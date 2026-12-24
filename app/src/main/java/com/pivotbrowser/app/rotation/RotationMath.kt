package com.pivotbrowser.app.rotation

data class ChildDimensions(val width: Int, val height: Int)

data class LayoutRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class Pivot(val x: Float, val y: Float)

object RotationMath {
    fun needsSoftwareRendering(angle: RotationAngle, viewportHeight: Int, windowHeight: Int) =
        angle.isSwapped && windowHeight > 0 && viewportHeight > windowHeight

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
}
