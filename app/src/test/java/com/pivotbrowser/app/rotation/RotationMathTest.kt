package com.pivotbrowser.app.rotation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationMathTest {
    @Test
    fun `only tall quarter turns need software rendering`() {
        for (angle in RotationAngle.values()) {
            val tall = RotationMath.computeChildSize(2340, 1080, angle)
            val short = RotationMath.computeChildSize(1080, 2340, angle)
            assertEquals(
                angle == RotationAngle.DEG_90 || angle == RotationAngle.DEG_270,
                RotationMath.needsSoftwareRendering(angle, tall.height - 120, 1080)
            )
            assertFalse(RotationMath.needsSoftwareRendering(angle, short.height - 120, 2340))
            assertFalse(RotationMath.needsSoftwareRendering(angle, 1080, 1080))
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
}
