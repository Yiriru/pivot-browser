package com.pivotbrowser.app.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStorageTest {

    @Test
    fun `recordVisit prepends newest and deduplicates consecutive url`() {
        val first = HistoryStorage.recordVisit(
            existing = emptyList(),
            url = "https://example.com",
            title = "Example",
            timestampMs = 1000L,
            id = "h1"
        )
        assertEquals(1, first.size)
        assertEquals("h1", first.first().id)

        val deduped = HistoryStorage.recordVisit(
            existing = first,
            url = "https://example.com",
            title = "Example Updated",
            timestampMs = 2000L,
            id = "h2"
        )
        assertEquals(1, deduped.size)
        assertEquals("h2", deduped.first().id)
        assertEquals("Example Updated", deduped.first().title)

        val second = HistoryStorage.recordVisit(
            existing = deduped,
            url = "https://google.com",
            title = "Google",
            timestampMs = 3000L,
            id = "h3"
        )
        assertEquals(2, second.size)
        assertEquals("https://google.com", second.first().url)
    }

    @Test
    fun `recordVisit ignores blank and about urls and respects maxEntries`() {
        val empty = HistoryStorage.recordVisit(emptyList(), "about:blank", "Blank", 1L, "h1")
        assertTrue(empty.isEmpty())

        var list = emptyList<HistoryEntry>()
        for (i in 1..5) {
            list = HistoryStorage.recordVisit(list, "https://site$i.com", "Site $i", i.toLong(), "h$i", maxEntries = 3)
        }
        assertEquals(3, list.size)
        assertEquals("https://site5.com", list.first().url)
        assertEquals("https://site3.com", list.last().url)
    }

    @Test
    fun `removeEntry and json round trip work`() {
        val entries = listOf(
            HistoryEntry("h1", "https://one.com", "One", 10L),
            HistoryEntry("h2", "https://two.com", "Two", 20L)
        )
        val restored = HistoryStorage.deserialize(HistoryStorage.serialize(entries))
        assertEquals(entries, restored)

        val removed = HistoryStorage.removeEntry(restored, "h1")
        assertEquals(1, removed.size)
        assertEquals("h2", removed.first().id)

        assertTrue(HistoryStorage.deserialize("{not json").isEmpty())
    }
}
