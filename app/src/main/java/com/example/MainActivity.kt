package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.ai.FamilyAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesStore
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.data.remote.FamilyFirestoreRepository
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.DataChoiceDialog
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.ExpenseScreen
import com.example.ui.screens.FamilyMembersScreen
import com.example.ui.screens.FamilySetupScreen
import com.example.ui.screens.GroceryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IncomeScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionFormSheet
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.signOut
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FamilyFinanceTheme
import com.example.viewmodel.FamilyFinanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory App Check init with launch intent BEFORE setContent, ViewModels, or any Firebase call
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            FamilyFinanceRoot()
        }
    }
}

@Composable
private fun FamilyFinanceRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember { PreferencesStore(context.applicationContext) }
    val prefs by prefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = com.example.data.local.UserPrefs())
    var showSignInFromGuest by remember { mutableStateOf(false) }
    val appThemeMode = when (prefs.themeMode) {
        "dark" -> AppThemeMode.DARK
        "soft", "system" -> AppThemeMode.SOFT
        else -> AppThemeMode.LIGHT
    }

    FamilyFinanceTheme(themeMode = appThemeMode) {
        val user = currentUser
        if (user == null && (!prefs.guestMode || showSignInFromGuest)) {
            if (showSignInFromGuest) {
                BackHandler { showSignInFromGuest = false }
            }
            AuthScreen(
                onAuthSuccess = {
                    showSignInFromGuest = false
                    currentUser = Firebase.auth.currentUser
                    scope.launch { prefsStore.setGuestMode(false) }
                },
                onContinueWithoutSignIn = {
                    if (showSignInFromGuest) {
                        showSignInFromGuest = false
                    } else {
                        scope.launch { prefsStore.setGuestMode(true) }
                    }
                },
                tryAutoSignIn = !showSignInFromGuest,
                secondaryButtonLabel = if (showSignInFromGuest) "ফিরে যান (লোকাল মোড)" else "সাইন-ইন ছাড়াই চালিয়ে যান"
            )
        } else {
            val isGuest = user == null
            val activeUid = user?.uid ?: "local_guest"
            val activeName = if (isGuest) "স্থানীয় ব্যবহারকারী" else user.displayName.orEmpty()
            val activeEmail = if (isGuest) "" else user.email.orEmpty()
            key(activeUid) {
                val vm: FamilyFinanceViewModel = viewModel(
                    key = activeUid,
                    factory = viewModelFactory {
                        initializer {
                            val appCtx = context.applicationContext
                            FamilyFinanceViewModel(
                                appContext = appCtx,
                                uid = activeUid,
                                displayName = activeName,
                                email = activeEmail,
                                db = AppDatabase.getInstance(appCtx),
                                prefsStore = prefsStore,
                                firestoreRepo = FamilyFirestoreRepository(appCtx),
                                aiRepo = FamilyAiRepository(),
                                isGuestMode = isGuest
                            )
                        }
                    }
                )
                AuthenticatedAppShell(
                    vm = vm,
                    userEmail = activeEmail,
                    userDisplayName = activeName,
                    isGuest = isGuest,
                    onConnectGoogle = { showSignInFromGuest = true },
                    onAfterSignOut = {
                        scope.launch { prefsStore.setGuestMode(false) }
                    }
                )
            }
        }
    }
}

