package com.pivotbrowser.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pivotbrowser.app.browser.HistoryEntry
import com.pivotbrowser.app.browser.HistoryStorage
import com.pivotbrowser.app.browser.PivotWebView
import com.pivotbrowser.app.browser.PrivacyPreferences
import com.pivotbrowser.app.browser.TabManager
import com.pivotbrowser.app.browser.TabRecord
import com.pivotbrowser.app.browser.UrlUtils
import com.pivotbrowser.app.databinding.ActivityMainBinding
import com.pivotbrowser.app.rotation.RotationAngle
import com.pivotbrowser.app.rotation.RotationMath
import com.pivotbrowser.app.rotation.RotationPreferences
import java.util.UUID

class MainActivity : AppCompatActivity(), TabManager.Callbacks {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SharedPreferences
    private lateinit var rotationPrefs: RotationPreferences
    private lateinit var privacyPrefs: PrivacyPreferences
    private lateinit var tabManager: TabManager
    private lateinit var tabAdapter: TabAdapter
    private lateinit var historyAdapter: HistoryAdapter
    private lateinit var displayManager: DisplayManager
    private lateinit var backCallback: OnBackPressedCallback

    private var lockedPhysicalAngle: RotationAngle = RotationAngle.DEG_0
    private var lastDisplayRotation: RotationAngle = RotationAngle.DEG_0
    private var historyEntries: List<HistoryEntry> = emptyList()
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isCurrentPageLoading: Boolean = false
    private var handledForwardKey: Boolean = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == currentDisplayId()) {
                syncRotationToDisplay()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(RotationPreferences.PREFS_NAME, Context.MODE_PRIVATE)
        privacyPrefs = PrivacyPreferences(prefs)
        val isDarkUi = privacyPrefs.isDarkUiEnabled(isSystemDarkMode())
        applyWebNightMode(isDarkUi, privacyPrefs.darkenWebsites)

        rotationPrefs = RotationPreferences(this)
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        lastDisplayRotation = currentDisplayRotation()
        val initialAngle = if (
            savedInstanceState != null &&
            savedInstanceState.containsKey(KEY_PHYSICAL_ROTATION) &&
            savedInstanceState.containsKey(KEY_WINDOW_ROTATION)
        ) {
            lockedPhysicalAngle = RotationAngle.fromDegrees(savedInstanceState.getInt(KEY_PHYSICAL_ROTATION))
            if (rotationPrefs.lockPhysicalOrientation) {
                RotationMath.computeRelativeAngle(lockedPhysicalAngle, lastDisplayRotation)
            } else {
                RotationAngle.fromDegrees(savedInstanceState.getInt(KEY_WINDOW_ROTATION))
            }
        } else {
            val saved = rotationPrefs.loadAngle()
            if (rotationPrefs.lockPhysicalOrientation) {
                lockedPhysicalAngle = saved
                RotationMath.computeRelativeAngle(lockedPhysicalAngle, lastDisplayRotation)
            } else {
                lockedPhysicalAngle = RotationMath.computePhysicalAngle(lastDisplayRotation, saved)
                saved
            }
        }
        binding.rotatableLayout.rotationAngle = initialAngle
        binding.browserRoot.outlineProvider = ViewOutlineProvider.BOUNDS
        binding.browserRoot.clipToOutline = true
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        setupWindowInsets()
        setupToolbar()
        setupOverlays()
        setupBackNavigation()

        historyEntries = HistoryStorage.load(prefs)
        tabManager = TabManager(this, prefs, privacyPrefs, this)
        tabManager.applyCookiePolicyToAll()
        tabManager.restoreOrCreateDefault()
        updateBackCallbackState()
        applyUiTheme(isDarkUi)

        val incomingUrl = intent?.dataString
        if (savedInstanceState == null && !incomingUrl.isNullOrBlank()) {
            tabManager.createTab(incomingUrl, select = true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_WINDOW_ROTATION, binding.rotatableLayout.rotationAngle.degrees)
        outState.putInt(KEY_PHYSICAL_ROTATION, lockedPhysicalAngle.degrees)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncRotationToDisplay()
        val isDarkUi = privacyPrefs.isDarkUiEnabled(
            (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        )
        applyUiTheme(isDarkUi)
        tabManager.applyDarkModeToAll(isDarkUi, privacyPrefs.darkenWebsites)
    }

    override fun onResume() {
        super.onResume()
        syncRotationToDisplay()
        updateBackCallbackState()
    }

    override fun onPause() {
        super.onPause()
        val angleToSave = if (rotationPrefs.lockPhysicalOrientation) {
            lockedPhysicalAngle
        } else {
            binding.rotatableLayout.rotationAngle
        }
        rotationPrefs.saveAngle(angleToSave)
        tabManager.persist()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        binding.webViewContainer.removeAllViews()
        tabManager.destroyAll()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val noOverlayVisible = !hasVisibleOverlay() && customFullscreenView == null
        when (event.keyCode) {
            KeyEvent.KEYCODE_FORWARD,
            KeyEvent.KEYCODE_NAVIGATE_NEXT -> {
                if (noOverlayVisible) {
                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                        handledForwardKey = navigateForward()
                        if (handledForwardKey) return true
                    } else if (event.action == KeyEvent.ACTION_UP && handledForwardKey) {
                        handledForwardKey = false
                        return true
                    }
                }
            }
            KeyEvent.KEYCODE_NAVIGATE_PREVIOUS -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    if (handleBackAction()) return true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (event.isAltPressed && !binding.urlInput.hasFocus() &&
                    event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
                ) {
                    if (handleBackAction()) return true
                }
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (event.isAltPressed && !binding.urlInput.hasFocus() && noOverlayVisible &&
                    event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
                ) {
                    if (navigateForward()) return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS) {
            when (event.actionButton) {
                MotionEvent.BUTTON_BACK -> {
                    if (handleBackAction()) return true
                }
                MotionEvent.BUTTON_FORWARD -> {
                    if (!hasVisibleOverlay() && customFullscreenView == null && navigateForward()) {
                        return true
                    }
                }
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun currentDisplayRotation(): RotationAngle {
        val rot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.rotation
        }
        return when (rot) {
            Surface.ROTATION_90 -> RotationAngle.DEG_90
            Surface.ROTATION_180 -> RotationAngle.DEG_180
            Surface.ROTATION_270 -> RotationAngle.DEG_270
            else -> RotationAngle.DEG_0
        }
    }

    private fun currentDisplayId(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
        }
    }

    private fun syncRotationToDisplay() {
        val current = currentDisplayRotation()
        if (current == lastDisplayRotation) return
        lastDisplayRotation = current
        if (rotationPrefs.lockPhysicalOrientation) {
            binding.rotatableLayout.rotationAngle =
                RotationMath.computeRelativeAngle(lockedPhysicalAngle, current)
        }
    }

    private fun isSystemDarkMode(): Boolean {
        return (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun applySystemBarAppearance(isDark: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            binding.rotatableLayout.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            // The parent already shrinks the content for the keyboard.
            WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.NONE)
                .build()
        }
    }

    private fun setupToolbar() {
        binding.btnShowToolbar.setOnClickListener {
            binding.toolbarContainer.visibility = View.VISIBLE
            binding.btnShowToolbar.visibility = View.GONE
        }

        binding.urlInput.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                syncAddressBar()
            }
            updateBackCallbackState()
        }

        binding.urlInput.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                val targetUrl = tabManager.loadUrlInActiveTab(v.text.toString())
                v.clearFocus()
                hideKeyboard(v)
                syncAddressBar(targetUrl, force = true)
                true
            } else {
                false
            }
        }

        binding.btnRotate.setOnClickListener {
            setRotationAngle(binding.rotatableLayout.rotationAngle.rotateCw())
        }

        binding.btnRotate.setOnLongClickListener {
            setOverlayVisible(binding.anglePickerOverlay, true)
            true
        }

        binding.btnTabs.setOnClickListener {
            setOverlayVisible(binding.tabSwitcherOverlay, true)
        }

        binding.btnOverflow.setOnClickListener {
            refreshOverflowMenuState()
            setOverlayVisible(binding.overflowOverlay, true)
        }
    }

    private fun setupOverlays() {
        binding.overflowOverlay.setOnClickListener {
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuBack.setOnClickListener {
            navigateBack()
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuForward.setOnClickListener {
            navigateForward()
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuReload.setOnClickListener {
            val webView = tabManager.activeWebView()
            if (isCurrentPageLoading) webView?.stopLoading() else webView?.reload()
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuHideToolbar.setOnClickListener {
            binding.toolbarContainer.visibility = View.GONE
            binding.btnShowToolbar.visibility = View.VISIBLE
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuRotateCcw.setOnClickListener {
            setRotationAngle(binding.rotatableLayout.rotationAngle.rotateCcw())
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuDesktopSite.setOnClickListener {
            tabManager.toggleDesktopMode()
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuHistory.setOnClickListener {
            setOverlayVisible(binding.overflowOverlay, false)
            refreshHistoryUi()
            setOverlayVisible(binding.historyOverlay, true)
        }

        binding.menuPrivacy.setOnClickListener {
            setOverlayVisible(binding.overflowOverlay, false)
            syncPrivacyUi()
            binding.txtPrivacyStatus.visibility = View.GONE
            setOverlayVisible(binding.privacyOverlay, true)
        }

        binding.menuNewTab.setOnClickListener {
            tabManager.createTab(UrlUtils.DEFAULT_HOME_URL, select = true)
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuNewWindow.setOnClickListener {
            val newWindowIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                )
            }
            startActivity(newWindowIntent)
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.menuCloseTab.setOnClickListener {
            tabManager.activeTab()?.let { tabManager.closeTab(it.id) }
            setOverlayVisible(binding.overflowOverlay, false)
        }

        binding.anglePickerOverlay.setOnClickListener {
            setOverlayVisible(binding.anglePickerOverlay, false)
        }
        binding.angle0.setOnClickListener { pickAngle(RotationAngle.DEG_0) }
        binding.angle90.setOnClickListener { pickAngle(RotationAngle.DEG_90) }
        binding.angle180.setOnClickListener { pickAngle(RotationAngle.DEG_180) }
        binding.angle270.setOnClickListener { pickAngle(RotationAngle.DEG_270) }

        tabAdapter = TabAdapter(
            onSelect = { tab ->
                tabManager.selectTab(tab.id)
                setOverlayVisible(binding.tabSwitcherOverlay, false)
            },
            onClose = { tab ->
                tabManager.closeTab(tab.id)
            }
        )
        binding.tabRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.tabRecyclerView.adapter = tabAdapter

        binding.btnTabSwitcherNew.setOnClickListener {
            tabManager.createTab(UrlUtils.DEFAULT_HOME_URL, select = true)
            setOverlayVisible(binding.tabSwitcherOverlay, false)
        }
        binding.btnTabSwitcherClose.setOnClickListener {
            setOverlayVisible(binding.tabSwitcherOverlay, false)
        }

        historyAdapter = HistoryAdapter(
            onOpen = { entry ->
                tabManager.loadUrlInActiveTab(entry.url)
                syncAddressBar(entry.url, force = true)
                setOverlayVisible(binding.historyOverlay, false)
            },
            onDelete = { entry ->
                historyEntries = HistoryStorage.removeEntry(historyEntries, entry.id)
                HistoryStorage.save(prefs, historyEntries)
                refreshHistoryUi()
            }
        )
        binding.historyRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.historyRecyclerView.adapter = historyAdapter

        binding.btnClearHistory.setOnClickListener {
            clearHistoryData()
            refreshHistoryUi()
        }
        binding.btnHistoryClose.setOnClickListener {
            setOverlayVisible(binding.historyOverlay, false)
        }

        binding.btnPrivacyClose.setOnClickListener {
            setOverlayVisible(binding.privacyOverlay, false)
        }
        binding.switchLockPhysicalOrientation.setOnCheckedChangeListener { _, isChecked ->
            rotationPrefs.lockPhysicalOrientation = isChecked
            lastDisplayRotation = currentDisplayRotation()
            if (isChecked) {
                lockedPhysicalAngle = RotationMath.computePhysicalAngle(
                    lastDisplayRotation,
                    binding.rotatableLayout.rotationAngle
                )
                rotationPrefs.saveAngle(lockedPhysicalAngle)
            } else {
                rotationPrefs.saveAngle(binding.rotatableLayout.rotationAngle)
            }
        }
        binding.switchDarkUi.setOnCheckedChangeListener { _, isChecked ->
            privacyPrefs.setDarkUiEnabled(isChecked)
            binding.switchDarkenWebsites.isEnabled = isChecked
            applyWebNightMode(isChecked, privacyPrefs.darkenWebsites)
            applyUiTheme(isChecked)
            tabManager.applyDarkModeToAll(isChecked, privacyPrefs.darkenWebsites)
        }
        binding.switchDarkenWebsites.setOnCheckedChangeListener { _, isChecked ->
            privacyPrefs.darkenWebsites = isChecked
            val isDarkUi = privacyPrefs.isDarkUiEnabled(isSystemDarkMode())
            applyWebNightMode(isDarkUi, isChecked)
            tabManager.applyDarkModeToAll(isDarkUi, isChecked)
        }
        binding.switchAcceptCookies.setOnCheckedChangeListener { _, isChecked ->
            privacyPrefs.acceptCookies = isChecked
            binding.switchThirdPartyCookies.isEnabled = isChecked
            tabManager.applyCookiePolicyToAll()
        }
        binding.switchThirdPartyCookies.setOnCheckedChangeListener { _, isChecked ->
            privacyPrefs.acceptThirdPartyCookies = isChecked
            tabManager.applyCookiePolicyToAll()
        }
        binding.switchSaveHistory.setOnCheckedChangeListener { _, isChecked ->
            privacyPrefs.saveHistory = isChecked
        }

        binding.btnPrivacyClearCookies.setOnClickListener {
            clearCookiesData()
            showPrivacyStatus(R.string.cleared_cookies)
        }
        binding.btnPrivacyClearCache.setOnClickListener {
            clearCacheData()
            showPrivacyStatus(R.string.cleared_cache)
        }
        binding.btnPrivacyClearHistory.setOnClickListener {
            clearHistoryData()
            showPrivacyStatus(R.string.cleared_history)
        }
        binding.btnPrivacyClearAll.setOnClickListener {
            clearCookiesData()
            clearCacheData()
            clearHistoryData()
            showPrivacyStatus(R.string.cleared_all)
        }
    }

    private fun setupBackNavigation() {
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (!handleBackAction()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)
    }

    private fun hasVisibleOverlay(): Boolean {
        return binding.anglePickerOverlay.visibility == View.VISIBLE ||
            binding.overflowOverlay.visibility == View.VISIBLE ||
            binding.tabSwitcherOverlay.visibility == View.VISIBLE ||
            binding.historyOverlay.visibility == View.VISIBLE ||
            binding.privacyOverlay.visibility == View.VISIBLE
    }

    private fun shouldInterceptBack(): Boolean {
        return hasVisibleOverlay() ||
            customFullscreenView != null ||
            binding.urlInput.hasFocus() ||
            tabManager.activeWebView()?.canGoBack() == true
    }

    private fun updateBackCallbackState() {
        if (::backCallback.isInitialized) {
            backCallback.isEnabled = shouldInterceptBack()
        }
    }

    private fun setOverlayVisible(overlay: View, visible: Boolean) {
        overlay.visibility = if (visible) View.VISIBLE else View.GONE
        updateBackCallbackState()
    }

    private fun navigateBack(): Boolean {
        val webView = tabManager.activeWebView() ?: return false
        if (!webView.canGoBack()) {
            updateBackCallbackState()
            return false
        }
        webView.goBack()
        webView.post {
            syncAddressBar(webView.url)
            updateBackCallbackState()
        }
        updateBackCallbackState()
        return true
    }

    private fun navigateForward(): Boolean {
        val webView = tabManager.activeWebView() ?: return false
        if (!webView.canGoForward()) return false
        webView.goForward()
        webView.post {
            syncAddressBar(webView.url)
            updateBackCallbackState()
        }
        return true
    }

    private fun handleBackAction(): Boolean {
        val handled = when {
            binding.anglePickerOverlay.visibility == View.VISIBLE -> {
                setOverlayVisible(binding.anglePickerOverlay, false)
                true
            }
            binding.overflowOverlay.visibility == View.VISIBLE -> {
                setOverlayVisible(binding.overflowOverlay, false)
                true
            }
            binding.tabSwitcherOverlay.visibility == View.VISIBLE -> {
                setOverlayVisible(binding.tabSwitcherOverlay, false)
                true
            }
            binding.historyOverlay.visibility == View.VISIBLE -> {
                setOverlayVisible(binding.historyOverlay, false)
                true
            }
            binding.privacyOverlay.visibility == View.VISIBLE -> {
                setOverlayVisible(binding.privacyOverlay, false)
                true
            }
            customFullscreenView != null -> {
                onHideFullscreenView()
                true
            }
            binding.urlInput.hasFocus() -> {
                binding.urlInput.clearFocus()
                hideKeyboard(binding.urlInput)
                syncAddressBar()
                true
            }
            else -> navigateBack()
        }
        updateBackCallbackState()
        return handled
    }

    private fun setRotationAngle(angle: RotationAngle) {
        lastDisplayRotation = currentDisplayRotation()
        binding.rotatableLayout.rotationAngle = angle
        lockedPhysicalAngle = RotationMath.computePhysicalAngle(lastDisplayRotation, angle)
        rotationPrefs.saveAngle(
            if (rotationPrefs.lockPhysicalOrientation) lockedPhysicalAngle else angle
        )
    }

    private fun pickAngle(angle: RotationAngle) {
        setRotationAngle(angle)
        setOverlayVisible(binding.anglePickerOverlay, false)
    }

    private fun refreshOverflowMenuState() {
        val webView = tabManager.activeWebView()
        binding.menuBack.isEnabled = webView?.canGoBack() == true
        binding.menuBack.alpha = if (binding.menuBack.isEnabled) 1f else 0.35f
        binding.menuForward.isEnabled = webView?.canGoForward() == true
        binding.menuForward.alpha = if (binding.menuForward.isEnabled) 1f else 0.35f
        binding.menuReload.text = if (isCurrentPageLoading) "✕" else "↻"

        val isDesktop = tabManager.activeTab()?.isDesktopMode == true
        binding.menuDesktopSite.text = if (isDesktop) {
            "✓ ${getString(R.string.desktop_site)}"
        } else {
            getString(R.string.desktop_site)
        }
    }

    private fun refreshHistoryUi() {
        historyAdapter.submitList(historyEntries)
        binding.txtHistoryEmpty.visibility = if (historyEntries.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun applyWebNightMode(isDarkUi: Boolean, darkenWebsites: Boolean) {
        val targetMode = if (isDarkUi && darkenWebsites) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode)
        }
    }

    private fun applyUiTheme(isDarkUi: Boolean) {
        applySystemBarAppearance(isDarkUi)
        val surface = Color.parseColor(if (isDarkUi) "#0F172A" else "#FFFFFF")
        val surfaceVariant = Color.parseColor(if (isDarkUi) "#1E293B" else "#F1F5F9")
        val onSurface = Color.parseColor(if (isDarkUi) "#F1F5F9" else "#0F172A")
        val onSurfaceVariant = Color.parseColor(if (isDarkUi) "#94A3B8" else "#475569")

        binding.rootContainer.setBackgroundColor(surface)
        binding.browserRoot.setBackgroundColor(surface)
        binding.toolbarContainer.setBackgroundColor(surface)
        binding.overflowCard.setBackgroundColor(surface)
        binding.anglePickerCard.setBackgroundColor(surface)
        binding.tabSwitcherOverlay.setBackgroundColor(surface)
        binding.historyOverlay.setBackgroundColor(surface)
        binding.privacyOverlay.setBackgroundColor(surface)

        binding.tabSwitcherHeader.setBackgroundColor(surfaceVariant)
        binding.historyHeader.setBackgroundColor(surfaceVariant)
        binding.privacyHeader.setBackgroundColor(surfaceVariant)

        binding.urlInput.backgroundTintList = ColorStateList.valueOf(surfaceVariant)
        binding.urlInput.setTextColor(onSurface)
        binding.urlInput.setHintTextColor(onSurfaceVariant)

        binding.btnShowToolbar.backgroundTintList = ColorStateList.valueOf(surfaceVariant)
        binding.btnShowToolbar.setTextColor(onSurface)

        binding.txtTabCount.setTextColor(onSurface)
        (binding.txtTabCount.background as? GradientDrawable)?.setStroke(
            (1.5f * resources.displayMetrics.density).toInt(),
            onSurface
        )

        val iconTint = ColorStateList.valueOf(onSurface)
        binding.btnRotate.imageTintList = iconTint
        binding.btnOverflow.imageTintList = iconTint
        binding.btnTabSwitcherClose.imageTintList = iconTint
        binding.btnHistoryClose.imageTintList = iconTint
        binding.btnPrivacyClose.imageTintList = iconTint

        binding.txtAnglePickerTitle.setTextColor(onSurface)
        binding.txtTabSwitcherTitle.setTextColor(onSurface)
        binding.txtHistoryTitle.setTextColor(onSurface)
        binding.txtPrivacyTitle.setTextColor(onSurface)
        binding.txtHistoryEmpty.setTextColor(onSurfaceVariant)
        binding.txtPrivacyStatus.setTextColor(onSurfaceVariant)

        binding.menuBack.setTextColor(onSurface)
        binding.menuForward.setTextColor(onSurface)
        binding.menuReload.setTextColor(onSurface)
        binding.menuHideToolbar.setTextColor(onSurface)
        binding.menuRotateCcw.setTextColor(onSurface)
        binding.menuDesktopSite.setTextColor(onSurface)
        binding.menuHistory.setTextColor(onSurface)
        binding.menuPrivacy.setTextColor(onSurface)
        binding.menuNewTab.setTextColor(onSurface)
        binding.menuNewWindow.setTextColor(onSurface)
        binding.menuCloseTab.setTextColor(onSurface)

        binding.switchLockPhysicalOrientation.setTextColor(onSurface)
        binding.switchDarkUi.setTextColor(onSurface)
        binding.switchDarkenWebsites.setTextColor(onSurface)
        binding.switchAcceptCookies.setTextColor(onSurface)
        binding.switchThirdPartyCookies.setTextColor(onSurface)
        binding.switchSaveHistory.setTextColor(onSurface)
    }

    private fun syncPrivacyUi() {
        binding.switchLockPhysicalOrientation.isChecked = rotationPrefs.lockPhysicalOrientation
        val isDarkUi = privacyPrefs.isDarkUiEnabled(isSystemDarkMode())
        binding.switchDarkUi.isChecked = isDarkUi
        binding.switchDarkenWebsites.isChecked = privacyPrefs.darkenWebsites
        binding.switchDarkenWebsites.isEnabled = isDarkUi

        val accept = privacyPrefs.acceptCookies
        binding.switchAcceptCookies.isChecked = accept
        binding.switchThirdPartyCookies.isChecked = privacyPrefs.acceptThirdPartyCookies
        binding.switchThirdPartyCookies.isEnabled = accept
        binding.switchSaveHistory.isChecked = privacyPrefs.saveHistory
    }

    private fun clearCookiesData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    private fun clearCacheData() {
        WebStorage.getInstance().deleteAllData()
        tabManager.clearWebViewCaches()
    }

    private fun clearHistoryData() {
        historyEntries = emptyList()
        HistoryStorage.clear(prefs)
        tabManager.clearWebViewHistories()
    }

    private fun showPrivacyStatus(messageResId: Int) {
        binding.txtPrivacyStatus.setText(messageResId)
        binding.txtPrivacyStatus.visibility = View.VISIBLE
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun syncAddressBar(url: String? = null, force: Boolean = false) {
        val resolved = url?.takeIf { it.isNotBlank() }
            ?: tabManager.activeWebView()?.url?.takeIf { it.isNotBlank() }
            ?: tabManager.activeTab()?.url
            ?: return
        if ((force || !binding.urlInput.hasFocus()) && binding.urlInput.text.toString() != resolved) {
            binding.urlInput.setText(resolved)
            binding.urlInput.setSelection(0)
        }
    }

    // TabManager.Callbacks

    override fun onActiveTabChanged(tab: TabRecord, webView: PivotWebView) {
        binding.webViewContainer.removeAllViews()
        (webView.parent as? ViewGroup)?.removeView(webView)
        binding.webViewContainer.addView(
            webView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        if (binding.urlInput.hasFocus()) {
            binding.urlInput.clearFocus()
            hideKeyboard(binding.urlInput)
        }
        syncAddressBar(webView.url?.takeIf { it.isNotBlank() } ?: tab.url, force = true)
        updateBackCallbackState()
    }

    override fun onTabListChanged(tabs: List<TabRecord>, activeTabId: String?) {
        binding.txtTabCount.text = tabs.size.toString()
        tabAdapter.submitList(tabs)
    }

    override fun onPageProgress(progress: Int) {
        binding.progressBar.progress = progress
        binding.progressBar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE
        updateBackCallbackState()
    }

    override fun onPageMetaUpdated(url: String, title: String, isLoading: Boolean?) {
        if (isLoading != null) {
            isCurrentPageLoading = isLoading
        }
        syncAddressBar(url)
        updateBackCallbackState()
    }

    override fun onPageVisited(url: String, title: String) {
        if (!privacyPrefs.saveHistory) return
        historyEntries = HistoryStorage.recordVisit(
            existing = historyEntries,
            url = url,
            title = title,
            timestampMs = System.currentTimeMillis(),
            id = UUID.randomUUID().toString()
        )
        HistoryStorage.save(prefs, historyEntries)
    }

    override fun onShowFullscreenView(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (customFullscreenView != null) {
            callback.onCustomViewHidden()
            return
        }
        customFullscreenView = view
        customViewCallback = callback
        binding.toolbarContainer.visibility = View.GONE
        binding.btnShowToolbar.visibility = View.GONE
        binding.fullscreenContainer.removeAllViews()
        binding.fullscreenContainer.addView(
            view,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        binding.fullscreenContainer.visibility = View.VISIBLE
        updateBackCallbackState()
    }

    override fun onHideFullscreenView() {
        val view = customFullscreenView ?: return
        binding.fullscreenContainer.removeView(view)
        binding.fullscreenContainer.visibility = View.GONE
        binding.toolbarContainer.visibility = View.VISIBLE
        binding.btnShowToolbar.visibility = View.GONE
        customFullscreenView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        updateBackCallbackState()
    }

    private class TabAdapter(
        private val onSelect: (TabRecord) -> Unit,
        private val onClose: (TabRecord) -> Unit
    ) : RecyclerView.Adapter<TabAdapter.TabViewHolder>() {

        private var items: List<TabRecord> = emptyList()

        fun submitList(newItems: List<TabRecord>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TabViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_tab, parent, false)
            return TabViewHolder(view)
        }

        override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
            holder.bind(items[position], onSelect, onClose)
        }

        override fun getItemCount(): Int = items.size

        class TabViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val titleView: TextView = itemView.findViewById(R.id.tabTitle)
            private val urlView: TextView = itemView.findViewById(R.id.tabUrl)
            private val closeBtn: ImageButton = itemView.findViewById(R.id.btnCloseTabItem)

            fun bind(
                tab: TabRecord,
                onSelect: (TabRecord) -> Unit,
                onClose: (TabRecord) -> Unit
            ) {
                titleView.text = UrlUtils.displayTitle(tab.title, tab.url)
                urlView.text = tab.url
                itemView.setOnClickListener { onSelect(tab) }
                closeBtn.setOnClickListener { onClose(tab) }
            }
        }
    }

    private class HistoryAdapter(
        private val onOpen: (HistoryEntry) -> Unit,
        private val onDelete: (HistoryEntry) -> Unit
    ) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

        private var items: List<HistoryEntry> = emptyList()

        fun submitList(newItems: List<HistoryEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_tab, parent, false)
            return HistoryViewHolder(view)
        }

        override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
            holder.bind(items[position], onOpen, onDelete)
        }

        override fun getItemCount(): Int = items.size

        class HistoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val titleView: TextView = itemView.findViewById(R.id.tabTitle)
            private val urlView: TextView = itemView.findViewById(R.id.tabUrl)
            private val deleteBtn: ImageButton = itemView.findViewById(R.id.btnCloseTabItem)

            fun bind(
                entry: HistoryEntry,
                onOpen: (HistoryEntry) -> Unit,
                onDelete: (HistoryEntry) -> Unit
            ) {
                titleView.text = UrlUtils.displayTitle(entry.title, entry.url)
                urlView.text = entry.url
                itemView.setOnClickListener { onOpen(entry) }
                deleteBtn.setOnClickListener { onDelete(entry) }
            }
        }
    }

    companion object {
        private const val KEY_WINDOW_ROTATION = "window_rotation_degrees"
        private const val KEY_PHYSICAL_ROTATION = "physical_rotation_degrees"
    }
}
