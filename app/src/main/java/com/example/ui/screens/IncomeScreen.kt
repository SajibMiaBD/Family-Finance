package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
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
fun IncomeScreen(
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

    val allIncome = remember(transactions) { transactions.filter { !it.deleted && it.type == TxType.INCOME } }
    val incomeCats = remember(prefs.customCategoriesJson, prefs.hiddenCategoryIdsJson) { FinanceCategories.incomeCategoriesWithCustom() }
    val monthTotal = remember(allIncome) {
        FinanceCalculator.totalIncome(FinanceCalculator.filterByDate(allIncome, FinanceFormat.startOfMonthMs(0), FinanceFormat.endOfMonthMs(0)))
    }
    val yearTotal = remember(allIncome) {
        FinanceCalculator.totalIncome(FinanceCalculator.filterByDate(allIncome, FinanceFormat.startOfYearMs(), FinanceFormat.endOfTodayMs()))
    }
    val filtered = remember(allIncome, searchQuery, selectedCat, selectedMember) {
        allIncome.filter { tx ->
            val matchSearch = searchQuery.isBlank() || tx.title.contains(searchQuery, true) || tx.description.contains(searchQuery, true)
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
            Text(if (isBn) "আয় ব্যবস্থাপনা" else "Income Management", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinanceCard(modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "এই মাসের আয়" else "Monthly Income", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(FinanceFormat.formatMoney(monthTotal, currency, useBnNum), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.income)
                }
                FinanceCard(modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "বার্ষিক আয়" else "Yearly Income", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(FinanceFormat.formatMoney(yearTotal, currency, useBnNum), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.balance)
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(if (isBn) "আয়ের উৎস খুঁজুন..." else "Search income...") },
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
                item {
                    FilterChip(selected = selectedCat == "ALL", onClick = { selectedCat = "ALL" }, label = { Text(if (isBn) "সব খাত" else "All") })
                }
                items(incomeCats, key = { it.id }) { cat ->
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
                        icon = Icons.Outlined.ArrowDownward,
                        title = if (isBn) "কোনো আয় পাওয়া যায়নি" else "No income records",
                        subtitle = if (isBn) "+ বাটনে ক্লিক করে নতুন আয় যোগ করুন" else "Tap + to add income"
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
            title = if (isBn) "আয় মুছবেন?" else "Delete Income?",
            message = "${target.title} (${FinanceFormat.formatMoney(target.amountPoisha, currency, useBnNum)})",
            isBn = isBn,
            onConfirm = { onDelete(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