private enum class MainTab(val route: String, val labelBn: String, val labelEn: String) {
    HOME("home", "হোম", "Home"),
    INCOME("income", "আয়", "Income"),
    EXPENSE("expense", "খরচ", "Expense"),
    REPORTS("reports", "রিপোর্ট", "Reports"),
    SETTINGS("settings", "সেটিংস", "Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    vm: FamilyFinanceViewModel,
    userEmail: String,
    userDisplayName: String,
    isGuest: Boolean,
    onConnectGoogle: () -> Unit,
    onAfterSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSyncCount.collectAsStateWithLifecycle()
    val familyBusy by vm.familySetupBusy.collectAsStateWithLifecycle()
    val familyError by vm.familySetupError.collectAsStateWithLifecycle()
    val pinUnlocked by vm.pinUnlocked.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()

    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val accountBalances by vm.accountBalances.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val grocerySessions by vm.grocerySessions.collectAsStateWithLifecycle()
    val priceHistory by vm.priceHistory.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val savingsGoals by vm.savingsGoals.collectAsStateWithLifecycle()
    val savingsContributions by vm.savingsContributions.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val debtPayments by vm.debtPayments.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val dataChoicePrompt by vm.dataChoicePrompt.collectAsStateWithLifecycle()

    val isBn = prefs.language == "bn"
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    if (dataChoicePrompt != null) {
        DataChoiceDialog(
            prompt = dataChoicePrompt!!,
            isBn = isBn,
            useBnNum = prefs.bengaliNumerals,
            onChooseOld = vm::chooseOldData,
            onChooseNew = vm::chooseNewData
        )
    }

    if (!isGuest && dataChoicePrompt == null && prefs.activeFamilyId.isBlank()) {
        FamilySetupScreen(
            isBusy = familyBusy,
            errorMsg = familyError,
            onCreateFamily = { vm.createFamily(it) },
            onJoinFamily = { vm.joinFamilyByCode(it) }
        )
        return
    }

    if ((prefs.pinEnabled || prefs.biometricEnabled) && !pinUnlocked) {
        PinLockScreen(
            isBn = isBn,
            pinEnabled = prefs.pinEnabled,
            biometricEnabled = prefs.biometricEnabled,
            recoveryEmail = prefs.pinRecoveryEmail,
            signedInEmail = userEmail,
            onVerify = { vm.verifyPin(it) },
            onBiometricUnlock = vm::unlockWithBiometric,
            onResetPinWithVerifiedEmail = { newPin -> vm.resetPinKeepingData(newPin) }
        )
        return
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subRoute by remember { mutableStateOf<String?>(null) }

    var showTxSheet by remember { mutableStateOf(false) }
    var txSheetType by remember { mutableStateOf(TxType.EXPENSE) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    BackHandler(enabled = subRoute != null) {
        subRoute = null
    }

    val subRouteTitle = when (subRoute) {
        "grocery" -> if (isBn) "স্মার্ট বাজার" else "Smart Grocery"
        "accounts" -> if (isBn) "ওয়ালেট ও ব্যাংক" else "Accounts & Wallets"
        "budgets" -> if (isBn) "মাসিক বাজেট" else "Monthly Budgets"
        "savings" -> if (isBn) "সঞ্চয় লক্ষ্য" else "Savings Goals"
        "debts" -> if (isBn) "ঋণ ও ধার" else "Debts & Loans"
        "bills" -> if (isBn) "বিল রিমাইন্ডার" else "Bill Reminders"
        "family" -> if (isBn) "পরিবারের সদস্য" else "Family Members"
        "history" -> if (isBn) "লেনদেনের ইতিহাস" else "Transaction History"
        "ai_assistant" -> if (isBn) "AI আর্থিক সহায়ক" else "AI Financial Assistant"
        else -> ""
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (subRoute != null) {
                TopAppBar(
                    title = { Text(subRouteTitle, style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(onClick = { subRoute = null }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (subRoute == null && currentTab != MainTab.SETTINGS && currentTab != MainTab.REPORTS) {
                FloatingActionButton(
                    onClick = {
                        editingTx = null
                        txSheetType = if (currentTab == MainTab.INCOME) TxType.INCOME else TxType.EXPENSE
                        showTxSheet = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_transaction")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = if (isBn) "নতুন লেনদেন" else "Add Transaction")
                }
            }
        },
        bottomBar = {
            if (subRoute == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            MainTab.HOME -> Icons.Outlined.Home
                            MainTab.INCOME -> Icons.Outlined.ArrowDownward
                            MainTab.EXPENSE -> Icons.Outlined.ArrowUpward
                            MainTab.REPORTS -> Icons.Outlined.BarChart
                            MainTab.SETTINGS -> Icons.Outlined.Settings
                        }
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(icon, contentDescription = tab.label(isBn)) },
                            label = { Text(tab.label(isBn), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (subRoute) {
                "grocery" -> GroceryScreen(
                    prefs = prefs,
                    accounts = accounts,
                    sessions = grocerySessions,
                    priceHistory = priceHistory,
                    onAddCustomCategory = vm::addCustomCategory,
                    onRemoveCategory = vm::removeCategory,
                    onSaveSession = vm::saveGrocerySession
                )
                "accounts" -> AccountsScreen(
                    prefs = prefs,
                    accountBalances = accountBalances,
                    onSaveAccount = vm::saveAccount,
                    onDeleteAccount = vm::deleteAccount,
                    onQuickTransfer = {
                        editingTx = null; txSheetType = TxType.TRANSFER; showTxSheet = true
                    }
                )
                "budgets" -> BudgetsScreen(
                    prefs = prefs,
                    budgets = budgets,
                    transactions = transactions,
                    onSaveBudget = vm::saveBudget
                )
                "savings" -> SavingsScreen(
                    prefs = prefs,
                    goals = savingsGoals,
                    accounts = accounts,
                    onSaveGoal = { name, target, current, notes -> vm.saveSavingsGoal(null, name, target, current, 0L, notes) },
                    onContribute = vm::contributeSavings
                )
                "debts" -> DebtsScreen(
                    prefs = prefs,
                    debts = debts,
                    accounts = accounts,
                    onSaveDebt = vm::saveDebt,
                    onRecordPayment = vm::recordDebtPayment
                )
                "bills" -> BillsScreen(
                    prefs = prefs,
                    bills = bills,
                    accounts = accounts,
                    onSaveBill = { title, cat, amt, due, sched, accId, notes -> vm.saveBill(null, title, cat, amt, due, sched, accId, notes) },
                    onMarkPaid = vm::markBillPaid
                )
                "family" -> FamilyMembersScreen(
                    prefs = prefs,
                    members = members,
                    transactions = transactions,
                    onAddMember = { name, role -> vm.addOrUpdateMember(null, name, role) },
                    onRemoveMember = vm::removeMember,
                    onCreateInvite = vm::createInviteForRole
                )
                "history" -> TransactionHistoryScreen(
                    prefs = prefs,
                    transactions = transactions,
                    accounts = accounts,
                    onEdit = { tx -> editingTx = tx; txSheetType = tx.type; showTxSheet = true },
                    onDelete = vm::deleteTransaction
                )
                "ai_assistant" -> AiAssistantScreen(
                    prefs = prefs,
                    aiState = aiState,
                    accounts = accounts,
                    isOnline = isOnline,
                    onAskQuestion = vm::askAi,
                    onParseTransaction = vm::parseVoiceOrTextTransaction,
                    onConfirmDraft = vm::confirmAiDraft,
                    onCancelDraft = vm::clearAiDraft
                )
                null -> when (currentTab) {
                    MainTab.HOME -> HomeDashboardScreen(
                        prefs = prefs,
                        syncState = syncState,
                        pendingSyncCount = pendingSync,
                        accountBalances = accountBalances,
                        accounts = accounts,
                        transactions = transactions,
                        budgets = budgets,
                        savingsGoals = savingsGoals,
                        onSyncClick = vm::syncNow,
                        onQuickIncome = { editingTx = null; txSheetType = TxType.INCOME; showTxSheet = true },
                        onQuickExpense = { editingTx = null; txSheetType = TxType.EXPENSE; showTxSheet = true },
                        onQuickTransfer = { editingTx = null; txSheetType = TxType.TRANSFER; showTxSheet = true },
                        onOpenRoute = { subRoute = it },
                        onOpenIncomeTab = { currentTab = MainTab.INCOME },
                        onOpenExpenseTab = { currentTab = MainTab.EXPENSE },
                        onEditTransaction = { tx -> editingTx = tx; txSheetType = tx.type; showTxSheet = true },
                        onDeleteTransaction = vm::deleteTransaction
                    )
                    MainTab.INCOME -> IncomeScreen(
                        prefs = prefs,
                        transactions = transactions,
                        accounts = accounts,
                        members = members,
                        onEdit = { tx -> editingTx = tx; txSheetType = tx.type; showTxSheet = true },
                        onDelete = vm::deleteTransaction
                    )
                    MainTab.EXPENSE -> ExpenseScreen(
                        prefs = prefs,
                        transactions = transactions,
                        accounts = accounts,
                        members = members,
                        onEdit = { tx -> editingTx = tx; txSheetType = tx.type; showTxSheet = true },
                        onDelete = vm::deleteTransaction
                    )
                    MainTab.REPORTS -> ReportsScreen(
                        prefs = prefs,
                        transactions = transactions,
                        accounts = accounts,
                        accountBalances = accountBalances,
                        savingsGoals = savingsGoals,
                        priceHistory = priceHistory
                    )
                    MainTab.SETTINGS -> SettingsScreen(
                        prefs = prefs,
                        userEmail = userEmail,
                        userDisplayName = userDisplayName,
                        syncState = syncState,
                        pendingSyncCount = pendingSync,
                        accounts = accounts,
                        members = members,
                        transactions = transactions,
                        groceries = grocerySessions,
                        priceHistory = priceHistory,
                        budgets = budgets,
                        goals = savingsGoals,
                        savingsContributions = savingsContributions,
                        debts = debts,
                        debtPayments = debtPayments,
                        bills = bills,
                        notifications = notifications,
                        isGuest = isGuest,
                        onLanguageChange = vm::setLanguage,
                        onBengaliNumeralsChange = vm::setBengaliNumerals,
                        onCurrencyChange = vm::setCurrency,
                        onThemeModeChange = vm::setThemeMode,
                        onSetPin = vm::setPin,
                        onUpdateRecoveryEmail = vm::setPinRecoveryEmail,
                        onDisablePin = vm::disablePin,
                        onBiometricChange = vm::setBiometricEnabled,
                        onNotificationChange = vm::setNotificationSettings,
                        onSyncNow = vm::syncNow,
                        onOpenFamily = { subRoute = "family" },
                        onImportBackupJson = vm::restoreFromBackupJson,
                        onStatusMessage = vm::showToastMessage,
                        onConnectGoogle = onConnectGoogle,
                        onResetAllData = vm::resetAllData,
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeSignOut = {
                                    vm.saveSignOutSnapshot()
                                    vm.cancelListenersForSignOut()
                                    vm.clearActiveFamilyOnSignOut()
                                },
                                onSignOutComplete = onAfterSignOut
                            )
                        }
                    )
                }
            }
        }
    }

    if (showTxSheet) {
        TransactionFormSheet(
            initialType = txSheetType,
            editing = editingTx,
            accounts = accounts,
            members = members,
            isBn = isBn,
            useBnNum = prefs.bengaliNumerals,
            currency = prefs.currency,
            customCategoriesJson = prefs.customCategoriesJson,
            hiddenCategoryIdsJson = prefs.hiddenCategoryIdsJson,
            onAddCustomCategory = vm::addCustomCategory,
            onRemoveCategory = vm::removeCategory,
            onSave = { existingId, type, title, amountPoisha, categoryId, subcategory, accountId, toAccountId, memberName, dateMs, description, itemsSummary, receiptUri, recurring ->
                vm.saveTransaction(
                    existingId = existingId,
                    type = type,
                    title = title,
                    amountPoisha = amountPoisha,
                    categoryId = categoryId,
                    subcategory = subcategory,
                    accountId = accountId,
                    toAccountId = toAccountId,
                    memberName = memberName,
                    dateMs = dateMs,
                    description = description,
                    itemsSummary = itemsSummary,
                    receiptUri = receiptUri,
                    recurring = recurring
                )
            },
            onDelete = vm::deleteTransaction,
            onDismiss = { showTxSheet = false; editingTx = null }
        )
    }
}

private fun MainTab.label(isBn: Boolean): String = if (isBn) labelBn else labelEn
