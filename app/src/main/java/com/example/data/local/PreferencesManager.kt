package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "apni_sawari_prefs")

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val role: UserRole = UserRole.PASSENGER,
    val hasCompletedOnboarding: Boolean = false,
    val largeSimpleMode: Boolean = false,
    val darkTheme: Boolean = false,
    val activeCityId: String = "lahore",
    val activeDriverId: Long = 0L,
    val activePassengerId: Long = 0L,
    val isTestMode: Boolean = false,
    val ownerSessionUid: String? = null
)

class PreferencesManager(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val ROLE = stringPreferencesKey("role")
        val ONBOARDED = booleanPreferencesKey("has_onboarded")
        val LARGE_MODE = booleanPreferencesKey("large_simple_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CITY_ID = stringPreferencesKey("active_city_id")
        val DRIVER_ID = stringPreferencesKey("active_driver_id")
        val PASSENGER_ID = stringPreferencesKey("active_passenger_id")
        val TEST_MODE = booleanPreferencesKey("is_test_mode")
        val OWNER_SESSION_UID = stringPreferencesKey("owner_session_uid")
    }

    val preferencesFlow: Flow<UserPreferences> = appContext.dataStore.data.map { prefs ->
        val lang = when (prefs[Keys.LANGUAGE]) {
            AppLanguage.URDU.name -> AppLanguage.URDU
            else -> AppLanguage.ENGLISH
        }
        // Public role is strictly PASSENGER or DRIVER; OWNER is session-only via secret login
        val role = when (prefs[Keys.ROLE]) {
            UserRole.DRIVER.name -> UserRole.DRIVER
            else -> UserRole.PASSENGER
        }
        UserPreferences(
            language = lang,
            role = role,
            hasCompletedOnboarding = prefs[Keys.ONBOARDED] ?: false,
            largeSimpleMode = prefs[Keys.LARGE_MODE] ?: false,
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            activeCityId = prefs[Keys.CITY_ID] ?: "lahore",
            activeDriverId = prefs[Keys.DRIVER_ID]?.toLongOrNull() ?: 0L,
            activePassengerId = prefs[Keys.PASSENGER_ID]?.toLongOrNull() ?: 0L,
            isTestMode = prefs[Keys.TEST_MODE] ?: false,
            ownerSessionUid = prefs[Keys.OWNER_SESSION_UID]
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setRole(role: UserRole) {
        val safeRole = if (role == UserRole.DRIVER) UserRole.DRIVER else UserRole.PASSENGER
        appContext.dataStore.edit { it[Keys.ROLE] = safeRole.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        appContext.dataStore.edit { it[Keys.ONBOARDED] = completed }
    }

    suspend fun completeOnboarding(language: AppLanguage, role: UserRole) {
        val safeRole = if (role == UserRole.DRIVER) UserRole.DRIVER else UserRole.PASSENGER
        appContext.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.name
            prefs[Keys.ROLE] = safeRole.name
            prefs[Keys.ONBOARDED] = true
        }
    }

    suspend fun setLargeSimpleMode(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.LARGE_MODE] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setActiveCity(cityId: String) {
        appContext.dataStore.edit { it[Keys.CITY_ID] = cityId }
    }

    suspend fun setActiveDriverId(driverId: Long) {
        appContext.dataStore.edit { it[Keys.DRIVER_ID] = driverId.toString() }
    }

    suspend fun setActivePassengerId(passengerId: Long) {
        appContext.dataStore.edit { it[Keys.PASSENGER_ID] = passengerId.toString() }
    }

    suspend fun setTestMode(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.TEST_MODE] = enabled }
    }

    suspend fun setOwnerSessionUid(uid: String?) {
        appContext.dataStore.edit { prefs ->
            if (uid.isNullOrBlank()) {
                prefs.remove(Keys.OWNER_SESSION_UID)
            } else {
                prefs[Keys.OWNER_SESSION_UID] = uid
            }
        }
    }

    suspend fun clearAccountSession() {
        appContext.dataStore.edit { prefs ->
            prefs.remove(Keys.ONBOARDED)
            prefs.remove(Keys.ROLE)
            prefs.remove(Keys.DRIVER_ID)
            prefs.remove(Keys.PASSENGER_ID)
            prefs.remove(Keys.OWNER_SESSION_UID)
            prefs.remove(Keys.TEST_MODE)
        }
    }
}
