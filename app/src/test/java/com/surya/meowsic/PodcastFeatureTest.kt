package com.surya.meowsic

import com.surya.meowsic.podcast.PodcastEpisode
import com.surya.meowsic.podcast.PodcastRepository
import com.surya.meowsic.podcast.PodcastStorage
import com.surya.meowsic.podcast.toPlayableSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastFeatureTest {

    @Test
    fun mergeRecentSearch_dedupesMovesToTopAndCapsAtTen() {
        val seed = (1..10).map { "query $it" }
        val updated = PodcastStorage.mergeRecentSearch(seed, "Query 5")
        assertEquals(10, updated.size)
        assertEquals("Query 5", updated.first())
        assertEquals(1, updated.count { it.equals("query 5", ignoreCase = true) })

        val afterNew = PodcastStorage.mergeRecentSearch(updated, "Fresh Podcast")
        assertEquals(10, afterNew.size)
        assertEquals("Fresh Podcast", afterNew.first())
        assertFalse(afterNew.contains("query 10"))

        assertEquals(afterNew, PodcastStorage.mergeRecentSearch(afterNew, "   "))
    }

    @Test
    fun extractShowNameFromSubtitle_skipsDurationAndFallsBackCleanly() {
        assertEquals(
            "Figuring Out With Raj Shamani",
            PodcastRepository.extractShowNameFromSubtitle(
                subtitle = "990k views • 3 days ago • Figuring Out With Raj Shamani",
                fallback = "Popular episodes",
            ),
        )
        assertEquals(
            "Popular episodes",
            PodcastRepository.extractShowNameFromSubtitle(
                subtitle = "21:58",
                fallback = "Popular episodes",
            ),
        )
    }

    @Test
    fun episodeToPlayableSong_preservesPodcastMetadata() {
        val episode = PodcastEpisode(
            videoId = "ep_vid_123",
            title = "How Rockets Work",
            subtitle = "120k views • 2 days ago • Space Talk",
            showName = "Space Talk",
            durationText = "42:15",
            thumbnailUrl = "https://example.com/thumb.jpg",
        )
        val song = episode.toPlayableSong()
        assertEquals("ep_vid_123", song.id)
        assertEquals("How Rockets Work", song.title)
        assertEquals("Space Talk", song.artist)
        assertEquals("https://example.com/thumb.jpg", song.thumbnailUrl)
        assertEquals("42:15", song.duration)
    }

    @Test
    fun durationRegex_matchesStandardEpisodeTimestamps() {
        assertTrue(PodcastRepository.durationRegex.matches("21:58"))
        assertTrue(PodcastRepository.durationRegex.matches("1:56:26"))
        assertFalse(PodcastRepository.durationRegex.matches("3 days ago"))
    }
}
