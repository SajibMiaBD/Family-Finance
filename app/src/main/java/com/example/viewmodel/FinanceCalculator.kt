package com.example.viewmodel

import com.example.core.FinanceFormat
import com.example.core.GroceryItemsCodec
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import java.util.Calendar

enum class DateRangeFilter(val labelBn: String, val labelEn: String) {
    TODAY("আজ", "Today"),
    WEEK("এই সপ্তাহ", "This Week"),
    MONTH("এই মাস", "This Month"),
    LAST_MONTH("গত মাস", "Last Month"),
    YEAR("এই বছর", "This Year"),
    CUSTOM("নির্দিষ্ট তারিখ", "Custom");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn
}

data class AccountBalance(
    val account: AccountEntity,
    val balancePoisha: Long
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val spentPoisha: Long,
    val ratio: Double // 0.0..1.0+
)

data class ProductPriceComparison(
    val productName: String,
    val unit: String,
    val latestPricePoisha: Long,
    val previousPricePoisha: Long?,
    val latestDateMs: Long,
    val previousDateMs: Long?,
    val latestShop: String,
    val entryCount: Int
) {
    val diffPoisha: Long?
        get() = previousPricePoisha?.let { latestPricePoisha - it }
}

data class MonthlyPoint(
    val monthKey: String,
    val incomePoisha: Long,
    val expensePoisha: Long,
    val savingsPoisha: Long
)

object FinanceCalculator {
    fun dateRangeBounds(
        filter: DateRangeFilter,
        customStartMs: Long = FinanceFormat.startOfMonthMs(),
        customEndMs: Long = FinanceFormat.endOfTodayMs()
    ): Pair<Long, Long> = when (filter) {
        DateRangeFilter.TODAY -> FinanceFormat.startOfTodayMs() to FinanceFormat.endOfTodayMs()
        DateRangeFilter.WEEK -> FinanceFormat.startOfWeekMs() to FinanceFormat.endOfTodayMs()
        DateRangeFilter.MONTH -> FinanceFormat.startOfMonthMs(0) to FinanceFormat.endOfMonthMs(0)
        DateRangeFilter.LAST_MONTH -> FinanceFormat.startOfMonthMs(-1) to FinanceFormat.endOfMonthMs(-1)
        DateRangeFilter.YEAR -> FinanceFormat.startOfYearMs() to FinanceFormat.endOfTodayMs()
        DateRangeFilter.CUSTOM -> minOf(customStartMs, customEndMs) to maxOf(customStartMs, customEndMs)
    }

    fun filterByDate(
        transactions: List<TransactionEntity>,
        startMs: Long,
        endMs: Long
    ): List<TransactionEntity> = transactions.filter { !it.deleted && it.dateMs in startMs..endMs }

    // Transfers, savings transfers, and loan principals are strictly excluded from income/expense totals
    fun totalIncome(transactions: List<TransactionEntity>): Long =
        transactions.filter { !it.deleted && it.type == TxType.INCOME }.sumOf { it.amountPoisha }

    fun totalExpense(transactions: List<TransactionEntity>): Long =
        transactions.filter { !it.deleted && it.type == TxType.EXPENSE }.sumOf { it.amountPoisha }

    fun netCashFlow(transactions: List<TransactionEntity>): Long =
        totalIncome(transactions) - totalExpense(transactions)

    fun totalSavings(goals: List<SavingsGoalEntity>): Long =
        goals.filter { !it.deleted }.sumOf { it.currentPoisha }

