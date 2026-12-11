package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "relay_theme_prefs")

enum class AppThemeMode(
    val displayName: String,
    val subtitle: String,
) {
    SYSTEM("تلقائي", "حسب إعداد الجهاز"),
    LIGHT("فاتح", "إضاءة نهارية ناعمة"),
    DARK("داكن", "سليت ليلي مريح"),
    CYBER_NEON("نيون سايبر", "النمط الثالث • AMOLED متوهج");

    fun next(): AppThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> CYBER_NEON
        CYBER_NEON -> SYSTEM
    }

    companion object {
        fun safeValueOf(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

object ThemePreferences {
    private val KEY_THEME_MODE = stringPreferencesKey("app_theme_mode")

    fun observeThemeMode(context: Context): Flow<AppThemeMode> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            AppThemeMode.safeValueOf(prefs[KEY_THEME_MODE])
        }

    suspend fun setThemeMode(context: Context, mode: AppThemeMode) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }
}
