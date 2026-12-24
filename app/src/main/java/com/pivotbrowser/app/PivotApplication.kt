package com.pivotbrowser.app

import android.app.Application
import android.webkit.WebView

class PivotApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // A quarter turn can expose content beyond the physical screen height.
        // Set the recording policy once, before any window creates its first tab.
        WebView.enableSlowWholeDocumentDraw()
    }
}
