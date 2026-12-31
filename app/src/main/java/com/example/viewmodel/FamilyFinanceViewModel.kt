package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ExportHelper
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.core.GroceryItemsCodec
import com.example.core.GroceryLineDetail
import com.example.core.NetworkMonitor
import com.example.core.NotificationHelper
import com.example.data.ai.AiChatTurn
import com.example.data.ai.FamilyAiRepository
import com.example.data.ai.LocalOfflineAiEngine
import com.example.data.ai.NetworkUnavailableException
import com.example.data.ai.ParsedTransactionDraft
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.BillEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.data.local.UserPrefs
import com.example.data.remote.FamilyFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class GroceryDraftItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String = "grocery",
    val quantity: Double,
    val unit: String = "KG",
    val unitPricePoisha: Long,
    val shopName: String = "",
    val notes: String = "",
    val accountId: String = "",
    val dateMs: Long = System.currentTimeMillis(),
    val recordAsExpense: Boolean = true
) {
    val totalPoisha: Long get() = Math.round(quantity * unitPricePoisha)
}

enum class SyncUiState { IDLE, SYNCING, SYNCED, ERROR, OFFLINE }

data class AiUiState(
    val messages: List<AiChatTurn> = emptyList(),
    val isLoading: Boolean = false,
    val streamingText: String = "",
    val error: String? = null,
    val pendingDraft: ParsedTransactionDraft? = null,
    val isExtracting: Boolean = false
)

