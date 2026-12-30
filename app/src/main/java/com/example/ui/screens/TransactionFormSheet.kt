package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.ui.components.CategorySelectorField
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.financeColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormSheet(
    initialType: String,
    editing: TransactionEntity? = null,
    accounts: List<AccountEntity>,
    members: List<FamilyMemberEntity>,
    isBn: Boolean,
    useBnNum: Boolean = isBn,
    currency: String = "BDT",
    customCategoriesJson: String = "[]",
    hiddenCategoryIdsJson: String = "[]",
    onAddCustomCategory: (name: String, isIncome: Boolean, onCreated: (String) -> Unit) -> Unit = { _, _, _ -> },
    onRemoveCategory: (categoryId: String, onRemoved: () -> Unit) -> Unit = { _, _ -> },
    onSave: (
        existingId: String?,
        type: String,
        title: String,
        amountPoisha: Long,
        categoryId: String,
        subcategory: String,
        accountId: String,
        toAccountId: String,
        memberName: String,
        dateMs: Long,
        description: String,
        itemsSummary: String,
        receiptUri: String,
        recurring: Boolean
    ) -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var txType by remember { mutableStateOf(editing?.type ?: initialType) }
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var selectedDateMs by remember { mutableStateOf(editing?.dateMs ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var amountText by remember {
        mutableStateOf(
            if (editing != null) {
                val taka = editing.amountPoisha / 100.0
                if (editing.amountPoisha % 100L == 0L) (editing.amountPoisha / 100L).toString() else taka.toString()
            } else ""
        )
    }
    val cats = remember(txType, customCategoriesJson, hiddenCategoryIdsJson) {
        if (txType == TxType.INCOME) FinanceCategories.incomeCategoriesWithCustom()
        else FinanceCategories.expenseCategoriesWithCustom()
    }
    var selectedCatId by remember(txType) {
        mutableStateOf(
            if (editing != null && editing.type == txType) editing.categoryId
            else if (txType == TxType.TRANSFER) "transfer"
            else cats.firstOrNull()?.id ?: if (txType == TxType.INCOME) "other_income" else "other_expense"
        )
    }
    var categoryManuallyChosen by remember(txType, editing?.id) {
        mutableStateOf(editing != null)
    }
    var categoryAutoSelected by remember(txType, editing?.id) {
        mutableStateOf(false)
    }
    var pendingAutoCreateName by remember(txType, editing?.id) {
        mutableStateOf<String?>(null)
    }
    var selectedAccountId by remember { mutableStateOf(editing?.accountId.orEmpty().ifBlank { accounts.firstOrNull()?.id.orEmpty() }) }
    var toAccountId by remember { mutableStateOf(editing?.toAccountId.orEmpty().ifBlank { accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id.orEmpty() }) }
    var selectedMember by remember { mutableStateOf(editing?.memberName.orEmpty().ifBlank { members.firstOrNull()?.name.orEmpty() }) }
    var recurring by remember { mutableStateOf(editing?.recurring ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val resolvedAccountId = selectedAccountId.ifBlank { accounts.firstOrNull()?.id.orEmpty() }
    val resolvedToAccountId = toAccountId.ifBlank {
        accounts.firstOrNull { it.id != resolvedAccountId }?.id ?: resolvedAccountId
    }
    val resolvedMember = selectedMember.ifBlank { members.firstOrNull()?.name.orEmpty() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    editing != null -> if (isBn) "লেনদেন সম্পাদনা" else "Edit Transaction"
                    txType == TxType.INCOME -> if (isBn) "নতুন আয় যোগ করুন" else "Add Income"
                    txType == TxType.TRANSFER -> if (isBn) "অ্যাকাউন্টে স্থানান্তর" else "Transfer Money"
                    else -> if (isBn) "নতুন খরচ যোগ করুন" else "Add Expense"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // Type Switcher
            if (editing == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TxType.INCOME to (if (isBn) "আয়" else "Income"),
                        TxType.EXPENSE to (if (isBn) "খরচ" else "Expense"),
                        TxType.TRANSFER to (if (isBn) "স্থানান্তর" else "Transfer")
                    ).forEach { (typeKey, label) ->
                        FilterChip(
                            selected = txType == typeKey,
                            onClick = { txType = typeKey },
                            label = { Text(label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMsg = null },
                label = { Text(if (isBn) "পরিমাণ (৳ / BDT) *" else "Amount (৳ / BDT) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { nextTitle ->
                    title = nextTitle
                    if (txType == TxType.EXPENSE && editing == null) {
                        val clean = nextTitle.trim()
                        if (clean.isBlank()) {
                            categoryManuallyChosen = false
                            categoryAutoSelected = false
                            pendingAutoCreateName = null
                        } else if (!categoryManuallyChosen) {
                            val matched = FinanceCategories.findMatchingExpenseCategoryId(clean)
                            if (matched != null) {
                                selectedCatId = matched
                                pendingAutoCreateName = null
                                categoryAutoSelected = true
                            } else if (clean.length >= 2) {
                                pendingAutoCreateName = clean.take(40)
                                categoryAutoSelected = true
                            } else {
                                pendingAutoCreateName = null
                                categoryAutoSelected = false
                            }
                        }
                    }
                },
                label = {
                    Text(
                        when (txType) {
                            TxType.INCOME -> if (isBn) "আয়ের উৎস / শিরোনাম" else "Income Source / Title"
                            TxType.TRANSFER -> if (isBn) "স্থানান্তরের নোট" else "Transfer Title"
                            else -> if (isBn) "খরচের শিরোনাম" else "Expense Title"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_title_input")
            )

            // Date Selector (Calendar Picker + Quick Today/Yesterday Chips)
            val todayKey = FinanceFormat.dayKey(FinanceFormat.startOfTodayMs())
            val yesterdayMs = FinanceFormat.startOfTodayMs() - 86_400_000L
            val yesterdayKey = FinanceFormat.dayKey(yesterdayMs)
            val selectedDayKey = FinanceFormat.dayKey(selectedDateMs)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (isBn) "তারিখ" else "Date", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedDayKey == todayKey,
                        onClick = {
                            selectedDateMs = FinanceFormat.datePickerUtcToDhakaMs(
                                FinanceFormat.dhakaMsToDatePickerUtc(FinanceFormat.startOfTodayMs()),
                                selectedDateMs
                            )
                        },
                        label = { Text(if (isBn) "আজ" else "Today", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = selectedDayKey == yesterdayKey,
                        onClick = {
                            selectedDateMs = FinanceFormat.datePickerUtcToDhakaMs(
                                FinanceFormat.dhakaMsToDatePickerUtc(yesterdayMs),
                                selectedDateMs
                            )
                        },
                        label = { Text(if (isBn) "গতকাল" else "Yesterday", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tx_date_picker_button")
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = if (isBn) "তারিখ নির্বাচন" else "Select Date")
                    Spacer(Modifier.width(8.dp))
                    Text(
                        FinanceFormat.formatDate(selectedDateMs, isBn, useBnNum),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (txType != TxType.TRANSFER) {
                CategorySelectorField(
                    categories = cats,
                    selectedCategoryId = selectedCatId,
                    isBn = isBn,
                    isIncome = txType == TxType.INCOME,
                    autoSelected = txType == TxType.EXPENSE && categoryAutoSelected,
                    pendingAutoCreateName = if (txType == TxType.EXPENSE && !categoryManuallyChosen) pendingAutoCreateName else null,
                    testTagPrefix = "tx_category",
                    onSelectCategory = { cat ->
                        selectedCatId = cat.id
                        categoryManuallyChosen = true
                        categoryAutoSelected = false
                        pendingAutoCreateName = null
                    },
                    onAddCustomCategory = { name, isIncomeCat, onCreated ->
                        onAddCustomCategory(name, isIncomeCat) { createdId ->
                            selectedCatId = createdId
                            categoryManuallyChosen = true
                            categoryAutoSelected = false
                            pendingAutoCreateName = null
                            onCreated(createdId)
                        }
                    },
                    onRemoveCategory = { removedId, onRemoved ->
                        onRemoveCategory(removedId) {
                            val remaining = if (txType == TxType.INCOME) {
                                FinanceCategories.incomeCategoriesWithCustom()
                            } else {
                                FinanceCategories.expenseCategoriesWithCustom()
                            }
                            if (selectedCatId == removedId) {
                                selectedCatId = remaining.firstOrNull()?.id
                                    ?: if (txType == TxType.INCOME) "other_income" else "other_expense"
                            }
                            onRemoved()
                        }
                    }
                )
            }

            if (accounts.isNotEmpty()) {
                Text(
                    if (txType == TxType.TRANSFER) (if (isBn) "যে অ্যাকাউন্ট থেকে" else "From Account")
                    else (if (isBn) "অ্যাকাউন্ট / ওয়ালেট" else "Account / Wallet"),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = resolvedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (txType == TxType.TRANSFER && accounts.size >= 2) {
                Text(if (isBn) "যে অ্যাকাউন্টে" else "To Account", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = resolvedToAccountId == acc.id,
                            onClick = { toAccountId = acc.id },
                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (members.isNotEmpty() && txType != TxType.TRANSFER) {
                Text(
                    if (txType == TxType.INCOME) (if (isBn) "যিনি গ্রহণ করেছেন" else "Received By")
                    else (if (isBn) "যিনি খরচ করেছেন" else "Paid By"),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    members.forEach { m ->
                        FilterChip(
                            selected = resolvedMember == m.name,
                            onClick = { selectedMember = m.name },
                            label = { Text(m.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (txType != TxType.TRANSFER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (isBn) "পুনরাবৃত্ত লেনদেন (Recurring)" else "Recurring Transaction", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }

            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
                Button(
                    onClick = {
                        val poisha = FinanceFormat.parseTakaToPoisha(amountText)
                        if (poisha == null || poisha <= 0L) {
                            errorMsg = if (isBn) "সঠিক পরিমাণ লিখুন (০ এর বেশি)" else "Enter a valid amount greater than 0"
                            return@Button
                        }
                        if (txType == TxType.TRANSFER && resolvedAccountId == resolvedToAccountId && accounts.size >= 2) {
                            errorMsg = if (isBn) "ভিন্ন দুটি অ্যাকাউন্ট নির্বাচন করুন" else "Choose two different accounts"
                            return@Button
                        }
                        val commitSave: (String) -> Unit = { finalCatId ->
                            onSave(
                                editing?.id,
                                txType,
                                title,
                                poisha,
                                if (txType == TxType.TRANSFER) "transfer" else finalCatId,
                                editing?.subcategory.orEmpty(),
                                resolvedAccountId,
                                if (txType == TxType.TRANSFER) resolvedToAccountId else "",
                                resolvedMember,
                                selectedDateMs,
                                editing?.description.orEmpty(),
                                editing?.itemsSummary.orEmpty(),
                                editing?.receiptUri.orEmpty(),
                                recurring
                            )
                            onDismiss()
                        }
                        val autoCatName = if (txType == TxType.EXPENSE && editing == null && !categoryManuallyChosen) {
                            pendingAutoCreateName?.trim().takeIf { !it.isNullOrBlank() }
                        } else null
                        if (autoCatName != null) {
                            val existingMatch = FinanceCategories.expenseCategoriesWithCustom()
                                .firstOrNull { it.nameBn.equals(autoCatName, ignoreCase = true) || it.nameEn.equals(autoCatName, ignoreCase = true) }
                            if (existingMatch != null) {
                                commitSave(existingMatch.id)
                            } else {
                                onAddCustomCategory(autoCatName, false) { createdId ->
                                    commitSave(createdId)
                                }
                            }
                        } else {
                            commitSave(selectedCatId)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_tx_button")
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save")
                }
            }

            if (editing != null && onDelete != null) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.financeColors.expense),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sheet_delete_tx_button")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isBn) "এই লেনদেনটি মুছে ফেলুন" else "Delete This Transaction",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && editing != null && onDelete != null) {
        ConfirmDeleteDialog(
            title = if (isBn) "লেনদেন মুছবেন?" else "Delete Transaction?",
            message = "${editing.title} (${FinanceFormat.formatMoney(editing.amountPoisha, currency, useBnNum)})",
            isBn = isBn,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editing)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = FinanceFormat.dhakaMsToDatePickerUtc(selectedDateMs)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        selectedDateMs = FinanceFormat.datePickerUtcToDhakaMs(utcMillis, selectedDateMs)
                    }
                    showDatePicker = false
                }) {
                    Text(if (isBn) "নির্বাচন করুন" else "OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
