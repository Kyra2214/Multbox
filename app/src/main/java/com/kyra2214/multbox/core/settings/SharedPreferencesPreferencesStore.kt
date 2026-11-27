package com.kyra2214.multbox.core.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferences live in app-private SharedPreferences, not in Room, so the theme is available
 * even when the database needs recovery and no schema migration is required.
 */
class SharedPreferencesPreferencesStore(context: Context) : PreferencesStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override val preferences: StateFlow<AppPreferences> = state.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
        state.value = state.value.copy(themeMode = mode)
    }

    override fun setThirdPartyCookiesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_THIRD_PARTY_COOKIES, enabled).apply()
        state.value = state.value.copy(thirdPartyCookiesEnabled = enabled)
    }

    private fun read(): AppPreferences = AppPreferences(
        themeMode = ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)),
        thirdPartyCookiesEnabled = prefs.getBoolean(KEY_THIRD_PARTY_COOKIES, false)
    )

    private companion object {
        const val FILE = "multbox_app_preferences"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THIRD_PARTY_COOKIES = "third_party_cookies"
    }
}
