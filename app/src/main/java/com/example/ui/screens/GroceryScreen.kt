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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.GroceryItemsCodec
import com.example.data.local.AccountEntity
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.CategorySelectorField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceCard
import com.example.ui.components.GrocerySessionDetailsSheet
import com.example.ui.theme.financeColors
import com.example.viewmodel.FinanceCalculator
import com.example.viewmodel.GroceryDraftItem

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GroceryScreen(
    prefs: UserPrefs,
    accounts: List<AccountEntity>,
    sessions: List<GrocerySessionEntity>,
    priceHistory: List<PriceHistoryEntity>,
    onAddCustomCategory: (name: String, isIncome: Boolean, onCreated: (String) -> Unit) -> Unit = { _, _, _ -> },
    onRemoveCategory: (categoryId: String, onRemoved: () -> Unit) -> Unit = { _, _ -> },
    onSaveSession: (
        title: String,
        shopName: String,
        purchasedBy: String,
        accountId: String,
        dateMs: Long,
        notes: String,
        items: List<GroceryDraftItem>,
        alsoRecordExpense: Boolean
    ) -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedDateMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var alsoRecordExpense by remember { mutableStateOf(true) }

    val expenseCats = remember(prefs.customCategoriesJson, prefs.hiddenCategoryIdsJson) {
        FinanceCategories.expenseCategoriesWithCustom()
    }
    var selectedCategoryId by remember {
        mutableStateOf(expenseCats.firstOrNull()?.id ?: "grocery")
    }
    var categoryManuallyChosen by remember { mutableStateOf(false) }
    var categoryAutoSelected by remember { mutableStateOf(false) }
    var pendingAutoCreateName by remember { mutableStateOf<String?>(null) }

    var productName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var unitPriceText by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf("KG") }
    var productError by remember { mutableStateOf<String?>(null) }
    var searchPrice by remember { mutableStateOf("") }
    var selectedSession by remember { mutableStateOf<GrocerySessionEntity?>(null) }

    val resolvedAccountId = selectedAccountId.ifBlank { accounts.firstOrNull()?.id.orEmpty() }
    val accMap = remember(accounts) { accounts.associate { it.id to it.name } }
    val draftItems = remember { mutableStateListOf<GroceryDraftItem>() }
    val draftTotal = draftItems.sumOf { it.totalPoisha }

    val monthlyGroceryTotal = remember(sessions) {
        val start = FinanceFormat.startOfMonthMs(0)
        sessions.filter { !it.deleted && it.dateMs >= start }.sumOf { it.totalPoisha }
    }
    val comparisons = remember(priceHistory) { FinanceCalculator.compareProductPrices(priceHistory) }
    val filteredComparisons = remember(comparisons, searchPrice) {
        comparisons.filter { searchPrice.isBlank() || it.productName.contains(searchPrice, true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(if (isBn) "নতুন বাজার" else "New List") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(if (isBn) "ইতিহাস" else "Sessions") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text(if (isBn) "দর তুলনা" else "Price Compare") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tabIndex) {
                0 -> {
                    item {
                        FinanceCard {
                            Text(
                                if (isBn) "মাসিক বাজার খরচ" else "Monthly Grocery Summary",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                FinanceFormat.formatMoney(monthlyGroceryTotal, currency, useBnNum),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Unified "পণ্য যোগ করুন" card:
                    // Product name -> Qty/Price -> Units (ending with অন্যান্য)
                    // -> List name, Date, Account, Auto-record switch
                    // -> Select Category (+ নতুন খাত)
                    // -> Total preview & Add Product button
                    item {
                        FinanceCard {
                            Text(
                                if (isBn) "পণ্য যোগ করুন" else "Add Product",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = productName,
                                onValueChange = { nextName ->
                                    productName = nextName
                                    productError = null
                                    val clean = nextName.trim()
                                    if (clean.isBlank()) {
                                        categoryManuallyChosen = false
                                        categoryAutoSelected = false
                                        pendingAutoCreateName = null
                                    } else if (!categoryManuallyChosen) {
                                        val matched = FinanceCategories.findMatchingExpenseCategoryId(clean)
                                        if (matched != null) {
                                            selectedCategoryId = matched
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
                                },
                                label = { Text(if (isBn) "পণ্যের নাম (যেমন: চাল, ডাল, তেল)" else "Product Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("grocery_product_name_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = qtyText,
                                    onValueChange = { qtyText = it; productError = null },
                                    label = { Text(if (isBn) "পরিমাণ" else "Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("grocery_qty_input")
                                )
                                OutlinedTextField(
                                    value = unitPriceText,
                                    onValueChange = { unitPriceText = it; productError = null },
                                    label = { Text(if (isBn) "প্রতি একক দাম (৳)" else "Unit Price (৳)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("grocery_unit_price_input")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FinanceCategories.groceryUnits.forEach { (en, bn) ->
                                    FilterChip(
                                        selected = selectedUnit == en,
                                        onClick = { selectedUnit = en },
                                        label = { Text(if (isBn) bn else en, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            Spacer(Modifier.height(8.dp))

                            // Compact Category selector dropdown (full list opens on tap, new categories sit at bottom)
                            CategorySelectorField(
                                categories = expenseCats,
                                selectedCategoryId = selectedCategoryId,
                                isBn = isBn,
                                isIncome = false,
                                autoSelected = categoryAutoSelected,
                                pendingAutoCreateName = if (!categoryManuallyChosen) pendingAutoCreateName else null,
                                testTagPrefix = "grocery_category",
                                onSelectCategory = { cat ->
                                    selectedCategoryId = cat.id
                                    pendingAutoCreateName = null
                                    categoryManuallyChosen = true
                                    categoryAutoSelected = false
                                },
                                onAddCustomCategory = onAddCustomCategory,
                                onRemoveCategory = onRemoveCategory
                            )

                            Spacer(Modifier.height(12.dp))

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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("grocery_date_picker_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.CalendarMonth,
                                        contentDescription = if (isBn) "তারিখ নির্বাচন" else "Select Date"
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        FinanceFormat.formatDate(selectedDateMs, isBn, useBnNum),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            if (accounts.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (isBn) "অ্যাকাউন্ট / ওয়ালেট" else "Account / Wallet",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    accounts.forEach { acc ->
                                        FilterChip(
                                            selected = resolvedAccountId == acc.id,
                                            onClick = { selectedAccountId = acc.id },
                                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (isBn) "স্বয়ংক্রিয়ভাবে খরচ হিসাবে যোগ করুন" else "Auto-record as Expense",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = alsoRecordExpense,
                                    onCheckedChange = { alsoRecordExpense = it },
                                    modifier = Modifier.testTag("grocery_auto_expense_switch")
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            Spacer(Modifier.height(10.dp))

                            val previewQty = FinanceFormat.normalizeDigitsToAscii(qtyText).toDoubleOrNull() ?: 0.0
                            val previewPrice = FinanceFormat.parseTakaToPoisha(unitPriceText) ?: 0L
                            val previewTotal = Math.round(previewQty * previewPrice)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (isBn) "মোট" else "Total"}: ${FinanceFormat.formatMoney(previewTotal, currency, useBnNum)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedButton(
                                    onClick = {
                                        when {
                                            productName.isBlank() -> productError = if (isBn) "পণ্যের নাম লিখুন" else "Enter product name"
                                            previewQty <= 0.0 -> productError = if (isBn) "সঠিক পরিমাণ লিখুন" else "Enter valid quantity"
                                            previewPrice <= 0L -> productError = if (isBn) "সঠিক দাম লিখুন" else "Enter valid price"
                                            else -> {
                                                productError = null
                                                val capturedName = productName.trim()
                                                val capturedQty = previewQty
                                                val capturedUnit = selectedUnit
                                                val capturedPrice = previewPrice
                                                val capturedAcc = resolvedAccountId
                                                val capturedDate = selectedDateMs
                                                val capturedRecord = alsoRecordExpense
                                                val capturedCatId = selectedCategoryId
                                                val autoCreateName = if (!categoryManuallyChosen) pendingAutoCreateName else null

                                                productName = ""
                                                qtyText = "1"
                                                unitPriceText = ""
                                                categoryManuallyChosen = false
                                                categoryAutoSelected = false
                                                pendingAutoCreateName = null

                                                if (!autoCreateName.isNullOrBlank()) {
                                                    onAddCustomCategory(autoCreateName, false) { newId ->
                                                        selectedCategoryId = newId
                                                        draftItems.add(
                                                            GroceryDraftItem(
                                                                name = capturedName,
                                                                category = newId,
                                                                quantity = capturedQty,
                                                                unit = capturedUnit,
                                                                unitPricePoisha = capturedPrice,
                                                                shopName = "",
                                                                accountId = capturedAcc,
                                                                dateMs = capturedDate,
                                                                recordAsExpense = capturedRecord
                                                            )
                                                        )
                                                    }
                                                } else {
                                                    draftItems.add(
                                                        GroceryDraftItem(
                                                            name = capturedName,
                                                            category = capturedCatId,
                                                            quantity = capturedQty,
                                                            unit = capturedUnit,
                                                            unitPricePoisha = capturedPrice,
                                                            shopName = "",
                                                            accountId = capturedAcc,
                                                            dateMs = capturedDate,
                                                            recordAsExpense = capturedRecord
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("grocery_add_item_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "পণ্য যোগ করুন" else "Add Product")
                                }
                            }
                            if (productError != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    productError.orEmpty(),
                                    color = MaterialTheme.financeColors.expense,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (draftItems.isNotEmpty()) {
                        item {
                            FinanceCard {
                                Text(
                                    "${if (isBn) "নির্বাচিত পণ্য" else "Selected Items"} (${FinanceFormat.toLocalizedDigits(draftItems.size.toString(), useBnNum)})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                draftItems.forEachIndexed { idx, item ->
                                    val itemCat = FinanceCategories.findById(item.category)
                                    val itemAccName = accMap[item.accountId].orEmpty()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    item.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "${GroceryItemsCodec.formatQuantity(item.quantity, useBnNum)} ${FinanceCategories.unitLabel(item.unit, isBn)} × ${FinanceFormat.formatMoney(item.unitPricePoisha, currency, useBnNum)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                FinanceFormat.formatMoney(item.totalPoisha, currency, useBnNum),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(onClick = { draftItems.removeAt(idx) }) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = if (isBn) "মুছে ফেলুন" else "Remove",
                                                    tint = MaterialTheme.financeColors.expense,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            DraftMetaBadge(label = itemCat.label(isBn), tint = itemCat.color)
                                            DraftMetaBadge(
                                                label = FinanceFormat.formatShortDate(item.dateMs, isBn, useBnNum),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            if (itemAccName.isNotBlank()) {
                                                DraftMetaBadge(
                                                    label = itemAccName,
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            if (!item.recordAsExpense) {
                                                DraftMetaBadge(
                                                    label = if (isBn) "শুধু তালিকায়" else "List only",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (idx < draftItems.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        if (isBn) "সর্বমোট বিল" else "Grand Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        FinanceFormat.formatMoney(draftTotal, currency, useBnNum),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val firstDate = draftItems.firstOrNull()?.dateMs ?: selectedDateMs
                                        val firstAcc = draftItems.firstOrNull()?.accountId?.ifBlank { resolvedAccountId } ?: resolvedAccountId
                                        val anyExpense = draftItems.any { it.recordAsExpense }
                                        onSaveSession(
                                            "",
                                            "",
                                            "",
                                            firstAcc,
                                            firstDate,
                                            "",
                                            draftItems.toList(),
                                            anyExpense
                                        )
                                        draftItems.clear()
                                        selectedDateMs = System.currentTimeMillis()
                                        categoryManuallyChosen = false
                                        categoryAutoSelected = false
                                        tabIndex = 1
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("save_grocery_session_button")
                                ) {
                                    Text(if (isBn) "সংরক্ষণ করুন" else "Save", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (sessions.isEmpty()) {
                        item {
                            EmptyStateView(
                                Icons.Outlined.ShoppingCart,
                                if (isBn) "কোনো বাজার সেশন নেই" else "No shopping sessions",
                                if (isBn) "প্রথম ট্যাব থেকে বাজারের পণ্য যোগ করুন" else "Add products in the New List tab"
                            )
                        }
                    } else {
                        items(sessions) { s ->
                            FinanceCard(onClick = { selectedSession = s }) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${FinanceFormat.formatDate(s.dateMs, isBn, useBnNum)} • ${FinanceFormat.toLocalizedDigits(s.itemCount.toString(), useBnNum)} ${if (isBn) "টি পণ্য" else "items"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (s.shopName.isNotBlank()) {
                                            Text(s.shopName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Text(
                                        FinanceFormat.formatMoney(s.totalPoisha, currency, useBnNum),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.financeColors.expense
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        OutlinedTextField(
                            value = searchPrice,
                            onValueChange = { searchPrice = it },
                            label = { Text(if (isBn) "পণ্যের নাম খুঁজুন (যেমন: চাল)" else "Search product...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (filteredComparisons.isEmpty()) {
                        item {
                            EmptyStateView(
                                Icons.Outlined.TrendingUp,
                                if (isBn) "এখনো কোনো দরের ইতিহাস নেই" else "No price history yet",
                                if (isBn) "বাজার তালিকা সংরক্ষণ করলে স্বয়ংক্রিয়ভাবে দরের তুলনা দেখাবে" else "Save grocery sessions to compare prices across dates"
                            )
                        }
                    } else {
                        items(filteredComparisons) { comp ->
                            val diff = comp.diffPoisha
                            val unitLbl = FinanceCategories.unitLabel(comp.unit, isBn)
                            FinanceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(comp.productName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${if (isBn) "আগের দাম" else "Previous"}: ${comp.previousPricePoisha?.let { FinanceFormat.formatMoney(it, currency, useBnNum) + "/$unitLbl" } ?: (if (isBn) "প্রথম কেনা" else "First record")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${if (isBn) "বর্তমান দাম" else "Current"}: ${FinanceFormat.formatMoney(comp.latestPricePoisha, currency, useBnNum)}/$unitLbl",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (diff != null && diff != 0L) {
                                        val increased = diff > 0
                                        val color = if (increased) MaterialTheme.financeColors.expense else MaterialTheme.financeColors.income
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                if (increased) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                                contentDescription = null,
                                                tint = color,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                "${FinanceFormat.formatMoney(kotlin.math.abs(diff), currency, useBnNum)}/$unitLbl",
                                                color = color,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSession?.let { sess ->
        GrocerySessionDetailsSheet(
            session = sess,
            accountNameMap = accMap,
            isBn = isBn,
            useBnNum = useBnNum,
            currency = currency,
            onDismiss = { selectedSession = null }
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

@Composable
private fun DraftMetaBadge(
    label: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
