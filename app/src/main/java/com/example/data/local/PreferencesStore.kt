package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.example.core.CustomCategorySpec
import com.example.core.FinanceCategories
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "family_finance_prefs")

data class UserPrefs(
    val language: String = "bn", // Default Bengali
    val bengaliNumerals: Boolean = true,
    val currency: String = "BDT",
    val themeMode: String = "light", // Default calm light mode (light, dark, system)
    val activeFamilyId: String = "",
    val activeFamilyName: String = "",
    val activeFamilyInviteCode: String = "",
    val pinHash: String = "",
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinRecoveryEmail: String = "",
    val dailyReminderEnabled: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val billAlertsEnabled: Boolean = true,
    val lastSyncMs: Long = 0L,
    val guestMode: Boolean = false,
    val oldBackupTimestampMs: Long = 0L,
    val oldBackupTxCount: Int = 0,
    val oldBackupFamilyId: String = "",
    val oldBackupFamilyName: String = "",
    val oldBackupOwnerUid: String = "",
    val customCategoriesJson: String = "[]",
    val hiddenCategoryIdsJson: String = "[]"
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val BENGALI_NUMERALS = booleanPreferencesKey("bengali_numerals")
        val CURRENCY = stringPreferencesKey("currency")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_FAMILY_ID = stringPreferencesKey("active_family_id")
        val ACTIVE_FAMILY_NAME = stringPreferencesKey("active_family_name")
        val ACTIVE_FAMILY_INVITE = stringPreferencesKey("active_family_invite")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_RECOVERY_EMAIL = stringPreferencesKey("pin_recovery_email")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val BUDGET_ALERTS = booleanPreferencesKey("budget_alerts")
        val BILL_ALERTS = booleanPreferencesKey("bill_alerts")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val OLD_BACKUP_TS = longPreferencesKey("old_backup_ts")
        val OLD_BACKUP_TX_COUNT = longPreferencesKey("old_backup_tx_count")
        val OLD_BACKUP_FAMILY_ID = stringPreferencesKey("old_backup_family_id")
        val OLD_BACKUP_FAMILY_NAME = stringPreferencesKey("old_backup_family_name")
        val OLD_BACKUP_OWNER_UID = stringPreferencesKey("old_backup_owner_uid")
        val CUSTOM_CATEGORIES_JSON = stringPreferencesKey("custom_categories_json")
        val HIDDEN_CATEGORY_IDS_JSON = stringPreferencesKey("hidden_category_ids_json")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            language = p[Keys.LANGUAGE] ?: "bn",
            bengaliNumerals = p[Keys.BENGALI_NUMERALS] ?: true,
            currency = p[Keys.CURRENCY] ?: "BDT",
            themeMode = p[Keys.THEME_MODE] ?: "light",
            activeFamilyId = p[Keys.ACTIVE_FAMILY_ID] ?: "",
            activeFamilyName = p[Keys.ACTIVE_FAMILY_NAME] ?: "",
            activeFamilyInviteCode = p[Keys.ACTIVE_FAMILY_INVITE] ?: "",
            pinHash = p[Keys.PIN_HASH] ?: "",
            pinEnabled = p[Keys.PIN_ENABLED] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            pinRecoveryEmail = p[Keys.PIN_RECOVERY_EMAIL] ?: "",
            dailyReminderEnabled = p[Keys.DAILY_REMINDER] ?: true,
            budgetAlertsEnabled = p[Keys.BUDGET_ALERTS] ?: true,
            billAlertsEnabled = p[Keys.BILL_ALERTS] ?: true,
            lastSyncMs = p[Keys.LAST_SYNC_MS] ?: 0L,
            guestMode = p[Keys.GUEST_MODE] ?: false,
            oldBackupTimestampMs = p[Keys.OLD_BACKUP_TS] ?: 0L,
            oldBackupTxCount = (p[Keys.OLD_BACKUP_TX_COUNT] ?: 0L).toInt(),
            oldBackupFamilyId = p[Keys.OLD_BACKUP_FAMILY_ID] ?: "",
            oldBackupFamilyName = p[Keys.OLD_BACKUP_FAMILY_NAME] ?: "",
            oldBackupOwnerUid = p[Keys.OLD_BACKUP_OWNER_UID] ?: "",
            customCategoriesJson = p[Keys.CUSTOM_CATEGORIES_JSON] ?: "[]",
            hiddenCategoryIdsJson = p[Keys.HIDDEN_CATEGORY_IDS_JSON] ?: "[]"
        )
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setBengaliNumerals(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BENGALI_NUMERALS] = enabled }
    }

    suspend fun setCurrency(currency: String) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setActiveFamily(familyId: String, name: String, inviteCode: String) {
        context.dataStore.edit {
            it[Keys.ACTIVE_FAMILY_ID] = familyId
            it[Keys.ACTIVE_FAMILY_NAME] = name
            it[Keys.ACTIVE_FAMILY_INVITE] = inviteCode
        }
    }

    suspend fun clearActiveFamily() {
        context.dataStore.edit {
            it[Keys.ACTIVE_FAMILY_ID] = ""
            it[Keys.ACTIVE_FAMILY_NAME] = ""
            it[Keys.ACTIVE_FAMILY_INVITE] = ""
        }
    }

    suspend fun setPin(pin: String, recoveryEmail: String? = null) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hashPinWithRandomSalt(pin)
            it[Keys.PIN_ENABLED] = true
            if (recoveryEmail != null) {
                it[Keys.PIN_RECOVERY_EMAIL] = normalizeEmail(recoveryEmail)
            }
        }
    }

    suspend fun setPinRecoveryEmail(email: String) {
        context.dataStore.edit {
            it[Keys.PIN_RECOVERY_EMAIL] = normalizeEmail(email)
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_ENABLED] = false
            it[Keys.PIN_RECOVERY_EMAIL] = ""
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setNotifications(daily: Boolean, budget: Boolean, bill: Boolean) {
        context.dataStore.edit {
            it[Keys.DAILY_REMINDER] = daily
            it[Keys.BUDGET_ALERTS] = budget
            it[Keys.BILL_ALERTS] = bill
        }
    }

    suspend fun setLastSyncMs(ms: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MS] = ms }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun setOldBackupMeta(
        timestampMs: Long,
        txCount: Int,
        familyId: String,
        familyName: String,
        ownerUid: String = ""
    ) {
        context.dataStore.edit {
            it[Keys.OLD_BACKUP_TS] = timestampMs
            it[Keys.OLD_BACKUP_TX_COUNT] = txCount.toLong()
            it[Keys.OLD_BACKUP_FAMILY_ID] = familyId
            it[Keys.OLD_BACKUP_FAMILY_NAME] = familyName
            it[Keys.OLD_BACKUP_OWNER_UID] = ownerUid
        }
    }

    suspend fun clearOldBackupMeta() {
        context.dataStore.edit {
            it[Keys.OLD_BACKUP_TS] = 0L
            it[Keys.OLD_BACKUP_TX_COUNT] = 0L
            it[Keys.OLD_BACKUP_FAMILY_ID] = ""
            it[Keys.OLD_BACKUP_FAMILY_NAME] = ""
            it[Keys.OLD_BACKUP_OWNER_UID] = ""
        }
    }

    suspend fun addCustomCategory(name: String, isIncome: Boolean): String {
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Category name cannot be empty" }
        var resolvedId = ""
        context.dataStore.edit { prefs ->
            val current = CustomCategorySpec.parseList(prefs[Keys.CUSTOM_CATEGORIES_JSON] ?: "[]").toMutableList()
            val existing = current.firstOrNull {
                it.isIncome == isIncome && it.name.equals(cleanName, ignoreCase = true)
            }
            if (existing != null) {
                resolvedId = existing.id
            } else {
                val newId = "custom_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                current.add(CustomCategorySpec(id = newId, name = cleanName, isIncome = isIncome))
                prefs[Keys.CUSTOM_CATEGORIES_JSON] = CustomCategorySpec.serializeList(current)
                resolvedId = newId
            }
        }
        return resolvedId
    }

    suspend fun setCustomCategoriesJson(json: String) {
        val normalized = CustomCategorySpec.serializeList(CustomCategorySpec.parseList(json))
        context.dataStore.edit { it[Keys.CUSTOM_CATEGORIES_JSON] = normalized }
    }

    suspend fun removeCategory(categoryId: String) {
        val targetId = categoryId.trim()
        if (targetId.isEmpty()) return
        context.dataStore.edit { prefs ->
            val currentCustom = CustomCategorySpec.parseList(prefs[Keys.CUSTOM_CATEGORIES_JSON] ?: "[]")
            val isCustom = currentCustom.any { it.id == targetId }
            if (isCustom) {
                val filtered = currentCustom.filterNot { it.id == targetId }
                prefs[Keys.CUSTOM_CATEGORIES_JSON] = CustomCategorySpec.serializeList(filtered)
                val currentHidden = FinanceCategories.parseHiddenCategoryIds(prefs[Keys.HIDDEN_CATEGORY_IDS_JSON] ?: "[]")
                if (targetId in currentHidden) {
                    prefs[Keys.HIDDEN_CATEGORY_IDS_JSON] = FinanceCategories.serializeHiddenCategoryIds(currentHidden - targetId)
                }
            } else {
                val currentHidden = FinanceCategories.parseHiddenCategoryIds(prefs[Keys.HIDDEN_CATEGORY_IDS_JSON] ?: "[]")
                prefs[Keys.HIDDEN_CATEGORY_IDS_JSON] = FinanceCategories.serializeHiddenCategoryIds(currentHidden + targetId)
            }
        }
    }

    suspend fun setHiddenCategoryIdsJson(json: String) {
        val normalized = FinanceCategories.serializeHiddenCategoryIds(FinanceCategories.parseHiddenCategoryIds(json))
        context.dataStore.edit { it[Keys.HIDDEN_CATEGORY_IDS_JSON] = normalized }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return false
        return if (storedHash.startsWith("v2:")) {
            val parts = storedHash.split(":")
            if (parts.size != 3) return false
            val saltHex = parts[1]
            val expectedHex = parts[2]
            val actualHex = sha256Hex("ff_pin_v2:$saltHex:$pin")
            MessageDigest.isEqual(
                actualHex.toByteArray(Charsets.UTF_8),
                expectedHex.toByteArray(Charsets.UTF_8)
            )
        } else {
            val actualHex = sha256Hex("ff_pin_salt_v1:$pin")
            MessageDigest.isEqual(
                actualHex.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun hashPinWithRandomSalt(pin: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = sha256Hex("ff_pin_v2:$saltHex:$pin")
        return "v2:$saltHex:$hashHex"
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.US)

        fun isValidRecoveryEmail(email: String): Boolean {
            val clean = normalizeEmail(email)
            return clean.isNotEmpty() && clean.length <= 254 && EMAIL_REGEX.matches(clean)
        }

        fun maskEmail(email: String): String {
            val clean = normalizeEmail(email)
            val at = clean.indexOf('@')
            if (at <= 0 || at == clean.lastIndex) return clean
            val local = clean.substring(0, at)
            val domain = clean.substring(at + 1)
            val maskedLocal = when {
                local.length <= 2 -> local.first() + "***"
                else -> local.take(2) + "***" + local.takeLast(1)
            }
            return "$maskedLocal@$domain"
        }
    }
}
