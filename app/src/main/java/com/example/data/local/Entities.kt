package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object SyncStatus {
    const val SYNCED = "SYNCED"
    const val PENDING_UPSERT = "PENDING_UPSERT"
    const val PENDING_DELETE = "PENDING_DELETE"
}

object TxType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    const val TRANSFER = "TRANSFER"
    const val SAVINGS_IN = "SAVINGS_IN"
    const val SAVINGS_OUT = "SAVINGS_OUT"
    const val LOAN_IN = "LOAN_IN"
    const val LOAN_OUT = "LOAN_OUT"
    const val DEBT_PAYMENT = "DEBT_PAYMENT"
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val userId: String,
    val type: String, // INCOME, EXPENSE, TRANSFER, SAVINGS_IN, SAVINGS_OUT, LOAN_IN, LOAN_OUT, DEBT_PAYMENT
    val title: String,
    val amountPoisha: Long,
    val categoryId: String,
    val subcategory: String = "",
    val accountId: String,
    val toAccountId: String = "",
    val memberName: String = "",
    val paymentMethod: String = "CASH",
    val dateMs: Long,
    val description: String = "",
    val itemsSummary: String = "",
    val receiptUri: String = "",
    val recurring: Boolean = false,
    val deleted: Boolean = false,
    val createdBy: String,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val name: String,
    val accountType: String, // CASH, BKASH, NAGAD, ROCKET, BANK, OTHER
    val openingBalancePoisha: Long,
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val userId: String,
    val name: String,
    val role: String, // OWNER, ADMIN, MEMBER, VIEWER
    val joinedAtMs: Long,
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "grocery_sessions")
data class GrocerySessionEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val title: String,
    val shopName: String = "",
    val purchasedBy: String = "",
    val accountId: String = "",
    val dateMs: Long,
    val totalPoisha: Long,
    val itemCount: Int,
    val itemsJson: String = "[]",
    val notes: String = "",
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "price_history")
data class PriceHistoryEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val productName: String,
    val category: String = "grocery",
    val unit: String = "KG",
    val unitPricePoisha: Long,
    val quantity: Double,
    val shopName: String = "",
    val dateMs: Long,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val categoryId: String, // "overall" or specific expense category id
    val monthKey: String, // "YYYY-MM"
    val limitPoisha: Long,
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val name: String,
    val targetPoisha: Long,
    val currentPoisha: Long,
    val targetDateMs: Long = 0L,
    val notes: String = "",
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "savings_contributions")
data class SavingsContributionEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val goalId: String,
    val accountId: String,
    val amountPoisha: Long, // positive deposit, negative withdraw
    val dateMs: Long,
    val note: String = ""
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val direction: String, // BORROWED, LENT, LOAN_RECEIVED, LOAN_GIVEN
    val personName: String,
    val principalPoisha: Long,
    val paidPrincipalPoisha: Long = 0L,
    val paidInterestPoisha: Long = 0L,
    val dateMs: Long,
    val dueDateMs: Long = 0L,
    val notes: String = "",
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "debt_payments")
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val debtId: String,
    val principalPoisha: Long,
    val interestPoisha: Long,
    val accountId: String,
    val dateMs: Long,
    val note: String = ""
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val title: String,
    val category: String,
    val amountPoisha: Long,
    val dueDateMs: Long,
    val schedule: String = "MONTHLY", // MONTHLY, QUARTERLY, YEARLY, ONCE
    val paid: Boolean = false,
    val lastPaidMs: Long = 0L,
    val accountId: String = "",
    val notes: String = "",
    val deleted: Boolean = false,
    val updatedAtMs: Long,
    val syncStatus: String = SyncStatus.PENDING_UPSERT
)

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val title: String,
    val message: String,
    val type: String, // BUDGET_WARNING, BILL_DUE, SAVINGS, SYNC, INVITE
    val createdAtMs: Long,
    val read: Boolean = false
)
