package com.surya.meowsic

import com.surya.meowsic.data.auth.KeystoreCrypto
import com.surya.meowsic.data.import.YouTubePlaylistImporter
import com.surya.meowsic.data.security.SecurityValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator

class SecurityHardeningTest {

    @Test
    fun aesGcm_encryptsWithUniqueIvAndDetectsTampering() {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()
        val cookie = "SAPISID=abc123; __Secure-3PAPISID=xyz789; SID=secret_token"

        val enc1 = KeystoreCrypto.encryptWithKey(cookie, key)
        val enc2 = KeystoreCrypto.encryptWithKey(cookie, key)

        assertTrue(enc1.startsWith("v1:"))
        assertNotEquals("Same plaintext must produce different IV ciphertexts", enc1, enc2)
        assertEquals(cookie, KeystoreCrypto.decryptWithKey(enc1, key))
        assertEquals(cookie, KeystoreCrypto.decryptWithKey(enc2, key))

        // Corrupt payload bytes -> GCM auth tag check must fail cleanly returning null
        val raw = java.util.Base64.getDecoder().decode(enc1.removePrefix("v1:"))
        raw[raw.lastIndex] = (raw[raw.lastIndex].toInt() xor 0xFF).toByte()
        val tampered = "v1:" + java.util.Base64.getEncoder().encodeToString(raw)
        assertNull(KeystoreCrypto.decryptWithKey(tampered, key))
        assertNull(KeystoreCrypto.decryptWithKey(cookie, key))
    }

