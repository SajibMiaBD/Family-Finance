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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceCard
import com.example.ui.theme.financeColors
import com.example.viewmodel.AccountBalance
import com.example.viewmodel.FinanceCalculator

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    prefs: UserPrefs,
    accountBalances: List<AccountBalance>,
    onSaveAccount: (existingId: String?, name: String, type: String, openingPoisha: Long) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onQuickTransfer: () -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AccountEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("CASH") }
    var openingText by remember { mutableStateOf("0") }

    val totalBalance = remember(accountBalances) { FinanceCalculator.familyBalance(accountBalances) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinanceCard {
                Text(if (isBn) "সকল অ্যাকাউন্টের মোট ব্যালেন্স" else "Combined Wallet Balance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(FinanceFormat.formatMoney(totalBalance, currency, useBnNum), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.balance)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { editing = null; name = ""; selectedType = "CASH"; openingText = "0"; showDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(if (isBn) "নতুন অ্যাকাউন্ট" else "Add Account")
                    }
                    OutlinedButton(onClick = onQuickTransfer, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null)
                        Text(if (isBn) "স্থানান্তর" else "Transfer")
                    }
                }
            }
        }
        items(accountBalances) { ab ->
            FinanceCard(onClick = {
                editing = ab.account
                name = ab.account.name
                selectedType = ab.account.accountType
                openingText = (ab.account.openingBalancePoisha / 100L).toString()
                showDialog = true
            }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ab.account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${FinanceCategories.accountTypeLabel(ab.account.accountType, isBn)} • ${if (isBn) "প্রারম্ভিক" else "Opening"}: ${FinanceFormat.formatMoney(ab.account.openingBalancePoisha, currency, useBnNum)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            FinanceFormat.formatMoney(ab.balancePoisha, currency, useBnNum),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ab.balancePoisha >= 0) MaterialTheme.financeColors.income else MaterialTheme.financeColors.expense
                        )
                        if (accountBalances.size > 1) {
                            IconButton(onClick = { onDeleteAccount(ab.account) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.financeColors.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) (if (isBn) "নতুন অ্যাকাউন্ট" else "New Account") else (if (isBn) "অ্যাকাউন্ট সম্পাদনা" else "Edit Account")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text(if (isBn) "অ্যাকাউন্টের নাম" else "Account Name") }, singleLine = true)
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { openingText = it; err = null },
                        label = { Text(if (isBn) "প্রারম্ভিক ব্যালেন্স (৳)" else "Opening Balance (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FinanceCategories.accountTypes.forEach { (key, bn, en) ->
                            FilterChip(selected = selectedType == key, onClick = { selectedType = key }, label = { Text(if (isBn) bn else en, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val poisha = FinanceFormat.parseTakaToPoisha(openingText) ?: 0L
                    if (name.isBlank()) {
                        err = if (isBn) "অ্যাকাউন্টের নাম লিখুন" else "Enter account name"
                    } else {
                        onSaveAccount(editing?.id, name, selectedType, poisha)
                        showDialog = false
                    }
                }) { Text(if (isBn) "সংরক্ষণ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    prefs: UserPrefs,
    budgets: List<BudgetEntity>,
    transactions: List<TransactionEntity>,
    onSaveBudget: (categoryId: String, monthKey: String, limitPoisha: Long) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency
    val monthKey = remember { FinanceFormat.monthKey() }

    val statuses = remember(budgets, transactions, monthKey) {
        FinanceCalculator.computeBudgetStatuses(budgets, transactions, monthKey)
    }

    var showDialog by remember { mutableStateOf(false) }
    var selectedCatId by remember { mutableStateOf("overall") }
    var limitText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(if (isBn) "মাসিক বাজেট ($monthKey)" else "Monthly Budgets ($monthKey)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(if (isBn) "৭৫%, ৯০% ও ১০০% খরচে সতর্কবার্তা" else "Alerts at 75%, 90% and 100%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { showDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(if (isBn) "বাজেট" else "Add")
                }
            }
        }
        if (statuses.isEmpty()) {
            item {
                EmptyStateView(
                    Icons.Outlined.PieChart,
                    if (isBn) "এখনো কোনো বাজেট সেট করা হয়নি" else "No budgets set yet",
                    if (isBn) "মাসিক মোট বা খাতভিত্তিক বাজেট নির্ধারণ করুন" else "Set overall or category budgets to track spending"
                )
            }
        } else {
            items(statuses) { st ->
                val pct = (st.ratio * 100).toInt()
                val barColor = when {
                    pct >= 100 -> MaterialTheme.financeColors.expense
                    pct >= 75 -> MaterialTheme.financeColors.warning
                    else -> MaterialTheme.financeColors.income
                }
                val title = if (st.budget.categoryId == "overall") (if (isBn) "সামগ্রিক মাসিক বাজেট" else "Overall Monthly Budget")
                else FinanceCategories.findById(st.budget.categoryId).label(isBn)
                val remaining = st.budget.limitPoisha - st.spentPoisha

                FinanceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(FinanceFormat.formatPercent(st.ratio * 100.0, useBnNum), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = barColor)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { st.ratio.toFloat().coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${if (isBn) "খরচ" else "Spent"}: ${FinanceFormat.formatMoney(st.spentPoisha, currency, useBnNum)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${if (isBn) "বাজেট" else "Limit"}: ${FinanceFormat.formatMoney(st.budget.limitPoisha, currency, useBnNum)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        if (remaining >= 0) "${if (isBn) "বাকি আছে" else "Remaining"}: ${FinanceFormat.formatMoney(remaining, currency, useBnNum)}"
                        else "${if (isBn) "অতিরিক্ত খরচ" else "Over budget"}: ${FinanceFormat.formatMoney(-remaining, currency, useBnNum)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.financeColors.expense,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showDialog) {
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (isBn) "মাসিক বাজেট সেট করুন" else "Set Monthly Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it; err = null },
                        label = { Text(if (isBn) "বাজেটের পরিমাণ (৳)" else "Budget Limit (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = selectedCatId == "overall", onClick = { selectedCatId = "overall" }, label = { Text(if (isBn) "মোট মাসিক" else "Overall") })
                        listOf("grocery", "food", "education", "medical", "transport", "electricity", "house_rent").forEach { id ->
                            FilterChip(
                                selected = selectedCatId == id,
                                onClick = { selectedCatId = id },
                                label = { Text(FinanceCategories.findById(id).label(isBn), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val poisha = FinanceFormat.parseTakaToPoisha(limitText) ?: 0L
                    if (poisha <= 0L) {
                        err = if (isBn) "সঠিক বাজেটের পরিমাণ লিখুন" else "Enter valid budget limit"
                    } else {
                        onSaveBudget(selectedCatId, monthKey, poisha)
                        limitText = ""
                        showDialog = false
                    }
                }) { Text(if (isBn) "সংরক্ষণ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}
