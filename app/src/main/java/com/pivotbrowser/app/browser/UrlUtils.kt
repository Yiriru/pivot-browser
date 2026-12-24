package com.pivotbrowser.app.browser

import java.net.URI
import java.net.URLEncoder

object UrlUtils {
    const val DEFAULT_HOME_URL = "https://www.google.com"
    private const val GOOGLE_SEARCH_PREFIX = "https://www.google.com/search?q="

    private val IPV4_REGEX = Regex(
        """^((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)(:\d+)?(/.*)?$"""
    )
    private val LOCALHOST_REGEX = Regex("""^localhost(:\d+)?(/.*)?$""", RegexOption.IGNORE_CASE)
    private val DOMAIN_REGEX = Regex("""^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:\d+)?(/.*)?$""")

    fun normalizeInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return DEFAULT_HOME_URL

        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:")) {
            return trimmed
        }

        if (!trimmed.any { it.isWhitespace() }) {
            if (LOCALHOST_REGEX.matches(trimmed) || IPV4_REGEX.matches(trimmed)) {
                return "http://$trimmed"
            }
            if (DOMAIN_REGEX.matches(trimmed)) {
                return "https://$trimmed"
            }
        }

        return GOOGLE_SEARCH_PREFIX + URLEncoder.encode(trimmed, "UTF-8")
    }

    fun displayTitle(title: String?, url: String): String {
        val trimmedTitle = title?.trim()
        if (!trimmedTitle.isNullOrEmpty()) return trimmedTitle
        return try {
            val host = URI(url).host
            if (!host.isNullOrBlank()) host.removePrefix("www.") else url
        } catch (_: Exception) {
            url
        }
    }
}
