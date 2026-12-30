package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyMembersScreen(
    prefs: UserPrefs,
    members: List<FamilyMemberEntity>,
    transactions: List<TransactionEntity>,
    onAddMember: (name: String, role: String) -> Unit,
    onRemoveMember: (FamilyMemberEntity) -> Unit,
    onCreateInvite: (role: String) -> String
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    val incByMem = remember(transactions) { FinanceCalculator.incomeByMember(transactions) }
    val expByMem = remember(transactions) { FinanceCalculator.expenseByMember(transactions) }

    var showAddDialog by remember { mutableStateOf(false) }
    var latestInvite by remember { mutableStateOf(prefs.activeFamilyInviteCode) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinanceCard {
                Text(prefs.activeFamilyName.ifBlank { if (isBn) "আমাদের পরিবার" else "Our Family" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${if (isBn) "আমন্ত্রণ কোড" else "Invite Code"}: $latestInvite",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(if (isBn) "সদস্য যোগ" else "Add Member")
                    }
                    OutlinedButton(onClick = { latestInvite = onCreateInvite("MEMBER") }, modifier = Modifier.weight(1f)) {
                        Text(if (isBn) "নতুন কোড" else "New Invite")
                    }
                }
            }
        }
        if (members.isEmpty()) {
            item { EmptyStateView(Icons.Outlined.Group, if (isBn) "কোনো সদস্য নেই" else "No members", "") }
        } else {
            items(members) { m ->
                val memInc = incByMem[m.name] ?: 0L
                val memExp = expByMem[m.name] ?: 0L
                FinanceCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${m.role} • ${FinanceFormat.formatShortDate(m.joinedAtMs, isBn, useBnNum)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (m.role != "OWNER") {
                            IconButton(onClick = { onRemoveMember(m) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.financeColors.expense)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${if (isBn) "আয়" else "Income"}: ${FinanceFormat.formatMoney(memInc, currency, useBnNum)}", color = MaterialTheme.financeColors.income, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("${if (isBn) "খরচ" else "Expense"}: ${FinanceFormat.formatMoney(memExp, currency, useBnNum)}", color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("MEMBER") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isBn) "নতুন সদস্য যোগ করুন" else "Add Family Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text(if (isBn) "সদস্যের নাম" else "Name") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("ADMIN", "MEMBER", "VIEWER").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) {
                        err = if (isBn) "সদস্যের নাম লিখুন" else "Enter member name"
                    } else {
                        onAddMember(name, role)
                        showAddDialog = false
                    }
                }) { Text(if (isBn) "যোগ করুন" else "Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}

@Composable
fun TransactionHistoryScreen(
    prefs: UserPrefs,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    onEdit: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var typeFilter by remember { mutableStateOf("ALL") }
    var accountFilter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var deleteTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var detailTarget by remember { mutableStateOf<TransactionEntity?>(null) }

    val accMap = remember(accounts) { accounts.associate { it.id to it.name } }
    val filtered = remember(transactions, typeFilter, accountFilter, search, newestFirst) {
        val base = transactions.filter { tx ->
            !tx.deleted &&
                (typeFilter == "ALL" || tx.type == typeFilter) &&
                (accountFilter == "ALL" || tx.accountId == accountFilter || tx.toAccountId == accountFilter) &&
                (search.isBlank() || tx.title.contains(search, true) || tx.memberName.contains(search, true) || tx.description.contains(search, true))
        }
        if (newestFirst) {
            base.sortedWith(compareByDescending<TransactionEntity> { it.dateMs }.thenByDescending { it.updatedAtMs })
        } else {
            base.sortedWith(compareBy<TransactionEntity> { it.dateMs }.thenBy { it.updatedAtMs })
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(if (isBn) "লেনদেন খুঁজুন..." else "Search transactions...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to (if (isBn) "সব" else "All"),
                    TxType.INCOME to (if (isBn) "আয়" else "Income"),
                    TxType.EXPENSE to (if (isBn) "খরচ" else "Expense"),
                    TxType.TRANSFER to (if (isBn) "স্থানান্তর" else "Transfer"),
                    TxType.SAVINGS_IN to (if (isBn) "সঞ্চয়" else "Savings"),
                    TxType.DEBT_PAYMENT to (if (isBn) "ঋণ পরিশোধ" else "Debt")
                ).forEach { (k, lbl) ->
                    item {
                        FilterChip(selected = typeFilter == k, onClick = { typeFilter = k }, label = { Text(lbl) })
                    }
                }
                item {
                    FilterChip(
                        selected = !newestFirst,
                        onClick = { newestFirst = !newestFirst },
                        label = { Text(if (newestFirst) (if (isBn) "নতুন আগে" else "Newest") else (if (isBn) "পুরোনো আগে" else "Oldest")) }
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(selected = accountFilter == "ALL", onClick = { accountFilter = "ALL" }, label = { Text(if (isBn) "সব অ্যাকাউন্ট" else "All Accounts") }) }
                items(accounts) { acc ->
                    FilterChip(selected = accountFilter == acc.id, onClick = { accountFilter = acc.id }, label = { Text(acc.name) })
                }
            }
        }
        item {
            FinanceCard {
                if (filtered.isEmpty()) {
                    EmptyStateView(Icons.Outlined.History, if (isBn) "কোনো লেনদেন পাওয়া যায়নি" else "No matching transactions", "")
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

    deleteTarget?.let { t ->
        ConfirmDeleteDialog(
            title = if (isBn) "লেনদেন মুছবেন?" else "Delete Transaction?",
            message = "${t.title} (${FinanceFormat.formatMoney(t.amountPoisha, currency, useBnNum)})",
            isBn = isBn,
            onConfirm = { onDelete(t); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
