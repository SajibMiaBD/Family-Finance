package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.core.GroceryItemsCodec
import com.example.core.GroceryLineDetail
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.ui.theme.financeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailsSheet(
    tx: TransactionEntity,
    accountNameMap: Map<String, String>,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cat = remember(tx.categoryId) { FinanceCategories.findById(tx.categoryId) }
    val items = remember(tx.itemsSummary) { GroceryItemsCodec.parse(tx.itemsSummary) }
    val accountName = accountNameMap[tx.accountId].orEmpty()
    val amountColor = when (tx.type) {
        TxType.INCOME, TxType.LOAN_IN, TxType.SAVINGS_OUT -> MaterialTheme.financeColors.income
        TxType.EXPENSE, TxType.DEBT_PAYMENT -> MaterialTheme.financeColors.expense
        else -> MaterialTheme.financeColors.balance
    }
    val prefix = when (tx.type) {
        TxType.INCOME, TxType.LOAN_IN -> "+"
        TxType.EXPENSE, TxType.DEBT_PAYMENT -> "-"
        else -> ""
    }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(cat.color.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(cat.icon, contentDescription = cat.label(isBn), tint = cat.color, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isBn) "বিস্তারিত তথ্য (এডিট নয়)" else "Read-only details",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Total amount card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = amountColor.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, amountColor.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "মোট পরিমাণ" else "Total Amount",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$prefix${FinanceFormat.formatMoney(tx.amountPoisha, currency, useBnNum)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                }
            }

            // Summary info rows
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailMetaRow(
                        icon = Icons.Outlined.Category,
                        label = if (isBn) "খাত" else "Category",
                        value = cat.label(isBn)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    DetailMetaRow(
                        icon = Icons.Outlined.CalendarMonth,
                        label = if (isBn) "তারিখ" else "Date",
                        value = FinanceFormat.formatDate(tx.dateMs, isBn, useBnNum)
                    )
                    if (accountName.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        DetailMetaRow(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            label = if (isBn) "অ্যাকাউন্ট / ওয়ালেট" else "Account / Wallet",
                            value = accountName
                        )
                    }
                    if (tx.memberName.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        DetailMetaRow(
                            icon = Icons.Outlined.Person,
                            label = if (tx.type == TxType.INCOME) (if (isBn) "যিনি গ্রহণ করেছেন" else "Received By")
                            else (if (isBn) "যিনি খরচ করেছেন" else "Paid By"),
                            value = tx.memberName
                        )
                    }
                    if (tx.recurring) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        DetailMetaRow(
                            icon = Icons.Outlined.Repeat,
                            label = if (isBn) "পুনরাবৃত্তি" else "Recurring",
                            value = if (isBn) "হ্যাঁ (পুনরাবৃত্ত লেনদেন)" else "Yes"
                        )
                    }
                    if (tx.description.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        DetailMetaRow(
                            icon = Icons.Outlined.Description,
                            label = if (isBn) "বিবরণ / নোট" else "Description / Note",
                            value = tx.description
                        )
                    }
                }
            }

            // Product breakdown section (if any products recorded)
            if (items.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        Icons.Outlined.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${if (isBn) "পণ্যসমূহের বিস্তারিত" else "Product Breakdown"} (${FinanceFormat.toLocalizedDigits(items.size.toString(), useBnNum)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { idx, item ->
                        ProductDetailCard(
                            index = idx + 1,
                            item = item,
                            parentCategoryId = tx.categoryId,
                            parentDateMs = tx.dateMs,
                            parentAccountId = tx.accountId,
                            accountNameMap = accountNameMap,
                            isBn = isBn,
                            useBnNum = useBnNum,
                            currency = currency
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_tx_details_button")
            ) {
                Text(if (isBn) "বন্ধ করুন" else "Close", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrocerySessionDetailsSheet(
    session: GrocerySessionEntity,
    accountNameMap: Map<String, String>,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val items = remember(session.itemsJson) { GroceryItemsCodec.parse(session.itemsJson) }
    val defaultAccountName = accountNameMap[session.accountId].orEmpty()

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = buildString {
                            append(FinanceFormat.formatDate(session.dateMs, isBn, useBnNum))
                            if (defaultAccountName.isNotBlank()) {
                                append(" • ")
                                append(defaultAccountName)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${if (isBn) "মোট" else "Total"} (${FinanceFormat.toLocalizedDigits(items.size.toString(), useBnNum)} ${if (isBn) "টি পণ্য" else "items"})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        FinanceFormat.formatMoney(session.totalPoisha, currency, useBnNum),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { idx, item ->
                    ProductDetailCard(
                        index = idx + 1,
                        item = item,
                        parentCategoryId = "",
                        parentDateMs = session.dateMs,
                        parentAccountId = session.accountId,
                        accountNameMap = accountNameMap,
                        isBn = isBn,
                        useBnNum = useBnNum,
                        currency = currency
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isBn) "বন্ধ করুন" else "Close", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 2.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductDetailCard(
    index: Int,
    item: GroceryLineDetail,
    parentCategoryId: String,
    parentDateMs: Long,
    parentAccountId: String,
    accountNameMap: Map<String, String>,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String
) {
    val resolvedCatId = item.categoryId.ifBlank { parentCategoryId }
    val cat = if (resolvedCatId.isNotBlank()) FinanceCategories.findById(resolvedCatId) else null
    val resolvedDateMs = if (item.dateMs > 0L) item.dateMs else parentDateMs
    val resolvedAccId = item.accountId.ifBlank { parentAccountId }
    val accName = accountNameMap[resolvedAccId].orEmpty()
    val unitLabel = if (item.unit.isNotBlank()) FinanceCategories.unitLabel(item.unit, isBn) else ""
    val qtyText = if (item.quantity > 0.0) GroceryItemsCodec.formatQuantity(item.quantity, useBnNum) else ""

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = FinanceFormat.toLocalizedDigits(index.toString(), useBnNum),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (item.totalPoisha > 0L) {
                    Text(
                        text = FinanceFormat.formatMoney(item.totalPoisha, currency, useBnNum),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.financeColors.expense
                    )
                }
            }

            if (qtyText.isNotBlank() || item.unitPricePoisha > 0L) {
                val calcLine = buildString {
                    if (qtyText.isNotBlank()) {
                        append(if (isBn) "পরিমাণ: " else "Qty: ")
                        append(qtyText)
                        if (unitLabel.isNotBlank()) {
                            append(" ")
                            append(unitLabel)
                        }
                    }
                    if (item.unitPricePoisha > 0L) {
                        if (isNotEmpty()) append("  ×  ")
                        append(FinanceFormat.formatMoney(item.unitPricePoisha, currency, useBnNum))
                        if (unitLabel.isNotBlank()) append("/$unitLabel")
                    }
                }
                Text(
                    text = calcLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (cat != null) {
                    DetailTagChip(label = cat.label(isBn), tint = cat.color)
                }
                if (resolvedDateMs > 0L) {
                    DetailTagChip(
                        label = FinanceFormat.formatShortDate(resolvedDateMs, isBn, useBnNum),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (accName.isNotBlank()) {
                    DetailTagChip(
                        label = accName,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTagChip(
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
