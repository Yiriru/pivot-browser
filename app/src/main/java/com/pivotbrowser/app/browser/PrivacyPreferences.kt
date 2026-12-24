package com.pivotbrowser.app.browser

import android.content.SharedPreferences

class PrivacyPreferences(private val prefs: SharedPreferences) {
    var acceptCookies: Boolean
        get() = prefs.getBoolean(KEY_ACCEPT_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_ACCEPT_COOKIES, value).apply()

    var acceptThirdPartyCookies: Boolean
        get() = prefs.getBoolean(KEY_THIRD_PARTY_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_THIRD_PARTY_COOKIES, value).apply()

    var saveHistory: Boolean
        get() = prefs.getBoolean(KEY_SAVE_HISTORY, true)
        set(value) = prefs.edit().putBoolean(KEY_SAVE_HISTORY, value).apply()

    var darkenWebsites: Boolean
        get() = prefs.getBoolean(KEY_DARKEN_WEBSITES, false)
        set(value) = prefs.edit().putBoolean(KEY_DARKEN_WEBSITES, value).apply()

    fun isDarkUiEnabled(systemDarkDefault: Boolean): Boolean {
        return prefs.getBoolean(KEY_UI_DARK_MODE, systemDarkDefault)
    }

    fun setDarkUiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_UI_DARK_MODE, enabled).apply()
    }

    companion object {
        private const val KEY_ACCEPT_COOKIES = "privacy_accept_cookies"
        private const val KEY_THIRD_PARTY_COOKIES = "privacy_third_party_cookies"
        private const val KEY_SAVE_HISTORY = "privacy_save_history"
        private const val KEY_UI_DARK_MODE = "ui_dark_mode"
        private const val KEY_DARKEN_WEBSITES = "ui_darken_websites"
    }
}
