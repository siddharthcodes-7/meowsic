package com.surya.meowsic.presentation.home

import com.surya.meowsic.data.auth.YouTubeAccountInfo
import com.surya.meowsic.data.home.HomeFeedItem.Collection
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.model.PlaylistWithCount
import com.surya.meowsic.data.recommendation.*
import com.surya.meowsic.domain.Song
import java.util.UUID

internal fun YouTubeAccountInfo.homeScope() = if (!isLoggedIn) "guest"
    else UUID.nameUUIDFromBytes(libraryId.ifBlank { scopeKey }.toByteArray()).toString()

internal data class HomeLibrary(
    val likes: List<Song>, val playlistMusic: List<Song>, val playlists: List<PlaylistWithCount>,
    val images: Map<Long, List<String>>, val rows: List<CollectionRecord>
) {
    val music = (likes + playlistMusic).distinctBy { it.id }
    // A stored album tracklist can supply the relationship even without a network response.
    val localTracks by lazy {
        val albums = mutableMapOf<String, CollectionRecord>()
        rows.filter { it.kind == "album" && it.title.isNotBlank() }.forEach { album ->
            album.ids.forEach { id -> albums.putIfAbsent(id, album) }
        }
        music.take(60).map { song ->
            val track = song.homeTrack()
            albums[song.id]?.let { track.copy(albumId = it.id, albumName = it.title) } ?: track
        }
    }

    fun profile(events: List<TrackInteraction>, now: Long): MeowsicTasteProfile {
        val creators = rows.filter { it.savedAt > 0 }.mapNotNull {
            when (it.kind) {
                "artist" -> it.title
                "album" -> it.creator
                else -> null
            }
        }
        val base = buildTaste(events, music, creators, now)
        return base.copy(seeds = base.seeds.filter { base.allowed(it.homeTrack()) })
    }

    fun recent(sessions: List<Collection>, account: YouTubeAccountInfo, taste: MeowsicTasteProfile): List<Collection> {
        val local = playlists.associateBy { it.playlist.id.toString() }
        val mixes = sessions.associateBy { it.source }
        return rows.filter { it.lastPlayed > 0 }.sortedByDescending { it.lastPlayed }.mapNotNull { row ->
            when (row.kind) {
                "favourites" -> Collection(row.key, "Favourite Songs",
                    if (likes.size == 1) "1 song" else "${likes.size} songs", "", source = row.key)
                "local" -> local[row.id]?.takeIf { it.songCount > 0 }?.playlist?.let {
                    Collection(row.key, it.name, "Playlist · You",
                        it.coverImagePath.orEmpty().ifBlank { images[it.id]?.firstOrNull().orEmpty() }, source = row.key)
                }
                "home" -> mixes[row.key]?.let { taste.clean(it) as? Collection }
                "synced", "playlist", "album" -> {
                    if (row.kind == "synced" && (!account.isLoggedIn || !row.key.startsWith(account.scopeKey))) return@mapNotNull null
                    if (row.title.isBlank() || row.id.isBlank()) return@mapNotNull null
                    Collection(row.id, row.title, row.creator, row.artwork, row.kind == "album", source = row.key)
                }
                else -> null
            }
        }.distinctBy { it.canonical }
    }
}

internal fun HomeFeedSection.cleaned(taste: MeowsicTasteProfile): HomeFeedSection? =
    copy(items = items.mapNotNull(taste::clean)).takeIf { it.items.isNotEmpty() }

internal fun withRecents(rows: List<HomeFeedSection>, history: List<Collection>): List<HomeFeedSection> {
    if (history.isEmpty()) return rows
    val recent = HomeFeedSection("recents", "Recents", layout = HomeShelfLayout.RECENTS, items = history.take(12))
    val index = rows.takeWhile { it.key in setOf("start", "albums", "mixes") }.size
    return rows.toMutableList().apply { add(index, recent) }
}

// Keep already visible shelves anchored while optional sources finish below them.
internal fun appendWhileBrowsing(
    current: List<HomeFeedSection>, ranked: List<HomeFeedSection>, profile: MeowsicTasteProfile
): List<HomeFeedSection> {
    val pinned = current.filterNot { it.layout == HomeShelfLayout.RECENTS }.mapNotNull { it.cleaned(profile) }
    if (pinned.isEmpty()) return ranked
    val keys = pinned.mapTo(hashSetOf()) { it.key }
    val seen = pinned.flatMap { it.items }.mapTo(hashSetOf()) { it.canonical }
    return pinned + ranked.filterNot { it.key in keys }.mapNotNull { row ->
        row.copy(items = row.items.filter { seen.add(it.canonical) }).takeIf { it.items.isNotEmpty() }
    }
}
