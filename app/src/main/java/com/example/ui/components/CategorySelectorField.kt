package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CategoryDef
import com.example.core.FinanceCategories
import com.example.ui.theme.financeColors

/**
 * Compact, uncluttered category dropdown selector with:
 * - Tapping header or selector box opens a scrollable dialog containing ALL categories
 *   (new custom categories always appear below existing categories).
 * - '+ নতুন' button opens an add-category dialog.
 * - 'রিমুভ' button opens the full category list in remove mode so users can remove
 *   categories one by one with confirmation while keeping the list open.
 * - Optional smart auto-select / auto-create preview badge support (for Smart Grocery).
 */
@Composable
fun CategorySelectorField(
    categories: List<CategoryDef>,
    selectedCategoryId: String,
    isBn: Boolean,
    isIncome: Boolean,
    autoSelected: Boolean = false,
    pendingAutoCreateName: String? = null,
    testTagPrefix: String = "category",
    onSelectCategory: (CategoryDef) -> Unit,
    onAddCustomCategory: (name: String, isIncome: Boolean, onCreated: (String) -> Unit) -> Unit,
    onRemoveCategory: (categoryId: String, onRemoved: () -> Unit) -> Unit
) {
    var showPickerDialog by remember { mutableStateOf(false) }
    var pickerRemoveMode by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var newCategoryError by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<CategoryDef?>(null) }
    var removeError by remember { mutableStateOf<String?>(null) }

    val selectedCat = remember(selectedCategoryId, categories) {
        categories.firstOrNull { it.id == selectedCategoryId }
            ?: FinanceCategories.findById(selectedCategoryId)
    }
    val showingAutoCreate = !pendingAutoCreateName.isNullOrBlank()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Header row: clickable label + auto badge | Remove + New
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clickable {
                        pickerRemoveMode = false
                        removeError = null
                        showPickerDialog = true
                    }
                    .padding(end = 6.dp)
                    .testTag("${testTagPrefix}_header_button")
            ) {
                Text(
                    text = if (isBn) "খাত নির্বাচন" else "Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (autoSelected) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showingAutoCreate) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = if (showingAutoCreate) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (showingAutoCreate) {
                                    if (isBn) "অটো নতুন" else "Auto New"
                                } else {
                                    if (isBn) "অটো" else "Auto"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showingAutoCreate) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        pickerRemoveMode = true
                        removeError = null
                        showPickerDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_open_remove_button")
                ) {
                    Text(
                        text = if (isBn) "রিমুভ" else "Remove",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.financeColors.expense,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = {
                        newCategoryName = ""
                        newCategoryError = null
                        showAddDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_add_custom_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = if (isBn) "নতুন খাত যোগ করুন" else "Add New Category",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = if (isBn) "নতুন" else "New",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Single clean selector box showing active/auto-selected category
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable {
                    pickerRemoveMode = false
                    removeError = null
                    showPickerDialog = true
                }
                .testTag("${testTagPrefix}_selector_box"),
            shape = RoundedCornerShape(12.dp),
            color = if (showingAutoCreate) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (showingAutoCreate) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            color = if (showingAutoCreate) MaterialTheme.colorScheme.tertiaryContainer
                            else selectedCat.color.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showingAutoCreate) Icons.Outlined.AutoAwesome else selectedCat.icon,
                        contentDescription = null,
                        tint = if (showingAutoCreate) MaterialTheme.colorScheme.onTertiaryContainer
                        else selectedCat.color,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showingAutoCreate) {
                            pendingAutoCreateName.orEmpty()
                        } else {
                            selectedCat.label(isBn)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (showingAutoCreate) {
                        Text(
                            text = if (isBn) "পণ্য যোগ করলে নতুন খাত অটো তৈরি হবে" else "New category will be created automatically",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (isBn) "সকল খাত দেখুন" else "Show all categories",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Full scrollable category list dialog (Select mode OR Remove mode)
    if (showPickerDialog) {
        Dialog(
            onDismissRequest = { showPickerDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 32.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                ) {
                    // Dialog Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pickerRemoveMode) {
                                    if (isBn) "খাত রিমুভ করুন" else "Remove Categories"
                                } else {
                                    if (isBn) "খাত নির্বাচন করুন" else "Select Category"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (pickerRemoveMode) {
                                    if (isBn) "ডিলিট আইকনে ট্যাপ করে ১টি ১টি করে রিমুভ করুন" else "Tap delete icon to remove one by one"
                                } else {
                                    if (isBn) "সকল খাত (নতুন খাত নিচে যুক্ত থাকে)" else "All categories (custom items at bottom)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pickerRemoveMode) MaterialTheme.financeColors.expense
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showPickerDialog = false }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = if (isBn) "বন্ধ করুন" else "Close"
                            )
                        }
                    }

                    if (removeError != null) {
                        Text(
                            text = removeError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.financeColors.expense,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 420.dp)
                    ) {
                        if (!pickerRemoveMode && showingAutoCreate) {
                            item(key = "__auto_create_preview__") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f))
                                        .clickable { showPickerDialog = false }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pendingAutoCreateName.orEmpty(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBn) "পণ্য যোগ করলে অটো তৈরি হবে" else "Will auto-create on add",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            }
                        }

                        items(categories, key = { it.id }) { cat ->
                            val isSelected = !showingAutoCreate && selectedCategoryId == cat.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .background(
                                        if (!pickerRemoveMode && isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        } else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable {
                                        if (pickerRemoveMode) {
                                            if (categories.size <= 1) {
                                                removeError = if (isBn) "কমপক্ষে ১টি খাত রাখতে হবে" else "Keep at least 1 category"
                                            } else {
                                                removeError = null
                                                deleteTarget = cat
                                            }
                                        } else {
                                            onSelectCategory(cat)
                                            showPickerDialog = false
                                        }
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(cat.color.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = cat.label(isBn),
                                        tint = cat.color,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = cat.label(isBn),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (!pickerRemoveMode && isSelected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (pickerRemoveMode) {
                                    IconButton(
                                        onClick = {
                                            if (categories.size <= 1) {
                                                removeError = if (isBn) "কমপক্ষে ১টি খাত রাখতে হবে" else "Keep at least 1 category"
                                            } else {
                                                removeError = null
                                                deleteTarget = cat
                                            }
                                        },
                                        modifier = Modifier.testTag("${testTagPrefix}_delete_${cat.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = if (isBn) "রিমুভ করুন" else "Remove",
                                            tint = MaterialTheme.financeColors.expense,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!pickerRemoveMode) {
                            TextButton(
                                onClick = {
                                    newCategoryName = ""
                                    newCategoryError = null
                                    showAddDialog = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "নতুন খাত" else "New Category")
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        FilledTonalButton(
                            onClick = { showPickerDialog = false },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .then(if (!pickerRemoveMode) Modifier.weight(1f) else Modifier.fillMaxWidth())
                        ) {
                            Text(
                                text = if (pickerRemoveMode) (if (isBn) "সম্পন্ন" else "Done")
                                else (if (isBn) "বন্ধ করুন" else "Close"),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    if (isBn) {
                        if (isIncome) "নতুন আয়ের খাত যোগ করুন" else "নতুন খরচের খাত যোগ করুন"
                    } else {
                        if (isIncome) "Add Income Category" else "Add Expense Category"
                    }
                )
            },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = {
                        newCategoryName = it
                        newCategoryError = null
                    },
                    label = { Text(if (isBn) "খাতের নাম *" else "Category Name *") },
                    placeholder = {
                        Text(
                            if (isBn) {
                                if (isIncome) "যেমন: বোনাস, কমিশন" else "যেমন: গ্যাজেট, খেলনা, উপহার"
                            } else {
                                if (isIncome) "e.g. Bonus, Commission" else "e.g. Gadgets, Toys, Gift"
                            }
                        )
                    },
                    singleLine = true,
                    isError = newCategoryError != null,
                    supportingText = newCategoryError?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_new_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newCategoryName.trim()
                        if (clean.isBlank()) {
                            newCategoryError = if (isBn) "খাতের নাম লিখুন" else "Please enter a category name"
                            return@Button
                        }
                        onAddCustomCategory(clean, isIncome) { newId ->
                            val found = FinanceCategories.findById(newId)
                            onSelectCategory(found)
                        }
                        showAddDialog = false
                        newCategoryName = ""
                        newCategoryError = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_save_new_button")
                ) {
                    Text(if (isBn) "যোগ করুন" else "Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = if (isBn) "খাত রিমুভ করবেন?" else "Remove Category?",
            message = if (isBn) {
                "\"${target.label(true)}\" খাতটি তালিকা থেকে রিমুভ হবে। পূর্বের সংরক্ষিত হিসাব অপরিবর্তিত থাকবে।"
            } else {
                "Remove \"${target.label(false)}\" from the list? Existing records stay unchanged."
            },
            isBn = isBn,
            onConfirm = {
                val removedId = target.id
                deleteTarget = null
                onRemoveCategory(removedId) {
                    if (selectedCategoryId == removedId) {
                        val fallback = categories.firstOrNull { it.id != removedId }
                        if (fallback != null) {
                            onSelectCategory(fallback)
                        }
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
