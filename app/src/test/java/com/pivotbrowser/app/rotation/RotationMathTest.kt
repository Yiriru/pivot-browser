package com.pivotbrowser.app.rotation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationMathTest {
    @Test
    fun `rotated viewport fits the window even with a toolbar or keyboard`() {
        for (angle in listOf(RotationAngle.DEG_90, RotationAngle.DEG_270)) {
            for (bottom in listOf(1080, 680)) {
                val top = RotationMath.viewportTop(angle, 204, 2210, bottom)
                assertEquals(bottom, top + 2210)
            }
            assertEquals(204, RotationMath.viewportTop(angle, 204, 850, 2340))
        }
        for (angle in listOf(RotationAngle.DEG_0, RotationAngle.DEG_180)) {
            assertEquals(204, RotationMath.viewportTop(angle, 204, 2210, 1080))
        }
    }


    @Test
    fun `swaps child dimensions at 90 and 270 degrees`() {
        assertEquals(ChildDimensions(400, 800), RotationMath.computeChildSize(400, 800, RotationAngle.DEG_0))
        assertEquals(ChildDimensions(800, 400), RotationMath.computeChildSize(400, 800, RotationAngle.DEG_90))
        assertEquals(ChildDimensions(400, 800), RotationMath.computeChildSize(400, 800, RotationAngle.DEG_180))
        assertEquals(ChildDimensions(800, 400), RotationMath.computeChildSize(400, 800, RotationAngle.DEG_270))
    }

    @Test
    fun `centers swapped child inside parent bounds`() {
        val rect = RotationMath.computeCenteredLayoutRect(400, 800, 800, 400)
        assertEquals(LayoutRect(left = -200, top = 200, right = 600, bottom = 600), rect)
    }

    @Test
    fun `computes center pivot`() {
        assertEquals(Pivot(400f, 200f), RotationMath.computePivot(800, 400))
    }

    @Test
    fun `cycles clockwise and counter clockwise`() {
        assertEquals(RotationAngle.DEG_90, RotationAngle.DEG_0.rotateCw())
        assertEquals(RotationAngle.DEG_180, RotationAngle.DEG_90.rotateCw())
        assertEquals(RotationAngle.DEG_270, RotationAngle.DEG_180.rotateCw())
        assertEquals(RotationAngle.DEG_0, RotationAngle.DEG_270.rotateCw())

        assertEquals(RotationAngle.DEG_270, RotationAngle.DEG_0.rotateCcw())
        assertEquals(RotationAngle.DEG_0, RotationAngle.DEG_90.rotateCcw())
    }

    @Test
    fun `normalizes arbitrary angles`() {
        assertEquals(RotationAngle.DEG_0, RotationAngle.fromDegrees(0))
        assertEquals(RotationAngle.DEG_90, RotationAngle.fromDegrees(90))
        assertEquals(RotationAngle.DEG_270, RotationAngle.fromDegrees(-90))
        assertEquals(RotationAngle.DEG_0, RotationAngle.fromDegrees(360))
        assertTrue(RotationAngle.DEG_90.isSwapped)
        assertFalse(RotationAngle.DEG_180.isSwapped)
    }

    @Test
    fun `counter rotates to lock physical direction across display rotations`() {
        assertEquals(
            RotationAngle.DEG_270,
            RotationMath.computeRelativeAngle(RotationAngle.DEG_0, RotationAngle.DEG_90)
        )
        assertEquals(
            RotationAngle.DEG_0,
            RotationMath.computeRelativeAngle(RotationAngle.DEG_90, RotationAngle.DEG_90)
        )
        // 180-degree landscape flip (90 -> 270) counter-rotates by 180 degrees.
        val physical = RotationMath.computePhysicalAngle(RotationAngle.DEG_90, RotationAngle.DEG_270)
        assertEquals(
            RotationAngle.DEG_90,
            RotationMath.computeRelativeAngle(physical, RotationAngle.DEG_270)
        )
        for (p in RotationAngle.values()) {
            for (d in RotationAngle.values()) {
                val rel = RotationMath.computeRelativeAngle(p, d)
                assertEquals(p, RotationMath.computePhysicalAngle(d, rel))
            }
        }
    }
}
