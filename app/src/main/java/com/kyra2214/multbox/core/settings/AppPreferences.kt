package com.kyra2214.multbox.core.settings

import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

/** App-wide preferences. Contains no credentials, cookies, tokens or conversation content. */
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Off by default. Applies the next time a Box is opened. */
    val thirdPartyCookiesEnabled: Boolean = false
)

interface PreferencesStore {
    val preferences: StateFlow<AppPreferences>
    fun setThemeMode(mode: ThemeMode)
    fun setThirdPartyCookiesEnabled(enabled: Boolean)
}
