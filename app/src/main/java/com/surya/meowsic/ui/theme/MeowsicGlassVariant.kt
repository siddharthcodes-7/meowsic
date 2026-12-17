package com.surya.meowsic.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Glass rendering styles selectable when Meowsic Liquid Glass is enabled.
 */
enum class MeowsicGlassVariant(
    val storageKey: String,
    val label: String,
    val subtitle: String,
) {
    PURE_LIQUID(
        storageKey = "pure_liquid",
        label = "Pure Liquid Glass",
        subtitle = "Clear refractive glass with crisp edge lensing",
    ),
    FROSTED(
        storageKey = "frosted",
        label = "Frosted Glass",
        subtitle = "Smooth blurred translucent glass with adaptive dark tint",
    );

    companion object {
        fun fromKey(key: String?): MeowsicGlassVariant =
            entries.firstOrNull { it.storageKey == key } ?: PURE_LIQUID
    }
}

val LocalMeowsicGlassVariant = staticCompositionLocalOf { MeowsicGlassVariant.PURE_LIQUID }
