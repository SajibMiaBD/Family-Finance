package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.BillEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FamilyFirestoreRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    suspend fun getUserProfile(): Result<FsUserProfile?> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val snap = db.collection("users").document(uid).get().await()
            if (!snap.exists()) return Result.success(null)
            Result.success(snap.toObject(FsUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(
        displayName: String,
        email: String,
        familyId: String,
        language: String,
        bengaliNumerals: Boolean,
        currency: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100).ifBlank { "Member" },
                    "email" to email.take(160),
                    "familyId" to familyId.take(128),
                    "language" to if (language == "en") "en" else "bn",
                    "bengaliNumerals" to bengaliNumerals,
                    "currency" to if (currency == "USD") "USD" else "BDT",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName.take(100).ifBlank { "Member" },
                    "email" to email.take(160),
                    "familyId" to familyId.take(128),
                    "language" to if (language == "en") "en" else "bn",
                    "bengaliNumerals" to bengaliNumerals,
                    "currency" to if (currency == "USD") "USD" else "BDT",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createFamily(name: String, currency: String = "BDT"): Result<FsFamily> {
        var path = "families"
        return try {
            val uid = requireUserId()
            val familyId = "fam_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val inviteCode = "FF${UUID.randomUUID().toString().replace("-", "").uppercase().take(6)}"
            val ref = db.collection("families").document(familyId)
            path = ref.path
            val payload = mapOf(
                "name" to name.trim().take(100).ifBlank { "আমাদের পরিবার" },
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "inviteCode" to inviteCode,
                "currency" to if (currency == "USD") "USD" else "BDT",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                FsFamily(
                    id = familyId,
                    name = payload["name"] as String,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    inviteCode = inviteCode,
                    currency = payload["currency"] as String
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun getMyFamilies(): Result<List<FsFamily>> {
        val path = "families"
        return try {
            val uid = requireUserId()
            val snap = db.collection("families")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            Result.success(snap.toObjects(FsFamily::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun getFamily(familyId: String): Result<FsFamily?> {
        val path = "families/$familyId"
        return try {
            requireUserId()
            val snap = db.collection("families").document(familyId).get().await()
            if (!snap.exists()) return Result.success(null)
            Result.success(snap.toObject(FsFamily::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createInvitation(familyId: String, familyName: String, inviteCode: String, role: String): Result<Unit> {
        val cleanCode = inviteCode.trim().uppercase()
        val path = "invitations/$cleanCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("invitations").document(cleanCode)
            val payload = mapOf(
                "familyId" to familyId,
                "familyName" to familyName.take(100),
                "inviteCode" to cleanCode,
                "role" to if (role in listOf("ADMIN", "MEMBER", "VIEWER")) role else "MEMBER",
                "status" to "active",
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvitation(inviteCode: String, displayName: String): Result<FsFamily> {
        val cleanCode = inviteCode.trim().uppercase()
        var path = "invitations/$cleanCode"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("invitations").document(cleanCode).get().await()
            val invite = inviteSnap.toObject(FsInvitation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("আমন্ত্রণ কোড পাওয়া যায়নি / Invite code not found"))
            if (invite.status != "active") {
                return Result.failure(IllegalStateException("আমন্ত্রণ কোডটি ইতিমধ্যে ব্যবহৃত বা বাতিল হয়েছে"))
            }
            val familyRef = db.collection("families").document(invite.familyId)
            path = familyRef.path
            familyRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("invitations").document(cleanCode).update(
                mapOf(
                    "status" to "used",
                    "acceptedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val updatedFamily = familyRef.get().await().toObject(FsFamily::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: FsFamily(id = invite.familyId, name = invite.familyName, memberUids = listOf(uid), inviteCode = cleanCode)
            // Add member document
            upsertMember(
                FamilyMemberEntity(
                    id = "mem_$uid",
                    familyId = updatedFamily.id,
                    userId = uid,
                    name = displayName.ifBlank { "সদস্য" },
                    role = invite.role,
                    joinedAtMs = System.currentTimeMillis(),
                    updatedAtMs = System.currentTimeMillis()
                ),
                updatedFamily.memberUids
            )
            Result.success(updatedFamily)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMember(member: FamilyMemberEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${member.familyId}/members/${member.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(member.familyId).collection("members").document(member.id)
            val safeName = member.name.trim().take(100).ifBlank { "সদস্য" }
            val safeRole = if (member.role in listOf("OWNER", "ADMIN", "MEMBER", "VIEWER")) member.role else "MEMBER"
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to member.familyId,
                        "memberUids" to uids,
                        "userId" to member.userId.ifBlank { uid },
                        "name" to safeName,
                        "role" to safeRole,
                        "joinedAtMs" to member.joinedAtMs.coerceAtLeast(0L),
                        "deleted" to member.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "name" to safeName,
                        "role" to safeRole,
                        "deleted" to member.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAccount(account: AccountEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${account.familyId}/accounts/${account.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(account.familyId).collection("accounts").document(account.id)
            val safeName = account.name.trim().take(80).ifBlank { "Account" }
            val safeType = if (account.accountType in listOf("CASH", "BKASH", "NAGAD", "ROCKET", "BANK", "OTHER")) account.accountType else "OTHER"
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to account.familyId,
                        "memberUids" to uids,
                        "name" to safeName,
                        "accountType" to safeType,
                        "openingBalancePoisha" to account.openingBalancePoisha.coerceAtLeast(0L),
                        "deleted" to account.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "name" to safeName,
                        "accountType" to safeType,
                        "openingBalancePoisha" to account.openingBalancePoisha.coerceAtLeast(0L),
                        "deleted" to account.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTransaction(tx: TransactionEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${tx.familyId}/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(tx.familyId).collection("transactions").document(tx.id)
            val validTypes = listOf("INCOME", "EXPENSE", "TRANSFER", "SAVINGS_IN", "SAVINGS_OUT", "LOAN_IN", "LOAN_OUT", "DEBT_PAYMENT")
            val safeType = if (tx.type in validTypes) tx.type else "EXPENSE"
            val safeCategory = tx.categoryId.trim().take(80).ifBlank { "other_expense" }
            val safeTitle = tx.title.trim().take(160).ifBlank { safeCategory }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to tx.familyId,
                        "memberUids" to uids,
                        "userId" to tx.userId.ifBlank { uid },
                        "type" to safeType,
                        "title" to safeTitle,
                        "amountPoisha" to tx.amountPoisha.coerceAtLeast(1L),
                        "categoryId" to safeCategory,
                        "subcategory" to tx.subcategory.take(80),
                        "accountId" to tx.accountId.take(128).ifBlank { "acc_cash" },
                        "toAccountId" to tx.toAccountId.take(128),
                        "memberName" to tx.memberName.take(100),
                        "paymentMethod" to tx.paymentMethod.take(60),
                        "dateMs" to tx.dateMs.coerceAtLeast(0L),
                        "description" to tx.description.take(500),
                        "itemsSummary" to tx.itemsSummary.take(1000),
                        "recurring" to tx.recurring,
                        "deleted" to tx.deleted,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "type" to safeType,
                        "title" to safeTitle,
                        "amountPoisha" to tx.amountPoisha.coerceAtLeast(1L),
                        "categoryId" to safeCategory,
                        "subcategory" to tx.subcategory.take(80),
                        "accountId" to tx.accountId.take(128).ifBlank { "acc_cash" },
                        "toAccountId" to tx.toAccountId.take(128),
                        "memberName" to tx.memberName.take(100),
                        "paymentMethod" to tx.paymentMethod.take(60),
                        "dateMs" to tx.dateMs.coerceAtLeast(0L),
                        "description" to tx.description.take(500),
                        "itemsSummary" to tx.itemsSummary.take(1000),
                        "recurring" to tx.recurring,
                        "deleted" to tx.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertGrocerySession(s: GrocerySessionEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${s.familyId}/grocerySessions/${s.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(s.familyId).collection("grocerySessions").document(s.id)
            val safeTitle = s.title.trim().take(140).ifBlank { "বাজার" }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to s.familyId,
                        "memberUids" to uids,
                        "title" to safeTitle,
                        "shopName" to s.shopName.take(120),
                        "purchasedBy" to s.purchasedBy.take(100),
                        "accountId" to s.accountId.take(128),
                        "dateMs" to s.dateMs.coerceAtLeast(0L),
                        "totalPoisha" to s.totalPoisha.coerceAtLeast(0L),
                        "itemCount" to s.itemCount.coerceIn(0, 500),
                        "itemsJson" to s.itemsJson.take(20000),
                        "notes" to s.notes.take(500),
                        "deleted" to s.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "title" to safeTitle,
                        "shopName" to s.shopName.take(120),
                        "purchasedBy" to s.purchasedBy.take(100),
                        "accountId" to s.accountId.take(128),
                        "dateMs" to s.dateMs.coerceAtLeast(0L),
                        "totalPoisha" to s.totalPoisha.coerceAtLeast(0L),
                        "itemCount" to s.itemCount.coerceIn(0, 500),
                        "itemsJson" to s.itemsJson.take(20000),
                        "notes" to s.notes.take(500),
                        "deleted" to s.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPriceHistory(entry: PriceHistoryEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${entry.familyId}/priceHistory/${entry.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(entry.familyId).collection("priceHistory").document(entry.id)
            val safeProduct = entry.productName.trim().take(120).ifBlank { "Item" }
            val safeUnit = entry.unit.trim().take(40).ifBlank { "PCS" }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to entry.familyId,
                        "memberUids" to uids,
                        "productName" to safeProduct,
                        "category" to entry.category.take(80),
                        "unit" to safeUnit,
                        "unitPricePoisha" to entry.unitPricePoisha.coerceAtLeast(0L),
                        "quantity" to entry.quantity.coerceAtLeast(0.001),
                        "shopName" to entry.shopName.take(120),
                        "dateMs" to entry.dateMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "productName" to safeProduct,
                        "category" to entry.category.take(80),
                        "unit" to safeUnit,
                        "unitPricePoisha" to entry.unitPricePoisha.coerceAtLeast(0L),
                        "quantity" to entry.quantity.coerceAtLeast(0.001),
                        "shopName" to entry.shopName.take(120),
                        "dateMs" to entry.dateMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePriceHistory(familyId: String, entryId: String): Result<Unit> {
        val path = "families/$familyId/priceHistory/$entryId"
        return try {
            requireUserId()
            db.collection("families").document(familyId).collection("priceHistory").document(entryId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBudget(b: BudgetEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${b.familyId}/budgets/${b.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(b.familyId).collection("budgets").document(b.id)
            val safeCategory = b.categoryId.trim().take(80).ifBlank { "overall" }
            val safeMonthKey = b.monthKey.trim().take(12).let { if (it.length >= 6) it else com.example.core.FinanceFormat.monthKey() }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to b.familyId,
                        "memberUids" to uids,
                        "categoryId" to safeCategory,
                        "monthKey" to safeMonthKey,
                        "limitPoisha" to b.limitPoisha.coerceAtLeast(1L),
                        "deleted" to b.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "categoryId" to safeCategory,
                        "monthKey" to safeMonthKey,
                        "limitPoisha" to b.limitPoisha.coerceAtLeast(1L),
                        "deleted" to b.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSavingsGoal(g: SavingsGoalEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${g.familyId}/savingsGoals/${g.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(g.familyId).collection("savingsGoals").document(g.id)
            val safeName = g.name.trim().take(120).ifBlank { "Savings" }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to g.familyId,
                        "memberUids" to uids,
                        "name" to safeName,
                        "targetPoisha" to g.targetPoisha.coerceAtLeast(1L),
                        "currentPoisha" to g.currentPoisha.coerceAtLeast(0L),
                        "targetDateMs" to g.targetDateMs,
                        "notes" to g.notes.take(400),
                        "deleted" to g.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "name" to safeName,
                        "targetPoisha" to g.targetPoisha.coerceAtLeast(1L),
                        "currentPoisha" to g.currentPoisha.coerceAtLeast(0L),
                        "targetDateMs" to g.targetDateMs,
                        "notes" to g.notes.take(400),
                        "deleted" to g.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDebt(d: DebtEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${d.familyId}/debts/${d.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(d.familyId).collection("debts").document(d.id)
            val safeDir = if (d.direction in listOf("BORROWED", "LENT", "LOAN_RECEIVED", "LOAN_GIVEN")) d.direction else "BORROWED"
            val safePerson = d.personName.trim().take(120).ifBlank { "Unknown" }
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to d.familyId,
                        "memberUids" to uids,
                        "direction" to safeDir,
                        "personName" to safePerson,
                        "principalPoisha" to d.principalPoisha.coerceAtLeast(1L),
                        "paidPrincipalPoisha" to d.paidPrincipalPoisha.coerceAtLeast(0L),
                        "paidInterestPoisha" to d.paidInterestPoisha.coerceAtLeast(0L),
                        "dateMs" to d.dateMs.coerceAtLeast(0L),
                        "dueDateMs" to d.dueDateMs,
                        "notes" to d.notes.take(500),
                        "deleted" to d.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "direction" to safeDir,
                        "personName" to safePerson,
                        "principalPoisha" to d.principalPoisha.coerceAtLeast(1L),
                        "paidPrincipalPoisha" to d.paidPrincipalPoisha.coerceAtLeast(0L),
                        "paidInterestPoisha" to d.paidInterestPoisha.coerceAtLeast(0L),
                        "dateMs" to d.dateMs.coerceAtLeast(0L),
                        "dueDateMs" to d.dueDateMs,
                        "notes" to d.notes.take(500),
                        "deleted" to d.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBill(b: BillEntity, memberUids: List<String>): Result<Unit> {
        val path = "families/${b.familyId}/bills/${b.id}"
        return try {
            val uid = requireUserId()
            val uids = (memberUids + uid).distinct().take(20)
            val ref = db.collection("families").document(b.familyId).collection("bills").document(b.id)
            val safeTitle = b.title.trim().take(140).ifBlank { "Bill" }
            val safeCategory = b.category.trim().take(80).ifBlank { "electricity" }
            val safeSchedule = if (b.schedule in listOf("MONTHLY", "QUARTERLY", "YEARLY", "ONCE")) b.schedule else "MONTHLY"
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "familyId" to b.familyId,
                        "memberUids" to uids,
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "amountPoisha" to b.amountPoisha.coerceAtLeast(1L),
                        "dueDateMs" to b.dueDateMs.coerceAtLeast(0L),
                        "schedule" to safeSchedule,
                        "paid" to b.paid,
                        "lastPaidMs" to b.lastPaidMs,
                        "accountId" to b.accountId.take(128),
                        "notes" to b.notes.take(500),
                        "deleted" to b.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberUids" to uids,
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "amountPoisha" to b.amountPoisha.coerceAtLeast(1L),
                        "dueDateMs" to b.dueDateMs.coerceAtLeast(0L),
                        "schedule" to safeSchedule,
                        "paid" to b.paid,
                        "lastPaidMs" to b.lastPaidMs,
                        "accountId" to b.accountId.take(128),
                        "notes" to b.notes.take(500),
                        "deleted" to b.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // Real-time snapshot listener for transactions matching firestore.rules allow list
    fun observeTransactions(familyId: String): Flow<List<FsTransaction>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/transactions"
        emitAll(
            db.collection("families").document(familyId).collection("transactions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pullAllSubcollections(familyId: String): Result<FamilySnapshot> {
        val path = "families/$familyId"
        return try {
            val uid = requireUserId()
            val famRef = db.collection("families").document(familyId)
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val members = famRef.collection("members").whereArrayContains("memberUids", uid).get().await().toObjects(FsFamilyMember::class.java, est)
            val accounts = famRef.collection("accounts").whereArrayContains("memberUids", uid).get().await().toObjects(FsAccount::class.java, est)
            val transactions = famRef.collection("transactions").whereArrayContains("memberUids", uid).get().await().toObjects(FsTransaction::class.java, est)
            val groceries = famRef.collection("grocerySessions").whereArrayContains("memberUids", uid).get().await().toObjects(FsGrocerySession::class.java, est)
            val prices = famRef.collection("priceHistory").whereArrayContains("memberUids", uid).get().await().toObjects(FsPriceHistory::class.java, est)
            val budgets = famRef.collection("budgets").whereArrayContains("memberUids", uid).get().await().toObjects(FsBudget::class.java, est)
            val goals = famRef.collection("savingsGoals").whereArrayContains("memberUids", uid).get().await().toObjects(FsSavingsGoal::class.java, est)
            val debts = famRef.collection("debts").whereArrayContains("memberUids", uid).get().await().toObjects(FsDebt::class.java, est)
            val bills = famRef.collection("bills").whereArrayContains("memberUids", uid).get().await().toObjects(FsBill::class.java, est)
            Result.success(
                FamilySnapshot(members, accounts, transactions, groceries, prices, budgets, goals, debts, bills)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllSubcollections(familyId: String): Result<Unit> {
        val path = "families/$familyId"
        return try {
            val uid = requireUserId()
            val famRef = db.collection("families").document(familyId)
            val cols = listOf(
                "transactions", "accounts", "members", "grocerySessions",
                "priceHistory", "budgets", "savingsGoals", "debts", "bills"
            )
            for (col in cols) {
                val snap = famRef.collection(col).whereArrayContains("memberUids", uid).get().await()
                if (!snap.isEmpty) {
                    val chunks = snap.documents.chunked(400)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

data class FamilySnapshot(
    val members: List<FsFamilyMember>,
    val accounts: List<FsAccount>,
    val transactions: List<FsTransaction>,
    val grocerySessions: List<FsGrocerySession>,
    val priceHistory: List<FsPriceHistory>,
    val budgets: List<FsBudget>,
    val savingsGoals: List<FsSavingsGoal>,
    val debts: List<FsDebt>,
    val bills: List<FsBill>
)
