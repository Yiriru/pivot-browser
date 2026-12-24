package com.pivotbrowser.app.browser

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.pivotbrowser.app.R

class PivotWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.webViewStyle
) : WebView(context, attrs, defStyleAttr), NestedScrollingChild {

    var onScrollDeltaListener: ((dx: Int, dy: Int, scrollY: Int) -> Unit)? = null
    private val defaultUserAgent: String by lazy { settings.userAgentString }

    private val childHelper = NestedScrollingChildHelper(this)
    private var lastTouchY = 0
    private var nestedOffsetY = 0
    private val scrollConsumed = IntArray(2)

    init {
        isNestedScrollingEnabled = true
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applyBrowserSettings(isDesktopMode: Boolean) {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else defaultUserAgent
        }
    }

    fun applyDarkMode(isDarkMode: Boolean) {
        setBackgroundColor(ContextCompat.getColor(context, R.color.pivot_surface))
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, isDarkMode)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setForceDark(
                settings,
                if (isDarkMode) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
            )
        }
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollDeltaListener?.invoke(l - oldl, t - oldt, t)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.pointerCount > 1) {
            stopNestedScroll()
            return super.onTouchEvent(ev)
        }

        val event = MotionEvent.obtain(ev)
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            nestedOffsetY = 0
        }
        val eventY = event.y.toInt()
        event.offsetLocation(0f, nestedOffsetY.toFloat())
        val container = parent as? View

        val handled = when (action) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchY = eventY
                startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL)
                super.onTouchEvent(event)
            }
            MotionEvent.ACTION_MOVE -> {
                var deltaY = lastTouchY - eventY
                scrollConsumed[0] = 0
                scrollConsumed[1] = 0
                val topBefore = container?.top ?: 0
                if (dispatchNestedPreScroll(0, deltaY, scrollConsumed, null)) {
                    val localOffsetY = (container?.top ?: 0) - topBefore
                    deltaY -= scrollConsumed[1]
                    event.offsetLocation(0f, -localOffsetY.toFloat())
                    nestedOffsetY += localOffsetY
                    lastTouchY = eventY - localOffsetY
                } else {
                    lastTouchY = eventY
                }
                val result = super.onTouchEvent(event)
                if (deltaY < 0) {
                    val topBeforePost = container?.top ?: 0
                    if (dispatchNestedScroll(0, 0, 0, deltaY, null)) {
                        val localOffsetY = (container?.top ?: 0) - topBeforePost
                        event.offsetLocation(0f, localOffsetY.toFloat())
                        nestedOffsetY += localOffsetY
                        lastTouchY -= localOffsetY
                    }
                }
                result
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val result = super.onTouchEvent(event)
                stopNestedScroll()
                result
            }
            else -> super.onTouchEvent(event)
        }
        event.recycle()
        return handled
    }

    // NestedScrollingChild delegation

    override fun setNestedScrollingEnabled(enabled: Boolean) {
        childHelper.isNestedScrollingEnabled = enabled
    }

    override fun isNestedScrollingEnabled(): Boolean = childHelper.isNestedScrollingEnabled

    override fun startNestedScroll(axes: Int): Boolean = childHelper.startNestedScroll(axes)

    override fun stopNestedScroll() = childHelper.stopNestedScroll()

    override fun hasNestedScrollingParent(): Boolean = childHelper.hasNestedScrollingParent()

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?
    ): Boolean = childHelper.dispatchNestedScroll(
        dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow
    )

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?
    ): Boolean = childHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow)

    override fun dispatchNestedFling(
        velocityX: Float,
        velocityY: Float,
        consumed: Boolean
    ): Boolean = childHelper.dispatchNestedFling(velocityX, velocityY, consumed)

    override fun dispatchNestedPreFling(velocityX: Float, velocityY: Float): Boolean =
        childHelper.dispatchNestedPreFling(velocityX, velocityY)

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
