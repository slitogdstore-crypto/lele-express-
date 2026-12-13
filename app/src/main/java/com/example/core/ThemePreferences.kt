package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) {
    LIGHT("Terang"),
    DARK("Gelap"),
    SYSTEM("Otomatis")
}

private val Context.themeDataStore by preferencesDataStore(name = "leleku_theme_prefs")
private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")

class ThemePreferences(context: Context) {
    private val appContext = context.applicationContext

    val themeModeFlow: Flow<ThemeMode> = appContext.themeDataStore.data.map { prefs ->
        val raw = prefs[THEME_MODE_KEY]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.themeDataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = mode.name
        }
    }
}
