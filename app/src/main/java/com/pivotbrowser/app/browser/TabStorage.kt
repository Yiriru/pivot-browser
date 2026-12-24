package com.pivotbrowser.app.browser

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object TabStorage {
    private const val KEY_TAB_SESSION = "tab_session_json"
    private const val FIELD_ACTIVE_TAB_ID = "activeTabId"
    private const val FIELD_TABS = "tabs"
    private const val FIELD_ID = "id"
    private const val FIELD_URL = "url"
    private const val FIELD_TITLE = "title"
    private const val FIELD_DESKTOP = "isDesktopMode"

    fun serialize(session: TabSession): String {
        val root = JSONObject()
        if (session.activeTabId != null) {
            root.put(FIELD_ACTIVE_TAB_ID, session.activeTabId)
        } else {
            root.put(FIELD_ACTIVE_TAB_ID, JSONObject.NULL)
        }

        val tabsArray = JSONArray()
        for (tab in session.tabs) {
            val obj = JSONObject()
            obj.put(FIELD_ID, tab.id)
            obj.put(FIELD_URL, tab.url)
            obj.put(FIELD_TITLE, tab.title)
            obj.put(FIELD_DESKTOP, tab.isDesktopMode)
            tabsArray.put(obj)
        }
        root.put(FIELD_TABS, tabsArray)
        return root.toString()
    }

    fun deserialize(json: String?): TabSession {
        if (json.isNullOrBlank()) {
            return TabSession(emptyList(), null)
        }
        return try {
            val root = JSONObject(json)
            val tabsArray = root.optJSONArray(FIELD_TABS) ?: return TabSession(emptyList(), null)
            val tabs = mutableListOf<TabRecord>()
            for (i in 0 until tabsArray.length()) {
                val obj = tabsArray.optJSONObject(i) ?: continue
                val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                val url = obj.optString(FIELD_URL).ifBlank { UrlUtils.DEFAULT_HOME_URL }
                val title = obj.optString(FIELD_TITLE).ifBlank { UrlUtils.displayTitle(null, url) }
                val isDesktop = obj.optBoolean(FIELD_DESKTOP, false)
                tabs.add(TabRecord(id = id, url = url, title = title, isDesktopMode = isDesktop))
            }

            val rawActive = if (root.isNull(FIELD_ACTIVE_TAB_ID)) null else root.optString(FIELD_ACTIVE_TAB_ID)
            val activeId = when {
                rawActive != null && tabs.any { it.id == rawActive } -> rawActive
                tabs.isNotEmpty() -> tabs.first().id
                else -> null
            }
            TabSession(tabs = tabs, activeTabId = activeId)
        } catch (_: Exception) {
            TabSession(emptyList(), null)
        }
    }

    fun load(prefs: SharedPreferences): TabSession {
        return deserialize(prefs.getString(KEY_TAB_SESSION, null))
    }

    fun save(prefs: SharedPreferences, session: TabSession) {
        prefs.edit().putString(KEY_TAB_SESSION, serialize(session)).apply()
    }
}
