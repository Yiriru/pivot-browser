package com.pivotbrowser.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarScrollControllerTest {

    @Test
    fun `hides on scroll down and clamps to negative height`() {
        val controller = ToolbarScrollController(toolbarHeightPx = 100f)
        assertEquals(-40f, controller.onScroll(dy = 40, scrollY = 40))
        assertEquals(-100f, controller.onScroll(dy = 90, scrollY = 130))
    }

    @Test
    fun `reveals on scroll up and clamps to zero`() {
        val controller = ToolbarScrollController(toolbarHeightPx = 100f)
        controller.onScroll(dy = 100, scrollY = 200)
        assertEquals(-70f, controller.onScroll(dy = -30, scrollY = 170))
        assertEquals(0f, controller.onScroll(dy = -100, scrollY = 70))
    }

    @Test
    fun `stays revealed when pinned or at top`() {
        val controller = ToolbarScrollController(toolbarHeightPx = 100f)
        controller.onScroll(dy = 80, scrollY = 100)
        assertEquals(0f, controller.onScroll(dy = 20, scrollY = 0))

        controller.isPinned = true
        assertEquals(0f, controller.onScroll(dy = 60, scrollY = 200))
    }
}
