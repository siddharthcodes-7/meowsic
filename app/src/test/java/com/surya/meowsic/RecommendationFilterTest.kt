package com.surya.meowsic

import com.surya.meowsic.data.recommendation.InteractionType
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.domain.Song
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecommendationFilterTest {

    @Before
    fun setUp() {
        MeowsicFeedQualityFilter.clearInMemoryForTest()
        MeowsicRecommendationEngine.clearInMemoryForTest()
    }

    @After
    fun tearDown() {
        MeowsicFeedQualityFilter.clearInMemoryForTest()
        MeowsicRecommendationEngine.clearInMemoryForTest()
    }

    @Test
    fun feedQualityFilter_stripsSpamAndAllowsOfficialAudioAndCollections() {
        assertFalse(MeowsicFeedQualityFilter.isAllowedShelf("Covers and remixes"))
        assertFalse(MeowsicFeedQualityFilter.isAllowedShelf("Recommended music videos"))
        assertTrue(MeowsicFeedQualityFilter.isAllowedShelf("Artists you like"))
        assertTrue(MeowsicFeedQualityFilter.isAllowedShelf("Trending songs for you"))

        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("id1", "Sheru Bhai Trance", "DJ Mix"))
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("id2", "Blinding Lights (Slowed + Reverb)", "Edits"))
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("id3", "Official Video", "766K views"))
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("id4", "Midnight Vibe 🔥", "Artist"))
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("id5", "Song A x Song B", "Creator"))

        assertTrue(MeowsicFeedQualityFilter.isGenuineItem("id6", "Song A x Song B (From \"Movie\")", "Official Artist"))
        assertTrue(MeowsicFeedQualityFilter.isGenuineItem("id7", "Blinding Lights", "The Weeknd"))
        assertTrue(
            MeowsicFeedQualityFilter.isGenuineItem(
                id = "pl1",
                title = "Today's Biggest Hits",
                subtitleOrArtist = "Playlist",
                browseId = "VLRDCLAK5uy_example"
            )
        )
    }

    @Test
    fun feedQualityFilter_upgradesSquareCoversAndPersistsNotInterested() {
        val raw = "https://lh3.googleusercontent.com/sample-cover=w120-h120-l90-rj"
        assertEquals(
            "https://lh3.googleusercontent.com/sample-cover=w544-h544-l90-rj",
            MeowsicFeedQualityFilter.crispSquareThumbnailUrl(raw)
        )
        assertTrue(MeowsicFeedQualityFilter.isOfficialSquareThumbnail(raw))
        assertFalse(MeowsicFeedQualityFilter.isOfficialSquareThumbnail("https://i.ytimg.com/vi/abc123/hqdefault.jpg"))

        MeowsicFeedQualityFilter.markNotInterested("bad_song", "Spam Artist, Featured")
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("bad_song", "Track", "Other Artist"))
        assertFalse(MeowsicFeedQualityFilter.isGenuineItem("other_id", "Track", "Spam Artist"))
    }

    @Test
    fun recommendationEngine_weightsImplicitSignalsAndRanks8020() {
        val likedArtistSong = Song("s1", "Track 1", "Arijit Singh, Someone", "https://lh3.googleusercontent.com/1=w120-h120")
        val skippedSong = Song("s2", "Track 2", "Skipped Artist", "")

        MeowsicRecommendationEngine.recordEvent(likedArtistSong, InteractionType.ADDED_TO_PLAYLIST)
        MeowsicRecommendationEngine.recordEvent(likedArtistSong, InteractionType.LIKED)
        MeowsicRecommendationEngine.recordEvent(skippedSong, InteractionType.SKIPPED_EARLY, listenDurationSec = 10)

        assertEquals("Arijit Singh", MeowsicRecommendationEngine.topArtists.value.first().artistName)
        assertTrue(
            MeowsicRecommendationEngine.scoreCandidate("fresh_id", "New Song", "Arijit Singh") >
                MeowsicRecommendationEngine.scoreCandidate("s2", "Track 2", "Skipped Artist")
        )

        val candidates = listOf("a1", "a2", "a3", "a4", "a5", "a6")
        val ranked = MeowsicRecommendationEngine.rankWithExploration(
            candidates = candidates,
            idSelector = { it },
            titleSelector = { if (it == "a6") "New Hit" else "Other" },
            subtitleSelector = { if (it == "a6") "Arijit Singh" else "Unknown" }
        )
        assertEquals(6, ranked.size)
        assertEquals("a6", ranked.first())
    }
}
