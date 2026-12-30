package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.ui.theme.financeColors
import com.example.viewmodel.DateRangeFilter
import com.example.viewmodel.SyncUiState

@Composable
fun FinanceCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(if (MaterialTheme.financeColors.isSoftPremium) 22.dp else 20.dp)
    Surface(
        modifier = if (onClick != null) modifier.fillMaxWidth().clickable(onClick = onClick) else modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder),
        tonalElevation = if (MaterialTheme.financeColors.isSoftPremium) 0.dp else 1.dp,
        shadowElevation = MaterialTheme.financeColors.cardShadowElevation
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun DateFilterRow(
    selected: DateRangeFilter,
    isBn: Boolean,
    onSelect: (DateRangeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(DateRangeFilter.entries) { filter ->
            val isSelected = filter == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label(isBn), style = MaterialTheme.typography.labelMedium, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
fun SyncStatusBadge(state: SyncUiState, pendingCount: Int, isBn: Boolean, onClick: () -> Unit) {
    val (icon, color, text) = when {
        state == SyncUiState.SYNCING -> Triple(Icons.Outlined.Sync, MaterialTheme.financeColors.balance, if (isBn) "সিঙ্ক হচ্ছে..." else "Syncing...")
        state == SyncUiState.OFFLINE -> Triple(Icons.Outlined.CloudOff, MaterialTheme.financeColors.warning, if (isBn) "অফলাইন" else "Offline")
        state == SyncUiState.ERROR && pendingCount > 0 -> Triple(Icons.Outlined.Sync, MaterialTheme.financeColors.expense, if (isBn) "সিঙ্ক ত্রুটি ($pendingCount)" else "Retry ($pendingCount)")
        state == SyncUiState.ERROR -> Triple(Icons.Outlined.Sync, MaterialTheme.financeColors.expense, if (isBn) "সিঙ্ক ত্রুটি" else "Sync Error")
        pendingCount > 0 -> Triple(Icons.Outlined.Sync, MaterialTheme.financeColors.warning, if (isBn) "পেন্ডিং ($pendingCount)" else "Pending ($pendingCount)")
        else -> Triple(Icons.Outlined.CloudDone, MaterialTheme.financeColors.income, if (isBn) "সিঙ্কড" else "Synced")
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = text, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun TransactionRowItem(
    tx: TransactionEntity,
    accountName: String,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null
) {
    val cat = FinanceCategories.findById(tx.categoryId)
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
    val rowClickAction = onViewDetails ?: onEdit
    val rowModifier = Modifier
        .fillMaxWidth()
        .then(if (rowClickAction != null) Modifier.clickable(onClick = rowClickAction) else Modifier)
        .padding(vertical = 10.dp)
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(cat.color.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(cat.icon, contentDescription = cat.label(isBn), tint = cat.color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (tx.syncStatus != SyncStatus.SYNCED) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Outlined.Sync,
                        contentDescription = "Pending sync",
                        tint = MaterialTheme.financeColors.warning,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Text(
                text = "${cat.label(isBn)} • $accountName • ${FinanceFormat.formatShortDate(tx.dateMs, isBn, useBnNum)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tx.memberName.isNotBlank()) {
                Text(
                    text = tx.memberName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${FinanceFormat.formatMoney(tx.amountPoisha, currency, useBnNum)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
            if (onEdit != null || onDelete != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onEdit != null) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("tx_edit_${tx.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = if (isBn) "সম্পাদনা করুন" else "Edit",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("tx_delete_${tx.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(MaterialTheme.financeColors.expenseContainer.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = if (isBn) "মুছে ফেলুন" else "Delete",
                                    tint = MaterialTheme.financeColors.expense,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    isBn: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(if (isBn) "মুছুন" else "Delete", color = MaterialTheme.financeColors.expense)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun DateGroupedTransactionList(
    transactions: List<TransactionEntity>,
    accountNameMap: Map<String, String>,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String,
    newestFirst: Boolean = true,
    onEdit: ((TransactionEntity) -> Unit)? = null,
    onDelete: ((TransactionEntity) -> Unit)? = null,
    onViewDetails: ((TransactionEntity) -> Unit)? = null
) {
    val sorted = if (newestFirst) {
        transactions.sortedWith(compareByDescending<TransactionEntity> { it.dateMs }.thenByDescending { it.updatedAtMs })
    } else {
        transactions.sortedWith(compareBy<TransactionEntity> { it.dateMs }.thenBy { it.updatedAtMs })
    }
    val grouped = sorted.groupBy { FinanceFormat.dayKey(it.dateMs) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        grouped.entries.forEach { (_, dayItems) ->
            val groupTimeMs = dayItems.first().dateMs
            val dayTotalDelta = dayItems.sumOf { tx ->
                when (tx.type) {
                    TxType.INCOME, TxType.LOAN_IN, TxType.SAVINGS_OUT -> tx.amountPoisha
                    TxType.EXPENSE, TxType.DEBT_PAYMENT -> -tx.amountPoisha
                    else -> 0L
                }
            }
            Column {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = FinanceFormat.formatDateGroupLabel(groupTimeMs, isBn, useBnNum),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (dayTotalDelta != 0L) {
                            Text(
                                text = FinanceFormat.formatMoney(dayTotalDelta, currency, useBnNum, showSign = true),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dayTotalDelta > 0) MaterialTheme.financeColors.income else MaterialTheme.financeColors.expense
                            )
                        }
                    }
                }
                dayItems.forEachIndexed { idx, tx ->
                    TransactionRowItem(
                        tx = tx,
                        accountName = accountNameMap[tx.accountId] ?: "",
                        isBn = isBn,
                        useBnNum = useBnNum,
                        currency = currency,
                        onEdit = onEdit?.let { cb -> { cb(tx) } },
                        onDelete = onDelete?.let { cb -> { cb(tx) } },
                        onViewDetails = onViewDetails?.let { cb -> { cb(tx) } }
                    )
                    if (idx < dayItems.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }
        }
    }
}
