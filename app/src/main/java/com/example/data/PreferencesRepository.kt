package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bluedeck_prefs")

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("白天模式"),
    DARK("深色模式");

    companion object {
        fun fromName(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class AppThemeColor(val label: String) {
    SLATE("石板灰"),
    BLUE("沉稳蓝"),
    GREEN("松林绿"),
    AMBER("暖棕黄"),
    INDIGO("靛蓝"),
    CRIMSON("砖红"),
    CUSTOM("自定义");

    companion object {
        fun fromName(name: String?): AppThemeColor =
            entries.firstOrNull { it.name == name } ?: SLATE
    }
}

const val DEFAULT_CUSTOM_COLOR_ARGB: Int = 0xFF2563EB.toInt()

data class TouchpadSettings(
    val pointerSensitivity: Float = 1.4f,
    val scrollSensitivity: Float = 1.2f,
    val naturalScroll: Boolean = false,
    val tapToClick: Boolean = true,
    val hapticFeedback: Boolean = true,
    val seededInitialData: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val themeColor: AppThemeColor = AppThemeColor.SLATE,
    val customThemeColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB
)

class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.dataStore

    private object Keys {
        val POINTER_SENSITIVITY = floatPreferencesKey("pointer_sensitivity")
        val SCROLL_SENSITIVITY = floatPreferencesKey("scroll_sensitivity")
        val NATURAL_SCROLL = booleanPreferencesKey("natural_scroll")
        val TAP_TO_CLICK = booleanPreferencesKey("tap_to_click")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SEEDED_INITIAL = booleanPreferencesKey("seeded_initial_v1")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val CUSTOM_THEME_COLOR_ARGB = intPreferencesKey("custom_theme_color_argb")
    }

    val settingsFlow: Flow<TouchpadSettings> = dataStore.data.map { prefs ->
        TouchpadSettings(
            pointerSensitivity = prefs[Keys.POINTER_SENSITIVITY] ?: 1.4f,
            scrollSensitivity = prefs[Keys.SCROLL_SENSITIVITY] ?: 1.2f,
            naturalScroll = prefs[Keys.NATURAL_SCROLL] ?: false,
            tapToClick = prefs[Keys.TAP_TO_CLICK] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            seededInitialData = prefs[Keys.SEEDED_INITIAL] ?: false,
            themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE]),
            themeColor = AppThemeColor.fromName(prefs[Keys.THEME_COLOR]),
            customThemeColorArgb = prefs[Keys.CUSTOM_THEME_COLOR_ARGB] ?: DEFAULT_CUSTOM_COLOR_ARGB
        )
    }

    suspend fun updatePointerSensitivity(value: Float) {
        dataStore.edit { it[Keys.POINTER_SENSITIVITY] = value.coerceIn(0.4f, 3.0f) }
    }

    suspend fun updateScrollSensitivity(value: Float) {
        dataStore.edit { it[Keys.SCROLL_SENSITIVITY] = value.coerceIn(0.4f, 3.0f) }
    }

    suspend fun setNaturalScroll(enabled: Boolean) {
        dataStore.edit { it[Keys.NATURAL_SCROLL] = enabled }
    }

    suspend fun setTapToClick(enabled: Boolean) {
        dataStore.edit { it[Keys.TAP_TO_CLICK] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeColor(color: AppThemeColor) {
        dataStore.edit { it[Keys.THEME_COLOR] = color.name }
    }

    suspend fun setCustomThemeColor(argb: Int) {
        dataStore.edit {
            it[Keys.CUSTOM_THEME_COLOR_ARGB] = argb
            it[Keys.THEME_COLOR] = AppThemeColor.CUSTOM.name
        }
    }

    suspend fun markSeeded() {
        dataStore.edit { it[Keys.SEEDED_INITIAL] = true }
    }
}
