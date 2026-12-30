package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.data.local.UserPrefs
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateGroupedTransactionList
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceCard
import com.example.ui.components.TransactionDetailsSheet
import com.example.ui.theme.financeColors
import com.example.viewmodel.FinanceCalculator

@Composable
fun ExpenseScreen(
    prefs: UserPrefs,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    members: List<FamilyMemberEntity>,
    onEdit: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var searchQuery by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("ALL") }
    var selectedMember by remember { mutableStateOf("ALL") }
    var newestFirst by remember { mutableStateOf(true) }
    var deleteTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var detailTarget by remember { mutableStateOf<TransactionEntity?>(null) }

    val allExpense = remember(transactions) { transactions.filter { !it.deleted && it.type == TxType.EXPENSE } }
    val expenseCats = remember(prefs.customCategoriesJson, prefs.hiddenCategoryIdsJson) { FinanceCategories.expenseCategoriesWithCustom() }
    val dayTotal = remember(allExpense) { FinanceCalculator.totalExpense(FinanceCalculator.filterByDate(allExpense, FinanceFormat.startOfTodayMs(), FinanceFormat.endOfTodayMs())) }
    val weekTotal = remember(allExpense) { FinanceCalculator.totalExpense(FinanceCalculator.filterByDate(allExpense, FinanceFormat.startOfWeekMs(), FinanceFormat.endOfTodayMs())) }
    val monthTotal = remember(allExpense) { FinanceCalculator.totalExpense(FinanceCalculator.filterByDate(allExpense, FinanceFormat.startOfMonthMs(0), FinanceFormat.endOfMonthMs(0))) }
    val yearTotal = remember(allExpense) { FinanceCalculator.totalExpense(FinanceCalculator.filterByDate(allExpense, FinanceFormat.startOfYearMs(), FinanceFormat.endOfTodayMs())) }

    val filtered = remember(allExpense, searchQuery, selectedCat, selectedMember) {
        allExpense.filter { tx ->
            val q = searchQuery.trim()
            val matchSearch = q.isBlank() || tx.title.contains(q, true) || tx.description.contains(q, true) || tx.itemsSummary.contains(q, true)
            val matchCat = selectedCat == "ALL" || tx.categoryId == selectedCat
            val matchMem = selectedMember == "ALL" || tx.memberName == selectedMember
            matchSearch && matchCat && matchMem
        }
    }
    val accMap = remember(accounts) { accounts.associate { it.id to it.name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(if (isBn) "খরচ ব্যবস্থাপনা" else "Expense Management", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniExpenseStat(if (isBn) "আজ" else "Today", dayTotal, currency, useBnNum, Modifier.weight(1f))
                    MiniExpenseStat(if (isBn) "সপ্তাহ" else "Week", weekTotal, currency, useBnNum, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniExpenseStat(if (isBn) "মাস" else "Month", monthTotal, currency, useBnNum, Modifier.weight(1f))
                    MiniExpenseStat(if (isBn) "বছর" else "Year", yearTotal, currency, useBnNum, Modifier.weight(1f))
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(if (isBn) "খরচ বা পণ্য খুঁজুন..." else "Search expense or items...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !newestFirst,
                        onClick = { newestFirst = !newestFirst },
                        label = { Text(if (newestFirst) (if (isBn) "নতুন তারিখ আগে" else "Newest Date") else (if (isBn) "পুরোনো তারিখ আগে" else "Oldest Date")) }
                    )
                }
                item { FilterChip(selected = selectedCat == "ALL", onClick = { selectedCat = "ALL" }, label = { Text(if (isBn) "সব খাত" else "All") }) }
                items(expenseCats, key = { it.id }) { cat ->
                    FilterChip(selected = selectedCat == cat.id, onClick = { selectedCat = cat.id }, label = { Text(cat.label(isBn)) })
                }
            }
        }
        if (members.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = selectedMember == "ALL", onClick = { selectedMember = "ALL" }, label = { Text(if (isBn) "সব সদস্য" else "All Members") }) }
                    items(members) { m ->
                        FilterChip(selected = selectedMember == m.name, onClick = { selectedMember = m.name }, label = { Text(m.name) })
                    }
                }
            }
        }
        item {
            FinanceCard {
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.ArrowUpward,
                        title = if (isBn) "কোনো খরচ পাওয়া যায়নি" else "No expense records",
                        subtitle = if (isBn) "+ বাটনে ক্লিক করে নতুন খরচ যোগ করুন" else "Tap + to add expense"
                    )
                } else {
                    DateGroupedTransactionList(
                        transactions = filtered,
                        accountNameMap = accMap,
                        isBn = isBn,
                        useBnNum = useBnNum,
                        currency = currency,
                        newestFirst = newestFirst,
                        onEdit = onEdit,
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
            accountNameMap = accMap,
            isBn = isBn,
            useBnNum = useBnNum,
            currency = currency,
            onDismiss = { detailTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = if (isBn) "খরচ মুছবেন?" else "Delete Expense?",
            message = "${target.title} (${FinanceFormat.formatMoney(target.amountPoisha, currency, useBnNum)})",
            isBn = isBn,
            onConfirm = { onDelete(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun MiniExpenseStat(label: String, poisha: Long, currency: String, useBnNum: Boolean, modifier: Modifier) {
    FinanceCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            FinanceFormat.formatMoney(poisha, currency, useBnNum),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.financeColors.expense
        )
    }
}
