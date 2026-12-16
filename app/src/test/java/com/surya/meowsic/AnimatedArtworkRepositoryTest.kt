package com.surya.meowsic

import com.surya.meowsic.data.artwork.AnimatedArtworkRepository
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AnimatedArtworkRepositoryTest {

    @Test
    fun animatedArtworkPreferenceDefaultsOff() {
        assertFalse(MeowsicAppearancePrefs.animatedArtworkEnabled.value)
    }

    @Test
    fun cleansYouTubeTitleAndArtistNoiseBeforeLookup() {
        assertEquals(
            "Blinding Lights",
            AnimatedArtworkRepository.cleanQueryText("Blinding Lights (Official Music Video) [HD]")
        )
        assertEquals(
            "Starboy",
            AnimatedArtworkRepository.cleanQueryText("Starboy [Explicit] (feat. Daft Punk)")
        )
        assertEquals(
            "The Weeknd",
            AnimatedArtworkRepository.cleanArtistName("The Weeknd - Topic, Daft Punk & Ariana Grande")
        )
    }

    @Test
    fun extractsHttpsAmpAmbientVideoAndRejectsHttpUrls() {
        val validHtml = """
            <html><body>
            <amp-ambient-video src="https://mvod.itunes.apple.com/itunes-assets/HLSVideo126/v4/aa/bb/cc/master.m3u8"></amp-ambient-video>
            </body></html>
        """.trimIndent()
        val parsed = AnimatedArtworkRepository.extractAnimatedArtworkFromHtml(validHtml)
        assertNotNull(parsed)
        assertEquals(
            "https://mvod.itunes.apple.com/itunes-assets/HLSVideo126/v4/aa/bb/cc/master.m3u8",
            parsed?.hlsUrl
        )

        val httpOnlyHtml = """
            <html><body>
            <amp-ambient-video src="http://mvod.itunes.apple.com/insecure.m3u8"></amp-ambient-video>
            </body></html>
        """.trimIndent()
        assertNull(AnimatedArtworkRepository.extractAnimatedArtworkFromHtml(httpOnlyHtml))
    }

    @Test
    fun extractsMvodM3u8FallbackFromHtml() {
        val html = """
            <script>var x = "https://mvod.itunes.apple.com/itunes-assets/Motion/v4/11/22/33/loop_master.m3u8";</script>
        """.trimIndent()
        val parsed = AnimatedArtworkRepository.extractAnimatedArtworkFromHtml(html)
        assertEquals(
            "https://mvod.itunes.apple.com/itunes-assets/Motion/v4/11/22/33/loop_master.m3u8",
            parsed?.hlsUrl
        )
    }
}
