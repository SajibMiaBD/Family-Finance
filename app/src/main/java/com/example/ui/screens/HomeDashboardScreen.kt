package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import com.example.R
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.data.local.UserPrefs
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateFilterRow
import com.example.ui.components.DateGroupedTransactionList
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ExpenseCategoryPieChart
import com.example.ui.components.FinanceCard
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothTrendLineChart
import com.example.ui.components.SyncStatusBadge
import com.example.ui.components.TransactionDetailsSheet
import com.example.ui.theme.financeColors
import com.example.viewmodel.AccountBalance
import com.example.viewmodel.DateRangeFilter
import com.example.viewmodel.FinanceCalculator
import com.example.viewmodel.SyncUiState

@Composable
fun HomeDashboardScreen(
    prefs: UserPrefs,
    syncState: SyncUiState,
    pendingSyncCount: Int,
    accountBalances: List<AccountBalance>,
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    budgets: List<BudgetEntity>,
    savingsGoals: List<SavingsGoalEntity>,
    onSyncClick: () -> Unit,
    onQuickIncome: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickTransfer: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onOpenIncomeTab: () -> Unit = {},
    onOpenExpenseTab: () -> Unit = {},
    onEditTransaction: (TransactionEntity) -> Unit = {},
    onDeleteTransaction: (TransactionEntity) -> Unit = {}
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var dateFilter by remember { mutableStateOf(DateRangeFilter.MONTH) }
    var deleteTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var detailTarget by remember { mutableStateOf<TransactionEntity?>(null) }

    var familyBalanceRevealed by remember { mutableStateOf(false) }
    var familyBalanceRevealTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(familyBalanceRevealed, familyBalanceRevealTrigger) {
        if (familyBalanceRevealed) {
            delay(4000L)
            familyBalanceRevealed = false
        }
    }
    val toggleFamilyBalanceVisibility: () -> Unit = {
        if (familyBalanceRevealed) {
            familyBalanceRevealed = false
        } else {
            familyBalanceRevealed = true
            familyBalanceRevealTrigger++
        }
    }

    var savingsRevealed by remember { mutableStateOf(false) }
    var savingsRevealTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(savingsRevealed, savingsRevealTrigger) {
        if (savingsRevealed) {
            delay(4000L)
            savingsRevealed = false
        }
    }
    val toggleSavingsVisibility: () -> Unit = {
        if (savingsRevealed) {
            savingsRevealed = false
        } else {
            savingsRevealed = true
            savingsRevealTrigger++
        }
    }

    val (rangeStart, rangeEnd) = remember(dateFilter) { FinanceCalculator.dateRangeBounds(dateFilter) }
    val filteredTx = remember(transactions, rangeStart, rangeEnd) {
        FinanceCalculator.filterByDate(transactions, rangeStart, rangeEnd)
    }

    val familyBalance = remember(accountBalances) { FinanceCalculator.familyBalance(accountBalances) }
    val latestIncomePoisha = remember(transactions) {
        transactions
            .filter { !it.deleted && it.type == TxType.INCOME }
            .maxWithOrNull(compareBy<TransactionEntity> { it.dateMs }.thenBy { it.updatedAtMs })
            ?.amountPoisha ?: 0L
    }
    val latestExpensePoisha = remember(transactions) {
        transactions
            .filter { !it.deleted && it.type == TxType.EXPENSE }
            .maxWithOrNull(compareBy<TransactionEntity> { it.dateMs }.thenBy { it.updatedAtMs })
            ?.amountPoisha ?: 0L
    }
    // Unified savings and family balance: all income goes into savings, all expenses reduce both equally
    val currencySymbol = if (currency == "USD") "$" else "৳"
    val maskedAmount = "$currencySymbol ***"
    val formattedFamilyBalance = remember(familyBalance, currency, useBnNum) {
        FinanceFormat.formatMoney(familyBalance, currency, useBnNum)
    }
    val displayedFamilyBalance = if (familyBalanceRevealed) formattedFamilyBalance else maskedAmount
    val displayedTotalSavings = if (savingsRevealed) formattedFamilyBalance else maskedAmount
    val openingTotal = remember(accountBalances) { accountBalances.sumOf { it.account.openingBalancePoisha } }

    val todayTx = remember(transactions) {
        FinanceCalculator.filterByDate(transactions, FinanceFormat.startOfTodayMs(), FinanceFormat.endOfTodayMs())
    }
    val todayExpense = remember(todayTx) { FinanceCalculator.totalExpense(todayTx) }

    val monthTx = remember(transactions) {
        FinanceCalculator.filterByDate(transactions, FinanceFormat.startOfMonthMs(0), FinanceFormat.endOfMonthMs(0))
    }
    val monthExpense = remember(monthTx) { FinanceCalculator.totalExpense(monthTx) }

    val monthKey = remember { FinanceFormat.monthKey() }
    val overallBudget = remember(budgets, monthKey) {
        budgets.firstOrNull { !it.deleted && it.monthKey == monthKey && it.categoryId == "overall" }
    }
    val remainingBudget = (overallBudget?.limitPoisha ?: 0L) - monthExpense

    val trendPoints = remember(transactions, savingsGoals, openingTotal) {
        FinanceCalculator.computeMonthlyTrend(transactions, savingsGoals, monthsBack = 6, openingBalancePoisha = openingTotal)
    }
    val expenseCategories = remember(filteredTx) { FinanceCalculator.expenseByCategory(filteredTx) }
    val accountNameMap = remember(accounts) { accounts.associate { it.id to it.name } }

    val bannerPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_dashboard_bg_1798393756434) else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prefs.activeFamilyName.ifBlank { if (isBn) "পারিবারিক অর্থ" else "Family Finance" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FinanceFormat.formatDate(System.currentTimeMillis(), isBn, useBnNum),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SyncStatusBadge(syncState, pendingSyncCount, isBn, onSyncClick)
            }
        }

        // Total Family Balance Hero Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                shadowElevation = if (MaterialTheme.financeColors.isSoftPremium) 6.dp else 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.financeColors.heroStart,
                                    MaterialTheme.financeColors.heroEnd
                                )
                            )
                        )
                ) {
                    AsyncImage(
                        model = R.drawable.img_dashboard_bg_1798393756434,
                        contentDescription = null,
                        placeholder = bannerPreview,
                        error = bannerPreview,
                        contentScale = ContentScale.Crop,
                        alpha = if (MaterialTheme.financeColors.isSoftPremium) 0.24f else 0.35f,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.financeColors.heroStart.copy(alpha = 0.72f),
                                        MaterialTheme.financeColors.heroEnd.copy(alpha = 0.56f)
                                    )
                                )
                            )
                    )
                    Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "মোট পারিবারিক ব্যালেন্স" else "Total Family Balance",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                                modifier = Modifier.clickable { onOpenRoute("ai_assistant") }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.financeColors.heroAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (isBn) "AI সহায়ক" else "AI Help", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val toggleFamilyA11y = if (familyBalanceRevealed) {
                            if (isBn) "পারিবারিক ব্যালেন্স লুকাতে ট্যাপ করুন" else "Tap to hide family balance"
                        } else {
                            if (isBn) "পারিবারিক ব্যালেন্স দেখতে ট্যাপ করুন" else "Tap to reveal family balance"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = toggleFamilyBalanceVisibility)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .semantics { contentDescription = toggleFamilyA11y }
                                .testTag("hero_balance_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = displayedFamilyBalance,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = responsiveHeroFontSize(displayedFamilyBalance),
                                    lineHeight = (responsiveHeroFontSize(displayedFamilyBalance).value + 6f).sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (familyBalanceRevealed) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = toggleFamilyA11y,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroMiniPill(
                                label = if (isBn) "সর্বশেষ আয়" else "Latest Income",
                                value = FinanceFormat.formatMoney(latestIncomePoisha, currency, useBnNum),
                                tint = Color(0xFF6EE7B7),
                                onClick = onOpenIncomeTab,
                                modifier = Modifier.weight(1f).testTag("hero_latest_income_pill")
                            )
                            HeroMiniPill(
                                label = if (isBn) "সর্বশেষ ব্যয়" else "Latest Expense",
                                value = FinanceFormat.formatMoney(latestExpensePoisha, currency, useBnNum),
                                tint = Color(0xFFFCA5A5),
                                onClick = onOpenExpenseTab,
                                modifier = Modifier.weight(1f).testTag("hero_latest_expense_pill")
                            )
                        }
                    }
                }
            }
        }

        // Date Filter Row
        item {
            DateFilterRow(
                selected = dateFilter,
                isBn = isBn,
                onSelect = { dateFilter = it }
            )
        }

        // Quick Actions
        item {
            val actions = listOf(
                Triple(if (isBn) "আয় যোগ" else "Income", Icons.Outlined.ArrowDownward, MaterialTheme.financeColors.income) to onQuickIncome,
                Triple(if (isBn) "খরচ যোগ" else "Expense", Icons.Outlined.ArrowUpward, MaterialTheme.financeColors.expense) to onQuickExpense,
                Triple(if (isBn) "বাজার" else "Grocery", Icons.Outlined.ShoppingCart, MaterialTheme.colorScheme.primary) to { onOpenRoute("grocery") },
                Triple(if (isBn) "স্থানান্তর" else "Transfer", Icons.Outlined.SwapHoriz, MaterialTheme.financeColors.balance) to onQuickTransfer,
                Triple(if (isBn) "বিল" else "Bill", Icons.Outlined.ReceiptLong, MaterialTheme.financeColors.warning) to { onOpenRoute("bills") }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(actions) { (meta, click) ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder),
                        shadowElevation = MaterialTheme.financeColors.cardShadowElevation,
                        modifier = Modifier
                            .clickable(onClick = click)
                            .testTag("quick_action_${meta.first}")
                    ) {
                        Column(
                            modifier = Modifier.widthIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(meta.third.copy(alpha = 0.13f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(meta.second, contentDescription = meta.first, tint = meta.third, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                meta.first,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // KPI Summary Grid (Savings, Today, This Month, Remaining Budget)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val toggleSavingsA11y = if (savingsRevealed) {
                    if (isBn) "মোট সঞ্চয় লুকাতে ট্যাপ করুন" else "Tap to hide total savings"
                } else {
                    if (isBn) "মোট সঞ্চয় দেখতে ট্যাপ করুন" else "Tap to reveal total savings"
                }
                KpiMetricCard(
                    title = if (isBn) "মোট সঞ্চয়" else "Total Savings",
                    value = displayedTotalSavings,
                    color = MaterialTheme.financeColors.income,
                    icon = if (savingsRevealed) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = toggleSavingsVisibility)
                        .semantics { contentDescription = toggleSavingsA11y }
                        .testTag("total_savings_toggle")
                )
                KpiMetricCard(
                    title = if (isBn) "আজকের খরচ" else "Today's Expense",
                    value = FinanceFormat.formatMoney(todayExpense, currency, useBnNum),
                    color = MaterialTheme.financeColors.expense,
                    icon = Icons.Outlined.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard(
                    title = if (isBn) "এই মাসের খরচ" else "Month Expense",
                    value = FinanceFormat.formatMoney(monthExpense, currency, useBnNum),
                    color = MaterialTheme.financeColors.warning,
                    icon = Icons.Outlined.ReceiptLong,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = if (isBn) "বাকি বাজেট" else "Remaining Budget",
                    value = if (overallBudget != null) FinanceFormat.formatMoney(remainingBudget, currency, useBnNum)
                    else (if (isBn) "সেট করুন" else "Set Budget"),
                    color = if (overallBudget != null && remainingBudget < 0) MaterialTheme.financeColors.expense else MaterialTheme.financeColors.balance,
                    icon = Icons.Outlined.PieChart,
                    modifier = Modifier.weight(1f).clickable { onOpenRoute("budgets") }
                )
            }
        }

        // Family Finance Modules Grid
        item {
            SectionHeader(title = if (isBn) "সকল মডিউল" else "Family Modules")
            Spacer(Modifier.height(6.dp))
            val modules = listOf(
                Triple("grocery", if (isBn) "স্মার্ট বাজার" else "Grocery", Icons.Outlined.ShoppingCart),
                Triple("accounts", if (isBn) "ওয়ালেট ও ব্যাংক" else "Wallets", Icons.Outlined.AccountBalanceWallet),
                Triple("budgets", if (isBn) "মাসিক বাজেট" else "Budgets", Icons.Outlined.PieChart),
                Triple("savings", if (isBn) "সঞ্চয় লক্ষ্য" else "Savings", Icons.Outlined.Savings),
                Triple("debts", if (isBn) "ঋণ ও ধার" else "Debts", Icons.Outlined.RequestQuote),
                Triple("bills", if (isBn) "বিল রিমাইন্ডার" else "Bills", Icons.Outlined.NotificationsActive),
                Triple("family", if (isBn) "পরিবারের সদস্য" else "Members", Icons.Outlined.Group),
                Triple("history", if (isBn) "সব লেনদেন" else "History", Icons.Outlined.History),
                Triple("ai_assistant", if (isBn) "AI সহায়ক" else "AI Assistant", Icons.Outlined.AutoAwesome)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modules.chunked(3).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (route, label, icon) ->
                            val accent = if (route == "ai_assistant") MaterialTheme.financeColors.balance else MaterialTheme.colorScheme.primary
                            FinanceCard(
                                modifier = Modifier.weight(1f).testTag("module_$route"),
                                contentPadding = PaddingValues(12.dp),
                                onClick = { onOpenRoute(route) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .background(accent.copy(alpha = 0.13f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Charts: Income vs Expense Bar Chart
        item {
            FinanceCard {
                Text(
                    if (isBn) "আয় বনাম খরচ (গত ৬ মাস)" else "Income vs Expense (6 Months)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                IncomeExpenseBarChart(trendPoints, isBn, useBnNum)
            }
        }

        // Expense Category Pie Chart
        item {
            FinanceCard {
                Text(
                    if (isBn) "খাতভিত্তিক খরচ" else "Expense by Category",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                ExpenseCategoryPieChart(expenseCategories, isBn, useBnNum, currency)
            }
        }

        // Monthly Expense Line Chart & Savings Growth
        item {
            FinanceCard {
                Text(
                    if (isBn) "মাসিক খরচের প্রবণতা" else "Monthly Expense Trend",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                SmoothTrendLineChart(
                    labels = trendPoints.map { FinanceFormat.monthLabelShort(it.monthKey, isBn) },
                    values = trendPoints.map { it.expensePoisha },
                    lineColor = MaterialTheme.financeColors.expense,
                    isBn = isBn
                )
            }
        }

        item {
            FinanceCard {
                Text(
                    if (isBn) "সঞ্চয় বৃদ্ধি" else "Savings Growth",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                SmoothTrendLineChart(
                    labels = trendPoints.map { FinanceFormat.monthLabelShort(it.monthKey, isBn) },
                    values = trendPoints.map { it.savingsPoisha },
                    lineColor = MaterialTheme.financeColors.income,
                    isBn = isBn
                )
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = if (isBn) "সাম্প্রতিক লেনদেন" else "Recent Transactions",
                actionLabel = if (isBn) "সব দেখুন" else "See All",
                onAction = { onOpenRoute("history") }
            )
            FinanceCard {
                val recent = remember(transactions) {
                    transactions
                        .filter { !it.deleted }
                        .sortedWith(compareByDescending<TransactionEntity> { it.dateMs }.thenByDescending { it.updatedAtMs })
                        .take(8)
                }
                if (recent.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Add,
                        title = if (isBn) "এখনো কোনো লেনদেন নেই" else "No transactions yet",
                        subtitle = if (isBn) "নিচের + বাটন চেপে প্রথম আয় বা খরচ যোগ করুন" else "Tap + below to add your first income or expense"
                    )
                } else {
                    DateGroupedTransactionList(
                        transactions = recent,
                        accountNameMap = accountNameMap,
                        isBn = isBn,
                        useBnNum = useBnNum,
                        currency = currency,
                        newestFirst = true,
                        onEdit = onEditTransaction,
                        onDelete = { deleteTarget = it },
                        onViewDetails = { detailTarget = it }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    detailTarget?.let { target ->
        TransactionDetailsSheet(
            tx = target,
            accountNameMap = accountNameMap,
            isBn = isBn,
            useBnNum = useBnNum,
            currency = currency,
            onDismiss = { detailTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = if (isBn) "লেনদেন মুছবেন?" else "Delete Transaction?",
            message = "${target.title} (${FinanceFormat.formatMoney(target.amountPoisha, currency, useBnNum)})",
            isBn = isBn,
            onConfirm = {
                onDeleteTransaction(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

private fun responsiveHeroFontSize(text: String): TextUnit = when {
    text.length <= 8 -> 34.sp
    text.length <= 10 -> 30.sp
    text.length <= 12 -> 26.sp
    text.length <= 14 -> 22.sp
    text.length <= 17 -> 19.sp
    text.length <= 20 -> 16.sp
    else -> 14.sp
}

private fun responsivePillFontSize(text: String): TextUnit = when {
    text.length <= 8 -> 16.sp
    text.length <= 11 -> 14.sp
    text.length <= 14 -> 12.sp
    else -> 11.sp
}

private fun responsiveKpiFontSize(text: String): TextUnit = when {
    text.length <= 9 -> 16.sp
    text.length <= 12 -> 14.sp
    text.length <= 15 -> 12.sp
    else -> 11.sp
}

@Composable
private fun HeroMiniPill(
    label: String,
    value: String,
    tint: Color,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = responsivePillFontSize(value),
                    lineHeight = (responsivePillFontSize(value).value + 4f).sp
                ),
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    FinanceCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = responsiveKpiFontSize(value),
                lineHeight = (responsiveKpiFontSize(value).value + 4f).sp
            ),
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 2
        )
    }
}
