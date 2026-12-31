package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE familyId = :familyId AND deleted = 0 ORDER BY dateMs DESC, updatedAtMs DESC")
    fun observeAll(familyId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(familyId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE familyId = :familyId")
    suspend fun getAllSnapshot(familyId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE familyId = :familyId ORDER BY dateMs DESC, updatedAtMs DESC")
    fun observeAllIncludingDeleted(familyId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?
}

@Dao
interface AccountDao {
    @Query(
        "SELECT * FROM accounts WHERE familyId = :familyId AND deleted = 0 " +
            "ORDER BY CASE accountType " +
            "WHEN 'CASH' THEN 0 " +
            "WHEN 'BKASH' THEN 1 " +
            "WHEN 'NAGAD' THEN 2 " +
            "WHEN 'ROCKET' THEN 3 " +
            "WHEN 'BANK' THEN 4 " +
            "ELSE 5 END ASC, name ASC"
    )
    fun observeAll(familyId: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(familyId: String): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE familyId = :familyId")
    suspend fun getAllSnapshot(familyId: String): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AccountEntity>)

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Query("DELETE FROM accounts WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)
}

@Dao
interface FamilyMemberDao {
    @Query("SELECT * FROM family_members WHERE familyId = :familyId AND deleted = 0 ORDER BY joinedAtMs ASC")
    fun observeAll(familyId: String): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(familyId: String): List<FamilyMemberEntity>

    @Query("SELECT * FROM family_members WHERE familyId = :familyId")
    suspend fun getAllSnapshot(familyId: String): List<FamilyMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FamilyMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FamilyMemberEntity>)

    @Query("DELETE FROM family_members WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)
}

@Dao
interface GroceryDao {
    @Query("SELECT * FROM grocery_sessions WHERE familyId = :familyId AND deleted = 0 ORDER BY dateMs DESC")
    fun observeSessions(familyId: String): Flow<List<GrocerySessionEntity>>

    @Query("SELECT * FROM grocery_sessions WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSessions(familyId: String): List<GrocerySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: GrocerySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<GrocerySessionEntity>)

    @Query("SELECT * FROM price_history WHERE familyId = :familyId ORDER BY dateMs DESC")
    fun observePriceHistory(familyId: String): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingPrices(familyId: String): List<PriceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrice(entry: PriceHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrices(entries: List<PriceHistoryEntity>)

    @Query("SELECT * FROM grocery_sessions WHERE familyId = :familyId")
    suspend fun getAllSessionsSnapshot(familyId: String): List<GrocerySessionEntity>

    @Query("SELECT * FROM price_history WHERE familyId = :familyId")
    suspend fun getAllPricesSnapshot(familyId: String): List<PriceHistoryEntity>

    @Query("DELETE FROM grocery_sessions WHERE familyId = :familyId")
    suspend fun clearSessions(familyId: String)

    @Query("DELETE FROM price_history WHERE familyId = :familyId")
    suspend fun clearPrices(familyId: String)

    @Query("DELETE FROM price_history WHERE id = :id")
    suspend fun deletePriceById(id: String)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE familyId = :familyId AND deleted = 0 ORDER BY monthKey DESC, categoryId ASC")
    fun observeAll(familyId: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(familyId: String): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("SELECT * FROM budgets WHERE familyId = :familyId")
    suspend fun getAllSnapshot(familyId: String): List<BudgetEntity>

    @Query("DELETE FROM budgets WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)
}

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals WHERE familyId = :familyId AND deleted = 0 ORDER BY updatedAtMs DESC")
    fun observeGoals(familyId: String): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingGoals(familyId: String): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<SavingsGoalEntity>)

    @Query("SELECT * FROM savings_contributions WHERE familyId = :familyId ORDER BY dateMs DESC")
    fun observeContributions(familyId: String): Flow<List<SavingsContributionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContribution(entry: SavingsContributionEntity)

    @Query("SELECT * FROM savings_goals WHERE familyId = :familyId")
    suspend fun getAllGoalsSnapshot(familyId: String): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_contributions WHERE familyId = :familyId")
    suspend fun getAllContributionsSnapshot(familyId: String): List<SavingsContributionEntity>

    @Query("DELETE FROM savings_goals WHERE familyId = :familyId")
    suspend fun clearGoals(familyId: String)

    @Query("DELETE FROM savings_contributions WHERE familyId = :familyId")
    suspend fun clearContributions(familyId: String)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts WHERE familyId = :familyId AND deleted = 0 ORDER BY dateMs DESC")
    fun observeDebts(familyId: String): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingDebts(familyId: String): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebts(debts: List<DebtEntity>)

    @Query("SELECT * FROM debt_payments WHERE familyId = :familyId ORDER BY dateMs DESC")
    fun observePayments(familyId: String): Flow<List<DebtPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: DebtPaymentEntity)

    @Query("SELECT * FROM debts WHERE familyId = :familyId")
    suspend fun getAllDebtsSnapshot(familyId: String): List<DebtEntity>

    @Query("SELECT * FROM debt_payments WHERE familyId = :familyId")
    suspend fun getAllPaymentsSnapshot(familyId: String): List<DebtPaymentEntity>

    @Query("DELETE FROM debts WHERE familyId = :familyId")
    suspend fun clearDebts(familyId: String)

    @Query("DELETE FROM debt_payments WHERE familyId = :familyId")
    suspend fun clearPayments(familyId: String)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE familyId = :familyId AND deleted = 0 ORDER BY dueDateMs ASC")
    fun observeBills(familyId: String): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE familyId = :familyId AND syncStatus != 'SYNCED'")
    suspend fun getPendingBills(familyId: String): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBill(bill: BillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBills(bills: List<BillEntity>)

    @Query("SELECT * FROM bills WHERE familyId = :familyId")
    suspend fun getAllBillsSnapshot(familyId: String): List<BillEntity>

    @Query("DELETE FROM bills WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM app_notifications WHERE familyId = :familyId ORDER BY createdAtMs DESC LIMIT 50")
    fun observeAll(familyId: String): Flow<List<AppNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AppNotificationEntity)

    @Query("UPDATE app_notifications SET read = 1 WHERE familyId = :familyId")
    suspend fun markAllRead(familyId: String)

    @Query("SELECT * FROM app_notifications WHERE familyId = :familyId ORDER BY createdAtMs DESC")
    suspend fun getAllSnapshot(familyId: String): List<AppNotificationEntity>

    @Query("DELETE FROM app_notifications WHERE familyId = :familyId")
    suspend fun clearFamily(familyId: String)
}
