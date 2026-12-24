package com.pivotbrowser.app.browser

import android.app.Presentation
import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.webkit.WebView

/**
 * Give Chromium an unrotated window matching the entire page viewport. Android
 * rotates the resulting texture together with the toolbar and maps touches back
 * into texture coordinates before dispatch. The texture and page are 1:1.
 */
class PortraitDisplay(
    context: Context,
    val page: WebView,
    private val onFailure: () -> Unit
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var surface: Surface? = null
    private var display: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var disposed = false

    init {
        isFocusableInTouchMode = true
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        if (disposed) return
        try {
            texture.setDefaultBufferSize(width, height)
            val output = Surface(texture)
            surface = output
            val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val target = checkNotNull(manager.createVirtualDisplay(
                "Pivot page", width, height, resources.displayMetrics.densityDpi, output,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            ))
            display = target
            val dialog = Presentation(context, target.display, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen)
            presentation = dialog
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            dialog.window?.setWindowAnimations(0)
            dialog.setContentView(page)
            dialog.show()
        } catch (error: RuntimeException) {
            fallback(error)
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        if (disposed || width <= 0 || height <= 0) return
        try {
            texture.setDefaultBufferSize(width, height)
            display?.resize(width, height, resources.displayMetrics.densityDpi)
        } catch (error: RuntimeException) {
            fallback(error)
        }
    }

    private fun fallback(error: RuntimeException) {
        Log.w("Pivot", "Cannot host the page on a private display", error)
        dispose()
        post { if (parent != null) onFailure() }
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        releaseDisplay()
        return true
    }

    fun dispose() {
        disposed = true
        releaseDisplay()
    }

    private fun releaseDisplay() {
        if (presentation != null) {
            (page.parent as? ViewGroup)?.removeView(page)
            presentation?.dismiss()
            presentation = null
        }
        display?.release()
        display = null
        surface?.release()
        surface = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) requestFocus()
        return presentation?.dispatchTouchEvent(event) ?: false
    }

    override fun onGenericMotionEvent(event: MotionEvent) =
        presentation?.dispatchGenericMotionEvent(event) ?: false

    override fun dispatchKeyEvent(event: KeyEvent) =
        (event.keyCode != KeyEvent.KEYCODE_BACK && page.dispatchKeyEvent(event)) ||
            super.dispatchKeyEvent(event)

    override fun checkInputConnectionProxy(view: View) = view === page
    override fun onCheckIsTextEditor() = page.onCheckIsTextEditor()
    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? =
        page.onCreateInputConnection(outAttrs)
}
