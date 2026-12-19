package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.htzkSettingsDataStore by preferencesDataStore(name = "htzk_settings")

enum class ThemeMode(val storageKey: String, val label: String) {
    DARK("dark", "Tối"),
    LIGHT("light", "Sáng"),
    SYSTEM("system", "Hệ thống");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

enum class AppLanguage(
    val storageKey: String,
    val nativeLabel: String,
    val shortCode: String
) {
    VI("vi", "Tiếng Việt", "VI"),
    EN("en", "English", "EN");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.storageKey == key } ?: VI
    }
}

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")

    val themeModeFlow: Flow<ThemeMode> = context.applicationContext.htzkSettingsDataStore.data
        .map { prefs -> ThemeMode.fromKey(prefs[themeModeKey]) }

    val languageFlow: Flow<AppLanguage> = context.applicationContext.htzkSettingsDataStore.data
        .map { prefs -> AppLanguage.fromKey(prefs[languageKey]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.htzkSettingsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.storageKey
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.applicationContext.htzkSettingsDataStore.edit { prefs ->
            prefs[languageKey] = language.storageKey
        }
    }
}
