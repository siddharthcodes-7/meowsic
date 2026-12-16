package com.surya.meowsic

import com.surya.meowsic.data.canvas.MeowsicCanvasRepository
import com.surya.meowsic.data.canvas.SpotifyAuthStore
import com.surya.meowsic.ui.screens.SPOTIFY_STATUS_URL_REGEX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyCanvasRepositoryTest {

    @Test
    fun extractSpDcValue_handlesRawTokensAndCookieHeaders() {
        assertEquals("AQD_token_123", SpotifyAuthStore.extractSpDcValue("  AQD_token_123  "))
        assertEquals(
            "AQD_token_456",
            SpotifyAuthStore.extractSpDcValue("sp_t=foo; SP_DC=AQD_token_456; sp_key=bar"),
        )
        assertEquals("", SpotifyAuthStore.extractSpDcValue("sp_t=foo; sp_key=bar"))
        assertEquals("", SpotifyAuthStore.extractSpDcValue("   "))
    }

    @Test
    fun statusUrlRegex_matchesSpotifyStatusWithOrWithoutFlowCtxAndRejectsOthers() {
        assertTrue(SPOTIFY_STATUS_URL_REGEX.matches("https://accounts.spotify.com/en/status"))
        assertTrue(SPOTIFY_STATUS_URL_REGEX.matches("https://accounts.spotify.com/status?flow_ctx=abc-123"))
        assertTrue(SPOTIFY_STATUS_URL_REGEX.matches("https://accounts.spotify.com/en/status?flow_ctx=xyz&a=1"))
        assertFalse(SPOTIFY_STATUS_URL_REGEX.matches("https://accounts.spotify.com/en/login"))
        assertFalse(SPOTIFY_STATUS_URL_REGEX.matches("https://evil.example/accounts.spotify.com/en/status"))
    }

    @Test
    fun cleanPrimaryArtistAndBaseTitle_normalizeYouTubeNoiseAndFeaturingSuffixes() {
        assertEquals(
            "Daft Punk",
            MeowsicCanvasRepository.cleanPrimaryArtist("Daft Punk - Topic, Pharrell Williams (Singer)"),
        )
        assertEquals(
            "Anirudh Ravichander",
            MeowsicCanvasRepository.cleanPrimaryArtist("Music Director, Anirudh Ravichander & Jonita Gandhi"),
        )
        assertEquals(
            "Starboy",
            MeowsicCanvasRepository.baseTitle("Starboy (feat. Daft Punk) | Official Audio"),
        )
    }

    @Test
    fun buildLookupTitles_preservesReleaseTagFirstAndFallsBackToLatinBilingualSegment() {
        val releaseTitles = MeowsicCanvasRepository.buildLookupTitles("""Aasa Kooda (From "Think Indie")""")
        assertEquals("""Aasa Kooda - From "Think Indie"""", releaseTitles.first())
        assertTrue("Aasa Kooda" in releaseTitles)

        val bilingualTitles = MeowsicCanvasRepository.buildLookupTitles("死ぬのがいいわ - Shinunoga E-Wa")
        assertEquals("死ぬのがいいわ - Shinunoga E-Wa", bilingualTitles.first())
        assertTrue("Shinunoga E-Wa" in bilingualTitles)
    }
}
