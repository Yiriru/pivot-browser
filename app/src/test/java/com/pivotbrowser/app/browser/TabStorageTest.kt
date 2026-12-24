package com.pivotbrowser.app.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabStorageTest {

    @Test
    fun `round trip serializes and deserializes session`() {
        val original = TabSession(
            tabs = listOf(
                TabRecord(id = "t1", url = "https://www.google.com", title = "Google", isDesktopMode = false),
                TabRecord(id = "t2", url = "https://example.com", title = "Example", isDesktopMode = true)
            ),
            activeTabId = "t2"
        )

        val json = TabStorage.serialize(original)
        val restored = TabStorage.deserialize(json)

        assertEquals(original, restored)
    }

    @Test
    fun `handles null blank and corrupt json gracefully`() {
        assertTrue(TabStorage.deserialize(null).tabs.isEmpty())
        assertNull(TabStorage.deserialize(null).activeTabId)
        assertTrue(TabStorage.deserialize("   ").tabs.isEmpty())
        assertTrue(TabStorage.deserialize("{invalid json").tabs.isEmpty())
    }
}
