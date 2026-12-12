package com.surya.meowsic.util

import android.app.Activity
import android.os.Build
import android.view.Display

object MeowsicDisplayRefreshHelper {
    fun apply(activity: Activity, enableHighRefreshRate: Boolean) {
        val window = activity.window ?: return
        val params = window.attributes

        if (!enableHighRefreshRate) {
            params.preferredDisplayModeId = 0
            params.preferredRefreshRate = 0f
            window.attributes = params
            return
        }

        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }

        if (display == null) return

        val currentMode = display.mode ?: return
        val supportedModes = display.supportedModes ?: return

        // Pick the highest refresh rate matching the current physical resolution
        val bestMode = supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: supportedModes.maxByOrNull { it.refreshRate }

        if (bestMode != null) {
            params.preferredDisplayModeId = bestMode.modeId
            params.preferredRefreshRate = bestMode.refreshRate
            window.attributes = params
        }
    }
}
