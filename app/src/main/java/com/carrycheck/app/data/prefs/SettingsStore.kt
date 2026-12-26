package com.carrycheck.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.carrycheck.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "carrycheck_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val ongoingNotificationEnabled: Boolean = true,
    val homeWifiReminderEnabled: Boolean = false,
    val homeWifiSsid: String = "",
    val fallbackAnyWifiWhenNoLocation: Boolean = true,
    val lastHomeWifiAlertAt: Long = 0L,
    val lastWeatherCity: String = "",
    val aiBaseUrl: String = "https://api.deepseek.com/v1",
    val aiApiKey: String = "",
    val aiModel: String = "deepseek-chat"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONGOING_NOTIF = booleanPreferencesKey("ongoing_notif")
        val HOME_WIFI_ENABLED = booleanPreferencesKey("home_wifi_enabled")
        val HOME_WIFI_SSID = stringPreferencesKey("home_wifi_ssid")
        val FALLBACK_ANY_WIFI = booleanPreferencesKey("fallback_any_wifi")
        val LAST_HOME_WIFI_ALERT = longPreferencesKey("last_home_wifi_alert")
        val LAST_WEATHER_CITY = stringPreferencesKey("last_weather_city")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            ongoingNotificationEnabled = prefs[Keys.ONGOING_NOTIF] ?: true,
            homeWifiReminderEnabled = prefs[Keys.HOME_WIFI_ENABLED] ?: false,
            homeWifiSsid = prefs[Keys.HOME_WIFI_SSID] ?: "",
            fallbackAnyWifiWhenNoLocation = prefs[Keys.FALLBACK_ANY_WIFI] ?: true,
            lastHomeWifiAlertAt = prefs[Keys.LAST_HOME_WIFI_ALERT] ?: 0L,
            lastWeatherCity = prefs[Keys.LAST_WEATHER_CITY] ?: "",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "https://api.deepseek.com/v1",
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiModel = prefs[Keys.AI_MODEL] ?: "deepseek-chat"
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOngoingNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ONGOING_NOTIF] = enabled }
    }

    suspend fun setHomeWifiConfig(enabled: Boolean, ssid: String, fallbackAnyWifi: Boolean) {
        context.dataStore.edit {
            it[Keys.HOME_WIFI_ENABLED] = enabled
            it[Keys.HOME_WIFI_SSID] = ssid.trim()
            it[Keys.FALLBACK_ANY_WIFI] = fallbackAnyWifi
        }
    }

    suspend fun markHomeWifiAlertSent(nowMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_HOME_WIFI_ALERT] = nowMillis }
    }

    suspend fun setLastWeatherCity(city: String) {
        context.dataStore.edit { it[Keys.LAST_WEATHER_CITY] = city.trim() }
    }

    suspend fun setAiConfig(baseUrl: String, apiKey: String, model: String) {
        context.dataStore.edit {
            it[Keys.AI_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.AI_API_KEY] = apiKey.trim()
            it[Keys.AI_MODEL] = model.trim()
        }
    }
}
