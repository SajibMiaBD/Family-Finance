package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.BiometricHelper
import com.example.core.BiometricStatus
import com.example.core.ExportHelper
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.AppNotificationEntity
import com.example.data.local.BillEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.FinanceCard
import com.example.ui.theme.financeColors
import com.example.viewmodel.SyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    userEmail: String,
    userDisplayName: String,
    syncState: SyncUiState,
    pendingSyncCount: Int,
    accounts: List<AccountEntity>,
    members: List<FamilyMemberEntity>,
    transactions: List<TransactionEntity>,
    groceries: List<GrocerySessionEntity>,
    priceHistory: List<PriceHistoryEntity> = emptyList(),
    budgets: List<BudgetEntity>,
    goals: List<SavingsGoalEntity>,
    savingsContributions: List<SavingsContributionEntity> = emptyList(),
    debts: List<DebtEntity>,
    debtPayments: List<DebtPaymentEntity> = emptyList(),
    bills: List<BillEntity>,
    notifications: List<AppNotificationEntity> = emptyList(),
    isGuest: Boolean = false,
    onLanguageChange: (String) -> Unit,
    onBengaliNumeralsChange: (Boolean) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onSetPin: (String, String) -> Unit,
    onUpdateRecoveryEmail: (String) -> Unit = {},
    onDisablePin: () -> Unit,
    onBiometricChange: (Boolean) -> Unit = {},
    onNotificationChange: (Boolean, Boolean, Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onOpenFamily: () -> Unit,
    onImportBackupJson: (String) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onConnectGoogle: () -> Unit = {},
    onResetAllData: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals

    var showPinDialog by remember { mutableStateOf(false) }
    var showRecoveryEmailDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    // Zero-permission SAF Export directly to phone storage (Downloads/Documents/etc.)
    val exportToStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = ExportHelper.buildFullBackupJsonString(
                familyId = prefs.activeFamilyId,
                familyName = prefs.activeFamilyName,
                accounts = accounts,
                members = members,
                transactions = transactions,
                groceries = groceries,
                priceHistory = priceHistory,
                budgets = budgets,
                goals = goals,
                savingsContributions = savingsContributions,
                debts = debts,
                debtPayments = debtPayments,
                bills = bills,
                notifications = notifications,
                settings = prefs
            )
            ExportHelper.writeTextToUri(context, uri, json)
                .onSuccess {
                    onStatusMessage(
                        if (isBn) "ডেটা সফলভাবে ফোনের স্টোরেজে এক্সপোর্ট হয়েছে!"
                        else "Data exported to phone storage!"
                    )
                }
                .onFailure { err ->
                    onStatusMessage(
                        if (isBn) "এক্সপোর্ট ব্যর্থ হয়েছে: ${err.localizedMessage}"
                        else "Export failed: ${err.localizedMessage}"
                    )
                }
        }
    }

    // Zero-permission SAF Import directly from phone storage
    val importFromStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ExportHelper.readTextFromUri(context, uri)
                .onSuccess { json -> pendingImportJson = json }
                .onFailure { err ->
                    onStatusMessage(
                        if (isBn) "ফাইল পড়া যায়নি: ${err.localizedMessage}"
                        else "Could not read file: ${err.localizedMessage}"
                    )
                }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(if (isBn) "সেটিংস ও নিরাপত্তা" else "Settings & Security", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Profile & Family
        item {
            FinanceCard {
                Text(
                    if (isGuest) (if (isBn) "স্থানীয় মোড (সাইন-ইন ছাড়া)" else "Local Mode (No Sign-In)")
                    else userDisplayName.ifBlank { "Family Member" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isGuest) (if (isBn) "ডেটা শুধুমাত্র এই ফোনেই সংরক্ষিত আছে" else "Data is stored locally on this phone")
                    else userEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isGuest) "${if (isBn) "পরিবার" else "Family"}: ${prefs.activeFamilyName}"
                    else "${if (isBn) "পরিবার" else "Family"}: ${prefs.activeFamilyName} (${prefs.activeFamilyInviteCode})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                if (isGuest) {
                    Button(
                        onClick = onConnectGoogle,
                        modifier = Modifier.fillMaxWidth().testTag("sign_in_from_settings_button")
                    ) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "ক্লাউড সিঙ্কের জন্য Google যুক্ত করুন" else "Sign in with Google for Cloud Sync")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(onClick = onOpenFamily, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Group, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "পরিবারের সদস্য ও রোল পরিচালনা" else "Manage Family Members & Roles")
                }
            }
        }

        // Language, Numerals, Currency, Theme
        item {
            FinanceCard {
                Text(if (isBn) "ভাষা, সংখ্যা ও থিম" else "Language, Numerals & Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.language == "bn", onClick = { onLanguageChange("bn") }, label = { Text("বাংলা") })
                    FilterChip(selected = prefs.language == "en", onClick = { onLanguageChange("en") }, label = { Text("English") })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isBn) "বাংলা সংখ্যা (০১২৩)" else "Bengali Numerals (০১২৩)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.bengaliNumerals, onCheckedChange = onBengaliNumeralsChange)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.currency == "BDT", onClick = { onCurrencyChange("BDT") }, label = { Text("৳ BDT") })
                    FilterChip(selected = prefs.currency == "USD", onClick = { onCurrencyChange("USD") }, label = { Text("$ USD") })
                }
                Text(
                    if (isBn) "অ্যাপ থিম" else "App Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = prefs.themeMode == "light",
                        onClick = { onThemeModeChange("light") },
                        leadingIcon = { Icon(Icons.Outlined.LightMode, contentDescription = null) },
                        label = { Text(if (isBn) "হালকা" else "Light", maxLines = 1) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).testTag("theme_light_chip")
                    )
                    FilterChip(
                        selected = prefs.themeMode == "soft" || prefs.themeMode == "system",
                        onClick = { onThemeModeChange("soft") },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                        label = { Text(if (isBn) "কোমল" else "Soft", maxLines = 1) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).testTag("theme_soft_chip")
                    )
                    FilterChip(
                        selected = prefs.themeMode == "dark",
                        onClick = { onThemeModeChange("dark") },
                        leadingIcon = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
                        label = { Text(if (isBn) "ডার্ক" else "Dark", maxLines = 1) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).testTag("theme_dark_chip")
                    )
                }
            }
        }

        // Security (PIN Lock)
        item {
            FinanceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "অ্যাপ পিন লক" else "PIN Lock Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                if (prefs.pinEnabled) {
                    val savedEmail = prefs.pinRecoveryEmail
                    if (savedEmail.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Email,
                                contentDescription = null,
                                tint = MaterialTheme.financeColors.income
                            )
                            Text(
                                if (isBn) "রিকভারি Gmail: ${PreferencesStore.maskEmail(savedEmail)}"
                                else "Recovery Gmail: ${PreferencesStore.maskEmail(savedEmail)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            if (isBn) "পিন পুনরুদ্ধারের জন্য একটি রিকভারি Gmail যুক্ত করুন।"
                            else "Add a recovery Gmail in case you forget your PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.financeColors.warning
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPinDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_pin_button")
                    ) {
                        Text(if (prefs.pinEnabled) (if (isBn) "পিন পরিবর্তন" else "Change PIN") else (if (isBn) "পিন চালু করুন" else "Enable PIN"))
                    }
                    if (prefs.pinEnabled) {
                        OutlinedButton(onClick = onDisablePin, modifier = Modifier.weight(1f).testTag("settings_disable_pin_button")) {
                            Text(if (isBn) "বন্ধ করুন" else "Disable")
                        }
                    }
                }
                if (prefs.pinEnabled) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { showRecoveryEmailDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("settings_update_recovery_gmail_button")
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (prefs.pinRecoveryEmail.isBlank()) {
                                if (isBn) "রিকভারি Gmail যুক্ত করুন" else "Add Recovery Gmail"
                            } else {
                                if (isBn) "রিকভারি Gmail পরিবর্তন করুন" else "Update Recovery Gmail"
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Spacer(Modifier.height(10.dp))
                val bioStatus = remember { BiometricHelper.checkStatus(context) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                if (isBn) "ফিঙ্গারপ্রিন্ট আনলক" else "Fingerprint Unlock",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when (bioStatus) {
                                    BiometricStatus.AVAILABLE -> if (prefs.biometricEnabled) {
                                        if (isBn) "চালু আছে (পিনের সাথেই কাজ করবে)" else "Enabled (works alongside PIN)"
                                    } else {
                                        if (isBn) "ফোনের ফিঙ্গারপ্রিন্ট দিয়ে অ্যাপ আনলক করুন" else "Unlock app using your fingerprint"
                                    }
                                    BiometricStatus.NONE_ENROLLED -> if (isBn) "ফোনের সেটিংসে আগে ফিঙ্গারপ্রিন্ট যুক্ত করুন" else "Enroll a fingerprint in phone settings first"
                                    BiometricStatus.NO_HARDWARE,
                                    BiometricStatus.UNAVAILABLE -> if (isBn) "এই ফোনে ফিঙ্গারপ্রিন্ট সেন্সর নেই" else "No fingerprint sensor available"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = prefs.biometricEnabled,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                onBiometricChange(false)
                            } else {
                                val currentStatus = BiometricHelper.checkStatus(context)
                                val activity = BiometricHelper.findFragmentActivity(context)
                                when {
                                    currentStatus == BiometricStatus.NONE_ENROLLED -> onStatusMessage(
                                        if (isBn) "ফোনের সেটিংস থেকে আগে ফিঙ্গারপ্রিন্ট যুক্ত করুন।"
                                        else "Please enroll a fingerprint in your phone settings first."
                                    )
                                    currentStatus != BiometricStatus.AVAILABLE -> onStatusMessage(
                                        if (isBn) "এই ডিভাইসে ফিঙ্গারপ্রিন্ট আনলক সমর্থিত নয়।"
                                        else "Fingerprint unlock is not available on this device."
                                    )
                                    activity == null -> onStatusMessage(
                                        if (isBn) "ফিঙ্গারপ্রিন্ট চালু করা যায়নি।"
                                        else "Could not start fingerprint setup."
                                    )
                                    else -> BiometricHelper.showPrompt(
                                        activity = activity,
                                        title = if (isBn) "ফিঙ্গারপ্রিন্ট সেটআপ করুন" else "Set Up Fingerprint",
                                        subtitle = if (isBn) "ফিঙ্গারপ্রিন্ট আনলক চালু করতে আঙুল স্পর্শ করুন" else "Touch sensor to enable fingerprint unlock",
                                        negativeButtonText = if (isBn) "বাতিল" else "Cancel",
                                        onSuccess = { onBiometricChange(true) },
                                        onError = { err ->
                                            onStatusMessage(
                                                if (isBn) "ফিঙ্গারপ্রিন্ট যাচাই ব্যর্থ: $err"
                                                else "Fingerprint verification failed: $err"
                                            )
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }
            }
        }

        // Notifications
        item {
            FinanceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "নোটিফিকেশন সেটিংস" else "Notification Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isBn) "দৈনিক খরচের রিমাইন্ডার" else "Daily Expense Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.dailyReminderEnabled, onCheckedChange = {
                        if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onNotificationChange(it, prefs.budgetAlertsEnabled, prefs.billAlertsEnabled)
                    })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isBn) "বাজেট সতর্কতা (৭৫/৯০/১০০%)" else "Budget Warnings (75/90/100%)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.budgetAlertsEnabled, onCheckedChange = { onNotificationChange(prefs.dailyReminderEnabled, it, prefs.billAlertsEnabled) })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isBn) "আসন্ন বিল সতর্কতা" else "Upcoming Bill Alerts", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.billAlertsEnabled, onCheckedChange = { onNotificationChange(prefs.dailyReminderEnabled, prefs.budgetAlertsEnabled, it) })
                }
            }
        }

        // Phone Storage Export/Import & Cloud Sync
        item {
            FinanceCard {
                Text(if (isBn) "ডেটা এক্সপোর্ট, ইম্পোর্ট ও সিঙ্ক" else "Data Export, Import & Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                val syncLabel = when (syncState) {
                    SyncUiState.IDLE -> if (isBn) "প্রস্তুত" else "Ready"
                    SyncUiState.SYNCED -> if (isBn) "সিঙ্ক হয়েছে" else "Synced"
                    SyncUiState.SYNCING -> if (isBn) "সিঙ্ক হচ্ছে..." else "Syncing..."
                    SyncUiState.ERROR -> if (isBn) "আংশিক / ত্রুটি" else "Partial / Error"
                    SyncUiState.OFFLINE -> if (isBn) "অফলাইন" else "Offline"
                }
                val totalBackupRecords = accounts.size + members.size + transactions.size +
                    groceries.size + priceHistory.size + budgets.size + goals.size +
                    savingsContributions.size + debts.size + debtPayments.size + bills.size +
                    notifications.size
                val totalStr = FinanceFormat.toLocalizedDigits(totalBackupRecords.toString(), useBnNum)
                val pendingStr = FinanceFormat.toLocalizedDigits(pendingSyncCount.toString(), useBnNum)
                Text(
                    if (isGuest) {
                        if (isBn) "অফলাইন লোকাল মোড • মোট $totalStr টি রেকর্ড ফোনে সংরক্ষিত (JSON এক্সপোর্ট/ইম্পোর্টে সব তথ্য ও সেটিংস থাকে)"
                        else "Offline local mode • $totalStr records saved (JSON backup includes all records & settings)"
                    } else {
                        "${if (isBn) "অবস্থা" else "Status"}: $syncLabel • ${if (isBn) "পেন্ডিং" else "Pending"}: $pendingStr • ${if (isBn) "মোট রেকর্ড" else "Records"}: $totalStr" +
                            if (prefs.lastSyncMs > 0) " • ${FinanceFormat.formatTime(prefs.lastSyncMs, useBnNum)}" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportToStorageLauncher.launch("family_finance_backup_$stamp.json")
                        },
                        modifier = Modifier.weight(1f).testTag("export_storage_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "ফোনে এক্সপোর্ট" else "Export", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            importFromStorageLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.weight(1f).testTag("import_storage_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "ইম্পোর্ট" else "Import", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isGuest) {
                        OutlinedButton(
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f).testTag("sync_now_button")
                        ) {
                            Icon(Icons.Outlined.Sync, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "ক্লাউড সিঙ্ক" else "Sync Now", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val file = ExportHelper.exportFullBackupJson(
                                    context = context,
                                    familyId = prefs.activeFamilyId,
                                    familyName = prefs.activeFamilyName,
                                    accounts = accounts,
                                    members = members,
                                    transactions = transactions,
                                    groceries = groceries,
                                    budgets = budgets,
                                    goals = goals,
                                    debts = debts,
                                    bills = bills,
                                    priceHistory = priceHistory,
                                    savingsContributions = savingsContributions,
                                    debtPayments = debtPayments,
                                    notifications = notifications,
                                    settings = prefs
                                )
                                ExportHelper.shareFile(context, file, "application/json", if (isBn) "JSON ব্যাকআপ শেয়ার" else "Share JSON Backup")
                            }.onFailure { err ->
                                onStatusMessage(
                                    if (isBn) "শেয়ার ব্যর্থ হয়েছে: ${err.localizedMessage}"
                                    else "Share failed: ${err.localizedMessage}"
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("share_backup_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "শেয়ার ব্যাকআপ" else "Share", maxLines = 1)
                    }
                }
            }
        }

        // Reset, About & Sign Out
        item {
            FinanceCard {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("reset_all_data_button")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.financeColors.expense)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isBn) "সব ডেটা রিসেট করুন (ক্লিয়ার)" else "Reset All Data",
                        color = MaterialTheme.financeColors.expense,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showAboutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isBn) "অ্যাপ সম্পর্কে ও গোপনীয়তা নীতি" else "About & Privacy Policy")
                }
                if (!isGuest) {
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = MaterialTheme.financeColors.expense)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "সাইন-আউট করুন" else "Sign Out", color = MaterialTheme.financeColors.expense)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var recoveryGmail by remember { mutableStateOf(prefs.pinRecoveryEmail.ifBlank { userEmail }) }
        var pinError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isBn) "নতুন পিন সেট করুন" else "Set New PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                newPin = it
                                pinError = null
                            }
                        },
                        label = { Text(if (isBn) "৪-৬ ডিজিটের পিন" else "4-6 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("set_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                confirmPin = it
                                pinError = null
                            }
                        },
                        label = { Text(if (isBn) "পিন নিশ্চিত করুন" else "Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("set_pin_confirm_input")
                    )
                    OutlinedTextField(
                        value = recoveryGmail,
                        onValueChange = {
                            recoveryGmail = it
                            pinError = null
                        },
                        label = { Text(if (isBn) "রিকভারি Gmail ঠিকানা" else "Recovery Gmail address") },
                        placeholder = { Text("example@gmail.com") },
                        supportingText = {
                            Text(
                                if (isBn) "পিন ভুলে গেলে Google দিয়ে এই Gmail যাচাই করে নতুন পিন সেট করা যাবে।"
                                else "Used to recover your PIN via Google verification without losing data."
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("set_pin_recovery_email_input")
                    )
                    if (pinError != null) {
                        Text(
                            pinError!!,
                            color = MaterialTheme.financeColors.expense,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = PreferencesStore.normalizeEmail(recoveryGmail)
                        when {
                            newPin.length !in 4..6 -> pinError = if (isBn) "৪ থেকে ৬ ডিজিটের সংখ্যা দিন" else "Enter a 4-6 digit PIN"
                            newPin != confirmPin -> pinError = if (isBn) "পিন দুটি মিলছে না" else "PINs do not match"
                            !PreferencesStore.isValidRecoveryEmail(normalized) -> pinError = if (isBn) "একটি সঠিক Gmail ঠিকানা লিখুন" else "Enter a valid Gmail address"
                            else -> {
                                onSetPin(newPin, normalized)
                                showPinDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_pin_dialog_button")
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showRecoveryEmailDialog) {
        var recoveryGmail by remember { mutableStateOf(prefs.pinRecoveryEmail.ifBlank { userEmail }) }
        var emailError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showRecoveryEmailDialog = false },
            title = { Text(if (isBn) "রিকভারি Gmail সেট করুন" else "Set Recovery Gmail") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recoveryGmail,
                        onValueChange = {
                            recoveryGmail = it
                            emailError = null
                        },
                        label = { Text(if (isBn) "Gmail ঠিকানা" else "Gmail address") },
                        placeholder = { Text("example@gmail.com") },
                        supportingText = {
                            Text(
                                if (isBn) "পিন ভুলে গেলে Google দিয়ে এই Gmail যাচাই করে পিন রিসেট করতে পারবেন।"
                                else "Verify this Gmail with Google to reset a forgotten PIN."
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("update_recovery_email_input")
                    )
                    if (emailError != null) {
                        Text(
                            emailError!!,
                            color = MaterialTheme.financeColors.expense,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = PreferencesStore.normalizeEmail(recoveryGmail)
                        if (!PreferencesStore.isValidRecoveryEmail(normalized)) {
                            emailError = if (isBn) "একটি সঠিক Gmail ঠিকানা লিখুন" else "Enter a valid Gmail address"
                        } else {
                            onUpdateRecoveryEmail(normalized)
                            showRecoveryEmailDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_recovery_email_button")
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryEmailDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (pendingImportJson != null) {
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text(if (isBn) "ব্যাকআপ ইম্পোর্ট নিশ্চিত করুন" else "Confirm Backup Import") },
            text = {
                Text(
                    if (isBn) "নির্বাচিত JSON ফাইলের সকল অ্যাকাউন্ট, সদস্য, লেনদেন, বাজার, দরের ইতিহাস, বাজেট, সঞ্চয় ও জমা, ঋণ ও কিস্তি, বিল, নোটিফিকেশন এবং সেটিংস বর্তমান ডেটার সাথে যুক্ত/আপডেট করা হবে।"
                    else "All accounts, members, transactions, groceries, price history, budgets, savings & contributions, debts & payments, bills, notifications, and settings from the selected file will be restored."
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingImportJson?.let(onImportBackupJson)
                    pendingImportJson = null
                }) {
                    Text(if (isBn) "ইম্পোর্ট করুন" else "Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportJson = null }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.financeColors.expense) },
            title = { Text(if (isBn) "সব ডেটা রিসেট করবেন?" else "Reset All Data?") },
            text = {
                Text(
                    if (isBn) "এটি আপনার সকল লেনদেন, বাজারের তালিকা, বাজেট, সঞ্চয় লক্ষ্য, ঋণ, বিল এবং অ্যাকাউন্ট ব্যালেন্স স্থায়ীভাবে মুছে ফেলবে। রিসেট করার আগে চাইলে ব্যাকআপ এক্সপোর্ট করে নিতে পারেন।"
                    else "This will permanently clear all transactions, groceries, budgets, savings goals, debts, bills, and account balances. You can export a backup first if needed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.financeColors.expense),
                    modifier = Modifier.testTag("confirm_reset_all_button")
                ) {
                    Text(if (isBn) "হ্যাঁ, সব মুছে ফেলুন" else "Yes, Reset All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Text(
                    if (isBn) "পারিবারিক অর্থ v${BuildConfig.VERSION_NAME}"
                    else "Family Finance v${BuildConfig.VERSION_NAME}"
                )
            },
            text = {
                Text(
                    if (isBn) "সমস্ত আর্থিক হিসাব পূর্ণসংখ্যা পয়সায় (Poisha) সংরক্ষিত হয় এবং Asia/Dhaka সময় অঞ্চল ব্যবহার করে। সাইন-ইন ছাড়া লোকাল মোডে অথবা Google Sign-In দিয়ে ক্লাউড সিঙ্কসহ ব্যবহার করতে পারবেন।"
                    else "All monetary amounts are stored as integer Poisha with Asia/Dhaka timezone boundaries. Use locally without sign-in, or sign in with Google for cloud sync."
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } }
        )
    }
}
