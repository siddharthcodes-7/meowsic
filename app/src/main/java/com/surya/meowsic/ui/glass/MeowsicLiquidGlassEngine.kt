package com.surya.meowsic.ui.glass

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persistent global toggle and style variant for Meowsic Liquid Glass. */
object MeowsicGlassPreferences {
    private const val PREFS_NAME = "meowsic_ui_prefs"
    private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
    private const val KEY_GLASS_VARIANT = "meowsic_glass_variant"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _glassVariant = MutableStateFlow(MeowsicGlassVariant.PURE_LIQUID)
    val glassVariant: StateFlow<MeowsicGlassVariant> = _glassVariant.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _enabled.value = prefs.getBoolean(KEY_LIQUID_GLASS, false)
        _glassVariant.value = MeowsicGlassVariant.fromKey(
            prefs.getString(KEY_GLASS_VARIANT, MeowsicGlassVariant.PURE_LIQUID.storageKey)
        )
    }

    fun setEnabled(context: Context, value: Boolean) {
        _enabled.value = value
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIQUID_GLASS, value)
            .apply()
    }

    fun setGlassVariant(context: Context, variant: MeowsicGlassVariant) {
        _glassVariant.value = variant
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GLASS_VARIANT, variant.storageKey)
            .apply()
    }
}

val LocalMeowsicLiquidGlassEnabled = staticCompositionLocalOf { false }
