package com.upigo.app.data.local.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.upigo.app.data.sync.SyncPreferences
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class StoredAuthState(
    val isLoggedIn: Boolean = false,
    val localUserId: String = "",
    val localUserEmail: String = "",
    val isLocalMode: Boolean = false,
    val localPasswordHash: String = ""
)

data class LocalAccountCredentials(
    val email: String,
    val userId: String,
    val passwordHash: String
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SyncPreferences {

    private object Keys {
        val INSTITUTION_NAME = stringPreferencesKey("institution_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDER_LEAD_MINUTES = intPreferencesKey("reminder_lead_minutes")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val LOCAL_USER_ID = stringPreferencesKey("local_user_id")
        val LOCAL_USER_EMAIL = stringPreferencesKey("local_user_email")
        val IS_LOCAL_MODE = booleanPreferencesKey("is_local_mode")
        val LOCAL_PASSWORD_HASH = stringPreferencesKey("local_password_hash")
        val LOCAL_ACCOUNTS = stringPreferencesKey("local_accounts")
    }

    private val safeData: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
    }

    val settingsFlow: Flow<UserSettings> = safeData.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = enumValues<ThemeMode>().firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM
        UserSettings(
            institutionName = prefs[Keys.INSTITUTION_NAME] ?: DEFAULT_INSTITUTION,
            themeMode = theme,
            reminderLeadMinutes = prefs[Keys.REMINDER_LEAD_MINUTES] ?: DEFAULT_REMINDER_LEAD_MINUTES,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L
        )
    }

    val authStateFlow: Flow<StoredAuthState> = safeData.map { prefs ->
        StoredAuthState(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            localUserId = prefs[Keys.LOCAL_USER_ID] ?: "",
            localUserEmail = prefs[Keys.LOCAL_USER_EMAIL] ?: "",
            isLocalMode = prefs[Keys.IS_LOCAL_MODE] ?: false,
            localPasswordHash = prefs[Keys.LOCAL_PASSWORD_HASH] ?: ""
        )
    }

    override suspend fun getLastSyncTimestamp(): Long =
        safeData.first()[Keys.LAST_SYNC_TIMESTAMP] ?: 0L

    override suspend fun setLastSyncTimestamp(timestampMillis: Long) {
        dataStore.edit { it[Keys.LAST_SYNC_TIMESTAMP] = timestampMillis }
    }

    suspend fun getStoredAuthState(): StoredAuthState = authStateFlow.first()

    suspend fun updateInstitutionName(name: String) {
        dataStore.edit { it[Keys.INSTITUTION_NAME] = name.trim().ifEmpty { DEFAULT_INSTITUTION } }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateReminderLeadMinutes(minutes: Int) {
        dataStore.edit { it[Keys.REMINDER_LEAD_MINUTES] = minutes.coerceAtLeast(1) }
    }

    suspend fun saveAuthSession(
        userId: String,
        email: String,
        isLocalMode: Boolean,
        localPasswordHash: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.LOCAL_USER_ID] = userId
            prefs[Keys.LOCAL_USER_EMAIL] = email
            prefs[Keys.IS_LOCAL_MODE] = isLocalMode
            if (localPasswordHash != null) {
                prefs[Keys.LOCAL_PASSWORD_HASH] = localPasswordHash
            }
        }
    }

    suspend fun getLocalAccount(email: String): LocalAccountCredentials? {
        val normalized = normalizeAccountKey(email)
        if (normalized.isEmpty()) return null
        val prefs = safeData.first()
        val accounts = parseLocalAccounts(prefs[Keys.LOCAL_ACCOUNTS].orEmpty())
        accounts[normalized]?.let { return it }

        // Legacy single-account fallback for upgrades from earlier builds
        val legacyEmail = normalizeAccountKey(prefs[Keys.LOCAL_USER_EMAIL].orEmpty())
        val legacyUserId = prefs[Keys.LOCAL_USER_ID].orEmpty()
        val legacyHash = prefs[Keys.LOCAL_PASSWORD_HASH].orEmpty()
        return if (legacyEmail == normalized && legacyUserId.isNotBlank() && legacyHash.isNotBlank()) {
            LocalAccountCredentials(
                email = legacyEmail,
                userId = legacyUserId,
                passwordHash = legacyHash
            )
        } else {
            null
        }
    }

    suspend fun hasAnyLocalAccount(): Boolean {
        val prefs = safeData.first()
        val accounts = parseLocalAccounts(prefs[Keys.LOCAL_ACCOUNTS].orEmpty())
        if (accounts.isNotEmpty()) return true
        val legacyEmail = prefs[Keys.LOCAL_USER_EMAIL].orEmpty()
        val legacyHash = prefs[Keys.LOCAL_PASSWORD_HASH].orEmpty()
        return legacyEmail.isNotBlank() && legacyHash.isNotBlank()
    }

    suspend fun saveLocalAccountSession(
        email: String,
        userId: String,
        passwordHash: String
    ) {
        val normalized = normalizeAccountKey(email)
        if (normalized.isEmpty() || userId.isBlank() || passwordHash.isBlank()) return
        dataStore.edit { prefs ->
            val accounts = parseLocalAccounts(prefs[Keys.LOCAL_ACCOUNTS].orEmpty()).toMutableMap()
            // Preserve legacy single account in map if upgrading
            val legacyEmail = normalizeAccountKey(prefs[Keys.LOCAL_USER_EMAIL].orEmpty())
            val legacyUserId = prefs[Keys.LOCAL_USER_ID].orEmpty()
            val legacyHash = prefs[Keys.LOCAL_PASSWORD_HASH].orEmpty()
            if (legacyEmail.isNotEmpty() && legacyUserId.isNotBlank() && legacyHash.isNotBlank() &&
                !accounts.containsKey(legacyEmail)
            ) {
                accounts[legacyEmail] = LocalAccountCredentials(
                    email = legacyEmail,
                    userId = legacyUserId,
                    passwordHash = legacyHash
                )
            }
            accounts[normalized] = LocalAccountCredentials(
                email = normalized,
                userId = userId,
                passwordHash = passwordHash
            )
            prefs[Keys.LOCAL_ACCOUNTS] = serializeLocalAccounts(accounts.values)
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.LOCAL_USER_ID] = userId
            prefs[Keys.LOCAL_USER_EMAIL] = normalized
            prefs[Keys.IS_LOCAL_MODE] = true
            prefs[Keys.LOCAL_PASSWORD_HASH] = passwordHash
        }
    }

    suspend fun clearLoginSession() {
        dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
        }
    }

    private fun normalizeAccountKey(email: String): String =
        email.replace("\t", "").replace("\n", "").replace("\r", "").trim().lowercase()

    private fun parseLocalAccounts(raw: String): Map<String, LocalAccountCredentials> {
        if (raw.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, LocalAccountCredentials>()
        raw.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val parts = line.split('\t')
            if (parts.size >= 3) {
                val email = normalizeAccountKey(parts[0])
                val userId = parts[1].trim()
                val hash = parts[2].trim()
                if (email.isNotEmpty() && userId.isNotEmpty() && hash.isNotEmpty()) {
                    result[email] = LocalAccountCredentials(
                        email = email,
                        userId = userId,
                        passwordHash = hash
                    )
                }
            }
        }
        return result
    }

    private fun serializeLocalAccounts(accounts: Collection<LocalAccountCredentials>): String =
        accounts.joinToString(separator = "\n") { account ->
            "${normalizeAccountKey(account.email)}\t${account.userId}\t${account.passwordHash}"
        }

    companion object {
        const val DEFAULT_INSTITUTION = "IPN - UPIICSA"
        const val DEFAULT_REMINDER_LEAD_MINUTES = 60
    }
}
