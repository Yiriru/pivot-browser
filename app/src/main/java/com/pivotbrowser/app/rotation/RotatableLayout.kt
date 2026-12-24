package com.pivotbrowser.app.rotation

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup

/**
 * A single-child ViewGroup that rotates its child independently of the system screen orientation.
 * At 90° and 270°, the child is measured with swapped width/height so web content naturally reflows.
 */
class RotatableLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    var rotationAngle: RotationAngle = RotationAngle.DEG_0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
                invalidate()
            }
        }

    init {
        clipChildren = false
        clipToPadding = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val parentWidth = MeasureSpec.getSize(widthMeasureSpec)
        val parentHeight = MeasureSpec.getSize(heightMeasureSpec)

        if (childCount > 1) {
            throw IllegalStateException("RotatableLayout can host only one direct child")
        }

        if (childCount == 1) {
            val child = getChildAt(0)
            val availWidth = (parentWidth - paddingLeft - paddingRight).coerceAtLeast(0)
            val availHeight = (parentHeight - paddingTop - paddingBottom).coerceAtLeast(0)
            val childDims = RotationMath.computeChildSize(availWidth, availHeight, rotationAngle)

            val childWidthSpec = MeasureSpec.makeMeasureSpec(childDims.width, MeasureSpec.EXACTLY)
            val childHeightSpec = MeasureSpec.makeMeasureSpec(childDims.height, MeasureSpec.EXACTLY)
            child.measure(childWidthSpec, childHeightSpec)
        }

        setMeasuredDimension(parentWidth, parentHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (childCount == 0) return

        val child = getChildAt(0)
        val availWidth = (r - l - paddingLeft - paddingRight).coerceAtLeast(0)
        val availHeight = (b - t - paddingTop - paddingBottom).coerceAtLeast(0)
        val childWidth = child.measuredWidth
        val childHeight = child.measuredHeight

        val rect = RotationMath.computeCenteredLayoutRect(
            parentWidth = availWidth,
            parentHeight = availHeight,
            childWidth = childWidth,
            childHeight = childHeight
        )

        child.layout(
            paddingLeft + rect.left,
            paddingTop + rect.top,
            paddingLeft + rect.right,
            paddingTop + rect.bottom
        )

        val pivot = RotationMath.computePivot(childWidth, childHeight)
        child.pivotX = pivot.x
        child.pivotY = pivot.y
        child.rotation = rotationAngle.degrees.toFloat()

        // Isolate rotated WebView in a GPU hardware layer so Chromium draws at 0° into an FBO
        // and the Android compositor rotates the resulting texture cleanly at 90°/180°/270°.
        val desiredLayerType = if (rotationAngle == RotationAngle.DEG_0) {
            LAYER_TYPE_NONE
        } else {
            LAYER_TYPE_HARDWARE
        }
        if (child.layerType != desiredLayerType) {
            child.setLayerType(desiredLayerType, null)
        }
    }
}
