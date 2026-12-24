package com.pivotbrowser.app.browser

data class TabRecord(
    val id: String,
    val url: String,
    val title: String,
    val isDesktopMode: Boolean = false
)

data class TabSession(
    val tabs: List<TabRecord>,
    val activeTabId: String?
)
