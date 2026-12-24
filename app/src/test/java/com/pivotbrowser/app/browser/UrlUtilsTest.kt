package com.pivotbrowser.app.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `preserves explicit schemes`() {
        assertEquals("https://example.com", UrlUtils.normalizeInput("https://example.com"))
        assertEquals("http://example.com/test", UrlUtils.normalizeInput("http://example.com/test"))
        assertEquals("about:blank", UrlUtils.normalizeInput("about:blank"))
    }

    @Test
    fun `prepends scheme for domains localhost and ipv4`() {
        assertEquals("https://example.com", UrlUtils.normalizeInput("example.com"))
        assertEquals("https://sub.example.com/path", UrlUtils.normalizeInput("sub.example.com/path"))
        assertEquals("http://localhost:8080", UrlUtils.normalizeInput("localhost:8080"))
        assertEquals("http://192.168.1.10/status", UrlUtils.normalizeInput("192.168.1.10/status"))
    }

    @Test
    fun `falls back to google search for queries`() {
        assertEquals(
            "https://www.google.com/search?q=android+split+screen",
            UrlUtils.normalizeInput("android split screen")
        )
    }

    @Test
    fun `blank input returns default home url`() {
        assertEquals(UrlUtils.DEFAULT_HOME_URL, UrlUtils.normalizeInput("   "))
    }

    @Test
    fun `display title falls back to host`() {
        assertEquals("Example Title", UrlUtils.displayTitle("Example Title", "https://www.example.com"))
        assertEquals("example.com", UrlUtils.displayTitle("  ", "https://www.example.com/page"))
    }
}
