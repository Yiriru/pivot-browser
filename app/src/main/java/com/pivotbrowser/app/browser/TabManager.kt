package com.pivotbrowser.app.browser

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.UUID

class TabManager(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val privacyPrefs: PrivacyPreferences,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onActiveTabChanged(tab: TabRecord, webView: PivotWebView)
        fun onTabListChanged(tabs: List<TabRecord>, activeTabId: String?)
        fun onPageProgress(progress: Int)
        fun onPageMetaUpdated(url: String, title: String, isLoading: Boolean?)
        fun onPageVisited(url: String, title: String)
        fun onShowFullscreenView(view: View, callback: WebChromeClient.CustomViewCallback)
        fun onHideFullscreenView()
    }

    private val tabs = mutableListOf<TabRecord>()
    private val webViews = mutableMapOf<String, PivotWebView>()
    private var activeTabId: String? = null

    fun restoreOrCreateDefault() {
        val restored = TabStorage.load(prefs)
        tabs.clear()
        if (restored.tabs.isNotEmpty()) {
            tabs.addAll(restored.tabs)
            activeTabId = restored.activeTabId ?: restored.tabs.first().id
        } else {
            val defaultTab = TabRecord(
                id = UUID.randomUUID().toString(),
                url = UrlUtils.DEFAULT_HOME_URL,
                title = "Google"
            )
            tabs.add(defaultTab)
            activeTabId = defaultTab.id
        }
        val targetId = activeTabId ?: return
        selectTab(targetId)
    }

    fun createTab(url: String = UrlUtils.DEFAULT_HOME_URL, select: Boolean = true): TabRecord {
        val normalized = UrlUtils.normalizeInput(url)
        val record = TabRecord(
            id = UUID.randomUUID().toString(),
            url = normalized,
            title = UrlUtils.displayTitle(null, normalized)
        )
        tabs.add(record)
        persist()
        callbacks.onTabListChanged(getAllTabs(), activeTabId)
        if (select) {
            selectTab(record.id)
        }
        return record
    }

    fun selectTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return

        activeTabId = id
        val record = tabs[index]
        val existing = webViews[id]
        val webView = if (existing != null) {
            existing
        } else {
            val created = createWebView(record)
            webViews[id] = created
            created.loadUrl(record.url)
            created
        }

        persist()
        callbacks.onTabListChanged(getAllTabs(), activeTabId)
        callbacks.onActiveTabChanged(record, webView)
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return

        tabs.removeAt(index)
        webViews.remove(id)?.apply {
            (parent as? ViewGroup)?.removeView(this)
            stopLoading()
            destroy()
        }

        if (tabs.isEmpty()) {
            createTab(UrlUtils.DEFAULT_HOME_URL, select = true)
            return
        }

        if (activeTabId == id) {
            val nextIndex = index.coerceAtMost(tabs.lastIndex)
            selectTab(tabs[nextIndex].id)
        } else {
            persist()
            callbacks.onTabListChanged(getAllTabs(), activeTabId)
        }
    }

    fun toggleDesktopMode(): Boolean {
        val id = activeTabId ?: return false
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return false

        val updated = tabs[index].copy(isDesktopMode = !tabs[index].isDesktopMode)
        tabs[index] = updated
        webViews[id]?.apply {
            applyBrowserSettings(updated.isDesktopMode)
            reload()
        }
        persist()
        callbacks.onTabListChanged(getAllTabs(), activeTabId)
        return updated.isDesktopMode
    }

    fun loadUrlInActiveTab(rawInput: String): String {
        val normalized = UrlUtils.normalizeInput(rawInput)
        val id = activeTabId ?: return normalized
        updateTab(id, url = normalized)
        webViews[id]?.loadUrl(normalized)
        return normalized
    }

    fun activeTab(): TabRecord? {
        val id = activeTabId ?: return null
        return tabs.firstOrNull { it.id == id }
    }

    fun activeWebView(): PivotWebView? {
        val id = activeTabId ?: return null
        return webViews[id]
    }

    fun getAllTabs(): List<TabRecord> = tabs.toList()

    fun persist() {
        TabStorage.save(prefs, TabSession(tabs.toList(), activeTabId))
    }

    fun applyCookiePolicyToAll() {
        val accept = privacyPrefs.acceptCookies
        val thirdParty = accept && privacyPrefs.acceptThirdPartyCookies
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(accept)
        webViews.values.forEach { webView ->
            cookieManager.setAcceptThirdPartyCookies(webView, thirdParty)
        }
    }

    fun applyDarkModeToAll(isDarkUi: Boolean, darkenWebsites: Boolean) {
        webViews.values.forEach { it.applyDarkMode(isDarkUi, darkenWebsites) }
    }

    fun clearWebViewCaches() {
        webViews.values.forEach { it.clearCache(true) }
    }

    fun clearWebViewHistories() {
        webViews.values.forEach { it.clearHistory() }
    }

    fun destroyAll() {
        webViews.values.forEach { webView ->
            webView.stopLoading()
            webView.destroy()
        }
        webViews.clear()
    }

    private fun updateTab(id: String, url: String? = null, title: String? = null) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = tabs[index]
        val nextUrl = url ?: current.url
        val nextTitle = if (!title.isNullOrBlank()) title else current.title
        if (nextUrl != current.url || nextTitle != current.title) {
            tabs[index] = current.copy(url = nextUrl, title = nextTitle)
            persist()
            callbacks.onTabListChanged(getAllTabs(), activeTabId)
        }
    }

    private fun createWebView(record: TabRecord): PivotWebView {
        val tabId = record.id
        return PivotWebView(context).apply {
            applyBrowserSettings(record.isDesktopMode)
            val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            applyDarkMode(privacyPrefs.isDarkUiEnabled(isSystemDark), privacyPrefs.darkenWebsites)
            val cookieManager = CookieManager.getInstance()
            val accept = privacyPrefs.acceptCookies
            cookieManager.setAcceptCookie(accept)
            cookieManager.setAcceptThirdPartyCookies(this, accept && privacyPrefs.acceptThirdPartyCookies)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val scheme = request.url.scheme?.lowercase()
                    return scheme != "http" && scheme != "https" && scheme != "about"
                }

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    updateTab(tabId, url = url)
                    if (activeTabId == tabId) {
                        callbacks.onPageMetaUpdated(url, view.title.orEmpty(), true)
                    }
                }

                override fun onPageCommitVisible(view: WebView, url: String) {
                    if (url.isNotBlank()) {
                        updateTab(tabId, url = url)
                        if (activeTabId == tabId) {
                            callbacks.onPageMetaUpdated(url, view.title.orEmpty(), null)
                        }
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    if (url.isNotBlank()) {
                        updateTab(tabId, url = url)
                        if (!isReload && !url.startsWith("about:", ignoreCase = true)) {
                            val pageTitle = view.title?.takeIf { it.isNotBlank() }
                                ?: UrlUtils.displayTitle(null, url)
                            callbacks.onPageVisited(url, pageTitle)
                        }
                        if (activeTabId == tabId) {
                            callbacks.onPageMetaUpdated(url, view.title.orEmpty(), null)
                        }
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    val pageTitle = view.title?.takeIf { it.isNotBlank() }
                        ?: UrlUtils.displayTitle(null, url)
                    updateTab(tabId, url = url, title = pageTitle)
                    if (!url.startsWith("about:", ignoreCase = true)) {
                        callbacks.onPageVisited(url, pageTitle)
                    }
                    if (activeTabId == tabId) {
                        callbacks.onPageMetaUpdated(url, pageTitle, false)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    if (activeTabId == tabId) {
                        callbacks.onPageProgress(newProgress)
                    }
                }

                override fun onReceivedTitle(view: WebView, title: String?) {
                    if (!title.isNullOrBlank()) {
                        val currentUrl = view.url?.takeIf { it.isNotBlank() }
                        updateTab(tabId, url = currentUrl, title = title)
                        if (activeTabId == tabId) {
                            callbacks.onPageMetaUpdated(currentUrl.orEmpty(), title, null)
                        }
                    }
                }

                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    callbacks.onShowFullscreenView(view, callback)
                }

                override fun onHideCustomView() {
                    callbacks.onHideFullscreenView()
                }
            }
        }
    }
}
