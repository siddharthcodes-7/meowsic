package com.surya.meowsic

import com.surya.meowsic.data.cache.playbackWindow
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.repository.playlistCoverUrls
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.library.*
import com.surya.meowsic.service.*
import com.surya.meowsic.widget.*
import com.surya.meowsic.data.auth.YouTubeAccountInfo
import com.surya.meowsic.data.auth.SyncedYouTubePlaylist
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class LibraryWidgetTest {
    private fun track(n: Int) = Song("id$n", "Title $n", "Artist $n", "")
    private val songs = (0..100).map(::track)

    @Test fun restoreWindowContainsCurrentTrackAndQueueRowsUseAbsoluteIndices() {
        for (index in listOf(0, 49, 50, 75, 100)) {
            val (window, offset) = playbackWindow(songs, index)
            assertEquals(songs[index], window[offset])
            assertEquals(50, window.size)
        }
        val queue = ServiceQueueSnapshot(songs, 75)
        assertEquals(75..87, queue.visibleQueue())
        assertTrue(queue.accepts(76, "id76", queue.revision))
        assertFalse(queue.copy(queue = songs.dropLast(1)).accepts(76, "id76", queue.revision))
        assertFalse(queue.accepts(500, null, queue.revision))
        assertFalse(queue.accepts(75, "id76", queue.revision))
        assertTrue(ServiceQueueSnapshot().visibleQueue().isEmpty())
    }

    @Test fun manualNextIgnoresRepeatOneAndWraps() {
        val queue = ServiceQueueSnapshot(songs, 75, "ONE")
        assertEquals(75, resolveServiceStepIndex(queue, true))
        assertEquals(76, resolveServiceStepIndex(queue, true, automatic = false))
        assertEquals(0, resolveServiceStepIndex(queue.copy(currentIndex = 100), true, automatic = false))
    }

    @Test fun sortPinSearchAndOfflineProjectionUseIndependentDates() {
        val rows = listOf(
            CollectionRecord("local:1", "Zebra", creator = "You", savedAt = 10, lastPlayed = 100),
            CollectionRecord("album:1", "Amber", creator = "Ana", savedAt = 80),
            CollectionRecord("artist:2", "Sol", savedAt = 2, pinnedAt = 60),
            CollectionRecord("favourites", "Favourite Songs")
        ).map { LibraryItem(it) }
        fun shown(sort: LibrarySort = LibrarySort.RECENT, filter: String? = null, query: String = "") =
            visibleItems(rows, filter, query, sort, mapOf("local:1" to 2))
        assertEquals(listOf("favourites", "artist:2", "local:1", "album:1"), shown().map { it.key })
        for (sort in listOf(LibrarySort.ADDED, LibrarySort.CREATOR, LibrarySort.NAME)) {
            assertEquals("album:1", shown(sort)[2].key)
        }
        assertEquals("artist:2", shown(filter = "Artists").single().key)
        assertEquals("album:1", shown(query = "aNa").single().key)
        assertEquals(listOf(0, 2), shown(filter = "Downloaded").map { it.count })
        assertEquals("favourites", shown(filter = "Playlists").first().key)
    }

    @Test fun collageUsesTheFirstFourDistinctNonBlankCoversInPlaylistOrder() {
        val urls = sequenceOf("", "a", "b", "a", " ", "c", "d", "e")
        assertEquals(listOf("a", "b", "c", "d"), playlistCoverUrls(urls))
        assertEquals(listOf("a"), playlistCoverUrls(sequenceOf("a", "", "a")))
        assertTrue(playlistCoverUrls(emptySequence()).isEmpty())
    }

    @Test fun playlistLabelsPreferTheCreatorAndKeepOfflineCounts() {
        val local = LibraryItem(CollectionRecord("local:42", creator = "You"), 4)
        assertEquals("Playlist · You", local.subtitle(offline = false))
        val offline = visibleItems(listOf(local), "Downloaded", "", LibrarySort.NAME, mapOf(local.key to 2))
        assertEquals("Playlist · 2 offline", offline.single().subtitle(offline = true))
        val synced = SyncedYouTubePlaylist("list", "Mix", "Playlist • 2Pac • 42 songs", "")
        assertEquals("2Pac", synced.creatorName)
        assertEquals("", synced.copy(subtitle = "Playlist • 42 songs").creatorName)
        assertEquals("Playlist · 1 song", LibraryItem(CollectionRecord("playlist:a"), 1).subtitle(false))
    }

    @Test fun playingHighlightTracksOnlyTheCurrentMusicSource() {
        val queue = ServiceQueueSnapshot(songs, 2, source = "local:42")
        assertEquals("local:42", queue.playingCollection("id2", true))
        assertNull(queue.playingCollection("id1", true))
        assertNull(queue.playingCollection("id2", false))
        assertNull(queue.copy(podcast = true).playingCollection("id2", true))
        assertNull(queue.copy(currentIndex = -1).playingCollection(null, true))
    }

    @Test fun weekIsLocalAndSplitsPlaysAcrossMidnightWithoutCountingTwice() {
        val zone = ZoneId.of("Asia/Kolkata")
        val monday = LocalDate.of(2026, 12, 21)
        val start = monday.atStartOfDay(zone).minusSeconds(10).toInstant()
        val days = listeningSlices(track(1), start, 25000, true, zone)
        assertEquals(listOf(10000L, 15000L), days.map { it.elapsed })
        assertEquals(listOf(1, 0), days.map { it.plays })
        assertEquals(monday.toEpochDay(), weekStart(monday.plusDays(6)))
        assertEquals(monday.minusDays(7).toEpochDay(), weekStart(monday.minusDays(1)))
        val resumed = listeningSlices(track(1), start.plusSeconds(60), 5000, false, zone)
        val other = listeningSlices(track(2), start.plusSeconds(80), 29000, true, zone)
        val stats = weeklyInsights(days + resumed + other)
        assertEquals(59000L, stats.elapsed)
        assertEquals(2, stats.plays)
        assertEquals("id1", stats.top?.id)
        assertEquals("Artist 1", stats.artist)
        assertNull(weeklyInsights(emptyList()).top)
    }

    @Test fun tilesFitTheAvailableSpaceAtFourAndFiveColumns() {
        for ((width, height) in listOf(288 to 158, 320 to 168, 380 to 176, 420 to 220)) {
            val side = quickTileDp(width, height)
            assertTrue(side >= 48)
            assertTrue(side * 5 + 48 <= width)
            assertTrue(side + 110 <= height)
        }
    }

    @Test fun signedOutAndOtherAccountsNeverInheritSyncedPins() {
        val first = YouTubeAccountInfo(isLoggedIn = true, libraryId = "first")
        val synced = listOf(SyncedYouTubePlaylist("sharedId", "Shared", "Owner", ""))
        val rows = listOf(CollectionRecord(first.scopeKey + "sharedId", pinnedAt = 1))
        fun items(user: YouTubeAccountInfo) = libraryItems(rows, emptyList(), emptyMap(), synced, user, 0)
        assertEquals(1, items(YouTubeAccountInfo()).size)
        assertTrue(items(first).last().pinned)
        assertFalse(items(first.copy(libraryId = "second")).last().pinned)
    }

    @Test fun bitmapBudgetsLeaveRoomForTheViewsAndText() {
        val art = 4 * MAIN_ART_PX * MAIN_ART_PX
        val tile = 4 * TILE_ART_PX * TILE_ART_PX
        val row = 4 * QUEUE_ART_PX * QUEUE_ART_PX
        val budget = 768 * 1024
        assertTrue(art + 5 * tile < budget)
        assertTrue(6 * tile < budget)
        assertTrue(art + (UPCOMING_LIMIT + 1) * row < budget)
        assertTrue(2 * art < budget)
    }
}
