package com.pivotbrowser.app.ui

class ToolbarScrollController(private val toolbarHeightPx: Float) {
    var currentOffsetPx: Float = 0f
        private set

    var isPinned: Boolean = false

    fun onScroll(dy: Int, scrollY: Int): Float {
        if (isPinned || scrollY <= 0) {
            currentOffsetPx = 0f
            return currentOffsetPx
        }
        currentOffsetPx = (currentOffsetPx - dy).coerceIn(-toolbarHeightPx, 0f)
        return currentOffsetPx
    }

    fun reveal(): Float {
        currentOffsetPx = 0f
        return currentOffsetPx
    }
}
