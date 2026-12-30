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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.example.data.local.BillEntity
import com.example.data.local.DebtEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceCard
import com.example.ui.theme.financeColors
import com.example.viewmodel.FinanceCalculator

@Composable
fun SavingsScreen(
    prefs: UserPrefs,
    goals: List<SavingsGoalEntity>,
    accounts: List<AccountEntity>,
    onSaveGoal: (name: String, targetPoisha: Long, currentPoisha: Long, notes: String) -> Unit,
    onContribute: (goal: SavingsGoalEntity, amountPoisha: Long, isDeposit: Boolean, accountId: String, note: String) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var showCreate by remember { mutableStateOf(false) }
    var contributeTarget by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) }

    val totalSaved = remember(goals) { FinanceCalculator.totalSavings(goals) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinanceCard {
                Text(if (isBn) "মোট পারিবারিক সঞ্চয়" else "Total Family Savings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(FinanceFormat.formatMoney(totalSaved, currency, useBnNum), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.income)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { showCreate = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(if (isBn) "নতুন সঞ্চয় লক্ষ্য" else "New Savings Goal")
                }
            }
        }
        if (goals.isEmpty()) {
            item {
                EmptyStateView(
                    Icons.Outlined.Savings,
                    if (isBn) "কোনো সঞ্চয় লক্ষ্য নেই" else "No savings goals yet",
                    if (isBn) "জরুরি তহবিল, শিক্ষা বা ভ্রমণের জন্য লক্ষ্য তৈরি করুন" else "Create goals like Emergency Fund or Education Fund"
                )
            }
        } else {
            items(goals) { goal ->
                val ratio = if (goal.targetPoisha > 0) goal.currentPoisha.toDouble() / goal.targetPoisha.toDouble() else 0.0
                FinanceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(FinanceFormat.formatPercent(ratio * 100.0, useBnNum), color = MaterialTheme.financeColors.income, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio.toFloat().coerceIn(0f, 1f) },
                        color = MaterialTheme.financeColors.income,
                        trackColor = MaterialTheme.financeColors.incomeContainer,
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${FinanceFormat.formatMoney(goal.currentPoisha, currency, useBnNum)} / ${FinanceFormat.formatMoney(goal.targetPoisha, currency, useBnNum)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { contributeTarget = goal to true }, modifier = Modifier.weight(1f)) { Text(if (isBn) "জমা দিন" else "Deposit") }
                        OutlinedButton(onClick = { contributeTarget = goal to false }, modifier = Modifier.weight(1f)) { Text(if (isBn) "উত্তোলন" else "Withdraw") }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(if (isBn) "নতুন সঞ্চয় লক্ষ্য" else "Create Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text(if (isBn) "লক্ষ্যের নাম" else "Goal Name") }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it; err = null }, label = { Text(if (isBn) "লক্ষ্যমাত্রা (৳)" else "Target Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = FinanceFormat.parseTakaToPoisha(target) ?: 0L
                    when {
                        name.isBlank() -> err = if (isBn) "লক্ষ্যের নাম লিখুন" else "Enter goal name"
                        p <= 0L -> err = if (isBn) "সঠিক লক্ষ্যমাত্রা লিখুন" else "Enter valid target amount"
                        else -> { onSaveGoal(name, p, 0L, ""); showCreate = false }
                    }
                }) { Text(if (isBn) "তৈরি করুন" else "Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }

    contributeTarget?.let { (goal, isDeposit) ->
        var amt by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val accId = accounts.firstOrNull()?.id.orEmpty()
        AlertDialog(
            onDismissRequest = { contributeTarget = null },
            title = { Text(if (isDeposit) "${if (isBn) "জমা দিন" else "Deposit"} — ${goal.name}" else "${if (isBn) "উত্তোলন" else "Withdraw"} — ${goal.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it; err = null }, label = { Text(if (isBn) "পরিমাণ (৳)" else "Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = FinanceFormat.parseTakaToPoisha(amt) ?: 0L
                    if (p <= 0L) {
                        err = if (isBn) "সঠিক পরিমাণ লিখুন" else "Enter valid amount"
                    } else {
                        onContribute(goal, p, isDeposit, accId, "")
                        contributeTarget = null
                    }
                }) { Text(if (isBn) "নিশ্চিত করুন" else "Confirm") }
            },
            dismissButton = { TextButton(onClick = { contributeTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtsScreen(
    prefs: UserPrefs,
    debts: List<DebtEntity>,
    accounts: List<AccountEntity>,
    onSaveDebt: (direction: String, personName: String, principalPoisha: Long, dueDateMs: Long, notes: String, accountId: String, recordWallet: Boolean) -> Unit,
    onRecordPayment: (debt: DebtEntity, principalPoisha: Long, interestPoisha: Long, accountId: String, note: String) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency
    val (totalBorrowed, totalLent, _) = remember(debts) { FinanceCalculator.debtTotals(debts) }

    var showCreate by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<DebtEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinanceCard(modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "মোট ধার নিয়েছি (দেনা)" else "Total Borrowed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FinanceFormat.formatMoney(totalBorrowed, currency, useBnNum), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.expense)
                }
                FinanceCard(modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "মোট ধার দিয়েছি (পাওনা)" else "Total Lent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FinanceFormat.formatMoney(totalLent, currency, useBnNum), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.financeColors.income)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text(if (isBn) "নতুন ঋণ বা ধার যোগ করুন" else "Add Debt / Loan")
            }
        }
        if (debts.isEmpty()) {
            item {
                EmptyStateView(
                    Icons.Outlined.RequestQuote,
                    if (isBn) "কোনো ঋণ বা ধারের রেকর্ড নেই" else "No debt records",
                    if (isBn) "আসল ও সুদ আলাদাভাবে হিসাব রাখা হবে" else "Loan principal is tracked separately from regular income/expense"
                )
            }
        } else {
            items(debts) { d ->
                val remaining = (d.principalPoisha - d.paidPrincipalPoisha).coerceAtLeast(0L)
                val isBorrow = d.direction == "BORROWED" || d.direction == "LOAN_RECEIVED"
                FinanceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (isBorrow) (if (isBn) "দেনা / ঋণ গ্রহণ" else "Borrowed") else (if (isBn) "পাওনা / ধার প্রদান" else "Lent")} • ${FinanceFormat.formatShortDate(d.dateMs, isBn, useBnNum)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            FinanceFormat.formatMoney(remaining, currency, useBnNum),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isBorrow) MaterialTheme.financeColors.expense else MaterialTheme.financeColors.income
                        )
                    }
                    Text(
                        "${if (isBn) "আসল" else "Principal"}: ${FinanceFormat.formatMoney(d.principalPoisha, currency, useBnNum)} • ${if (isBn) "পরিশোধিত" else "Paid"}: ${FinanceFormat.formatMoney(d.paidPrincipalPoisha, currency, useBnNum)}" +
                            if (d.paidInterestPoisha > 0) " • ${if (isBn) "সুদ" else "Interest"}: ${FinanceFormat.formatMoney(d.paidInterestPoisha, currency, useBnNum)}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (remaining > 0) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { repayTarget = d }) { Text(if (isBn) "পরিশোধ যোগ করুন" else "Record Repayment") }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var direction by remember { mutableStateOf("BORROWED") }
        var person by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(if (isBn) "নতুন ঋণ বা ধার" else "New Debt / Loan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "BORROWED" to (if (isBn) "ধার নিয়েছি" else "Borrowed"),
                            "LENT" to (if (isBn) "ধার দিয়েছি" else "Lent"),
                            "LOAN_RECEIVED" to (if (isBn) "ঋণ গ্রহণ" else "Loan In"),
                            "LOAN_GIVEN" to (if (isBn) "ঋণ প্রদান" else "Loan Out")
                        ).forEach { (k, lbl) ->
                            FilterChip(selected = direction == k, onClick = { direction = k }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it; err = null }, label = { Text(if (isBn) "ব্যক্তি বা প্রতিষ্ঠানের নাম" else "Borrower / Lender Name") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it; err = null }, label = { Text(if (isBn) "আসল পরিমাণ (৳)" else "Principal Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = FinanceFormat.parseTakaToPoisha(amount) ?: 0L
                    when {
                        person.isBlank() -> err = if (isBn) "ব্যক্তি বা প্রতিষ্ঠানের নাম লিখুন" else "Enter name"
                        p <= 0L -> err = if (isBn) "সঠিক পরিমাণ লিখুন" else "Enter valid amount"
                        else -> { onSaveDebt(direction, person, p, 0L, "", accounts.firstOrNull()?.id.orEmpty(), true); showCreate = false }
                    }
                }) { Text(if (isBn) "সংরক্ষণ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }

    repayTarget?.let { debt ->
        var principal by remember { mutableStateOf("") }
        var interest by remember { mutableStateOf("0") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { repayTarget = null },
            title = { Text("${if (isBn) "পরিশোধ" else "Repayment"} — ${debt.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = principal, onValueChange = { principal = it; err = null }, label = { Text(if (isBn) "আসল পরিশোধ (৳)" else "Principal Paid (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = interest, onValueChange = { interest = it; err = null }, label = { Text(if (isBn) "সুদ (৳)" else "Interest (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val pp = FinanceFormat.parseTakaToPoisha(principal) ?: 0L
                    val ip = FinanceFormat.parseTakaToPoisha(interest) ?: 0L
                    if (pp <= 0L && ip <= 0L) {
                        err = if (isBn) "সঠিক পরিমাণ লিখুন" else "Enter valid amount"
                    } else {
                        onRecordPayment(debt, pp, ip, accounts.firstOrNull()?.id.orEmpty(), "")
                        repayTarget = null
                    }
                }) { Text(if (isBn) "জমা দিন" else "Record") }
            },
            dismissButton = { TextButton(onClick = { repayTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillsScreen(
    prefs: UserPrefs,
    bills: List<BillEntity>,
    accounts: List<AccountEntity>,
    onSaveBill: (title: String, category: String, amountPoisha: Long, dueDateMs: Long, schedule: String, accountId: String, notes: String) -> Unit,
    onMarkPaid: (bill: BillEntity, accountId: String, recordExpense: Boolean) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isBn) "বিল রিমাইন্ডার" else "Bill Reminders", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Button(onClick = { showCreate = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(if (isBn) "বিল যোগ" else "Add Bill")
                }
            }
        }
        if (bills.isEmpty()) {
            item {
                EmptyStateView(
                    Icons.Outlined.NotificationsActive,
                    if (isBn) "কোনো বিল রিমাইন্ডার নেই" else "No bill reminders",
                    if (isBn) "বিদ্যুৎ, গ্যাস, পানি, ইন্টারনেট বা বাড়ি ভাড়ার বিল যোগ করুন" else "Track electricity, gas, water, internet, rent, and school fees"
                )
            }
        } else {
            items(bills) { bill ->
                FinanceCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${FinanceCategories.findById(bill.category).label(isBn)} • ${bill.schedule} • ${FinanceFormat.formatShortDate(bill.dueDateMs, isBn, useBnNum)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            FinanceFormat.formatMoney(bill.amountPoisha, currency, useBnNum),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (bill.paid) MaterialTheme.financeColors.income else MaterialTheme.financeColors.warning
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (bill.paid) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.financeColors.income)
                            Text(if (isBn) " পরিশোধিত" else " Paid", color = MaterialTheme.financeColors.income, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(onClick = { onMarkPaid(bill, accounts.firstOrNull()?.id.orEmpty(), true) }) {
                            Text(if (isBn) "বিল পরিশোধ করুন" else "Mark Paid & Record Expense")
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("electricity") }
        var amt by remember { mutableStateOf("") }
        var schedule by remember { mutableStateOf("MONTHLY") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(if (isBn) "নতুন বিল যোগ করুন" else "Add Bill Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text(if (isBn) "বিলের নাম" else "Bill Title") }, singleLine = true)
                    OutlinedTextField(value = amt, onValueChange = { amt = it; err = null }, label = { Text(if (isBn) "পরিমাণ (৳)" else "Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FinanceCategories.billCategories.forEach { (id, bn, en) ->
                            FilterChip(selected = cat == id, onClick = { cat = id }, label = { Text(if (isBn) bn else en, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("MONTHLY", "QUARTERLY", "YEARLY", "ONCE").forEach { s ->
                            FilterChip(selected = schedule == s, onClick = { schedule = s }, label = { Text(s, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = FinanceFormat.parseTakaToPoisha(amt) ?: 0L
                    when {
                        title.isBlank() -> err = if (isBn) "বিলের নাম লিখুন" else "Enter bill title"
                        p <= 0L -> err = if (isBn) "সঠিক পরিমাণ লিখুন" else "Enter valid amount"
                        else -> {
                            onSaveBill(title, cat, p, System.currentTimeMillis() + 7L * 86_400_000L, schedule, accounts.firstOrNull()?.id.orEmpty(), "")
                            showCreate = false
                        }
                    }
                }) { Text(if (isBn) "সংরক্ষণ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}
