package com.pivotbrowser.app.rotation

data class ChildDimensions(val width: Int, val height: Int)

data class LayoutRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class Pivot(val x: Float, val y: Float)

object RotationMath {
    // Chromium treats any bottom overflow as an occluded visual viewport.
    // A rotated page can be fully visible even when taller than the window.
    fun viewportTop(angle: RotationAngle, top: Int, pageHeight: Int, bottom: Int): Int =
        if (angle.isSwapped && bottom > 0) minOf(top, bottom - pageHeight) else top


    fun computeChildSize(
        parentWidth: Int,
        parentHeight: Int,
        angle: RotationAngle
    ): ChildDimensions {
        val safeW = parentWidth.coerceAtLeast(0)
        val safeH = parentHeight.coerceAtLeast(0)
        return if (angle.isSwapped) {
            ChildDimensions(width = safeH, height = safeW)
        } else {
            ChildDimensions(width = safeW, height = safeH)
        }
    }

    fun computeCenteredLayoutRect(
        parentWidth: Int,
        parentHeight: Int,
        childWidth: Int,
        childHeight: Int
    ): LayoutRect {
        val left = (parentWidth - childWidth) / 2
        val top = (parentHeight - childHeight) / 2
        return LayoutRect(
            left = left,
            top = top,
            right = left + childWidth,
            bottom = top + childHeight
        )
    }

    fun computePivot(childWidth: Int, childHeight: Int): Pivot {
        return Pivot(x = childWidth / 2f, y = childHeight / 2f)
    }

    fun computePhysicalAngle(
        displayRotation: RotationAngle,
        relativeAngle: RotationAngle
    ): RotationAngle {
        return RotationAngle.fromDegrees(displayRotation.degrees + relativeAngle.degrees)
    }

    fun computeRelativeAngle(
        physicalAngle: RotationAngle,
        displayRotation: RotationAngle
    ): RotationAngle {
        return RotationAngle.fromDegrees(physicalAngle.degrees - displayRotation.degrees)
    }
}