data class DataChoicePrompt(
    val targetFamilyId: String,
    val targetFamilyName: String,
    val targetInviteCode: String,
    val targetMemberUids: List<String>,
    val oldDataTimestampMs: Long,
    val oldDataTxCount: Int,
    val oldDataFamilyName: String,
    val newDataTimestampMs: Long,
    val newDataTxCount: Int,
    val newDataTotalItems: Int,
    val oldFromSnapshotFile: Boolean
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FamilyFinanceViewModel(
    private val appContext: Context,
    private val uid: String,
    private val displayName: String,
    private val email: String,
    private val db: AppDatabase,
    private val prefsStore: PreferencesStore,
    private val firestoreRepo: FamilyFirestoreRepository,
    private val aiRepo: FamilyAiRepository,
    private val isGuestMode: Boolean = false
) : ViewModel() {

    private val networkMonitor = NetworkMonitor(appContext)
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val syncMutex = Mutex()
    @Volatile private var pendingResyncRequested = false

    private fun canSyncFamily(familyId: String): Boolean =
        !isGuestMode && Firebase.auth.currentUser != null && familyId.isNotBlank() && familyId != "fam_local"

    private fun shouldSyncNow(familyId: String): Boolean =
        canSyncFamily(familyId) && networkMonitor.checkOnlineNow()

    private val canUseCloud: Boolean
        get() = canSyncFamily(prefs.value.activeFamilyId)

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _syncState = MutableStateFlow(SyncUiState.IDLE)
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _familySetupBusy = MutableStateFlow(false)
    val familySetupBusy: StateFlow<Boolean> = _familySetupBusy.asStateFlow()

    private val _familySetupError = MutableStateFlow<String?>(null)
    val familySetupError: StateFlow<String?> = _familySetupError.asStateFlow()

    private val _pinUnlocked = MutableStateFlow(false)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked.asStateFlow()

    private val _memberUids = MutableStateFlow(listOf(uid))
    val memberUids: StateFlow<List<String>> = _memberUids.asStateFlow()

    private val _aiState = MutableStateFlow(AiUiState())
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _dataChoicePrompt = MutableStateFlow<DataChoicePrompt?>(null)
    val dataChoicePrompt: StateFlow<DataChoicePrompt?> = _dataChoicePrompt.asStateFlow()

    private fun oldBackupFileFor(userUid: String): File {
        val safe = userUid.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        return File(appContext.filesDir, "signout_old_backup_$safe.json")
    }

    val prefs: StateFlow<UserPrefs> = prefsStore.prefsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserPrefs()
    )

    private val activeFamilyIdFlow = prefsStore.prefsFlow
        .map { it.activeFamilyId }
        .distinctUntilChanged()

    val transactions: StateFlow<List<TransactionEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.transactionDao().observeAll(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accounts: StateFlow<List<AccountEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.accountDao().observeAll(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val members: StateFlow<List<FamilyMemberEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.familyMemberDao().observeAll(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val grocerySessions: StateFlow<List<GrocerySessionEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.groceryDao().observeSessions(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val allTransactionsRaw: StateFlow<List<TransactionEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.transactionDao().observeAllIncludingDeleted(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val rawPriceHistory: StateFlow<List<PriceHistoryEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.groceryDao().observePriceHistory(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val priceHistory: StateFlow<List<PriceHistoryEntity>> = combine(rawPriceHistory, allTransactionsRaw) { prices, allTxs ->
        FinanceCalculator.filterActivePriceHistory(prices, allTxs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val budgets: StateFlow<List<BudgetEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.budgetDao().observeAll(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savingsGoals: StateFlow<List<SavingsGoalEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.savingsDao().observeGoals(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savingsContributions: StateFlow<List<SavingsContributionEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.savingsDao().observeContributions(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val debts: StateFlow<List<DebtEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.debtDao().observeDebts(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val debtPayments: StateFlow<List<DebtPaymentEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.debtDao().observePayments(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bills: StateFlow<List<BillEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.billDao().observeBills(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notifications: StateFlow<List<AppNotificationEntity>> = activeFamilyIdFlow
        .flatMapLatest { fid -> if (fid.isBlank()) flowOf(emptyList()) else db.notificationDao().observeAll(fid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountBalances: StateFlow<List<AccountBalance>> = combine(accounts, transactions) { accs, txs ->
        FinanceCalculator.computeAccountBalances(accs, txs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _pendingSyncCount = MutableStateFlow(0)
    val pendingSyncCount: StateFlow<Int> = _pendingSyncCount.asStateFlow()

    private suspend fun refreshPendingSyncCount(fid: String) {
        if (!canSyncFamily(fid)) {
            _pendingSyncCount.value = 0
            return
        }
        val count = db.familyMemberDao().getPendingSync(fid).size +
            db.accountDao().getPendingSync(fid).size +
            db.transactionDao().getPendingSync(fid).size +
            db.groceryDao().getPendingSessions(fid).size +
            db.groceryDao().getPendingPrices(fid).size +
            db.budgetDao().getPendingSync(fid).size +
            db.savingsDao().getPendingGoals(fid).size +
            db.debtDao().getPendingDebts(fid).size +
            db.billDao().getPendingBills(fid).size
        _pendingSyncCount.value = count
    }

    private var txListenerJob: Job? = null

    init {
        viewModelScope.launch {
            bootstrapUserFamily()
        }
        viewModelScope.launch {
            combine(
                listOf(
                    activeFamilyIdFlow,
                    transactions,
                    accounts,
                    members,
                    grocerySessions,
                    priceHistory,
                    budgets,
                    savingsGoals,
                    debts,
                    bills
                )
            ) { values -> values[0] as String }
                .collect { fid ->
                    runCatching { refreshPendingSyncCount(fid) }
                }
        }
        viewModelScope.launch {
            prefsStore.prefsFlow
                .map { it.customCategoriesJson }
                .distinctUntilChanged()
                .collect { json ->
                    FinanceCategories.updateCustomCategories(json)
                }
        }
        viewModelScope.launch {
            prefsStore.prefsFlow
                .map { it.hiddenCategoryIdsJson }
                .distinctUntilChanged()
                .collect { json ->
                    FinanceCategories.updateHiddenCategoryIds(json)
                }
        }
        viewModelScope.launch {
            var previouslyOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                val fid = prefs.value.activeFamilyId
                if (!online) {
                    if (canSyncFamily(fid)) {
                        _syncState.value = SyncUiState.OFFLINE
                    }
                    previouslyOnline = false
                } else {
                    if (!previouslyOnline && canSyncFamily(fid)) {
                        Log.i("Sync", "Internet restored; auto-syncing family $fid")
                        if (txListenerJob?.isActive != true) {
                            startRealtimeListener(fid)
                        }
                        syncFamily(fid, userInitiated = false, notifyIfUploaded = true)
                    }
                    previouslyOnline = true
                }
            }
        }
    }

    private suspend fun bootstrapUserFamily() {
        if (isGuestMode) {
            val localFid = "fam_local"
            prefsStore.setActiveFamily(localFid, "আমার পরিবার", "LOCAL")
            seedLocalDefaultsIfEmpty(localFid)
            _syncState.value = SyncUiState.OFFLINE
            return
        }
        val currentUser = Firebase.auth.currentUser ?: return
        val currentUid = currentUser.uid
        val storedPrefs = runCatching { prefsStore.prefsFlow.first() }.getOrDefault(prefs.value)
        val localFid = storedPrefs.activeFamilyId

        // Gather any local "New Data" created while signed out under fam_local
        val localStats = inspectFamilyLocalStats("fam_local")

        // Look up this specific Google account's own cloud profile & family
        val profileRes = firestoreRepo.getUserProfile()
        val remoteProfile = profileRes.getOrNull()
        if (remoteProfile != null) {
            if (remoteProfile.language == "bn" || remoteProfile.language == "en") {
                prefsStore.setLanguage(remoteProfile.language)
            }
            prefsStore.setBengaliNumerals(remoteProfile.bengaliNumerals)
            if (remoteProfile.currency == "BDT" || remoteProfile.currency == "USD") {
                prefsStore.setCurrency(remoteProfile.currency)
            }
        }

        // Strict ownership check: only accept families where currentUser.uid is a member
        var targetFamily = remoteProfile?.familyId?.takeIf { it.isNotBlank() && it != "fam_local" }?.let { rfid ->
            firestoreRepo.getFamily(rfid).getOrNull()?.takeIf { currentUid in it.memberUids }
        }
        if (targetFamily == null) {
            targetFamily = firestoreRepo.getMyFamilies().getOrNull().orEmpty()
                .firstOrNull { currentUid in it.memberUids }
        }
        if (targetFamily == null && localFid.isNotBlank() && localFid != "fam_local") {
            targetFamily = firestoreRepo.getFamily(localFid).getOrNull()
                ?.takeIf { currentUid in it.memberUids }
        }

        // Snapshot file must belong strictly to THIS Google account's UID
        val userSnapshotFile = oldBackupFileFor(currentUid)
        val hasSnapshotFile = storedPrefs.oldBackupOwnerUid == currentUid &&
            userSnapshotFile.exists() &&
            storedPrefs.oldBackupTimestampMs > 0L
        var remoteTxCount = 0
        var remoteLatestMs = 0L
        var remoteHasData = false
        if (targetFamily != null) {
            val snap = firestoreRepo.pullAllSubcollections(targetFamily.id).getOrNull()
            if (snap != null) {
                val activeTxs = snap.transactions.filter { !it.deleted }
                remoteTxCount = activeTxs.size
                remoteLatestMs = activeTxs.maxOfOrNull { it.updatedAt?.toDate()?.time ?: it.dateMs } ?: 0L
                remoteHasData = activeTxs.isNotEmpty() ||
                    snap.grocerySessions.any { !it.deleted } ||
                    snap.budgets.any { !it.deleted } ||
                    snap.savingsGoals.any { !it.deleted } ||
                    snap.debts.any { !it.deleted } ||
                    snap.bills.any { !it.deleted }
            }
        }

        val hasOldData = hasSnapshotFile || remoteHasData
        if (localStats.hasMeaningfulData && hasOldData) {
            val oldTs = maxOf(storedPrefs.oldBackupTimestampMs, remoteLatestMs)
                .takeIf { it > 0L } ?: System.currentTimeMillis()
            val oldCount = if (remoteTxCount > 0) remoteTxCount else storedPrefs.oldBackupTxCount
            val oldFamName = targetFamily?.name ?: storedPrefs.oldBackupFamilyName.ifBlank { "আমার পরিবার" }
            _dataChoicePrompt.value = DataChoicePrompt(
                targetFamilyId = targetFamily?.id.orEmpty(),
                targetFamilyName = targetFamily?.name ?: storedPrefs.oldBackupFamilyName.ifBlank { "আমার পরিবার" },
                targetInviteCode = targetFamily?.inviteCode.orEmpty(),
                targetMemberUids = targetFamily?.memberUids?.ifEmpty { listOf(currentUid) } ?: listOf(currentUid),
                oldDataTimestampMs = oldTs,
                oldDataTxCount = oldCount,
                oldDataFamilyName = oldFamName,
                newDataTimestampMs = localStats.latestTimestampMs,
                newDataTxCount = localStats.txCount,
                newDataTotalItems = localStats.totalItems,
                oldFromSnapshotFile = hasSnapshotFile && !remoteHasData
            )
            return
        }

        if (targetFamily != null) {
            prefsStore.setActiveFamily(targetFamily.id, targetFamily.name, targetFamily.inviteCode)
            _memberUids.value = targetFamily.memberUids.ifEmpty { listOf(currentUid) }
            firestoreRepo.saveUserProfile(
                displayName = displayName.ifBlank { "Member" },
                email = email,
                familyId = targetFamily.id,
                language = prefs.value.language,
                bengaliNumerals = prefs.value.bengaliNumerals,
                currency = prefs.value.currency
            )
            seedLocalDefaultsIfEmpty(targetFamily.id)
            startRealtimeListener(targetFamily.id)
            syncFamily(targetFamily.id)
        } else {
            // New Google account (or no matching cloud family): ALWAYS clear any previous account's activeFamilyId
            if (localFid.isNotBlank()) {
                prefsStore.clearActiveFamily()
            }
            _memberUids.value = listOf(currentUid)
            _pendingSyncCount.value = 0
            _syncState.value = SyncUiState.IDLE
        }
    }

    private data class LocalStats(
        val hasMeaningfulData: Boolean,
        val txCount: Int,
        val totalItems: Int,
        val latestTimestampMs: Long
    )

    private suspend fun inspectFamilyLocalStats(familyId: String): LocalStats {
        val txs = db.transactionDao().getAllSnapshot(familyId).filter { !it.deleted }
        val grocs = db.groceryDao().getAllSessionsSnapshot(familyId).filter { !it.deleted }
        val buds = db.budgetDao().getAllSnapshot(familyId).filter { !it.deleted }
        val goals = db.savingsDao().getAllGoalsSnapshot(familyId).filter { !it.deleted }
        val debts = db.debtDao().getAllDebtsSnapshot(familyId).filter { !it.deleted }
        val bills = db.billDao().getAllBillsSnapshot(familyId).filter { !it.deleted }
        val accs = db.accountDao().getAllSnapshot(familyId).filter { !it.deleted && it.openingBalancePoisha > 0L }
        val totalItems = txs.size + grocs.size + buds.size + goals.size + debts.size + bills.size
        val latestMs = listOfNotNull(
            txs.maxOfOrNull { it.updatedAtMs },
            grocs.maxOfOrNull { it.updatedAtMs },
            buds.maxOfOrNull { it.updatedAtMs },
            goals.maxOfOrNull { it.updatedAtMs },
            debts.maxOfOrNull { it.updatedAtMs },
            bills.maxOfOrNull { it.updatedAtMs },
            accs.maxOfOrNull { it.updatedAtMs }
        ).maxOrNull() ?: System.currentTimeMillis()
        return LocalStats(
            hasMeaningfulData = totalItems > 0 || accs.isNotEmpty(),
            txCount = txs.size,
            totalItems = totalItems,
            latestTimestampMs = latestMs
        )
    }

    fun chooseOldData() {
        val prompt = _dataChoicePrompt.value ?: return
        viewModelScope.launch {
            _dataChoicePrompt.value = null
            val fid = prompt.targetFamilyId.ifBlank {
                val created = firestoreRepo.createFamily(prompt.oldDataFamilyName.ifBlank { "আমাদের পরিবার" }, prefs.value.currency).getOrNull()
                created?.id.orEmpty()
            }
            if (fid.isNotBlank()) {
                prefsStore.setActiveFamily(fid, prompt.targetFamilyName.ifBlank { prompt.oldDataFamilyName }, prompt.targetInviteCode)
                _memberUids.value = prompt.targetMemberUids
                val userSnapshotFile = oldBackupFileFor(uid)
                if (prompt.oldFromSnapshotFile && userSnapshotFile.exists()) {
                    clearRoomFamily(fid)
                    val json = runCatching { userSnapshotFile.readText(Charsets.UTF_8) }.getOrNull()
                    if (!json.isNullOrBlank()) {
                        importJsonIntoFamily(fid, json, syncWhenDone = true)
                    }
                } else {
                    startRealtimeListener(fid)
                    syncFamily(fid)
                }
                firestoreRepo.saveUserProfile(
                    displayName = displayName.ifBlank { "Member" },
                    email = email,
                    familyId = fid,
                    language = prefs.value.language,
                    bengaliNumerals = prefs.value.bengaliNumerals,
                    currency = prefs.value.currency
                )
            }
            // Remove temporary signed-out draft so prompt does not repeat
            clearRoomFamily("fam_local")
            _statusMessage.value = if (prefs.value.language == "bn") "পুরাতন ডেটা লোড করা হয়েছে!" else "Old data restored!"
        }
    }

    fun chooseNewData() {
        val prompt = _dataChoicePrompt.value ?: return
        viewModelScope.launch {
            _dataChoicePrompt.value = null
            var fid = prompt.targetFamilyId
            var fName = prompt.targetFamilyName
            var fCode = prompt.targetInviteCode
            var uids = prompt.targetMemberUids
            if (fid.isBlank()) {
                val created = firestoreRepo.createFamily(fName.ifBlank { "আমাদের পরিবার" }, prefs.value.currency).getOrNull()
                if (created == null) {
                    _statusMessage.value = if (prefs.value.language == "bn") "ক্লাউড পরিবার তৈরি করা যায়নি" else "Failed to create cloud family"
                    return@launch
                }
                fid = created.id; fName = created.name; fCode = created.inviteCode; uids = created.memberUids
            } else if (canSyncFamily(fid)) {
                firestoreRepo.deleteAllSubcollections(fid)
            }
            // Export local "New Data" JSON before clearing fam_local, then import into cloud family
            val newJson = exportFamilySnapshotJson("fam_local", fName)
            clearRoomFamily(fid)
            clearRoomFamily("fam_local")
            prefsStore.setActiveFamily(fid, fName, fCode)
            _memberUids.value = uids
            importJsonIntoFamily(fid, newJson, syncWhenDone = false)
            seedLocalDefaultsIfEmpty(fid)
            firestoreRepo.saveUserProfile(
                displayName = displayName.ifBlank { "Owner" },
                email = email,
                familyId = fid,
                language = prefs.value.language,
                bengaliNumerals = prefs.value.bengaliNumerals,
                currency = prefs.value.currency
            )
            // Also clear old sign-out snapshot metadata because user explicitly replaced it with New Data
            prefsStore.clearOldBackupMeta()
            oldBackupFileFor(uid).delete()
            startRealtimeListener(fid)
            syncFamily(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "নতুন ডেটা Google অ্যাকাউন্টে সংরক্ষিত হয়েছে!" else "New data saved to your Google account!"
        }
    }

    private suspend fun exportFamilySnapshotJson(familyId: String, familyName: String): String {
        return ExportHelper.buildFullBackupJsonString(
            familyId = familyId,
            familyName = familyName,
            accounts = db.accountDao().getAllSnapshot(familyId).filter { !it.deleted },
            members = db.familyMemberDao().getAllSnapshot(familyId).filter { !it.deleted },
            transactions = db.transactionDao().getAllSnapshot(familyId).filter { !it.deleted },
            groceries = db.groceryDao().getAllSessionsSnapshot(familyId).filter { !it.deleted },
            priceHistory = FinanceCalculator.filterActivePriceHistory(
                db.groceryDao().getAllPricesSnapshot(familyId),
                db.transactionDao().getAllSnapshot(familyId)
            ),
            budgets = db.budgetDao().getAllSnapshot(familyId).filter { !it.deleted },
            goals = db.savingsDao().getAllGoalsSnapshot(familyId).filter { !it.deleted },
            savingsContributions = db.savingsDao().getAllContributionsSnapshot(familyId),
            debts = db.debtDao().getAllDebtsSnapshot(familyId).filter { !it.deleted },
            debtPayments = db.debtDao().getAllPaymentsSnapshot(familyId),
            bills = db.billDao().getAllBillsSnapshot(familyId).filter { !it.deleted },
            notifications = db.notificationDao().getAllSnapshot(familyId),
            settings = prefs.value
        )
    }

    suspend fun saveSignOutSnapshot() {
        if (isGuestMode) return
        val fid = prefs.value.activeFamilyId
        if (fid.isBlank() || fid == "fam_local") return
        try {
            val activeTxs = db.transactionDao().getAllSnapshot(fid).filter { !it.deleted }
            val json = exportFamilySnapshotJson(fid, prefs.value.activeFamilyName)
            oldBackupFileFor(uid).writeText(json, Charsets.UTF_8)
            prefsStore.setOldBackupMeta(
                timestampMs = System.currentTimeMillis(),
                txCount = activeTxs.size,
                familyId = fid,
                familyName = prefs.value.activeFamilyName,
                ownerUid = uid
            )
        } catch (e: Exception) {
            Log.w("Backup", "Failed to save sign-out snapshot: ${e.message}")
        }
    }

    suspend fun clearActiveFamilyOnSignOut() {
        prefsStore.clearActiveFamily()
        _memberUids.value = emptyList()
        _pendingSyncCount.value = 0
        _syncState.value = SyncUiState.IDLE
    }

    private suspend fun clearRoomFamily(familyId: String) {
        db.transactionDao().clearFamily(familyId)
        db.accountDao().clearFamily(familyId)
        db.familyMemberDao().clearFamily(familyId)
        db.groceryDao().clearSessions(familyId)
        db.groceryDao().clearPrices(familyId)
        db.budgetDao().clearFamily(familyId)
        db.savingsDao().clearGoals(familyId)
        db.savingsDao().clearContributions(familyId)
        db.debtDao().clearDebts(familyId)
        db.debtDao().clearPayments(familyId)
        db.billDao().clearFamily(familyId)
        db.notificationDao().clearFamily(familyId)
    }

    fun resetAllData() {
        val fid = prefs.value.activeFamilyId.ifBlank { "fam_local" }
        viewModelScope.launch {
            var cloudError: String? = null
            if (canSyncFamily(fid)) {
                val cloudRes = firestoreRepo.deleteAllSubcollections(fid)
                cloudRes.onFailure { err ->
                    cloudError = err.localizedMessage ?: "Cloud delete failed"
                }
            }
            // Clear any saved sign-out snapshot so old pre-reset data never reappears
            oldBackupFileFor(uid).delete()
            if (prefs.value.oldBackupOwnerUid == uid || prefs.value.oldBackupFamilyId == fid) {
                prefsStore.clearOldBackupMeta()
            }
            clearRoomFamily(fid)
            seedLocalDefaultsIfEmpty(fid)
            prefsStore.setLastSyncMs(0L)
            refreshPendingSyncCount(fid)
            if (isGuestMode || !canSyncFamily(fid)) {
                _syncState.value = SyncUiState.OFFLINE
                _statusMessage.value = if (prefs.value.language == "bn") {
                    "সব ডেটা সফলভাবে রিসেট করা হয়েছে!"
                } else {
                    "All data has been reset!"
                }
            } else if (cloudError != null) {
                _syncState.value = SyncUiState.ERROR
                _statusMessage.value = if (prefs.value.language == "bn") {
                    "ফোনের ডেটা মুছে গেছে, কিন্তু Google ব্যাকআপ মুছতে সমস্যা হয়েছে: $cloudError"
                } else {
                    "Local data cleared, but cloud reset failed: $cloudError"
                }
            } else {
                syncFamily(fid, userInitiated = false)
                _statusMessage.value = if (prefs.value.language == "bn") {
                    "সব ডেটা ও Google ব্যাকআপ সফলভাবে রিসেট করা হয়েছে!"
                } else {
                    "All data and Google backup have been reset!"
                }
            }
        }
    }

    private suspend fun seedLocalDefaultsIfEmpty(familyId: String) {
        val defaultSync = if (canSyncFamily(familyId)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
        val existingAccounts = db.accountDao().getAllSnapshot(familyId)
        val now = System.currentTimeMillis()
        if (existingAccounts.isEmpty()) {
            db.accountDao().upsertAll(
                listOf(
                    AccountEntity("acc_cash_$familyId", familyId, "নগদ টাকা / Cash", "CASH", 0L, false, now, defaultSync),
                    AccountEntity("acc_bkash_$familyId", familyId, "বিকাশ / bKash", "BKASH", 0L, false, now, defaultSync),
                    AccountEntity("acc_nagad_$familyId", familyId, "নগদ / Nagad", "NAGAD", 0L, false, now, defaultSync),
                    AccountEntity("acc_rocket_$familyId", familyId, "রকেট / Rocket", "ROCKET", 0L, false, now, defaultSync),
                    AccountEntity("acc_bank_$familyId", familyId, "ব্যাংক হিসাব / Bank", "BANK", 0L, false, now, defaultSync)
                )
            )
        }
        val existingMembers = db.familyMemberDao().getAllSnapshot(familyId)
        if (existingMembers.isEmpty()) {
            db.familyMemberDao().upsert(
                FamilyMemberEntity(
                    id = "mem_$uid",
                    familyId = familyId,
                    userId = uid,
                    name = displayName.ifBlank { "পরিবার প্রধান" },
                    role = "OWNER",
                    joinedAtMs = now,
                    deleted = false,
                    updatedAtMs = now,
                    syncStatus = defaultSync
                )
            )
        }
    }

    fun clearStatusMessage() { _statusMessage.value = null }
    fun clearFamilyError() { _familySetupError.value = null }
    fun unlockPin() { _pinUnlocked.value = true }
    fun verifyPin(pin: String): Boolean {
        val ok = prefsStore.verifyPin(pin, prefs.value.pinHash)
        if (ok) _pinUnlocked.value = true
        return ok
    }

    fun createFamily(name: String) {
        viewModelScope.launch {
            _familySetupBusy.value = true
            _familySetupError.value = null
            val res = firestoreRepo.createFamily(name.ifBlank { "আমাদের পরিবার" }, prefs.value.currency)
            res.onSuccess { family ->
                val famId = family.id
                _memberUids.value = listOf(uid)
                prefsStore.setActiveFamily(famId, family.name, family.inviteCode)
                firestoreRepo.saveUserProfile(
                    displayName = displayName.ifBlank { "Owner" },
                    email = email,
                    familyId = famId,
                    language = prefs.value.language,
                    bengaliNumerals = prefs.value.bengaliNumerals,
                    currency = prefs.value.currency
                )
                // Seed default accounts with 0 balance (no fake money totals)
                val now = System.currentTimeMillis()
                val defaultAccounts = listOf(
                    AccountEntity("acc_cash_$famId", famId, "নগদ টাকা / Cash", "CASH", 0L, false, now, SyncStatus.PENDING_UPSERT),
                    AccountEntity("acc_bkash_$famId", famId, "বিকাশ / bKash", "BKASH", 0L, false, now, SyncStatus.PENDING_UPSERT),
                    AccountEntity("acc_nagad_$famId", famId, "নগদ / Nagad", "NAGAD", 0L, false, now, SyncStatus.PENDING_UPSERT),
                    AccountEntity("acc_rocket_$famId", famId, "রকেট / Rocket", "ROCKET", 0L, false, now, SyncStatus.PENDING_UPSERT),
                    AccountEntity("acc_bank_$famId", famId, "ব্যাংক হিসাব / Bank", "BANK", 0L, false, now, SyncStatus.PENDING_UPSERT)
                )
                db.accountDao().upsertAll(defaultAccounts)
                val ownerMember = FamilyMemberEntity(
                    id = "mem_$uid",
                    familyId = famId,
                    userId = uid,
                    name = displayName.ifBlank { "পরিবার প্রধান" },
                    role = "OWNER",
                    joinedAtMs = now,
                    deleted = false,
                    updatedAtMs = now,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
                db.familyMemberDao().upsert(ownerMember)
                firestoreRepo.createInvitation(famId, family.name, family.inviteCode, "MEMBER")
                startRealtimeListener(famId)
                syncFamily(famId)
                _statusMessage.value = if (prefs.value.language == "bn") "পরিবার সফলভাবে তৈরি হয়েছে!" else "Family created!"
            }.onFailure { err ->
                _familySetupError.value = err.localizedMessage ?: "Failed to create family"
            }
            _familySetupBusy.value = false
        }
    }

    fun joinFamilyByCode(code: String) {
        viewModelScope.launch {
            _familySetupBusy.value = true
            _familySetupError.value = null
            val res = firestoreRepo.acceptInvitation(code, displayName)
            res.onSuccess { family ->
                prefsStore.setActiveFamily(family.id, family.name, family.inviteCode)
                _memberUids.value = family.memberUids.ifEmpty { listOf(uid) }
                firestoreRepo.saveUserProfile(
                    displayName = displayName.ifBlank { "Member" },
                    email = email,
                    familyId = family.id,
                    language = prefs.value.language,
                    bengaliNumerals = prefs.value.bengaliNumerals,
                    currency = prefs.value.currency
                )
                startRealtimeListener(family.id)
                syncFamily(family.id)
                _statusMessage.value = if (prefs.value.language == "bn") "পরিবারে যুক্ত হয়েছেন!" else "Joined family!"
            }.onFailure { err ->
                _familySetupError.value = err.localizedMessage ?: "Invalid invite code"
            }
            _familySetupBusy.value = false
        }
    }

    fun createInviteForRole(role: String): String {
        if (!canUseCloud) {
            _statusMessage.value = if (prefs.value.language == "bn") "আমন্ত্রণ কোড তৈরি করতে Google দিয়ে সাইন-ইন করুন" else "Sign in with Google to create invite codes"
            return ""
        }
        val fid = prefs.value.activeFamilyId
        val fName = prefs.value.activeFamilyName
        val newCode = "FF${UUID.randomUUID().toString().replace("-", "").uppercase().take(6)}"
        if (fid.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepo.createInvitation(fid, fName, newCode, role)
                    .onSuccess {
                        _statusMessage.value = if (prefs.value.language == "bn") "আমন্ত্রণ কোড তৈরি হয়েছে: $newCode" else "Invite created: $newCode"
                    }
                    .onFailure {
                        _statusMessage.value = it.localizedMessage
                    }
            }
        }
        return newCode
    }

    private fun startRealtimeListener(familyId: String) {
        txListenerJob?.cancel()
        if (!canSyncFamily(familyId)) return
        txListenerJob = viewModelScope.launch {
            firestoreRepo.observeTransactions(familyId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w("Sync", "Realtime listener warning: ${fsErr?.message ?: error.message}")
                    _syncState.value = SyncUiState.OFFLINE
                }
                .collect { remoteList ->
                    val locals = db.transactionDao().getAllSnapshot(familyId).associateBy { it.id }
                    val merged = remoteList.mapNotNull { fs ->
                        if (fs.id.isBlank()) return@mapNotNull null
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dateMs
                        val local = locals[fs.id]
                        // Conflict resolution: keep local if pending and newer
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs > remoteUpdated) {
                            return@mapNotNull null
                        }
                        TransactionEntity(
                            id = fs.id,
                            familyId = fs.familyId,
                            userId = fs.userId,
                            type = fs.type,
                            title = fs.title,
                            amountPoisha = fs.amountPoisha,
                            categoryId = fs.categoryId,
                            subcategory = fs.subcategory,
                            accountId = fs.accountId,
                            toAccountId = fs.toAccountId,
                            memberName = fs.memberName,
                            paymentMethod = fs.paymentMethod,
                            dateMs = fs.dateMs,
                            description = fs.description,
                            itemsSummary = fs.itemsSummary,
                            recurring = fs.recurring,
                            deleted = fs.deleted,
                            createdBy = fs.createdBy,
                            updatedAtMs = remoteUpdated,
                            syncStatus = SyncStatus.SYNCED
                        )
                    }
                    if (merged.isNotEmpty()) db.transactionDao().upsertAll(merged)
                }
        }
    }

    fun syncNow() {
        val fid = prefs.value.activeFamilyId
        if (!canSyncFamily(fid)) {
            _statusMessage.value = if (prefs.value.language == "bn") {
                "ক্লাউড সিঙ্কের জন্য আগে Google দিয়ে সাইন-ইন করুন"
            } else {
                "Sign in with Google first to sync to cloud"
            }
            _syncState.value = SyncUiState.OFFLINE
            return
        }
        syncFamily(fid, userInitiated = true)
    }

    private fun syncFamily(fid: String, userInitiated: Boolean = false, notifyIfUploaded: Boolean = false) {
        if (!canSyncFamily(fid)) {
            _syncState.value = SyncUiState.OFFLINE
            _pendingSyncCount.value = 0
            return
        }
        if (!networkMonitor.checkOnlineNow()) {
            _syncState.value = SyncUiState.OFFLINE
            if (userInitiated) {
                _statusMessage.value = if (prefs.value.language == "bn") {
                    "ইন্টারনেট সংযোগ নেই। অনলাইনে এলে অটো-সিঙ্ক হবে।"
                } else {
                    "Offline. Will auto-sync when back online."
                }
            }
            viewModelScope.launch { runCatching { refreshPendingSyncCount(fid) } }
            return
        }
        if (syncMutex.isLocked) {
            pendingResyncRequested = true
            return
        }
        viewModelScope.launch {
            syncMutex.withLock {
                do {
                    pendingResyncRequested = false
                    performSyncPass(fid, userInitiated, notifyIfUploaded)
                } while (pendingResyncRequested && canSyncFamily(fid) && networkMonitor.checkOnlineNow())
            }
        }
    }

    private suspend fun performSyncPass(fid: String, userInitiated: Boolean, notifyIfUploaded: Boolean) {
            _syncState.value = SyncUiState.SYNCING
            var uploadedCount = 0
            var failedUploads = 0
            var firstUploadError: String? = null
            try {
                val famRes = firestoreRepo.getFamily(fid)
                val famErr = famRes.exceptionOrNull()
                if (famErr != null) {
                    val isPerm = (famErr as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    refreshPendingSyncCount(fid)
                    _syncState.value = if (isPerm) SyncUiState.ERROR else SyncUiState.OFFLINE
                    if (userInitiated) {
                        _statusMessage.value = if (prefs.value.language == "bn") {
                            if (isPerm) "এই পরিবারের ক্লাউড অ্যাক্সেস নেই। পুনরায় সাইন-ইন করে চেষ্টা করুন।"
                            else "ইন্টারনেট সংযোগ নেই। পরে আবার সিঙ্ক করুন।"
                        } else {
                            if (isPerm) "No cloud permission for this family. Please sign in again."
                            else "Offline. Please retry sync later."
                        }
                    }
                    return
                }
                val fam = famRes.getOrNull()
                if (fam == null) {
                    refreshPendingSyncCount(fid)
                    _syncState.value = SyncUiState.ERROR
                    if (userInitiated) {
                        _statusMessage.value = if (prefs.value.language == "bn") {
                            "ক্লাউডে এই পরিবারটি পাওয়া যায়নি। সেটিংস থেকে সাইন-আউট করে আবার লগইন করুন।"
                        } else {
                            "Family not found in cloud. Sign out and sign in again."
                        }
                    }
                    return
                }
                if (fam.memberUids.isNotEmpty()) {
                    _memberUids.value = fam.memberUids
                }
                val uids = _memberUids.value

                // Sync user profile preferences alongside family data
                val p = prefs.value
                firestoreRepo.saveUserProfile(
                    displayName = displayName.ifBlank { "Member" },
                    email = email,
                    familyId = fid,
                    language = p.language,
                    bengaliNumerals = p.bengaliNumerals,
                    currency = p.currency
                )

                fun recordFailure(err: Throwable) {
                    failedUploads++
                    if (firstUploadError == null) {
                        firstUploadError = (err as? FirebaseFirestoreException)?.code?.name ?: err.localizedMessage
                    }
                }

                // Push pending records from Room -> Firestore
                db.familyMemberDao().getPendingSync(fid).forEach { m ->
                    firestoreRepo.upsertMember(m, uids)
                        .onSuccess { db.familyMemberDao().upsert(m.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.accountDao().getPendingSync(fid).forEach { a ->
                    firestoreRepo.upsertAccount(a, uids)
                        .onSuccess { db.accountDao().upsert(a.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.transactionDao().getPendingSync(fid).forEach { t ->
                    firestoreRepo.upsertTransaction(t, uids)
                        .onSuccess { db.transactionDao().upsert(t.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.groceryDao().getPendingSessions(fid).forEach { g ->
                    firestoreRepo.upsertGrocerySession(g, uids)
                        .onSuccess { db.groceryDao().upsertSession(g.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.groceryDao().getPendingPrices(fid).forEach { pr ->
                    firestoreRepo.upsertPriceHistory(pr, uids)
                        .onSuccess { db.groceryDao().upsertPrice(pr.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.budgetDao().getPendingSync(fid).forEach { b ->
                    firestoreRepo.upsertBudget(b, uids)
                        .onSuccess { db.budgetDao().upsert(b.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.savingsDao().getPendingGoals(fid).forEach { g ->
                    firestoreRepo.upsertSavingsGoal(g, uids)
                        .onSuccess { db.savingsDao().upsertGoal(g.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.debtDao().getPendingDebts(fid).forEach { d ->
                    firestoreRepo.upsertDebt(d, uids)
                        .onSuccess { db.debtDao().upsertDebt(d.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }
                db.billDao().getPendingBills(fid).forEach { b ->
                    firestoreRepo.upsertBill(b, uids)
                        .onSuccess { db.billDao().upsertBill(b.copy(syncStatus = SyncStatus.SYNCED)); uploadedCount++ }
                        .onFailure { recordFailure(it) }
                }

                // Pull snapshot from Firestore -> Room WITHOUT overwriting newer/unsynced local edits
                val pullRes = firestoreRepo.pullAllSubcollections(fid)
                pullRes.onSuccess { snap ->
                    // Clean up orphaned cloud priceHistory entries belonging to soft-deleted transactions
                    val allLocalTxs = db.transactionDao().getAllSnapshot(fid)
                    val deletedLocalExpenses = allLocalTxs.filter { it.deleted && it.type == TxType.EXPENSE }
                    val remoteOrphanPrices = if (deletedLocalExpenses.isEmpty()) emptyList() else {
                        snap.priceHistory.filter { fsPr ->
                            val entity = PriceHistoryEntity(
                                id = fsPr.id, familyId = fsPr.familyId, productName = fsPr.productName,
                                category = fsPr.category, unit = fsPr.unit, unitPricePoisha = fsPr.unitPricePoisha,
                                quantity = fsPr.quantity, shopName = fsPr.shopName, dateMs = fsPr.dateMs,
                                updatedAtMs = fsPr.updatedAt?.toDate()?.time ?: fsPr.dateMs, syncStatus = SyncStatus.SYNCED
                            )
                            deletedLocalExpenses.any { dTx -> FinanceCalculator.priceMatchesTransaction(entity, dTx) } &&
                                allLocalTxs.none { aTx -> !aTx.deleted && aTx.type == TxType.EXPENSE && FinanceCalculator.priceMatchesTransaction(entity, aTx) }
                        }
                    }
                    val orphanIds = remoteOrphanPrices.map { it.id }.toSet()
                    remoteOrphanPrices.forEach { orphan ->
                        runCatching { firestoreRepo.deletePriceHistory(fid, orphan.id) }
                        runCatching { db.groceryDao().deletePriceById(orphan.id) }
                    }
                    val localMembers = db.familyMemberDao().getAllSnapshot(fid).associateBy { it.id }
                    val mergedMembers = snap.members.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.joinedAtMs
                        val local = localMembers[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        FamilyMemberEntity(fs.id, fs.familyId, fs.userId, fs.name, fs.role, fs.joinedAtMs, fs.deleted, remoteUpdated, SyncStatus.SYNCED)
                    }
                    if (mergedMembers.isNotEmpty()) db.familyMemberDao().upsertAll(mergedMembers)

                    val localAccounts = db.accountDao().getAllSnapshot(fid).associateBy { it.id }
                    val mergedAccounts = snap.accounts.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: 0L
                        val local = localAccounts[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        AccountEntity(fs.id, fs.familyId, fs.name, fs.accountType, fs.openingBalancePoisha, fs.deleted, remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis(), SyncStatus.SYNCED)
                    }
                    if (mergedAccounts.isNotEmpty()) db.accountDao().upsertAll(mergedAccounts)

                    val localTxs = db.transactionDao().getAllSnapshot(fid).associateBy { it.id }
                    val mergedTxs = snap.transactions.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dateMs
                        val local = localTxs[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        TransactionEntity(
                            id = fs.id, familyId = fs.familyId, userId = fs.userId, type = fs.type,
                            title = fs.title, amountPoisha = fs.amountPoisha, categoryId = fs.categoryId,
                            subcategory = fs.subcategory, accountId = fs.accountId, toAccountId = fs.toAccountId,
                            memberName = fs.memberName, paymentMethod = fs.paymentMethod, dateMs = fs.dateMs,
                            description = fs.description, itemsSummary = fs.itemsSummary,
                            receiptUri = local?.receiptUri.orEmpty(),
                            recurring = fs.recurring, deleted = fs.deleted, createdBy = fs.createdBy,
                            updatedAtMs = remoteUpdated, syncStatus = SyncStatus.SYNCED
                        )
                    }
                    if (mergedTxs.isNotEmpty()) db.transactionDao().upsertAll(mergedTxs)

                    val localGrocs = db.groceryDao().getAllSessionsSnapshot(fid).associateBy { it.id }
                    val mergedGrocs = snap.grocerySessions.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dateMs
                        val local = localGrocs[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        GrocerySessionEntity(fs.id, fs.familyId, fs.title, fs.shopName, fs.purchasedBy, fs.accountId, fs.dateMs, fs.totalPoisha, fs.itemCount, fs.itemsJson, fs.notes, fs.deleted, remoteUpdated, SyncStatus.SYNCED)
                    }
                    if (mergedGrocs.isNotEmpty()) db.groceryDao().upsertSessions(mergedGrocs)

                    val localPrices = db.groceryDao().getAllPricesSnapshot(fid).associateBy { it.id }
                    val mergedPrices = snap.priceHistory.mapNotNull { fs ->
                        if (fs.id in orphanIds) return@mapNotNull null
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dateMs
                        val local = localPrices[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        PriceHistoryEntity(fs.id, fs.familyId, fs.productName, fs.category, fs.unit, fs.unitPricePoisha, fs.quantity, fs.shopName, fs.dateMs, remoteUpdated, SyncStatus.SYNCED)
                    }
                    if (mergedPrices.isNotEmpty()) db.groceryDao().upsertPrices(mergedPrices)

                    val localBudgets = db.budgetDao().getAllSnapshot(fid).associateBy { it.id }
                    val mergedBudgets = snap.budgets.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: 0L
                        val local = localBudgets[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        BudgetEntity(fs.id, fs.familyId, fs.categoryId, fs.monthKey, fs.limitPoisha, fs.deleted, remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis(), SyncStatus.SYNCED)
                    }
                    if (mergedBudgets.isNotEmpty()) db.budgetDao().upsertAll(mergedBudgets)

                    val localGoals = db.savingsDao().getAllGoalsSnapshot(fid).associateBy { it.id }
                    val mergedGoals = snap.savingsGoals.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: 0L
                        val local = localGoals[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        SavingsGoalEntity(fs.id, fs.familyId, fs.name, fs.targetPoisha, fs.currentPoisha, fs.targetDateMs, fs.notes, fs.deleted, remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis(), SyncStatus.SYNCED)
                    }
                    if (mergedGoals.isNotEmpty()) db.savingsDao().upsertGoals(mergedGoals)

                    val localDebts = db.debtDao().getAllDebtsSnapshot(fid).associateBy { it.id }
                    val mergedDebts = snap.debts.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dateMs
                        val local = localDebts[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        DebtEntity(fs.id, fs.familyId, fs.direction, fs.personName, fs.principalPoisha, fs.paidPrincipalPoisha, fs.paidInterestPoisha, fs.dateMs, fs.dueDateMs, fs.notes, fs.deleted, remoteUpdated, SyncStatus.SYNCED)
                    }
                    if (mergedDebts.isNotEmpty()) db.debtDao().upsertDebts(mergedDebts)

                    val localBills = db.billDao().getAllBillsSnapshot(fid).associateBy { it.id }
                    val mergedBills = snap.bills.mapNotNull { fs ->
                        val remoteUpdated = fs.updatedAt?.toDate()?.time ?: fs.dueDateMs
                        val local = localBills[fs.id]
                        if (local != null && local.syncStatus != SyncStatus.SYNCED && local.updatedAtMs >= remoteUpdated) return@mapNotNull null
                        BillEntity(fs.id, fs.familyId, fs.title, fs.category, fs.amountPoisha, fs.dueDateMs, fs.schedule, fs.paid, fs.lastPaidMs, fs.accountId, fs.notes, fs.deleted, remoteUpdated, SyncStatus.SYNCED)
                    }
                    if (mergedBills.isNotEmpty()) db.billDao().upsertBills(mergedBills)

                    refreshPendingSyncCount(fid)
                    if (failedUploads == 0) {
                        prefsStore.setLastSyncMs(System.currentTimeMillis())
                        _syncState.value = SyncUiState.SYNCED
                        if (userInitiated) {
                            _statusMessage.value = if (prefs.value.language == "bn") {
                                "সব ডেটা সফলভাবে Google ক্লাউডে ব্যাকআপ হয়েছে!"
                            } else {
                                "All data backed up to Google Cloud!"
                            }
                        } else if (notifyIfUploaded && uploadedCount > 0) {
                            val countStr = FinanceFormat.toLocalizedDigits(uploadedCount.toString(), prefs.value.bengaliNumerals)
                            _statusMessage.value = if (prefs.value.language == "bn") {
                                "অনলাইনে এসে অটো-সিঙ্ক সম্পন্ন ($countStr টি রেকর্ড)!"
                            } else {
                                "Auto-synced $uploadedCount pending change(s) to Google Cloud!"
                            }
                        }
                    } else {
                        _syncState.value = SyncUiState.ERROR
                        if (userInitiated) {
                            val errHint = firstUploadError?.let { " ($it)" }.orEmpty()
                            _statusMessage.value = if (prefs.value.language == "bn") {
                                "$failedUploads টি রেকর্ড এখনো সিঙ্ক হয়নি$errHint। আবার চেষ্টা করুন।"
                            } else {
                                "$failedUploads item(s) could not sync$errHint. Please retry."
                            }
                        }
                    }
                }.onFailure {
                    refreshPendingSyncCount(fid)
                    _syncState.value = SyncUiState.OFFLINE
                    if (userInitiated) {
                        _statusMessage.value = if (prefs.value.language == "bn") {
                            "ক্লাউড সিঙ্ক করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                        } else {
                            "Cloud sync failed. Check your connection."
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Sync", "Sync failed", e)
                refreshPendingSyncCount(fid)
                _syncState.value = SyncUiState.ERROR
                if (userInitiated) {
                    _statusMessage.value = if (prefs.value.language == "bn") {
                        "সিঙ্ক ত্রুটি: ${e.localizedMessage ?: "আবার চেষ্টা করুন"}"
                    } else {
                        "Sync error: ${e.localizedMessage ?: "Please retry"}"
                    }
                }
            }
    }

    private suspend fun ensureActiveFamilyId(): String {
        val current = prefs.value.activeFamilyId.ifBlank {
            runCatching { prefsStore.prefsFlow.first().activeFamilyId }.getOrDefault("")
        }
        if (current.isNotBlank()) {
            seedLocalDefaultsIfEmpty(current)
            return current
        }
        if (isGuestMode || Firebase.auth.currentUser == null) {
            val localFid = "fam_local"
            prefsStore.setActiveFamily(localFid, "আমার পরিবার", "LOCAL")
            seedLocalDefaultsIfEmpty(localFid)
            return localFid
        }
        _statusMessage.value = if (prefs.value.language == "bn") "প্রথমে একটি পরিবার তৈরি বা সিলেক্ট করুন" else "Please create or select a family first"
        return ""
    }

    // --- Transactions CRUD ---
    fun saveTransaction(
        existingId: String? = null,
        type: String,
        title: String,
        amountPoisha: Long,
        categoryId: String,
        subcategory: String = "",
        accountId: String,
        toAccountId: String = "",
        memberName: String = "",
        paymentMethod: String = "CASH",
        dateMs: Long = System.currentTimeMillis(),
        description: String = "",
        itemsSummary: String = "",
        receiptUri: String = "",
        recurring: Boolean = false,
        priceProductName: String? = null,
        priceUnit: String = "Other",
        priceQuantity: Double = 1.0
    ) {
        if (amountPoisha <= 0L) {
            _statusMessage.value = if (prefs.value.language == "bn") "সঠিক পরিমাণ লিখুন (০ এর বেশি)" else "Enter a valid amount greater than 0"
            return
        }
        viewModelScope.launch {
            try {
                val fid = ensureActiveFamilyId()
                if (fid.isBlank()) return@launch
                val fallbackAcc = accountId.ifBlank {
                    db.accountDao().getAllSnapshot(fid).firstOrNull { !it.deleted }?.id ?: "acc_cash_$fid"
                }
                val id = existingId ?: "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val onlineNow = shouldSyncNow(fid)
                val entity = TransactionEntity(
                    id = id,
                    familyId = fid,
                    userId = uid,
                    type = type,
                    title = title.trim().ifBlank { FinanceCategories.findById(categoryId).label(prefs.value.language == "bn") },
                    amountPoisha = amountPoisha,
                    categoryId = categoryId,
                    subcategory = subcategory.trim(),
                    accountId = fallbackAcc,
                    toAccountId = toAccountId,
                    memberName = memberName.ifBlank { displayName.ifBlank { "সদস্য" } },
                    paymentMethod = paymentMethod,
                    dateMs = dateMs,
                    description = description.trim(),
                    itemsSummary = itemsSummary.trim(),
                    receiptUri = receiptUri,
                    recurring = recurring,
                    deleted = false,
                    createdBy = uid,
                    updatedAtMs = System.currentTimeMillis(),
                    syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
                )
                db.transactionDao().upsert(entity)
                // Keep Product Price History (পণ্যভিত্তিক সর্বশেষ দর) strictly synced with expense add/edit
                val isGroceryEncoded = entity.itemsSummary.trim().startsWith("[")
                val txPriceId = "pr_tx_${entity.id}"
                if (type == TxType.EXPENSE && entity.title.isNotBlank() && !isGroceryEncoded) {
                    val safeQty = priceQuantity.coerceAtLeast(0.01)
                    val unitPrice = if (!priceProductName.isNullOrBlank() && safeQty > 0.0) {
                        Math.round(entity.amountPoisha / safeQty)
                    } else {
                        entity.amountPoisha
                    }
                    val priceEntry = PriceHistoryEntity(
                        id = txPriceId,
                        familyId = fid,
                        productName = priceProductName?.trim()?.ifBlank { entity.title.trim() } ?: entity.title.trim(),
                        category = entity.categoryId,
                        unit = priceUnit.ifBlank { "Other" },
                        unitPricePoisha = unitPrice,
                        quantity = safeQty,
                        shopName = entity.description.trim().take(120),
                        dateMs = entity.dateMs,
                        updatedAtMs = entity.updatedAtMs,
                        syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
                    )
                    db.groceryDao().upsertPrice(priceEntry)
                    if (onlineNow) {
                        runCatching {
                            firestoreRepo.upsertPriceHistory(priceEntry, _memberUids.value).onSuccess {
                                db.groceryDao().upsertPrice(priceEntry.copy(syncStatus = SyncStatus.SYNCED))
                            }
                        }.onFailure { Log.w("Sync", "Tx price history sync failed: ${it.message}") }
                    }
                } else if (existingId != null && type != TxType.EXPENSE) {
                    db.groceryDao().deletePriceById(txPriceId)
                    if (onlineNow) {
                        runCatching { firestoreRepo.deletePriceHistory(fid, txPriceId) }
                    }
                }
                if (type == TxType.EXPENSE && prefs.value.budgetAlertsEnabled) {
                    runCatching { checkBudgetAlerts(fid, categoryId) }
                        .onFailure { Log.w("BudgetAlert", "Alert check failed: ${it.message}") }
                }
                if (onlineNow) {
                    runCatching {
                        firestoreRepo.upsertTransaction(entity, _memberUids.value).onSuccess {
                            db.transactionDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
                        }
                    }.onFailure { Log.w("Sync", "Transaction sync failed: ${it.message}") }
                } else if (canSyncFamily(fid)) {
                    _syncState.value = SyncUiState.OFFLINE
                }
                refreshPendingSyncCount(fid)
                _statusMessage.value = if (prefs.value.language == "bn") {
                    when {
                        canSyncFamily(fid) && !onlineNow -> if (existingId != null) "আপডেট হয়েছে (অনলাইনে এলে ব্যাকআপ হবে)" else "সংরক্ষিত হয়েছে (অনলাইনে এলে ব্যাকআপ হবে)"
                        existingId != null -> "লেনদেন আপডেট হয়েছে"
                        else -> "লেনদেন সংরক্ষিত হয়েছে"
                    }
                } else {
                    when {
                        canSyncFamily(fid) && !onlineNow -> if (existingId != null) "Updated (will sync when online)" else "Saved (will sync when online)"
                        existingId != null -> "Transaction updated"
                        else -> "Transaction saved"
                    }
                }
            } catch (e: Exception) {
                Log.e("SaveTx", "Failed to save transaction", e)
                _statusMessage.value = if (prefs.value.language == "bn") "সংরক্ষণ করা যায়নি: ${e.localizedMessage}" else "Save failed: ${e.localizedMessage}"
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            runCatching {
                val updated = tx.copy(
                    deleted = true,
                    updatedAtMs = System.currentTimeMillis(),
                    syncStatus = if (canSyncFamily(tx.familyId)) SyncStatus.PENDING_DELETE else SyncStatus.SYNCED
                )
                db.transactionDao().upsert(updated)
                val onlineNow = shouldSyncNow(tx.familyId)
                if (tx.type == TxType.EXPENSE) {
                    val existingPrices = db.groceryDao().getAllPricesSnapshot(tx.familyId)
                    val matchingPrices = existingPrices.filter { FinanceCalculator.priceMatchesTransaction(it, tx) }
                    matchingPrices.forEach { price ->
                        db.groceryDao().deletePriceById(price.id)
                        if (onlineNow) {
                            runCatching { firestoreRepo.deletePriceHistory(tx.familyId, price.id) }
                        }
                    }
                }
                if (onlineNow) {
                    runCatching {
                        firestoreRepo.upsertTransaction(updated, _memberUids.value).onSuccess {
                            db.transactionDao().upsert(updated.copy(syncStatus = SyncStatus.SYNCED))
                        }
                    }
                } else if (canSyncFamily(tx.familyId)) {
                    _syncState.value = SyncUiState.OFFLINE
                }
                refreshPendingSyncCount(tx.familyId)
                _statusMessage.value = if (prefs.value.language == "bn") {
                    if (canSyncFamily(tx.familyId) && !onlineNow) "মুছে ফেলা হয়েছে (অনলাইনে এলে ব্যাকআপ হবে)" else "লেনদেন মুছে ফেলা হয়েছে"
                } else {
                    if (canSyncFamily(tx.familyId) && !onlineNow) "Deleted (will sync when online)" else "Transaction deleted"
                }
            }.onFailure { e ->
                _statusMessage.value = if (prefs.value.language == "bn") "মুছে ফেলা যায়নি: ${e.localizedMessage}" else "Delete failed: ${e.localizedMessage}"
            }
        }
    }

    private suspend fun checkBudgetAlerts(familyId: String, categoryId: String) {
        val mKey = FinanceFormat.monthKey()
        val allTx = db.transactionDao().getAllSnapshot(familyId)
        val statuses = FinanceCalculator.computeBudgetStatuses(budgets.value, allTx, mKey)
        val isBn = prefs.value.language == "bn"
        statuses.filter { it.budget.categoryId == "overall" || it.budget.categoryId == categoryId }.forEach { status ->
            val pct = (status.ratio * 100).toInt()
            val threshold = when {
                pct >= 100 -> 100
                pct >= 90 -> 90
                pct >= 75 -> 75
                else -> 0
            }
            if (threshold > 0) {
                val catLabel = if (status.budget.categoryId == "overall") (if (isBn) "মাসিক মোট বাজেট" else "Overall Monthly Budget")
                else FinanceCategories.findById(status.budget.categoryId).label(isBn)
                val title = if (isBn) "বাজেট সতর্কতা ($threshold%)" else "Budget Warning ($threshold%)"
                val msg = if (isBn) "$catLabel এর ${FinanceFormat.toLocalizedDigits(pct.toString(), prefs.value.bengaliNumerals)}% খরচ হয়ে গেছে!"
                else "$catLabel has reached $pct% of your budget!"
                db.notificationDao().insert(
                    AppNotificationEntity("notif_b_${status.budget.id}_$threshold", familyId, title, msg, "BUDGET_WARNING", System.currentTimeMillis())
                )
                NotificationHelper.sendNotification(appContext, (status.budget.id + threshold).hashCode(), title, msg)
            }
        }
    }

    // --- Accounts ---
    fun saveAccount(existingId: String? = null, name: String, type: String, openingBalancePoisha: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val entity = AccountEntity(
                id = existingId ?: "acc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                name = name.trim(),
                accountType = type,
                openingBalancePoisha = openingBalancePoisha.coerceAtLeast(0L),
                deleted = false,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.accountDao().upsert(entity)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertAccount(entity, _memberUids.value).onSuccess {
                        db.accountDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "অ্যাকাউন্ট সংরক্ষিত হয়েছে" else "Account saved"
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            val updated = account.copy(
                deleted = true,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(account.familyId)) SyncStatus.PENDING_DELETE else SyncStatus.SYNCED
            )
            db.accountDao().upsert(updated)
            if (shouldSyncNow(account.familyId)) {
                runCatching {
                    firestoreRepo.upsertAccount(updated, _memberUids.value).onSuccess {
                        db.accountDao().upsert(updated.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(account.familyId)
            _statusMessage.value = if (prefs.value.language == "bn") "অ্যাকাউন্ট মুছে ফেলা হয়েছে" else "Account deleted"
        }
    }

    // --- Family Members ---
    fun addOrUpdateMember(existingId: String? = null, name: String, role: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val entity = FamilyMemberEntity(
                id = existingId ?: "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                userId = existingId?.removePrefix("mem_") ?: "local_${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                role = role,
                joinedAtMs = System.currentTimeMillis(),
                deleted = false,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.familyMemberDao().upsert(entity)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertMember(entity, _memberUids.value).onSuccess {
                        db.familyMemberDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "সদস্য আপডেট হয়েছে" else "Member updated"
        }
    }

    fun removeMember(member: FamilyMemberEntity) {
        if (member.role == "OWNER") return
        viewModelScope.launch {
            val updated = member.copy(
                deleted = true,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(member.familyId)) SyncStatus.PENDING_DELETE else SyncStatus.SYNCED
            )
            db.familyMemberDao().upsert(updated)
            if (shouldSyncNow(member.familyId)) {
                runCatching {
                    firestoreRepo.upsertMember(updated, _memberUids.value).onSuccess {
                        db.familyMemberDao().upsert(updated.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(member.familyId)
            _statusMessage.value = if (prefs.value.language == "bn") "সদস্য মুছে ফেলা হয়েছে" else "Member removed"
        }
    }

    // --- Smart Grocery ---
    fun saveGrocerySession(
        title: String,
        shopName: String,
        purchasedBy: String,
        accountId: String,
        dateMs: Long,
        notes: String,
        items: List<GroceryDraftItem>,
        alsoRecordExpense: Boolean
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(fid).firstOrNull { !it.deleted }?.id ?: "acc_cash_$fid"
            }
            val now = System.currentTimeMillis()
            val totalPoisha = items.sumOf { it.totalPoisha }
            val isBn = prefs.value.language == "bn"
            val sessionDateMs = items.firstOrNull()?.dateMs?.takeIf { it > 0L } ?: dateMs
            val sessionAccId = items.firstOrNull()?.accountId?.ifBlank { resolvedAcc } ?: resolvedAcc
            val arr = JSONArray()
            items.forEach { i ->
                val itemDate = if (i.dateMs > 0L) i.dateMs else dateMs
                val itemAcc = i.accountId.ifBlank { resolvedAcc }
                val itemCat = i.category.ifBlank { "grocery" }
                arr.put(JSONObject().apply {
                    put("name", i.name.trim())
                    put("category", itemCat)
                    put("quantity", i.quantity)
                    put("unit", i.unit)
                    put("unitPricePoisha", i.unitPricePoisha)
                    put("totalPoisha", i.totalPoisha)
                    put("dateMs", itemDate)
                    put("accountId", itemAcc)
                    put("recordAsExpense", i.recordAsExpense)
                    put("shopName", i.shopName.ifBlank { shopName })
                    put("notes", i.notes)
                })
            }
            val session = GrocerySessionEntity(
                id = "groc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                title = title.trim().ifBlank {
                    items.joinToString(", ") { it.name.trim() }.take(80)
                        .ifBlank { if (isBn) "বাজার লিস্ট" else "Grocery List" }
                },
                shopName = shopName.trim(),
                purchasedBy = purchasedBy.ifBlank { displayName.ifBlank { "সদস্য" } },
                accountId = sessionAccId,
                dateMs = sessionDateMs,
                totalPoisha = totalPoisha,
                itemCount = items.size,
                itemsJson = arr.toString(),
                notes = notes.trim(),
                deleted = false,
                updatedAtMs = now,
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.groceryDao().upsertSession(session)
            val onlineNow = shouldSyncNow(fid)
            if (onlineNow) {
                runCatching {
                    firestoreRepo.upsertGrocerySession(session, _memberUids.value).onSuccess {
                        db.groceryDao().upsertSession(session.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            } else if (canSyncFamily(fid)) {
                _syncState.value = SyncUiState.OFFLINE
            }

            // Group expense items first so every expense-linked PriceHistoryEntity carries a deterministic txId prefix
            val expenseItems = items.filter { alsoRecordExpense && it.recordAsExpense && it.totalPoisha > 0L }
            val priceOnlyItems = items.filterNot { alsoRecordExpense && it.recordAsExpense && it.totalPoisha > 0L }

            // Record price-only products (not recorded as an expense)
            priceOnlyItems.forEach { item ->
                val itemDate = if (item.dateMs > 0L) item.dateMs else dateMs
                val itemCat = item.category.ifBlank { "grocery" }
                val priceEntry = PriceHistoryEntity(
                    id = "pr_only_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    familyId = fid,
                    productName = item.name.trim(),
                    category = itemCat,
                    unit = item.unit,
                    unitPricePoisha = item.unitPricePoisha,
                    quantity = item.quantity,
                    shopName = item.shopName.ifBlank { shopName },
                    dateMs = itemDate,
                    updatedAtMs = now,
                    syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
                )
                db.groceryDao().upsertPrice(priceEntry)
                if (onlineNow) {
                    runCatching {
                        firestoreRepo.upsertPriceHistory(priceEntry, _memberUids.value).onSuccess {
                            db.groceryDao().upsertPrice(priceEntry.copy(syncStatus = SyncStatus.SYNCED))
                        }
                    }
                }
            }

            if (expenseItems.isNotEmpty()) {
                val grouped = expenseItems.groupBy { item ->
                    val itemDate = if (item.dateMs > 0L) item.dateMs else dateMs
                    val itemAcc = item.accountId.ifBlank { resolvedAcc }
                    val itemCat = item.category.ifBlank { "grocery" }
                    Triple(FinanceFormat.dayKey(itemDate), itemAcc, itemCat)
                }
                val multiGroup = grouped.size > 1
                var savedTxCount = 0
                grouped.values.forEach { groupItems ->
                    val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    val first = groupItems.first()
                    val groupDate = if (first.dateMs > 0L) first.dateMs else dateMs
                    val groupAcc = first.accountId.ifBlank { resolvedAcc }
                    val groupCat = first.category.ifBlank { "grocery" }
                    val groupTotal = groupItems.sumOf { it.totalPoisha }
                    val cleanTitle = title.trim()
                    val txTitle = when {
                        !multiGroup && cleanTitle.isNotBlank() -> cleanTitle
                        multiGroup && cleanTitle.isNotBlank() -> "$cleanTitle • ${FinanceCategories.findById(groupCat).label(isBn)}"
                        else -> groupItems.joinToString(", ") { it.name.trim() }.take(80)
                    }
                    val lineDetails = groupItems.map { g ->
                        GroceryLineDetail(
                            name = g.name.trim(),
                            categoryId = g.category.ifBlank { "grocery" },
                            quantity = g.quantity,
                            unit = g.unit,
                            unitPricePoisha = g.unitPricePoisha,
                            totalPoisha = g.totalPoisha,
                            dateMs = if (g.dateMs > 0L) g.dateMs else dateMs,
                            accountId = g.accountId.ifBlank { resolvedAcc },
                            shopName = g.shopName.ifBlank { shopName },
                            notes = g.notes
                        )
                    }
                    val encodedSummary = GroceryItemsCodec.encodeForTxSummary(
                        items = lineDetails,
                        parentDateMs = groupDate,
                        parentAccountId = groupAcc
                    )
                    val txEntity = TransactionEntity(
                        id = txId,
                        familyId = fid,
                        userId = uid,
                        type = TxType.EXPENSE,
                        title = txTitle.ifBlank { FinanceCategories.findById(groupCat).label(isBn) },
                        amountPoisha = groupTotal,
                        categoryId = groupCat,
                        subcategory = "",
                        accountId = groupAcc,
                        toAccountId = "",
                        memberName = session.purchasedBy,
                        paymentMethod = "CASH",
                        dateMs = groupDate,
                        description = shopName.ifBlank { notes }.trim(),
                        itemsSummary = encodedSummary,
                        receiptUri = "",
                        recurring = false,
                        deleted = false,
                        createdBy = uid,
                        updatedAtMs = System.currentTimeMillis(),
                        syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
                    )
                    db.transactionDao().upsert(txEntity)
                    // Link each product's PriceHistoryEntity to txId so deleting this expense removes its prices too
                    groupItems.forEachIndexed { idx, item ->
                        val itemDate = if (item.dateMs > 0L) item.dateMs else dateMs
                        val itemCat = item.category.ifBlank { "grocery" }
                        val priceEntry = PriceHistoryEntity(
                            id = "pr_${txId}_$idx",
                            familyId = fid,
                            productName = item.name.trim(),
                            category = itemCat,
                            unit = item.unit,
                            unitPricePoisha = item.unitPricePoisha,
                            quantity = item.quantity,
                            shopName = item.shopName.ifBlank { shopName },
                            dateMs = itemDate,
                            updatedAtMs = now,
                            syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
                        )
                        db.groceryDao().upsertPrice(priceEntry)
                        if (onlineNow) {
                            runCatching {
                                firestoreRepo.upsertPriceHistory(priceEntry, _memberUids.value).onSuccess {
                                    db.groceryDao().upsertPrice(priceEntry.copy(syncStatus = SyncStatus.SYNCED))
                                }
                            }
                        }
                    }
                    savedTxCount++
                    if (prefs.value.budgetAlertsEnabled) {
                        runCatching { checkBudgetAlerts(fid, groupCat) }
                            .onFailure { Log.w("BudgetAlert", "Alert check failed: ${it.message}") }
                    }
                    if (onlineNow) {
                        runCatching {
                            firestoreRepo.upsertTransaction(txEntity, _memberUids.value).onSuccess {
                                db.transactionDao().upsert(txEntity.copy(syncStatus = SyncStatus.SYNCED))
                            }
                        }.onFailure { Log.w("Sync", "Grocery tx sync failed: ${it.message}") }
                    }
                }
                refreshPendingSyncCount(fid)
                _statusMessage.value = if (isBn) {
                    val suffix = if (canSyncFamily(fid) && !onlineNow) " (অনলাইনে এলে ব্যাকআপ হবে)" else ""
                    if (savedTxCount > 1) "বাজার তালিকা ও ${FinanceFormat.toLocalizedDigits(savedTxCount.toString(), true)}টি খরচ সংরক্ষিত হয়েছে$suffix"
                    else "বাজার তালিকা ও খরচ সংরক্ষিত হয়েছে$suffix"
                } else {
                    val suffix = if (canSyncFamily(fid) && !onlineNow) " (will sync when online)" else ""
                    if (savedTxCount > 1) "Grocery list and $savedTxCount expenses saved$suffix"
                    else "Grocery list and expense saved$suffix"
                }
            } else {
                refreshPendingSyncCount(fid)
                _statusMessage.value = if (isBn) "বাজার তালিকা সংরক্ষিত হয়েছে" else "Grocery session saved"
            }
        }
    }

    // --- Budgets ---
    fun saveBudget(categoryId: String, monthKey: String, limitPoisha: Long) {
        if (limitPoisha <= 0L) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val id = "bud_${categoryId}_${monthKey.replace("-", "")}"
            val entity = BudgetEntity(
                id, fid, categoryId, monthKey, limitPoisha, false, System.currentTimeMillis(),
                if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.budgetDao().upsert(entity)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertBudget(entity, _memberUids.value).onSuccess {
                        db.budgetDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "বাজেট সংরক্ষিত হয়েছে" else "Budget saved"
        }
    }

    // --- Savings ---
    fun saveSavingsGoal(existingId: String? = null, name: String, targetPoisha: Long, currentPoisha: Long, targetDateMs: Long, notes: String) {
        if (name.isBlank() || targetPoisha <= 0L) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val entity = SavingsGoalEntity(
                id = existingId ?: "sav_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                name = name.trim(),
                targetPoisha = targetPoisha,
                currentPoisha = currentPoisha.coerceAtLeast(0L),
                targetDateMs = targetDateMs,
                notes = notes.trim(),
                deleted = false,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.savingsDao().upsertGoal(entity)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertSavingsGoal(entity, _memberUids.value).onSuccess {
                        db.savingsDao().upsertGoal(entity.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "সঞ্চয় লক্ষ্য সংরক্ষিত হয়েছে" else "Savings goal saved"
        }
    }

    fun contributeSavings(goal: SavingsGoalEntity, amountPoisha: Long, isDeposit: Boolean, accountId: String, note: String) {
        if (amountPoisha <= 0L) return
        viewModelScope.launch {
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(goal.familyId).firstOrNull { !it.deleted }?.id ?: "acc_cash_${goal.familyId}"
            }
            val delta = if (isDeposit) amountPoisha else -amountPoisha
            val newAmt = (goal.currentPoisha + delta).coerceAtLeast(0L)
            val updated = goal.copy(
                currentPoisha = newAmt,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(goal.familyId)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.savingsDao().upsertGoal(updated)
            db.savingsDao().insertContribution(
                SavingsContributionEntity(UUID.randomUUID().toString(), goal.familyId, goal.id, resolvedAcc, delta, System.currentTimeMillis(), note)
            )
            // Savings transfers between accounts are strictly NOT counted as regular expenses
            saveTransaction(
                type = if (isDeposit) TxType.SAVINGS_IN else TxType.SAVINGS_OUT,
                title = "${if (isDeposit) "সঞ্চয় জমা" else "সঞ্চয় উত্তোলন"}: ${goal.name}",
                amountPoisha = amountPoisha,
                categoryId = "savings",
                accountId = resolvedAcc,
                description = note
            )
            if (shouldSyncNow(goal.familyId)) {
                runCatching {
                    firestoreRepo.upsertSavingsGoal(updated, _memberUids.value).onSuccess {
                        db.savingsDao().upsertGoal(updated.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(goal.familyId)
        }
    }

    // --- Debts & Loans ---
    fun saveDebt(direction: String, personName: String, principalPoisha: Long, dueDateMs: Long, notes: String, accountId: String, recordWalletLedger: Boolean) {
        if (personName.isBlank() || principalPoisha <= 0L) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(fid).firstOrNull { !it.deleted }?.id ?: "acc_cash_$fid"
            }
            val now = System.currentTimeMillis()
            val debt = DebtEntity(
                id = "debt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                direction = direction,
                personName = personName.trim(),
                principalPoisha = principalPoisha,
                dateMs = now,
                dueDateMs = dueDateMs,
                notes = notes.trim(),
                deleted = false,
                updatedAtMs = now,
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.debtDao().upsertDebt(debt)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertDebt(debt, _memberUids.value).onSuccess {
                        db.debtDao().upsertDebt(debt.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            if (recordWalletLedger) {
                val txType = if (direction == "BORROWED" || direction == "LOAN_RECEIVED") TxType.LOAN_IN else TxType.LOAN_OUT
                saveTransaction(
                    type = txType,
                    title = "${if (txType == TxType.LOAN_IN) "ঋণ গ্রহণ" else "ধার প্রদান"}: $personName",
                    amountPoisha = principalPoisha,
                    categoryId = "debt",
                    accountId = resolvedAcc,
                    description = notes
                )
            } else {
                _statusMessage.value = if (prefs.value.language == "bn") "ঋণ / ধার সংরক্ষিত হয়েছে" else "Debt saved"
            }
        }
    }

    fun recordDebtPayment(debt: DebtEntity, principalPoisha: Long, interestPoisha: Long, accountId: String, note: String) {
        if (principalPoisha <= 0L && interestPoisha <= 0L) return
        viewModelScope.launch {
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(debt.familyId).firstOrNull { !it.deleted }?.id ?: "acc_cash_${debt.familyId}"
            }
            val updated = debt.copy(
                paidPrincipalPoisha = debt.paidPrincipalPoisha + principalPoisha.coerceAtLeast(0L),
                paidInterestPoisha = debt.paidInterestPoisha + interestPoisha.coerceAtLeast(0L),
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(debt.familyId)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.debtDao().upsertDebt(updated)
            db.debtDao().insertPayment(
                DebtPaymentEntity(UUID.randomUUID().toString(), debt.familyId, debt.id, principalPoisha, interestPoisha, resolvedAcc, System.currentTimeMillis(), note)
            )
            // Principal repayment tracked separately from regular expense; interest recorded if > 0
            if (principalPoisha > 0L) {
                saveTransaction(
                    type = TxType.DEBT_PAYMENT,
                    title = "ঋণ পরিশোধ (আসল): ${debt.personName}",
                    amountPoisha = principalPoisha,
                    categoryId = "loan_payment",
                    accountId = resolvedAcc,
                    description = note
                )
            }
            if (interestPoisha > 0L) {
                saveTransaction(
                    type = TxType.EXPENSE,
                    title = "ঋণের সুদ: ${debt.personName}",
                    amountPoisha = interestPoisha,
                    categoryId = "loan_payment",
                    accountId = resolvedAcc,
                    description = note
                )
            }
            if (shouldSyncNow(debt.familyId)) {
                runCatching {
                    firestoreRepo.upsertDebt(updated, _memberUids.value).onSuccess {
                        db.debtDao().upsertDebt(updated.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(debt.familyId)
        }
    }

    // --- Bills ---
    fun saveBill(existingId: String? = null, title: String, category: String, amountPoisha: Long, dueDateMs: Long, schedule: String, accountId: String, notes: String) {
        if (title.isBlank() || amountPoisha <= 0L) return
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(fid).firstOrNull { !it.deleted }?.id ?: "acc_cash_$fid"
            }
            val bill = BillEntity(
                id = existingId ?: "bill_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                familyId = fid,
                title = title.trim(),
                category = category,
                amountPoisha = amountPoisha,
                dueDateMs = dueDateMs,
                schedule = schedule,
                paid = false,
                accountId = resolvedAcc,
                notes = notes.trim(),
                deleted = false,
                updatedAtMs = System.currentTimeMillis(),
                syncStatus = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.billDao().upsertBill(bill)
            if (shouldSyncNow(fid)) {
                runCatching {
                    firestoreRepo.upsertBill(bill, _memberUids.value).onSuccess {
                        db.billDao().upsertBill(bill.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(fid)
            _statusMessage.value = if (prefs.value.language == "bn") "বিল রিমাইন্ডার সংরক্ষিত হয়েছে" else "Bill reminder saved"
        }
    }

    fun markBillPaid(bill: BillEntity, accountId: String, recordExpense: Boolean) {
        viewModelScope.launch {
            val resolvedAcc = accountId.ifBlank {
                db.accountDao().getAllSnapshot(bill.familyId).firstOrNull { !it.deleted }?.id ?: "acc_cash_${bill.familyId}"
            }
            val now = System.currentTimeMillis()
            val updated = bill.copy(
                paid = true,
                lastPaidMs = now,
                accountId = resolvedAcc,
                updatedAtMs = now,
                syncStatus = if (canSyncFamily(bill.familyId)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            )
            db.billDao().upsertBill(updated)
            if (shouldSyncNow(bill.familyId)) {
                runCatching {
                    firestoreRepo.upsertBill(updated, _memberUids.value).onSuccess {
                        db.billDao().upsertBill(updated.copy(syncStatus = SyncStatus.SYNCED))
                    }
                }
            }
            refreshPendingSyncCount(bill.familyId)
            if (recordExpense) {
                saveTransaction(
                    type = TxType.EXPENSE,
                    title = bill.title,
                    amountPoisha = bill.amountPoisha,
                    categoryId = bill.category,
                    accountId = resolvedAcc,
                    dateMs = now,
                    description = bill.notes,
                    recurring = bill.schedule != "ONCE"
                )
            } else {
                _statusMessage.value = if (prefs.value.language == "bn") "বিল পরিশোধিত হিসেবে চিহ্নিত হয়েছে" else "Bill marked paid"
            }
        }
    }

    // --- Preferences ---
    private suspend fun syncUserProfileToCloud(
        language: String = prefs.value.language,
        bengaliNumerals: Boolean = prefs.value.bengaliNumerals,
        currency: String = prefs.value.currency
    ) {
        val fid = prefs.value.activeFamilyId
        if (!canSyncFamily(fid)) return
        runCatching {
            firestoreRepo.saveUserProfile(
                displayName = displayName.ifBlank { "Member" },
                email = email,
                familyId = fid,
                language = language,
                bengaliNumerals = bengaliNumerals,
                currency = currency
            )
        }
    }

    fun setLanguage(lang: String) = viewModelScope.launch {
        prefsStore.setLanguage(lang)
        syncUserProfileToCloud(language = lang)
    }
    fun setBengaliNumerals(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setBengaliNumerals(enabled)
        syncUserProfileToCloud(bengaliNumerals = enabled)
    }
    fun setCurrency(currency: String) = viewModelScope.launch {
        prefsStore.setCurrency(currency)
        syncUserProfileToCloud(currency = currency)
    }
    fun setThemeMode(mode: String) = viewModelScope.launch { prefsStore.setThemeMode(mode) }
    fun setPin(pin: String, recoveryEmail: String? = null) = viewModelScope.launch {
        prefsStore.setPin(pin, recoveryEmail)
        _pinUnlocked.value = true
        _statusMessage.value = if (prefs.value.language == "bn") {
            if (!recoveryEmail.isNullOrBlank()) "পিন ও রিকভারি Gmail সংরক্ষিত হয়েছে"
            else "পিন সংরক্ষিত হয়েছে"
        } else {
            if (!recoveryEmail.isNullOrBlank()) "PIN and recovery Gmail saved"
            else "PIN saved"
        }
    }

    fun resetPinKeepingData(newPin: String) = viewModelScope.launch {
        prefsStore.setPin(newPin, recoveryEmail = null)
        _pinUnlocked.value = true
        _statusMessage.value = if (prefs.value.language == "bn") {
            "নতুন পিন সেট হয়েছে। আপনার সব আগের ডেটা অক্ষত আছে।"
        } else {
            "New PIN set. All your existing data is safe."
        }
    }

    fun setPinRecoveryEmail(email: String) = viewModelScope.launch {
        prefsStore.setPinRecoveryEmail(email)
        _statusMessage.value = if (prefs.value.language == "bn") {
            "রিকভারি Gmail আপডেট হয়েছে"
        } else {
            "Recovery Gmail updated"
        }
    }

    fun disablePin() = viewModelScope.launch {
        prefsStore.disablePin()
        _statusMessage.value = if (prefs.value.language == "bn") "পিন লক বন্ধ করা হয়েছে" else "PIN lock disabled"
    }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setBiometricEnabled(enabled)
        if (enabled) _pinUnlocked.value = true
        _statusMessage.value = if (prefs.value.language == "bn") {
            if (enabled) "ফিঙ্গারপ্রিন্ট আনলক চালু হয়েছে" else "ফিঙ্গারপ্রিন্ট আনলক বন্ধ করা হয়েছে"
        } else {
            if (enabled) "Fingerprint unlock enabled" else "Fingerprint unlock disabled"
        }
    }

    fun unlockWithBiometric() {
        _pinUnlocked.value = true
    }
    fun setNotificationSettings(daily: Boolean, budget: Boolean, bill: Boolean) = viewModelScope.launch {
        prefsStore.setNotifications(daily, budget, bill)
    }

    fun addCustomCategory(name: String, isIncome: Boolean, onCreated: (String) -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val newId = prefsStore.addCustomCategory(clean, isIncome)
            val updatedJson = runCatching { prefsStore.prefsFlow.first().customCategoriesJson }.getOrDefault("[]")
            FinanceCategories.updateCustomCategories(updatedJson)
            onCreated(newId)
            _statusMessage.value = if (prefs.value.language == "bn") {
                "নতুন খাত \"$clean\" যুক্ত হয়েছে"
            } else {
                "Category \"$clean\" added"
            }
        }
    }

    fun removeCategory(categoryId: String, onRemoved: () -> Unit = {}) {
        val catLabel = FinanceCategories.findById(categoryId).label(prefs.value.language == "bn")
        viewModelScope.launch {
            prefsStore.removeCategory(categoryId)
            val latest = runCatching { prefsStore.prefsFlow.first() }.getOrNull()
            if (latest != null) {
                FinanceCategories.updateCustomCategories(latest.customCategoriesJson)
                FinanceCategories.updateHiddenCategoryIds(latest.hiddenCategoryIdsJson)
            }
            onRemoved()
            _statusMessage.value = if (prefs.value.language == "bn") {
                "খাত \"$catLabel\" রিমুভ করা হয়েছে"
            } else {
                "Category \"$catLabel\" removed"
            }
        }
    }

    // --- AI Financial Assistant (Gemini via Firebase AI Logic) ---
    private fun buildFinancialContextForAi(): String {
        val thisMonthStart = FinanceFormat.startOfMonthMs(0)
        val lastMonthStart = FinanceFormat.startOfMonthMs(-1)
        val lastMonthEnd = FinanceFormat.endOfMonthMs(-1)
        val activeTx = transactions.value
            .filter { !it.deleted }
            .sortedWith(compareByDescending<TransactionEntity> { it.dateMs }.thenByDescending { it.updatedAtMs })
        val thisMonthTx = FinanceCalculator.filterByDate(activeTx, thisMonthStart, FinanceFormat.endOfTodayMs())
        val lastMonthTx = FinanceCalculator.filterByDate(activeTx, lastMonthStart, lastMonthEnd)
        val accBals = accountBalances.value
        val byCat = FinanceCalculator.expenseByCategory(thisMonthTx)
        val totalBal = FinanceCalculator.familyBalance(accBals)
        val (borrowed, lent, _) = FinanceCalculator.debtTotals(debts.value)
        val cur = prefs.value.currency

        val sb = StringBuilder()
        sb.appendLine("Family:${prefs.value.activeFamilyName}|Cur:$cur|Bal:${FinanceFormat.formatMoney(totalBal, cur, false)}")
        sb.appendLine("ThisMo Inc:${FinanceFormat.formatMoney(FinanceCalculator.totalIncome(thisMonthTx), cur, false)}|Exp:${FinanceFormat.formatMoney(FinanceCalculator.totalExpense(thisMonthTx), cur, false)}")
        sb.appendLine("LastMo Inc:${FinanceFormat.formatMoney(FinanceCalculator.totalIncome(lastMonthTx), cur, false)}|Exp:${FinanceFormat.formatMoney(FinanceCalculator.totalExpense(lastMonthTx), cur, false)}")
        sb.appendLine("Borrowed:${FinanceFormat.formatMoney(borrowed, cur, false)}|Lent:${FinanceFormat.formatMoney(lent, cur, false)}")
        if (byCat.isNotEmpty()) {
            sb.appendLine("ThisMo Cats:")
            byCat.forEach { (catId, amt) ->
                val cat = FinanceCategories.findById(catId)
                sb.appendLine("-${cat.nameBn}:${FinanceFormat.formatMoney(amt, cur, false)}")
            }
        }
        sb.appendLine("Accounts:")
        accBals.forEach { sb.appendLine("-${it.account.name}:${FinanceFormat.formatMoney(it.balancePoisha, cur, false)}") }
        sb.appendLine("Recent Tx (newest first, up to 25):")
        activeTx.take(25).forEach { tx ->
            val catBn = FinanceCategories.findById(tx.categoryId).nameBn
            val shortItems = if (tx.itemsSummary.isNotBlank()) "|${tx.itemsSummary.take(60)}" else ""
            sb.appendLine("-${FinanceFormat.formatShortDate(tx.dateMs, false, false)}|${tx.type}|${tx.title}|$catBn|${FinanceFormat.formatMoney(tx.amountPoisha, cur, false)}$shortItems")
        }
        val priceEntries = priceHistory.value.sortedByDescending { it.dateMs }
        if (priceEntries.isNotEmpty()) {
            val grouped = priceEntries.groupBy { it.productName.trim().lowercase() }
            sb.appendLine("Price History (product|count|latest|prev):")
            grouped.entries.take(15).forEach { (_, entries) ->
                val latest = entries.first()
                val prev = entries.getOrNull(1)
                val prevStr = prev?.let {
                    "${FinanceFormat.formatMoney(it.unitPricePoisha, cur, false)}(${FinanceFormat.formatShortDate(it.dateMs, false, false)})"
                } ?: "N/A"
                sb.appendLine("-${latest.productName}(${latest.unit})|x${entries.size}|${FinanceFormat.formatMoney(latest.unitPricePoisha, cur, false)}(${FinanceFormat.formatShortDate(latest.dateMs, false, false)})|$prevStr")
            }
        }
        return sb.toString()
    }

    fun askAi(question: String) {
        if (question.isBlank()) return
        viewModelScope.launch {
            val current = _aiState.value
            val p = prefs.value
            val isBn = p.language == "bn"
            _aiState.value = current.copy(
                messages = current.messages + AiChatTurn(true, question),
                isLoading = true,
                streamingText = "",
                error = null
            )

            fun answerOfflineNow() {
                val offlineReply = LocalOfflineAiEngine.answerOffline(
                    question = question,
                    isBn = isBn,
                    useBnNum = p.bengaliNumerals,
                    currency = p.currency,
                    transactions = transactions.value,
                    priceHistory = priceHistory.value,
                    accountBalances = accountBalances.value,
                    budgets = budgets.value,
                    savingsGoals = savingsGoals.value,
                    debts = debts.value,
                    bills = bills.value
                )
                val latest = _aiState.value
                _aiState.value = latest.copy(
                    messages = latest.messages + AiChatTurn(
                        isUser = false,
                        text = offlineReply,
                        isOffline = true
                    ),
                    streamingText = "",
                    isLoading = false,
                    error = null
                )
            }

            if (!networkMonitor.checkOnlineNow()) {
                answerOfflineNow()
                return@launch
            }

            val context = buildFinancialContextForAi()
            val res = aiRepo.askFinancialQuestionStream(question, context) { partial ->
                _aiState.value = _aiState.value.copy(streamingText = partial, isLoading = false)
            }
            res.onSuccess { reply ->
                val latest = _aiState.value
                _aiState.value = latest.copy(
                    messages = latest.messages + AiChatTurn(
                        isUser = false,
                        text = reply.text,
                        sources = reply.sources,
                        isOffline = false
                    ),
                    streamingText = "",
                    isLoading = false,
                    error = null
                )
            }.onFailure { err ->
                if (err is NetworkUnavailableException || !networkMonitor.checkOnlineNow()) {
                    answerOfflineNow()
                } else {
                    _aiState.value = _aiState.value.copy(
                        isLoading = false,
                        streamingText = "",
                        error = err.localizedMessage ?: "AI request failed. Please try again."
                    )
                }
            }
        }
    }

    fun parseVoiceOrTextTransaction(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            if (!networkMonitor.checkOnlineNow()) {
                _aiState.value = _aiState.value.copy(
                    isExtracting = false,
                    error = if (prefs.value.language == "bn") {
                        "ইন্টারনেট কানেকশন নেই। ভয়েস/টেক্সট AI বিশ্লেষণের জন্য ইন্টারনেট চালু করুন।"
                    } else {
                        "No internet connection. Connect to the internet for AI parsing."
                    }
                )
                return@launch
            }
            _aiState.value = _aiState.value.copy(isExtracting = true, error = null)
            val res = aiRepo.extractTransactionDraft(input)
            res.onSuccess { draft ->
                _aiState.value = _aiState.value.copy(isExtracting = false, pendingDraft = draft)
            }.onFailure { err ->
                val msg = if (err is NetworkUnavailableException) {
                    if (prefs.value.language == "bn") "ইন্টারনেট কানেকশন নেই। পরে আবার চেষ্টা করুন।"
                    else "No internet connection. Please try again."
                } else {
                    err.localizedMessage ?: "Could not parse transaction"
                }
                _aiState.value = _aiState.value.copy(isExtracting = false, error = msg)
            }
        }
    }

    fun clearAiDraft() {
        _aiState.value = _aiState.value.copy(pendingDraft = null)
    }

    fun confirmAiDraft(draft: ParsedTransactionDraft, accountId: String) {
        val poisha = (draft.amountTaka * 100.0).toLong().coerceAtLeast(0L)
        if (poisha > 0L) {
            saveTransaction(
                type = draft.type,
                title = draft.title,
                amountPoisha = poisha,
                categoryId = draft.categoryId,
                accountId = accountId,
                description = draft.note,
                itemsSummary = if (draft.productName.isNotBlank()) "${draft.productName} (${draft.quantity} ${draft.unit})" else "",
                priceProductName = draft.productName.takeIf { it.isNotBlank() },
                priceUnit = draft.unit,
                priceQuantity = draft.quantity
            )
        }
        clearAiDraft()
    }

    fun restoreFromBackupJson(jsonText: String) {
        viewModelScope.launch {
            val fid = ensureActiveFamilyId()
            if (fid.isBlank()) return@launch
            importJsonIntoFamily(fid, jsonText, syncWhenDone = canSyncFamily(fid))
        }
    }

    private suspend fun importJsonIntoFamily(fid: String, jsonText: String, syncWhenDone: Boolean) {
        try {
            val root = JSONObject(jsonText)
            val looksValid = root.optString("app") == "Family Finance" ||
                root.has("accounts") || root.has("members") || root.has("transactions") ||
                root.has("grocerySessions") || root.has("priceHistory") || root.has("budgets") ||
                root.has("savingsGoals") || root.has("savingsContributions") ||
                root.has("debts") || root.has("debtPayments") || root.has("bills")
            if (!looksValid) {
                _statusMessage.value = if (prefs.value.language == "bn") "সঠিক ব্যাকআপ ফাইল নয় (Family Finance JSON নির্বাচন করুন)" else "Invalid backup file"
                return
            }
            val now = System.currentTimeMillis()
            val syncTag = if (canSyncFamily(fid)) SyncStatus.PENDING_UPSERT else SyncStatus.SYNCED
            var accCount = 0
            var txCount = 0
            var grocCount = 0
            var otherCount = 0

            // Restore family name if present in backup
            val importedFamilyName = root.optString("familyName").trim()
            if (importedFamilyName.isNotBlank()) {
                prefsStore.setActiveFamily(fid, importedFamilyName, prefs.value.activeFamilyInviteCode)
            }

            // Restore non-sensitive settings if included in backup (v3+)
            root.optJSONObject("settings")?.let { s ->
                val lang = s.optString("language", prefs.value.language)
                val bnNum = if (s.has("bengaliNumerals")) s.optBoolean("bengaliNumerals", true) else prefs.value.bengaliNumerals
                val curr = s.optString("currency", prefs.value.currency)
                if (lang == "bn" || lang == "en") prefsStore.setLanguage(lang)
                if (s.has("bengaliNumerals")) prefsStore.setBengaliNumerals(bnNum)
                if (curr == "BDT" || curr == "USD") prefsStore.setCurrency(curr)
                val theme = s.optString("themeMode", prefs.value.themeMode)
                if (theme in listOf("light", "dark", "soft", "system")) prefsStore.setThemeMode(theme)
                prefsStore.setNotifications(
                    daily = s.optBoolean("dailyReminderEnabled", prefs.value.dailyReminderEnabled),
                    budget = s.optBoolean("budgetAlertsEnabled", prefs.value.budgetAlertsEnabled),
                    bill = s.optBoolean("billAlertsEnabled", prefs.value.billAlertsEnabled)
                )
                if (s.has("customCategoriesJson")) {
                    val customJson = s.optString("customCategoriesJson", "[]")
                    prefsStore.setCustomCategoriesJson(customJson)
                    FinanceCategories.updateCustomCategories(customJson)
                }
                if (s.has("hiddenCategoryIdsJson")) {
                    val hiddenJson = s.optString("hiddenCategoryIdsJson", "[]")
                    prefsStore.setHiddenCategoryIdsJson(hiddenJson)
                    FinanceCategories.updateHiddenCategoryIds(hiddenJson)
                }
                if (canSyncFamily(fid)) {
                    syncUserProfileToCloud(
                        language = if (lang == "bn" || lang == "en") lang else prefs.value.language,
                        bengaliNumerals = bnNum,
                        currency = if (curr == "BDT" || curr == "USD") curr else prefs.value.currency
                    )
                }
            }

            root.optJSONArray("accounts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    db.accountDao().upsert(
                        AccountEntity(
                            id = id,
                            familyId = fid,
                            name = o.optString("name", "Account").ifBlank { "Account" },
                            accountType = o.optString("accountType", "CASH"),
                            openingBalancePoisha = o.optLong("openingBalancePoisha", 0L).coerceAtLeast(0L),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    accCount++
                }
            }
            root.optJSONArray("members")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    db.familyMemberDao().upsert(
                        FamilyMemberEntity(
                            id = id,
                            familyId = fid,
                            userId = o.optString("userId", uid),
                            name = o.optString("name", "সদস্য").ifBlank { "সদস্য" },
                            role = o.optString("role", "MEMBER"),
                            joinedAtMs = o.optLong("joinedAtMs", now),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("transactions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val amt = o.optLong("amountPoisha", 0L)
                    if (amt <= 0L) continue
                    db.transactionDao().upsert(
                        TransactionEntity(
                            id = id,
                            familyId = fid,
                            userId = o.optString("userId", uid),
                            type = o.optString("type", TxType.EXPENSE),
                            title = o.optString("title", "Transaction").ifBlank { "Transaction" },
                            amountPoisha = amt,
                            categoryId = o.optString("categoryId", "other_expense").ifBlank { "other_expense" },
                            subcategory = o.optString("subcategory"),
                            accountId = o.optString("accountId"),
                            toAccountId = o.optString("toAccountId"),
                            memberName = o.optString("memberName"),
                            paymentMethod = o.optString("paymentMethod", "CASH"),
                            dateMs = o.optLong("dateMs", now),
                            description = o.optString("description"),
                            itemsSummary = o.optString("itemsSummary"),
                            receiptUri = o.optString("receiptUri"),
                            recurring = o.optBoolean("recurring", false),
                            deleted = o.optBoolean("deleted", false),
                            createdBy = o.optString("createdBy", uid),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    txCount++
                }
            }
            root.optJSONArray("grocerySessions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    db.groceryDao().upsertSession(
                        GrocerySessionEntity(
                            id = id,
                            familyId = fid,
                            title = o.optString("title", "বাজার").ifBlank { "বাজার" },
                            shopName = o.optString("shopName"),
                            purchasedBy = o.optString("purchasedBy"),
                            accountId = o.optString("accountId"),
                            dateMs = o.optLong("dateMs", now),
                            totalPoisha = o.optLong("totalPoisha", 0L).coerceAtLeast(0L),
                            itemCount = o.optInt("itemCount", 0).coerceAtLeast(0),
                            itemsJson = o.optString("itemsJson", "[]"),
                            notes = o.optString("notes"),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    grocCount++
                }
            }
            root.optJSONArray("priceHistory")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val productName = o.optString("productName").ifBlank { continue }
                    db.groceryDao().upsertPrice(
                        PriceHistoryEntity(
                            id = id,
                            familyId = fid,
                            productName = productName,
                            category = o.optString("category", "grocery"),
                            unit = o.optString("unit", "KG").ifBlank { "KG" },
                            unitPricePoisha = o.optLong("unitPricePoisha", 0L).coerceAtLeast(0L),
                            quantity = o.optDouble("quantity", 1.0).coerceAtLeast(0.001),
                            shopName = o.optString("shopName"),
                            dateMs = o.optLong("dateMs", now),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val limit = o.optLong("limitPoisha", 0L)
                    if (limit <= 0L) continue
                    db.budgetDao().upsert(
                        BudgetEntity(
                            id = id,
                            familyId = fid,
                            categoryId = o.optString("categoryId", "overall").ifBlank { "overall" },
                            monthKey = o.optString("monthKey", FinanceFormat.monthKey()),
                            limitPoisha = limit,
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("savingsGoals")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val target = o.optLong("targetPoisha", 0L)
                    if (target <= 0L) continue
                    db.savingsDao().upsertGoal(
                        SavingsGoalEntity(
                            id = id,
                            familyId = fid,
                            name = o.optString("name", "সঞ্চয়").ifBlank { "সঞ্চয়" },
                            targetPoisha = target,
                            currentPoisha = o.optLong("currentPoisha", 0L).coerceAtLeast(0L),
                            targetDateMs = o.optLong("targetDateMs", 0L),
                            notes = o.optString("notes"),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("savingsContributions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val goalId = o.optString("goalId").ifBlank { continue }
                    db.savingsDao().insertContribution(
                        SavingsContributionEntity(
                            id = id,
                            familyId = fid,
                            goalId = goalId,
                            accountId = o.optString("accountId"),
                            amountPoisha = o.optLong("amountPoisha", 0L),
                            dateMs = o.optLong("dateMs", now),
                            note = o.optString("note")
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("debts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val principal = o.optLong("principalPoisha", 0L)
                    if (principal <= 0L) continue
                    db.debtDao().upsertDebt(
                        DebtEntity(
                            id = id,
                            familyId = fid,
                            direction = o.optString("direction", "BORROWED"),
                            personName = o.optString("personName", "Unknown").ifBlank { "Unknown" },
                            principalPoisha = principal,
                            paidPrincipalPoisha = o.optLong("paidPrincipalPoisha", 0L).coerceAtLeast(0L),
                            paidInterestPoisha = o.optLong("paidInterestPoisha", 0L).coerceAtLeast(0L),
                            dateMs = o.optLong("dateMs", now),
                            dueDateMs = o.optLong("dueDateMs", 0L),
                            notes = o.optString("notes"),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("debtPayments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val debtId = o.optString("debtId").ifBlank { continue }
                    db.debtDao().insertPayment(
                        DebtPaymentEntity(
                            id = id,
                            familyId = fid,
                            debtId = debtId,
                            principalPoisha = o.optLong("principalPoisha", 0L).coerceAtLeast(0L),
                            interestPoisha = o.optLong("interestPoisha", 0L).coerceAtLeast(0L),
                            accountId = o.optString("accountId"),
                            dateMs = o.optLong("dateMs", now),
                            note = o.optString("note")
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("bills")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    val amt = o.optLong("amountPoisha", 0L)
                    if (amt <= 0L) continue
                    db.billDao().upsertBill(
                        BillEntity(
                            id = id,
                            familyId = fid,
                            title = o.optString("title", "বিল").ifBlank { "বিল" },
                            category = o.optString("category", "electricity").ifBlank { "electricity" },
                            amountPoisha = amt,
                            dueDateMs = o.optLong("dueDateMs", now),
                            schedule = o.optString("schedule", "MONTHLY"),
                            paid = o.optBoolean("paid", false),
                            lastPaidMs = o.optLong("lastPaidMs", 0L),
                            accountId = o.optString("accountId"),
                            notes = o.optString("notes"),
                            deleted = o.optBoolean("deleted", false),
                            updatedAtMs = o.optLong("updatedAtMs", now),
                            syncStatus = syncTag
                        )
                    )
                    otherCount++
                }
            }
            root.optJSONArray("notifications")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { continue }
                    db.notificationDao().insert(
                        AppNotificationEntity(
                            id = id,
                            familyId = fid,
                            title = o.optString("title"),
                            message = o.optString("message"),
                            type = o.optString("type", "SYNC"),
                            createdAtMs = o.optLong("createdAtMs", now),
                            read = o.optBoolean("read", false)
                        )
                    )
                    otherCount++
                }
            }
            refreshPendingSyncCount(fid)
            if (syncWhenDone) {
                syncFamily(fid, userInitiated = false)
            }
            _statusMessage.value = if (prefs.value.language == "bn") {
                "ব্যাকআপ ইম্পোর্ট সম্পন্ন! ($txCount টি লেনদেন, $accCount টি অ্যাকাউন্ট, $grocCount টি বাজার, $otherCount টি অন্যান্য রেকর্ড)"
            } else {
                "Backup imported! ($txCount transactions, $accCount accounts, $grocCount groceries, $otherCount other records)"
            }
        } catch (e: Exception) {
            _statusMessage.value = if (prefs.value.language == "bn") {
                "ইম্পোর্ট ব্যর্থ হয়েছে: ${e.localizedMessage}"
            } else {
                "Import failed: ${e.localizedMessage}"
            }
        }
    }

    fun showToastMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun cancelListenersForSignOut() {
        txListenerJob?.cancel()
        txListenerJob = null
    }

    override fun onCleared() {
        txListenerJob?.cancel()
        networkMonitor.dispose()
        super.onCleared()
    }
}
