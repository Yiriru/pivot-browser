package com.pivotbrowser.app.rotation

import android.content.Context
import android.content.SharedPreferences

class RotationPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAngle(): RotationAngle {
        val degrees = prefs.getInt(KEY_GLOBAL_ROTATION_DEGREES, 0)
        return RotationAngle.fromDegrees(degrees)
    }

    fun saveAngle(angle: RotationAngle) {
        prefs.edit().putInt(KEY_GLOBAL_ROTATION_DEGREES, angle.degrees).commit()
    }

    var lockPhysicalOrientation: Boolean
        get() = prefs.getBoolean(KEY_LOCK_PHYSICAL_ORIENTATION, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCK_PHYSICAL_ORIENTATION, value).commit()
        }

    companion object {
        const val PREFS_NAME = "pivot_browser_prefs"
        private const val KEY_GLOBAL_ROTATION_DEGREES = "global_rotation_degrees"
        private const val KEY_LOCK_PHYSICAL_ORIENTATION = "lock_physical_orientation"
    }
}
