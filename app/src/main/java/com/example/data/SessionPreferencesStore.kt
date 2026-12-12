package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sukamDataStore: DataStore<Preferences> by preferencesDataStore(name = "sukam_session_prefs")

class SessionPreferencesStore(private val context: Context) {
    companion object {
        private val KEY_LOGGED_IN = booleanPreferencesKey("session_logged_in")
        private val KEY_AUTH_METHOD = stringPreferencesKey("session_auth_method")
        private val KEY_IDENTIFIER = stringPreferencesKey("session_identifier")
        private val KEY_PATIENT_ID = stringPreferencesKey("session_patient_id")
        private val KEY_SESSION_TOKEN = stringPreferencesKey("session_token")
        private val KEY_EXPIRES_AT = longPreferencesKey("session_expires_at")
        private val KEY_REMEMBER_ME = booleanPreferencesKey("session_remember_me")
        private val KEY_IS_DEMO = booleanPreferencesKey("session_is_demo")

        private val KEY_FONT_SCALE = floatPreferencesKey("pref_font_scale")
        private val KEY_HIGH_CONTRAST = booleanPreferencesKey("pref_high_contrast")
        private val KEY_MANUAL_DISTRICT = stringPreferencesKey("pref_manual_district")

        private val KEY_NOTIF_MEDS = booleanPreferencesKey("notif_meds")
        private val KEY_NOTIF_APPT = booleanPreferencesKey("notif_appt")
        private val KEY_NOTIF_MEALS = booleanPreferencesKey("notif_meals")
        private val KEY_NOTIF_GENERAL = booleanPreferencesKey("notif_general")
        private val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider_id")
        private val KEY_ACCESS_CONSENT = booleanPreferencesKey("prelogin_access_consent")
    }

    suspend fun saveSession(session: AuthSession) {
        context.sukamDataStore.edit { prefs ->
            prefs[KEY_LOGGED_IN] = session.isLoggedIn && session.rememberMe
            prefs[KEY_AUTH_METHOD] = session.authMethod
            prefs[KEY_IDENTIFIER] = session.userIdentifier
            prefs[KEY_PATIENT_ID] = session.patientId
            prefs[KEY_SESSION_TOKEN] = session.sessionToken
            prefs[KEY_EXPIRES_AT] = session.expiresAtMs
            prefs[KEY_REMEMBER_ME] = session.rememberMe
            prefs[KEY_IS_DEMO] = session.isDemoMode
        }
    }

    suspend fun loadValidSession(nowMs: Long = System.currentTimeMillis()): AuthSession? {
        return context.sukamDataStore.data.map { prefs ->
            val loggedIn = prefs[KEY_LOGGED_IN] ?: false
            val rememberMe = prefs[KEY_REMEMBER_ME] ?: false
            val expiresAt = prefs[KEY_EXPIRES_AT] ?: 0L
            val patientId = prefs[KEY_PATIENT_ID] ?: ""
            val token = prefs[KEY_SESSION_TOKEN] ?: ""
            if (loggedIn && rememberMe && patientId.isNotBlank() && token.isNotBlank() && expiresAt > nowMs) {
                AuthSession(
                    isLoggedIn = true,
                    authMethod = prefs[KEY_AUTH_METHOD] ?: "Email",
                    userIdentifier = prefs[KEY_IDENTIFIER] ?: "",
                    patientId = patientId,
                    sessionToken = token,
                    expiresAtMs = expiresAt,
                    rememberMe = true,
                    isDemoMode = prefs[KEY_IS_DEMO] ?: false
                )
            } else {
                null
            }
        }.first()
    }

    suspend fun clearSession() {
        context.sukamDataStore.edit { prefs ->
            prefs[KEY_LOGGED_IN] = false
            prefs[KEY_SESSION_TOKEN] = ""
            prefs[KEY_EXPIRES_AT] = 0L
            prefs[KEY_PATIENT_ID] = ""
            prefs[KEY_IS_DEMO] = false
        }
    }

    suspend fun saveAccessibility(prefsValue: AccessibilityPreferences) {
        context.sukamDataStore.edit { prefs ->
            prefs[KEY_FONT_SCALE] = prefsValue.fontScale
            prefs[KEY_HIGH_CONTRAST] = prefsValue.highContrast
        }
    }

    suspend fun loadAccessibility(): AccessibilityPreferences {
        return context.sukamDataStore.data.map { prefs ->
            AccessibilityPreferences(
                fontScale = prefs[KEY_FONT_SCALE] ?: 1.0f,
                highContrast = prefs[KEY_HIGH_CONTRAST] ?: false,
                largeTouchTargets = true
            )
        }.first()
    }

    suspend fun saveNotificationPreferences(notif: NotificationPreferences) {
        context.sukamDataStore.edit { prefs ->
            prefs[KEY_NOTIF_MEDS] = notif.medicationsEnabled
            prefs[KEY_NOTIF_APPT] = notif.appointmentsEnabled
            prefs[KEY_NOTIF_MEALS] = notif.mealRemindersEnabled
            prefs[KEY_NOTIF_GENERAL] = notif.generalUpdatesEnabled
        }
    }

    suspend fun loadNotificationPreferences(): NotificationPreferences {
        return context.sukamDataStore.data.map { prefs ->
            NotificationPreferences(
                medicationsEnabled = prefs[KEY_NOTIF_MEDS] ?: true,
                appointmentsEnabled = prefs[KEY_NOTIF_APPT] ?: true,
                mealRemindersEnabled = prefs[KEY_NOTIF_MEALS] ?: true,
                generalUpdatesEnabled = prefs[KEY_NOTIF_GENERAL] ?: true
            )
        }.first()
    }

    suspend fun saveManualDistrict(district: String) {
        context.sukamDataStore.edit { prefs -> prefs[KEY_MANUAL_DISTRICT] = district }
    }

    suspend fun loadManualDistrict(): String {
        return context.sukamDataStore.data.map { prefs -> prefs[KEY_MANUAL_DISTRICT] ?: "Chennai" }.first()
    }

    suspend fun savePreferredAiProvider(providerId: String) {
        context.sukamDataStore.edit { prefs -> prefs[KEY_AI_PROVIDER] = providerId }
    }

    suspend fun loadPreferredAiProvider(): String {
        return context.sukamDataStore.data.map { prefs -> prefs[KEY_AI_PROVIDER] ?: "groq" }.first()
    }

    suspend fun savePreLoginAccessConsent(accepted: Boolean) {
        context.sukamDataStore.edit { prefs -> prefs[KEY_ACCESS_CONSENT] = accepted }
    }

    suspend fun loadPreLoginAccessConsent(): Boolean {
        return context.sukamDataStore.data.map { prefs -> prefs[KEY_ACCESS_CONSENT] ?: false }.first()
    }
}
