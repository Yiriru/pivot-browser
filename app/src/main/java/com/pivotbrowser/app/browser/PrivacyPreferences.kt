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

    companion object {
        private const val KEY_ACCEPT_COOKIES = "privacy_accept_cookies"
        private const val KEY_THIRD_PARTY_COOKIES = "privacy_third_party_cookies"
        private const val KEY_SAVE_HISTORY = "privacy_save_history"
    }
}
