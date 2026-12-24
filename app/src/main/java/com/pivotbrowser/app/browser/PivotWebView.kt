package com.pivotbrowser.app.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.pivotbrowser.app.R
import com.pivotbrowser.app.rotation.RotatableLayout
import com.pivotbrowser.app.rotation.RotationAngle

class PivotWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.webViewStyle
) : WebView(context, attrs, defStyleAttr) {

    private val defaultUserAgent: String by lazy { settings.userAgentString }
    private val tmpOffset = IntArray(2)
    private val tmpLocation = IntArray(2)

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
            offscreenPreRaster = true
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

    override fun getLocationInWindow(outLocation: IntArray) {
        val rotatable = computeUnrotatedOffsetIfRotated(tmpOffset)
        if (rotatable == null) {
            super.getLocationInWindow(outLocation)
            return
        }
        rotatable.getLocationInWindow(tmpLocation)
        outLocation[0] = tmpLocation[0] + rotatable.paddingLeft + tmpOffset[0]
        outLocation[1] = tmpLocation[1] + rotatable.paddingTop + tmpOffset[1]
    }

    override fun getLocationOnScreen(outLocation: IntArray) {
        val rotatable = computeUnrotatedOffsetIfRotated(tmpOffset)
        if (rotatable == null) {
            super.getLocationOnScreen(outLocation)
            return
        }
        rotatable.getLocationOnScreen(tmpLocation)
        outLocation[0] = tmpLocation[0] + rotatable.paddingLeft + tmpOffset[0]
        outLocation[1] = tmpLocation[1] + rotatable.paddingTop + tmpOffset[1]
    }

    override fun getGlobalVisibleRect(r: Rect?, globalOffset: Point?): Boolean {
        val rotatable = computeUnrotatedOffsetIfRotated(tmpOffset)
            ?: return super.getGlobalVisibleRect(r, globalOffset)

        val browserRoot = rotatable.getChildAt(0) ?: return super.getGlobalVisibleRect(r, globalOffset)
        val localLeft = tmpOffset[0]
        val localTop = tmpOffset[1]
        val localRight = localLeft + width
        val localBottom = localTop + height

        val clippedLeft = localLeft.coerceAtLeast(0)
        val clippedTop = localTop.coerceAtLeast(0)
        val clippedRight = localRight.coerceAtMost(browserRoot.width)
        val clippedBottom = localBottom.coerceAtMost(browserRoot.height)

        if (clippedLeft >= clippedRight || clippedTop >= clippedBottom) {
            r?.setEmpty()
            return false
        }

        rotatable.getLocationInWindow(tmpLocation)
        val baseX = tmpLocation[0] + rotatable.paddingLeft
        val baseY = tmpLocation[1] + rotatable.paddingTop

        r?.set(
            baseX + clippedLeft,
            baseY + clippedTop,
            baseX + clippedRight,
            baseY + clippedBottom
        )
        globalOffset?.set(baseX + localLeft, baseY + localTop)
        return true
    }

    /**
     * Walks up from this WebView inside browserRoot without applying browserRoot's rotation matrix.
     * Returns the enclosing RotatableLayout if currently rotated (90/180/270), or null at 0°.
     */
    private fun computeUnrotatedOffsetIfRotated(outOffset: IntArray): RotatableLayout? {
        var x = 0
        var y = 0
        var current: View = this
        while (true) {
            val p = current.parent ?: return null
            if (p is RotatableLayout) {
                if (p.rotationAngle == RotationAngle.DEG_0) return null
                outOffset[0] = x
                outOffset[1] = y
                return p
            }
            if (p !is View) return null
            x += current.left - p.scrollX
            y += current.top - p.scrollY
            current = p
        }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
