package com.surya.meowsic

import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import com.surya.meowsic.ui.theme.frostedBlurPx
import com.surya.meowsic.ui.theme.frostedScrimAlpha
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassVariantTest {

    @Test
    fun fromKey_defaultsToPureLiquidAndMapsStoredValues() {
        assertEquals(MeowsicGlassVariant.PURE_LIQUID, MeowsicGlassVariant.fromKey(null))
        assertEquals(MeowsicGlassVariant.PURE_LIQUID, MeowsicGlassVariant.fromKey(""))
        assertEquals(MeowsicGlassVariant.PURE_LIQUID, MeowsicGlassVariant.fromKey("unknown"))
        assertEquals(MeowsicGlassVariant.PURE_LIQUID, MeowsicGlassVariant.fromKey("pure_liquid"))
        assertEquals(MeowsicGlassVariant.FROSTED, MeowsicGlassVariant.fromKey("frosted"))
    }

    @Test
    fun frostedAdaptiveMath_clampsScrimAndInterpolatesBlurAcrossLuminance() {
        assertEquals(0.12f, frostedScrimAlpha(0.1f), 0.0001f)
        assertEquals(0.12f, frostedScrimAlpha(0.3f), 0.0001f)
        assertEquals(0.272f, frostedScrimAlpha(0.5f), 0.001f)
        assertEquals(0.50f, frostedScrimAlpha(0.8f), 0.0001f)
        assertEquals(0.50f, frostedScrimAlpha(1.0f), 0.0001f)

        assertEquals(2f, frostedBlurPx(luminance = 0f, densityPxPerDp = 1f), 0.001f)
        assertEquals(8f, frostedBlurPx(luminance = 0.5f, densityPxPerDp = 1f), 0.001f)
        assertEquals(16f, frostedBlurPx(luminance = 1f, densityPxPerDp = 1f), 0.001f)
    }
}
