package com.pivotbrowser.app.browser

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val id: String,
    val url: String,
    val title: String,
    val timestampMs: Long
)

object HistoryStorage {
    private const val KEY_HISTORY = "browsing_history_json"
    private const val FIELD_ID = "id"
    private const val FIELD_URL = "url"
    private const val FIELD_TITLE = "title"
    private const val FIELD_TIMESTAMP = "timestampMs"
    const val DEFAULT_MAX_ENTRIES = 200

    fun recordVisit(
        existing: List<HistoryEntry>,
        url: String,
        title: String,
        timestampMs: Long,
        id: String,
        maxEntries: Int = DEFAULT_MAX_ENTRIES
    ): List<HistoryEntry> {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty() || trimmedUrl.startsWith("about:", ignoreCase = true)) {
            return existing
        }

        val resolvedTitle = UrlUtils.displayTitle(title, trimmedUrl)
        val entry = HistoryEntry(
            id = id,
            url = trimmedUrl,
            title = resolvedTitle,
            timestampMs = timestampMs
        )

        val updated = mutableListOf<HistoryEntry>()
        if (existing.firstOrNull()?.url == trimmedUrl) {
            updated.add(entry)
            updated.addAll(existing.drop(1))
        } else {
            updated.add(entry)
            updated.addAll(existing)
        }
        return if (updated.size > maxEntries) updated.take(maxEntries) else updated
    }

    fun removeEntry(existing: List<HistoryEntry>, id: String): List<HistoryEntry> {
        return existing.filterNot { it.id == id }
    }

    fun serialize(entries: List<HistoryEntry>): String {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
            obj.put(FIELD_ID, entry.id)
            obj.put(FIELD_URL, entry.url)
            obj.put(FIELD_TITLE, entry.title)
            obj.put(FIELD_TIMESTAMP, entry.timestampMs)
            array.put(obj)
        }
        return array.toString()
    }

    fun deserialize(json: String?): List<HistoryEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val entries = mutableListOf<HistoryEntry>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                val url = obj.optString(FIELD_URL).takeIf { it.isNotBlank() } ?: continue
                val title = obj.optString(FIELD_TITLE).ifBlank { UrlUtils.displayTitle(null, url) }
                val timestamp = obj.optLong(FIELD_TIMESTAMP, 0L)
                entries.add(HistoryEntry(id = id, url = url, title = title, timestampMs = timestamp))
            }
            entries
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun load(prefs: SharedPreferences): List<HistoryEntry> {
        return deserialize(prefs.getString(KEY_HISTORY, null))
    }

    fun save(prefs: SharedPreferences, entries: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, serialize(entries)).apply()
    }

    fun clear(prefs: SharedPreferences) {
        prefs.edit().remove(KEY_HISTORY).apply()
    }
}
