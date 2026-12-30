package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val familyId: String = "",
    val language: String = "bn",
    val bengaliNumerals: Boolean = true,
    val currency: String = "BDT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsFamily(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val currency: String = "BDT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsFamilyMember(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val userId: String = "",
    val name: String = "",
    val role: String = "MEMBER",
    val joinedAtMs: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsAccount(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val accountType: String = "CASH",
    val openingBalancePoisha: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTransaction(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val userId: String = "",
    val type: String = "EXPENSE",
    val title: String = "",
    val amountPoisha: Long = 0L,
    val categoryId: String = "other_expense",
    val subcategory: String = "",
    val accountId: String = "",
    val toAccountId: String = "",
    val memberName: String = "",
    val paymentMethod: String = "CASH",
    val dateMs: Long = 0L,
    val description: String = "",
    val itemsSummary: String = "",
    val recurring: Boolean = false,
    val deleted: Boolean = false,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsGrocerySession(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val shopName: String = "",
    val purchasedBy: String = "",
    val accountId: String = "",
    val dateMs: Long = 0L,
    val totalPoisha: Long = 0L,
    val itemCount: Int = 0,
    val itemsJson: String = "[]",
    val notes: String = "",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsPriceHistory(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val productName: String = "",
    val category: String = "grocery",
    val unit: String = "KG",
    val unitPricePoisha: Long = 0L,
    val quantity: Double = 1.0,
    val shopName: String = "",
    val dateMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsBudget(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val categoryId: String = "overall",
    val monthKey: String = "",
    val limitPoisha: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSavingsGoal(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val targetPoisha: Long = 0L,
    val currentPoisha: Long = 0L,
    val targetDateMs: Long = 0L,
    val notes: String = "",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsDebt(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val direction: String = "BORROWED",
    val personName: String = "",
    val principalPoisha: Long = 0L,
    val paidPrincipalPoisha: Long = 0L,
    val paidInterestPoisha: Long = 0L,
    val dateMs: Long = 0L,
    val dueDateMs: Long = 0L,
    val notes: String = "",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsBill(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val category: String = "electricity",
    val amountPoisha: Long = 0L,
    val dueDateMs: Long = 0L,
    val schedule: String = "MONTHLY",
    val paid: Boolean = false,
    val lastPaidMs: Long = 0L,
    val accountId: String = "",
    val notes: String = "",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsInvitation(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val familyName: String = "",
    val inviteCode: String = "",
    val role: String = "MEMBER",
    val status: String = "active",
    val createdBy: String = "",
    val acceptedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