    // Account Balance = Opening Balance + Credits - Debits
    // Transfers credit destination account & debit source account without changing total family balance
    fun computeAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ): List<AccountBalance> {
        val activeTx = transactions.filter { !it.deleted }
        return accounts.filter { !it.deleted }.map { account ->
            var balance = account.openingBalancePoisha
            activeTx.forEach { tx ->
                when (tx.type) {
                    TxType.INCOME -> if (tx.accountId == account.id) balance += tx.amountPoisha
                    TxType.EXPENSE -> if (tx.accountId == account.id) balance -= tx.amountPoisha
                    TxType.TRANSFER -> {
                        if (tx.accountId == account.id) balance -= tx.amountPoisha
                        if (tx.toAccountId == account.id) balance += tx.amountPoisha
                    }
                    TxType.SAVINGS_IN -> if (tx.accountId == account.id) balance -= tx.amountPoisha
                    TxType.SAVINGS_OUT -> if (tx.accountId == account.id) balance += tx.amountPoisha
                    TxType.LOAN_IN -> if (tx.accountId == account.id) balance += tx.amountPoisha
                    TxType.LOAN_OUT -> if (tx.accountId == account.id) balance -= tx.amountPoisha
                    TxType.DEBT_PAYMENT -> if (tx.accountId == account.id) balance -= tx.amountPoisha
                }
            }
            AccountBalance(account, balance)
        }
    }

    fun familyBalance(accountBalances: List<AccountBalance>): Long =
        accountBalances.sumOf { it.balancePoisha }

    fun expenseByCategory(transactions: List<TransactionEntity>): List<Pair<String, Long>> =
        transactions.filter { !it.deleted && it.type == TxType.EXPENSE }
            .groupBy { it.categoryId }
            .map { (cat, list) -> cat to list.sumOf { it.amountPoisha } }
            .sortedByDescending { it.second }

    fun incomeByMember(transactions: List<TransactionEntity>): Map<String, Long> =
        transactions.filter { !it.deleted && it.type == TxType.INCOME }
            .groupBy { it.memberName.ifBlank { "Member" } }
            .mapValues { (_, list) -> list.sumOf { it.amountPoisha } }

    fun expenseByMember(transactions: List<TransactionEntity>): Map<String, Long> =
        transactions.filter { !it.deleted && it.type == TxType.EXPENSE }
            .groupBy { it.memberName.ifBlank { "Member" } }
            .mapValues { (_, list) -> list.sumOf { it.amountPoisha } }

    fun mostExpensiveDay(transactions: List<TransactionEntity>): Pair<Long, Long>? {
        val expenses = transactions.filter { !it.deleted && it.type == TxType.EXPENSE }
        if (expenses.isEmpty()) return null
        val grouped = expenses.groupBy { tx ->
            val cal = Calendar.getInstance(FinanceFormat.dhakaTimeZone)
            cal.timeInMillis = tx.dateMs
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }.mapValues { (_, list) -> list.sumOf { it.amountPoisha } }
        return grouped.maxByOrNull { it.value }?.toPair()
    }

    fun computeBudgetStatuses(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        monthKey: String
    ): List<BudgetStatus> {
        val monthTx = transactions.filter {
            !it.deleted && it.type == TxType.EXPENSE && FinanceFormat.monthKey(it.dateMs) == monthKey
        }
        val totalMonthExpense = monthTx.sumOf { it.amountPoisha }
        return budgets.filter { !it.deleted && it.monthKey == monthKey }.map { budget ->
            val spent = if (budget.categoryId == "overall") {
                totalMonthExpense
            } else {
                monthTx.filter { it.categoryId == budget.categoryId }.sumOf { it.amountPoisha }
            }
            val ratio = if (budget.limitPoisha > 0) spent.toDouble() / budget.limitPoisha.toDouble() else 0.0
            BudgetStatus(budget, spent, ratio)
        }
    }

    fun computeMonthlyTrend(
        transactions: List<TransactionEntity>,
        goals: List<SavingsGoalEntity>,
        monthsBack: Int = 6,
        openingBalancePoisha: Long = 0L
    ): List<MonthlyPoint> {
        val activeTx = transactions.filter { !it.deleted }
        val points = mutableListOf<MonthlyPoint>()
        for (i in (monthsBack - 1) downTo 0) {
            val start = FinanceFormat.startOfMonthMs(-i)
            val end = FinanceFormat.endOfMonthMs(-i)
            val mKey = FinanceFormat.monthKey(start)
            val inMonth = activeTx.filter { FinanceFormat.monthKey(it.dateMs) == mKey }
            val inc = inMonth.filter { it.type == TxType.INCOME }.sumOf { it.amountPoisha }
            val exp = inMonth.filter { it.type == TxType.EXPENSE }.sumOf { it.amountPoisha }
            val upToEnd = activeTx.filter { it.dateMs <= end }
            val cumInc = upToEnd.filter { it.type == TxType.INCOME }.sumOf { it.amountPoisha }
            val cumExp = upToEnd.filter { it.type == TxType.EXPENSE }.sumOf { it.amountPoisha }
            val cumBalance = (openingBalancePoisha + cumInc - cumExp).coerceAtLeast(0L)
            points.add(MonthlyPoint(mKey, inc, exp, cumBalance))
        }
        return points
    }

    fun extractExpenseProductNames(tx: TransactionEntity): Set<String> {
        val names = mutableSetOf<String>()
        val cleanTitle = tx.title.trim().lowercase()
        if (cleanTitle.isNotEmpty()) names.add(cleanTitle)
        if (tx.itemsSummary.isNotBlank()) {
            val parsed = GroceryItemsCodec.parse(tx.itemsSummary)
            parsed.forEach { item ->
                val clean = item.name.trim().lowercase()
                if (clean.isNotEmpty()) names.add(clean)
            }
        }
        return names
    }

    fun priceMatchesTransaction(entry: PriceHistoryEntity, tx: TransactionEntity): Boolean {
        if (entry.id == "pr_tx_${tx.id}" || entry.id.startsWith("pr_${tx.id}_")) return true
        val entryName = entry.productName.trim().lowercase()
        if (entryName.isEmpty()) return false
        val sameDay = FinanceFormat.dayKey(entry.dateMs) == FinanceFormat.dayKey(tx.dateMs)
        if (!sameDay) return false
        val txNames = extractExpenseProductNames(tx)
        return entryName in txNames
    }

    /**
     * Excludes PriceHistory entries that belong to soft-deleted expense transactions
     * (both new deterministic IDs and legacy rows matched by product name + day),
     * while keeping entries linked to active expenses or price-only grocery entries.
     */
    fun filterActivePriceHistory(
        history: List<PriceHistoryEntity>,
        allTransactions: List<TransactionEntity>
    ): List<PriceHistoryEntity> {
        val activeExpenses = allTransactions.filter { !it.deleted && it.type == TxType.EXPENSE }
        val deletedExpenses = allTransactions.filter { it.deleted && it.type == TxType.EXPENSE }
        if (deletedExpenses.isEmpty()) return history

        val deletedTxIds = deletedExpenses.map { it.id }.toSet()
        val activeDayProducts = buildSet {
            activeExpenses.forEach { tx ->
                val day = FinanceFormat.dayKey(tx.dateMs)
                extractExpenseProductNames(tx).forEach { name -> add(day to name) }
            }
        }
        val deletedDayProducts = buildSet {
            deletedExpenses.forEach { tx ->
                val day = FinanceFormat.dayKey(tx.dateMs)
                extractExpenseProductNames(tx).forEach { name -> add(day to name) }
            }
        }
        val activeProductNames = buildSet {
            activeExpenses.forEach { tx ->
                extractExpenseProductNames(tx).forEach { add(it) }
            }
        }
        val deletedProductPrices = buildSet {
            deletedExpenses.forEach { tx ->
                extractExpenseProductNames(tx).forEach { add(it to tx.amountPoisha) }
            }
        }

        return history.filter { entry ->
            // 1. Explicitly tied to a deleted transaction ID
            if (entry.id.startsWith("pr_tx_")) {
                val txId = entry.id.removePrefix("pr_tx_")
                if (txId in deletedTxIds) return@filter false
            }
            if (entry.id.startsWith("pr_tx")) {
                val matchedDeletedId = deletedTxIds.firstOrNull { entry.id.startsWith("pr_${it}_") }
                if (matchedDeletedId != null) return@filter false
            }

            // 2. Legacy row matching a deleted expense on the same day (unless an active expense also matches)
            val entryName = entry.productName.trim().lowercase()
            val entryDay = FinanceFormat.dayKey(entry.dateMs)
            val key = entryDay to entryName
            if (key in deletedDayProducts && key !in activeDayProducts) {
                return@filter false
            }

            // 3. Fallback for legacy deleted expense entries whose date shifted slightly
            if (entryName !in activeProductNames && (entryName to entry.unitPricePoisha) in deletedProductPrices) {
                return@filter false
            }

            true
        }
    }

    fun compareProductPrices(history: List<PriceHistoryEntity>): List<ProductPriceComparison> =
        history.groupBy { "${it.productName.trim().lowercase()}|${it.unit.lowercase()}" }
            .map { (_, entries) ->
                val sorted = entries.sortedByDescending { it.dateMs }
                val latest = sorted.first()
                val prev = sorted.getOrNull(1)
                ProductPriceComparison(
                    productName = latest.productName,
                    unit = latest.unit,
                    latestPricePoisha = latest.unitPricePoisha,
                    previousPricePoisha = prev?.unitPricePoisha,
                    latestDateMs = latest.dateMs,
                    previousDateMs = prev?.dateMs,
                    latestShop = latest.shopName,
                    entryCount = sorted.size
                )
            }.sortedBy { it.productName.lowercase() }

    fun debtTotals(debts: List<DebtEntity>): Triple<Long, Long, Long> {
        val active = debts.filter { !it.deleted }
        val totalBorrowed = active.filter { it.direction == "BORROWED" || it.direction == "LOAN_RECEIVED" }
            .sumOf { (it.principalPoisha - it.paidPrincipalPoisha).coerceAtLeast(0L) }
        val totalLent = active.filter { it.direction == "LENT" || it.direction == "LOAN_GIVEN" }
            .sumOf { (it.principalPoisha - it.paidPrincipalPoisha).coerceAtLeast(0L) }
        return Triple(totalBorrowed, totalLent, totalLent - totalBorrowed)
    }
}