    @Test
    fun playTogetherWssUrl_allowsPublicWssAndBlocksWsAndSsrf() {
        assertNotNull(SecurityValidators.validatePublicWssUrl("wss://metroserverx.meowery.eu/ws"))
        assertNotNull(SecurityValidators.validatePublicWssUrl("  wss://relay.example.com:8443/room "))

        assertNull(SecurityValidators.validatePublicWssUrl("ws://metroserverx.meowery.eu/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("https://metroserverx.meowery.eu/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://localhost/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://sub.localhost:8080/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://server.local/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://metadata.internal/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://127.0.0.1/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://10.0.0.1/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://172.16.5.4/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://192.168.1.50/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://169.254.169.254/latest"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://[::1]/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://[fe80::1]/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://[fd00::1]/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://2130706433/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("wss://user:pass@relay.example.com/ws"))
        assertNull(SecurityValidators.validatePublicWssUrl("not-a-url"))
    }

    @Test
    fun loginWebViewUrlAllowlist_permitsTrustedHttpsOnly() {
        assertTrue(SecurityValidators.isAllowedYouTubeLoginUrl("https://accounts.google.com/ServiceLogin"))
        assertTrue(SecurityValidators.isAllowedYouTubeLoginUrl("https://music.youtube.com/"))
        assertTrue(SecurityValidators.isAllowedYouTubeLoginUrl("https://accounts.youtube.com/accounts/SetSID"))
        assertTrue(SecurityValidators.isAllowedYouTubeLoginUrl("https://myaccount.google.com/"))
        assertTrue(SecurityValidators.isAllowedYouTubeLoginUrl("https://consent.google.com/"))

        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("http://music.youtube.com/"))
        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("javascript:alert(1)"))
        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("file:///etc/hosts"))
        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("intent://scan/#Intent;end"))
        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("https://evil-google.com/ServiceLogin"))
        assertFalse(SecurityValidators.isAllowedYouTubeLoginUrl("https://accounts.google.com.evil.com/"))
    }

    @Test
    fun hostAllowlistAndCookieDomainCheck_rejectLookalikesAndQueryBypass() {
        assertNotNull(
            SecurityValidators.parseAllowedHttpsUrl(
                "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M",
                SecurityValidators.SPOTIFY_ALLOWED_HOSTS
            )
        )
        assertNotNull(
            SecurityValidators.parseAllowedHttpsUrl(
                "https://spotify.link/abc123",
                SecurityValidators.SPOTIFY_ALLOWED_HOSTS
            )
        )
        assertNull(
            SecurityValidators.parseAllowedHttpsUrl(
                "http://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M",
                SecurityValidators.SPOTIFY_ALLOWED_HOSTS
            )
        )
        assertNull(
            SecurityValidators.parseAllowedHttpsUrl(
                "https://169.254.169.254/?open.spotify.com",
                SecurityValidators.SPOTIFY_ALLOWED_HOSTS
            )
        )

        // Cookie attachment check for downloads
        assertTrue(
            SecurityValidators.isDomainOrSubdomainHttps(
                "https://rr3---sn-4g5ednsd.googlevideo.com/videoplayback?id=1",
                SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
            )
        )
        assertFalse(
            SecurityValidators.isDomainOrSubdomainHttps(
                "https://evil.com/steal?url=https://youtube.com",
                SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
            )
        )
        assertFalse(
            SecurityValidators.isDomainOrSubdomainHttps(
                "http://www.youtube.com/watch?v=dQw4w9WgXcQ",
                SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
            )
        )
        assertFalse(
            SecurityValidators.isDomainOrSubdomainHttps(
                "https://notyoutube.com/audio",
                SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
            )
        )
    }

    @Test
    fun mediaIdAndPathContainment_preventTraversalAndPrefixEscapes() {
        assertEquals("dQw4w9WgXcQ", SecurityValidators.sanitizeValidatedMediaId(" dQw4w9WgXcQ "))
        assertEquals("abc_12-XYZ", SecurityValidators.sanitizeValidatedMediaId("abc_12-XYZ"))
        assertNull(SecurityValidators.sanitizeValidatedMediaId("short"))
        assertNull(SecurityValidators.sanitizeValidatedMediaId("../../etc/passwd"))
        assertNull(SecurityValidators.sanitizeValidatedMediaId("id/with/slash"))
        assertNull(SecurityValidators.sanitizeValidatedMediaId(""))

        val tempRoot = Files.createTempDirectory("meowsic_sec_test").toFile()
        try {
            val downloadsDir = File(tempRoot, "downloads").apply { mkdirs() }
            val siblingDir = File(tempRoot, "downloads_evil").apply { mkdirs() }
            val validFile = File(downloadsDir, "dQw4w9WgXcQ.audio")
            val escapedParent = File(downloadsDir, "../outside.audio")
            val escapedSibling = File(siblingDir, "steal.audio")

            assertNotNull(SecurityValidators.resolveContainedFile(downloadsDir, validFile))
            assertNull(SecurityValidators.resolveContainedFile(downloadsDir, downloadsDir))
            assertNull(SecurityValidators.resolveContainedFile(downloadsDir, escapedParent))
            assertNull(SecurityValidators.resolveContainedFile(downloadsDir, escapedSibling))
            assertNull(SecurityValidators.resolveContainedChild(downloadsDir, "../bad.audio"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun youtubePlaylistExtractor_enforcesHttpsAndHostAllowlist() {
        assertEquals(
            "PL1234567890",
            YouTubePlaylistImporter.extractPlaylistId("https://music.youtube.com/playlist?list=PL1234567890")
        )
        assertEquals(
            "RDabcdef123",
            YouTubePlaylistImporter.extractPlaylistId("https://youtu.be/dQw4w9WgXcQ?list=RDabcdef123")
        )
        assertEquals("PL1234567890", YouTubePlaylistImporter.extractPlaylistId("VLPL1234567890"))

        assertNull(YouTubePlaylistImporter.extractPlaylistId("http://music.youtube.com/playlist?list=PL1234567890"))
        assertNull(YouTubePlaylistImporter.extractPlaylistId("https://evil.com/playlist?list=PL1234567890"))
        assertNull(YouTubePlaylistImporter.extractPlaylistId("https://music.youtube.com.evil.com/?list=PL1234567890"))
        assertNull(YouTubePlaylistImporter.extractPlaylistId("../../etc/passwd"))
    }
}
