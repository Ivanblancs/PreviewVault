package com.example.previewvault.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Persistent user choices: consent, capture switch, retention, app lock, onboarding progress. */
interface SettingsStore {
    val settings: Flow<UserSettings>
    suspend fun current(): UserSettings

    /** Records agreement to the current disclosure. Does NOT turn capture on. */
    suspend fun recordConsent(nowMs: Long)

    /** Withdraws consent and pauses capture. Saved history is left untouched. */
    suspend fun revokeConsent()

    /** Turning capture on is ignored unless consent has been recorded. Returns the resulting value. */
    suspend fun setCaptureEnabled(enabled: Boolean): Boolean
    suspend fun setRetention(policy: RetentionPolicy)
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun completeOnboarding()
}

class DataStoreSettingsStore(private val dataStore: DataStore<Preferences>) : SettingsStore {

    override val settings: Flow<UserSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }

    override suspend fun current(): UserSettings = settings.first()

    override suspend fun recordConsent(nowMs: Long) {
        dataStore.edit {
            it[CONSENT_AT] = nowMs
            it[CONSENT_VERSION] = UserSettings.CURRENT_DISCLOSURE_VERSION
            it[ONBOARDING_DONE] = true
        }
    }

    override suspend fun revokeConsent() {
        dataStore.edit {
            it.remove(CONSENT_AT)
            it.remove(CONSENT_VERSION)
            it[CAPTURE_ENABLED] = false
        }
    }

    override suspend fun setCaptureEnabled(enabled: Boolean): Boolean {
        var result = false
        dataStore.edit {
            val consented = it.toSettings().hasConsent
            result = enabled && consented
            it[CAPTURE_ENABLED] = result
        }
        return result
    }

    override suspend fun setRetention(policy: RetentionPolicy) {
        dataStore.edit { it[RETENTION] = policy.name }
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[APP_LOCK] = enabled }
    }

    override suspend fun completeOnboarding() {
        dataStore.edit { it[ONBOARDING_DONE] = true }
    }

    private fun Preferences.toSettings() = UserSettings(
        consentAtEpochMs = this[CONSENT_AT],
        consentVersion = this[CONSENT_VERSION] ?: 0,
        captureEnabled = this[CAPTURE_ENABLED] ?: false,
        retention = this[RETENTION]
            ?.let { name -> RetentionPolicy.entries.firstOrNull { it.name == name } }
            ?: RetentionPolicy.DAYS_30,
        appLockEnabled = this[APP_LOCK] ?: false,
        onboardingCompleted = this[ONBOARDING_DONE] ?: false,
    )

    private companion object {
        val CONSENT_AT = longPreferencesKey("consent_at_ms")
        val CONSENT_VERSION = intPreferencesKey("consent_version")
        val CAPTURE_ENABLED = booleanPreferencesKey("capture_enabled")
        val RETENTION = stringPreferencesKey("retention")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
