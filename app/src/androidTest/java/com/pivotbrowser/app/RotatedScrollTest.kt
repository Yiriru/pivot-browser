package com.pivotbrowser.app

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RotatedScrollTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    @Test
    fun pageStaysPaintedDuringLandscapeFlings() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            eventually("landscape window") {
                var landscape = false
                scenario.onActivity {
                    val root = it.window.decorView
                    landscape = root.width > root.height && root.height > 0
                }
                landscape
            }

            lateinit var page: WebView
            scenario.onActivity {
                val host = it.findViewById<ViewGroup>(R.id.webViewContainer).getChildAt(0)
                page = host as WebView
                // Separate painted blocks so a missing tile reveals the white page.
                val html = "<meta name=viewport content='width=device-width,initial-scale=1'><body style='margin:0;background:white'>" +
                    "<div style='height:100px;background:rgb(0,200,80)'></div>".repeat(500)
                page.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
            for (angle in listOf(R.id.angle90, R.id.angle270)) {
                scenario.onActivity {
                    it.findViewById<View>(R.id.btnRotate).performLongClick()
                    it.findViewById<View>(angle).performClick()
                }
                val bounds = Rect()
                eventually("painted portrait page") {
                    var ready = false
                    scenario.onActivity {
                        val container = it.findViewById<ViewGroup>(R.id.webViewContainer)
                        ready = page.height > it.window.decorView.height &&
                            container.getGlobalVisibleRect(bounds) && page.canScrollVertically(1)
                    }
                    ready && painted(bounds)
                }
                // A screenshot alone can look correct before the first drag.
                // Check the browser's actual CSS viewport before scrolling.
                eventually("visual viewport covers the whole page area") {
                    val done = CountDownLatch(1)
                    var fullHeight = false
                    scenario.onActivity {
                        page.evaluateJavascript("visualViewport.height >= innerHeight - 2") {
                            fullHeight = it == "true"
                            done.countDown()
                        }
                    }
                    done.await(1, TimeUnit.SECONDS) && fullHeight
                }
                // Match the slow held drag in the recording, before any fling.
                var before = 0
                scenario.onActivity { before = page.scrollY }
                dragAcrossPage(bounds, angle == R.id.angle90)
                scenario.onActivity { assertTrue("Drag did not scroll", page.scrollY > before) }
                for (velocity in listOf(9000, -9000)) {
                    var start = 0
                    scenario.onActivity {
                        start = page.scrollY
                        page.flingScroll(0, velocity)
                    }
                    var movingFrames = 0
                    var previous = start
                    val until = SystemClock.uptimeMillis() + 1500
                    while (SystemClock.uptimeMillis() < until) {
                        val filled = painted(bounds)
                        var y = 0
                        scenario.onActivity { y = page.scrollY }
                        assertTrue("Blank region at rotation ${if (angle == R.id.angle90) 90 else 270}, y=$y", filled)
                        if (y != previous) movingFrames++
                        previous = y
                        SystemClock.sleep(16)
                    }
                    assertTrue("No scrolling captured at velocity $velocity", movingFrames > 0)
                }
            }
        }
    }

    private fun dragAcrossPage(bounds: Rect, clockwise: Boolean) {
        val down = SystemClock.uptimeMillis()
        val direction = if (clockwise) 1 else -1
        fun send(action: Int, step: Int) {
            val x = bounds.centerX() + direction * (step - 30) * bounds.width() / 100f
            val event = MotionEvent.obtain(
                down, SystemClock.uptimeMillis(), action, x, bounds.centerY().toFloat(), 0
            )
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                check(automation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, 0)
        try {
            for (step in 1..60) {
                SystemClock.sleep(30)
                send(MotionEvent.ACTION_MOVE, step)
                if (step % 10 == 0) assertTrue("Blank during drag at step $step", painted(bounds))
            }
            SystemClock.sleep(200)
            assertTrue("Blank while finger held still", painted(bounds))
        } finally {
            send(MotionEvent.ACTION_UP, 60)
        }
    }

    private fun painted(bounds: Rect): Boolean {
        val frame = checkNotNull(automation.takeScreenshot())
        try {
            return (1..9).all { i ->
                val pixel = frame.getPixel(bounds.left + bounds.width() * i / 10, bounds.centerY())
                Color.green(pixel) > Color.red(pixel) + 60
            }
        } finally {
            frame.recycle()
        }
    }

    private fun eventually(description: String, check: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + 10000
        while (SystemClock.uptimeMillis() < until) {
            if (check()) return
            SystemClock.sleep(100)
        }
        error("Timed out waiting for $description")
    }
}
