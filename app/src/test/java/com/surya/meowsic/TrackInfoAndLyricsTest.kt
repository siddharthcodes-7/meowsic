package com.surya.meowsic

import com.surya.meowsic.data.player.MeowsicTrackInfoRepository
import com.surya.meowsic.presentation.player.hasInstrumentalGap
import com.surya.meowsic.presentation.player.resolveLyricDisplayText
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackInfoAndLyricsTest {

    @Test
    fun upgradeArtistThumbnailUrl_upgradesLowResGoogleUrls() {
        assertEquals(
            "https://yt3.googleusercontent.com/abc=w720-h720-l90-rj",
            MeowsicTrackInfoRepository.upgradeArtistThumbnailUrl(
                "https://yt3.googleusercontent.com/abc=s88-c-k-c0x00ffffff-no-rj"
            )
        )
        assertEquals(
            "https://lh3.googleusercontent.com/xyz=w720-h720-l90-rj",
            MeowsicTrackInfoRepository.upgradeArtistThumbnailUrl(
                "//lh3.googleusercontent.com/xyz=w120-h120-l90-rj"
            )
        )
        assertEquals(
            "https://lh3.googleusercontent.com/bare=w720-h720-l90-rj",
            MeowsicTrackInfoRepository.upgradeArtistThumbnailUrl(
                "https://lh3.googleusercontent.com/bare"
            )
        )
    }

    @Test
    fun formatUploadDate_formatsIsoAndStripsPrefixes() {
        assertEquals("Dec 9, 2024", MeowsicTrackInfoRepository.formatUploadDate("2024-12-09"))
        assertEquals("Dec 9, 2024", MeowsicTrackInfoRepository.formatUploadDate("2024-12-09T12:34:56Z"))
        assertEquals("Oct 15, 2026", MeowsicTrackInfoRepository.formatUploadDate("Premiered Oct 15, 2026"))
        assertNull(MeowsicTrackInfoRepository.formatUploadDate("   "))
    }

    @Test
    fun parseTrackTimestamps_extractsValidMsAndSkipsInvalidSeconds() {
        val text = "Intro 0:00\nChorus 1:23\nOutro 1:02:05\nBad 1:75"
        val spans = MeowsicTrackInfoRepository.parseTrackTimestamps(text)

        assertEquals(3, spans.size)
        assertEquals(0L, spans[0].timeMs)
        assertEquals("0:00", spans[0].label)
        assertEquals(83_000L, spans[1].timeMs)
        assertEquals("1:23", spans[1].label)
        assertEquals(3_725_000L, spans[2].timeMs)
        assertEquals("1:02:05", spans[2].label)
    }

    @Test
    fun parseCombinedTrackInfo_mergesNextPlayerAndRydGracefully() {
        assertNull(
            MeowsicTrackInfoRepository.parseCombinedTrackInfo(
                videoId = "v1",
                nextJson = null,
                playerJson = null,
                rydJson = null,
                fallbackArtistName = "Fallback"
            )
        )

        val ownerRenderer = JSONObject().apply {
            put("title", JSONObject().put("runs", JSONArray().put(JSONObject().put("text", "Sid Sriram - Topic"))))
            put("navigationEndpoint", JSONObject().put("browseEndpoint", JSONObject().put("browseId", "UC123456")))
            put(
                "thumbnail",
                JSONObject().put(
                    "thumbnails",
                    JSONArray()
                        .put(JSONObject().put("url", "https://yt3.googleusercontent.com/p=s88").put("width", 88))
                        .put(JSONObject().put("url", "https://yt3.googleusercontent.com/p=s176").put("width", 176))
                )
            )
            put("subscriberCountText", JSONObject().put("simpleText", "1.36M subscribers"))
        }
        val nextJson = JSONObject().put(
            "contents",
            JSONObject().put(
                "twoColumnWatchNextResults",
                JSONObject().put(
                    "results",
                    JSONObject().put(
                        "results",
                        JSONObject().put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "videoSecondaryInfoRenderer",
                                    JSONObject()
                                        .put("owner", JSONObject().put("videoOwnerRenderer", ownerRenderer))
                                        .put("attributedDescription", JSONObject().put("content", "Provided by Label 0:45"))
                                )
                            )
                        )
                    )
                )
            )
        )
        val playerJson = JSONObject()
            .put("videoDetails", JSONObject().put("viewCount", "12476544"))
            .put(
                "microformat",
                JSONObject().put(
                    "playerMicroformatRenderer",
                    JSONObject().put("publishDate", "2024-12-09")
                )
            )
        val rydJson = JSONObject()
            .put("likes", 98144L)
            .put("dislikes", 1854L)

        val info = MeowsicTrackInfoRepository.parseCombinedTrackInfo(
            videoId = "abc",
            nextJson = nextJson,
            playerJson = playerJson,
            rydJson = rydJson,
            fallbackArtistName = "Fallback"
        )!!

        assertEquals("Sid Sriram", info.authorName)
        assertEquals("UC123456", info.authorChannelId)
        assertEquals("https://yt3.googleusercontent.com/p=w720-h720-l90-rj", info.authorThumbnailUrl)
        assertEquals("1.36M subscribers", info.subscribersText)
        assertEquals("Dec 9, 2024", info.uploadDateFormatted)
        assertEquals(12476544L, info.viewCount)
        assertEquals(98144L, info.likeCount)
        assertEquals(1854L, info.dislikeCount)
        assertEquals("Provided by Label 0:45", info.description)
    }

    @Test
    fun hasInstrumentalGap_matchesFiveSecondThreshold() {
        assertFalse(hasInstrumentalGap(0L, 4_999L))
        assertFalse(hasInstrumentalGap(10_000L, 15_000L))
        assertTrue(hasInstrumentalGap(10_000L, 15_001L))
    }

    @Test
    fun resolveLyricDisplayText_replacesStrictlyWithOneLanguageAndFallsBackCleanly() {
        assertEquals(
            "உலகம் என",
            resolveLyricDisplayText("உலகம் என", "Ulagam ena", isTranslationEnabled = false)
        )
        assertEquals(
            "Ulagam ena",
            resolveLyricDisplayText("உலகம் என", "Ulagam ena", isTranslationEnabled = true)
        )
        assertEquals(
            "உலகம் என",
            resolveLyricDisplayText("உலகம் என", "   ", isTranslationEnabled = true)
        )
        assertEquals(
            "உலகம் என",
            resolveLyricDisplayText("உலகம் என", null, isTranslationEnabled = true)
        )
    }
}
