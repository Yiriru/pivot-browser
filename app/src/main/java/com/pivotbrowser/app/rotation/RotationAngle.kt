package com.pivotbrowser.app.rotation

enum class RotationAngle(val degrees: Int) {
    DEG_0(0),
    DEG_90(90),
    DEG_180(180),
    DEG_270(270);

    val isSwapped: Boolean
        get() = this == DEG_90 || this == DEG_270

    fun rotateCw(): RotationAngle = fromDegrees(degrees + 90)

    fun rotateCcw(): RotationAngle = fromDegrees(degrees + 270)

    companion object {
        fun fromDegrees(degrees: Int): RotationAngle {
            val normalized = ((degrees % 360) + 360) % 360
            return when {
                normalized in 45 until 135 -> DEG_90
                normalized in 135 until 225 -> DEG_180
                normalized in 225 until 315 -> DEG_270
                else -> DEG_0
            }
        }
    }
}
