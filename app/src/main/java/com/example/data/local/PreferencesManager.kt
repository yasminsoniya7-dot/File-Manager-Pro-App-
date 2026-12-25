package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.SortField
import com.example.domain.model.ThemeMode
import com.example.domain.model.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "filemaster_prefs")

data class UserPreferences(
    val language: AppLanguage = AppLanguage.BN,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultViewMode: ViewMode = ViewMode.LIST,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val onboardingDone: Boolean = false,
    val hasVaultPin: Boolean = false,
    val vaultPinHash: String = "",
    val vaultPinSalt: String = "",
    val vaultRecoveryHash: String = "",
    val biometricEnabled: Boolean = false,
    val transferPort: Int = 8787,
    val transferRequirePin: Boolean = true
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASC = booleanPreferencesKey("sort_asc")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_RECOVERY_HASH = stringPreferencesKey("vault_recovery_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val TRANSFER_PORT = intPreferencesKey("transfer_port")
        val TRANSFER_REQUIRE_PIN = booleanPreferencesKey("transfer_require_pin")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val hash = prefs[Keys.VAULT_PIN_HASH].orEmpty()
        val salt = prefs[Keys.VAULT_PIN_SALT].orEmpty()
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            defaultViewMode = ViewMode.fromKey(prefs[Keys.VIEW_MODE]),
            sortField = SortField.fromKey(prefs[Keys.SORT_FIELD]),
            sortAscending = prefs[Keys.SORT_ASC] ?: true,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            hasVaultPin = hash.isNotEmpty() && salt.isNotEmpty(),
            vaultPinHash = hash,
            vaultPinSalt = salt,
            vaultRecoveryHash = prefs[Keys.VAULT_RECOVERY_HASH].orEmpty(),
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            transferPort = prefs[Keys.TRANSFER_PORT] ?: 8787,
            transferRequirePin = prefs[Keys.TRANSFER_REQUIRE_PIN] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.dataStore.edit { it[Keys.VIEW_MODE] = mode.key }
    }

    suspend fun setSort(field: SortField, ascending: Boolean) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.key
            it[Keys.SORT_ASC] = ascending
        }
    }

    suspend fun setShowHidden(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setTransferSettings(port: Int, requirePin: Boolean) {
        val safePort = port.coerceIn(1024, 65000)
        context.dataStore.edit {
            it[Keys.TRANSFER_PORT] = safePort
            it[Keys.TRANSFER_REQUIRE_PIN] = requirePin
        }
    }

    /**
     * Generates and stores a salted SHA-256 PIN hash plus a one-time 8-character recovery code hash.
     * Returns the plain recovery code once so the user can save it.
     */
    suspend fun setVaultPin(pin: String): String {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashSecret(pin, salt)

        val recoveryCode = generateRecoveryCode()
        val recoveryHash = hashSecret(recoveryCode, salt)

        context.dataStore.edit {
            it[Keys.VAULT_PIN_SALT] = salt
            it[Keys.VAULT_PIN_HASH] = hash
            it[Keys.VAULT_RECOVERY_HASH] = recoveryHash
        }
        return recoveryCode
    }

    fun verifyPin(pin: String, savedHash: String, savedSalt: String): Boolean {
        if (savedHash.isEmpty() || savedSalt.isEmpty()) return false
        return hashSecret(pin, savedSalt) == savedHash
    }

    fun verifyRecoveryCode(code: String, savedRecoveryHash: String, savedSalt: String): Boolean {
        if (savedRecoveryHash.isEmpty() || savedSalt.isEmpty()) return false
        return hashSecret(code.trim().uppercase(), savedSalt) == savedRecoveryHash
    }

    private fun generateRecoveryCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return buildString(9) {
            repeat(4) { append(chars[rnd.nextInt(chars.length)]) }
            append('-')
            repeat(4) { append(chars[rnd.nextInt(chars.length)]) }
        }
    }

    private fun hashSecret(secret: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$secret".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
