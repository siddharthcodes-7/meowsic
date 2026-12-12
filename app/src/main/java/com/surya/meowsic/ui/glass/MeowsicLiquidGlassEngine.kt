package com.surya.meowsic.ui.glass

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persistent global toggle for Meowsic Liquid Glass (OFF by default so existing theme stays untouched). */
object MeowsicGlassPreferences {
    private const val PREFS_NAME = "meowsic_ui_prefs"
    private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _enabled.value = prefs.getBoolean(KEY_LIQUID_GLASS, false)
    }

    fun setEnabled(context: Context, value: Boolean) {
        _enabled.value = value
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIQUID_GLASS, value)
            .apply()
    }
}

val LocalMeowsicLiquidGlassEnabled = staticCompositionLocalOf { false }
