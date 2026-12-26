package com.surya.meowsic

import com.surya.meowsic.data.audio.MeowsicEqPresets
import com.surya.meowsic.data.audio.MeowsicEqualizerEngine
import com.surya.meowsic.data.preferences.MeowsicDownloadQuality
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.MeowsicThemeConfig
import com.surya.meowsic.ui.theme.MeowsicThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpgradeLogicUnitTest {

    @Test
    fun downloadQualityPresetsMatchSpecAndExcludeItag139() {
        val entries = MeowsicDownloadQuality.entries
        assertEquals(4, entries.size)
        assertEquals("Low - 66kbps", MeowsicDownloadQuality.LOW_66.displayLabel)
        assertEquals("Medium - 129kbps", MeowsicDownloadQuality.MEDIUM_129.displayLabel)
        assertEquals("High Opus - 256kbps (YT Premium)", MeowsicDownloadQuality.HIGH_OPUS_256.displayLabel)
        assertEquals("High AAC - 256kbps (YT Premium)", MeowsicDownloadQuality.HIGH_AAC_256.displayLabel)
        assertEquals(MeowsicDownloadQuality.MEDIUM_129, MeowsicDownloadQuality.fromName("UNKNOWN_VALUE"))
        entries.forEach { q ->
            assertFalse("itag 139 must stay excluded in ${q.name}", 139 in q.preferredItags)
        }
    }

    @Test
    fun equalizerPresetsAndAutoEqCurvesAreValid10BandDefinitions() {
        assertEquals(10, MeowsicEqualizerEngine.BAND_FREQUENCIES_HZ.size)
        assertEquals(10, MeowsicEqualizerEngine.BAND_LABELS.size)
        assertEquals(17, MeowsicEqPresets.ALL.size)
        assertEquals("flat", MeowsicEqPresets.ALL.first().id)
        assertTrue(MeowsicEqPresets.ALL.all { it.bandsDb.size == 10 })
        assertTrue(MeowsicEqPresets.AUTO_EQ_PROFILES.size >= 10)
        assertTrue(MeowsicEqPresets.AUTO_EQ_PROFILES.all { it.bandsDb.size == 10 })
    }

    @Test
    fun themeDefaultsToAmoledCrimsonPinkAndNavTokensMatchHex() {
        val config = MeowsicThemeConfig()
        assertEquals(MeowsicThemeMode.AMOLED, config.mode)
        assertFalse(config.dynamicColor)
        assertEquals(344f, config.hueDegrees, 0.001f)
        assertEquals(6, MeowsicThemeMode.entries.size)
        assertEquals(0xFA / 255f, MeowsicNavTokens.AppleRed.red, 0.005f)
        assertEquals(0x24 / 255f, MeowsicNavTokens.AppleRed.green, 0.005f)
        assertEquals(0x3C / 255f, MeowsicNavTokens.AppleRed.blue, 0.005f)
        assertEquals(0.12f, MeowsicNavTokens.NavSelectedFill.alpha, 0.01f)
        assertEquals(0.18f, MeowsicNavTokens.NavSelectedBorder.alpha, 0.01f)
        assertEquals(MeowsicNavTokens.NavIdleIcon, MeowsicNavTokens.NavIdle)
        assertEquals(0.94f, MeowsicNavTokens.NavIdleIcon.alpha, 0.01f)
        assertEquals(0.88f, MeowsicNavTokens.NavIdleLabel.alpha, 0.01f)
        assertEquals(0.72f, MeowsicNavTokens.GlassTint.alpha, 0.01f)
        assertEquals(0.82f, MeowsicNavTokens.LightGlassTint.alpha, 0.01f)
        assertEquals(0.20f, MeowsicNavTokens.GlassBorder.alpha, 0.01f)
    }
}
