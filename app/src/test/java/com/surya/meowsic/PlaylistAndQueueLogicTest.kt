package com.surya.meowsic

import com.surya.meowsic.data.local.model.PlaylistMembershipRow
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.meowsicBuildTrackShareText
import com.surya.meowsic.presentation.library.buildPlaylistIdsBySong
import com.surya.meowsic.presentation.playlist.meowsicBuildPlaylistShareText
import com.surya.meowsic.presentation.playlist.meowsicFilterPlaylistTracks
import com.surya.meowsic.presentation.playlist.meowsicParseCollectionMeta
import com.surya.meowsic.presentation.playlist.meowsicPrimaryArtistName
import com.surya.meowsic.presentation.search.computeQueueAppend
import com.surya.meowsic.presentation.search.computeQueuePlayNext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistAndQueueLogicTest {

    private fun song(id: String, title: String = "Title $id", artist: String = "Artist $id") =
        Song(id = id, title = title, artist = artist, thumbnailUrl = "")

    @Test
    fun computeQueuePlayNext_insertsAfterCurrentAndMovesUpcomingDuplicate() {
        val s1 = song("s1")
        val s2 = song("s2")
        val s3 = song("s3")
        val s4 = song("s4")

        val insertedNew = computeQueuePlayNext(
            existingQueue = listOf(s1, s2, s3),
            currentIndex = 0,
            currentSong = s1,
            newSong = s4
        )
        assertEquals(listOf(s1, s4, s2, s3), insertedNew.queue)
        assertEquals(0, insertedNew.currentIndex)
        assertEquals(1, insertedNew.nextIndex)

        val movedUpcoming = computeQueuePlayNext(
            existingQueue = listOf(s1, s2, s3),
            currentIndex = 0,
            currentSong = s1,
            newSong = s3
        )
        assertEquals(listOf(s1, s3, s2), movedUpcoming.queue)
        assertEquals(0, movedUpcoming.currentIndex)
        assertEquals(1, movedUpcoming.nextIndex)

        val emptyWithCurrent = computeQueuePlayNext(
            existingQueue = emptyList(),
            currentIndex = -1,
            currentSong = s1,
            newSong = s4
        )
        assertEquals(listOf(s1, s4), emptyWithCurrent.queue)
        assertEquals(0, emptyWithCurrent.currentIndex)
        assertEquals(1, emptyWithCurrent.nextIndex)
    }

    @Test
    fun computeQueueAppend_appendsWithoutDisruptingCurrentIndex() {
        val s1 = song("s1")
        val s2 = song("s2")
        val s3 = song("s3")

        val appended = computeQueueAppend(
            existingQueue = listOf(s1, s2),
            currentIndex = 1,
            currentSong = s2,
            newSongs = listOf(s3)
        )
        assertEquals(listOf(s1, s2, s3), appended.queue)
        assertEquals(1, appended.currentIndex)
        assertEquals(2, appended.nextIndex)
    }

    @Test
    fun filterPlaylistTracks_matchesTitleOrArtistCaseInsensitively() {
        val tracks = listOf(
            song("1", "Midnight Rain", "Taylor Swift"),
            song("2", "Starboy", "The Weeknd"),
            song("3", "Blinding Lights", "The Weeknd")
        )

        assertEquals(tracks, meowsicFilterPlaylistTracks(tracks, "  "))
        assertEquals(listOf(tracks[1], tracks[2]), meowsicFilterPlaylistTracks(tracks, "weeknd"))
        assertEquals(listOf(tracks[0]), meowsicFilterPlaylistTracks(tracks, "RAIN"))
    }

    @Test
    fun parseCollectionMeta_extractsAuthorAndMetadataCleanly() {
        assertEquals(
            "Arijit Singh" to "Album • 2024",
            meowsicParseCollectionMeta("Album • Arijit Singh • 2024", isAlbum = true)
        )
        assertEquals(
            "YouTube Music" to "Playlist",
            meowsicParseCollectionMeta("Playlist • YouTube Music", isAlbum = false)
        )
        assertEquals(
            "" to "Album",
            meowsicParseCollectionMeta("", isAlbum = true)
        )
    }

    @Test
    fun primaryArtistAndShareHelpers_formatCleanly() {
        assertEquals("Arijit Singh", meowsicPrimaryArtistName("Arijit Singh, Shilpa Rao • 3:45"))
        val trackShare = meowsicBuildTrackShareText(song("dQw4w9WgXcQ", "Song A", "Artist B"))
        assertTrue(trackShare.contains("Song A — Artist B"))
        assertTrue(trackShare.contains("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))

        val playlistShare = meowsicBuildPlaylistShareText("Chill Mix", "VLPL12345")
        assertTrue(playlistShare.contains("https://music.youtube.com/playlist?list=PL12345"))
    }

    @Test
    fun buildPlaylistIdsBySong_groupsAndDeduplicatesMemberships() {
        val grouped = buildPlaylistIdsBySong(
            listOf(
                PlaylistMembershipRow(playlistId = 10L, songId = "songA"),
                PlaylistMembershipRow(playlistId = 25L, songId = "songA"),
                PlaylistMembershipRow(playlistId = 10L, songId = "songA"),
                PlaylistMembershipRow(playlistId = 25L, songId = "songB")
            )
        )

        assertEquals(setOf("10", "25"), grouped["songA"])
        assertEquals(setOf("25"), grouped["songB"])
        assertEquals(setOf("songA", "songB"), grouped.keys)
        assertTrue(buildPlaylistIdsBySong(emptyList()).isEmpty())
    }
}
