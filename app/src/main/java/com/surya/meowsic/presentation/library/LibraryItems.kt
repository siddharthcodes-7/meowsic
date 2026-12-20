package com.surya.meowsic.presentation.library

import com.surya.meowsic.data.auth.SyncedYouTubePlaylist
import com.surya.meowsic.data.auth.YouTubeAccountInfo
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.model.PlaylistWithCount
import com.surya.meowsic.service.ServiceQueueSnapshot

internal fun ServiceQueueSnapshot.playingCollection(currentId: String?, isPlaying: Boolean): String? =
    source.takeIf { isPlaying && !podcast && currentId != null && current?.id == currentId }

internal val SYNCED_TRACK_COUNT_REGEX = Regex("(\\d+)\\s+(?:tracks?|songs?)", RegexOption.IGNORE_CASE)

internal val SyncedYouTubePlaylist.creatorName: String
    get() = subtitle.split('•').map(String::trim).firstOrNull {
        it.isNotBlank() && !it.equals("Playlist", ignoreCase = true) && !SYNCED_TRACK_COUNT_REGEX.matches(it)
    }.orEmpty()

internal enum class LibrarySort(val label: String) {
    RECENT("Recents"), ADDED("Recently Added"), NAME("Alphabetical"), CREATOR("Creator")
}

internal data class LibraryItem(
    val record: CollectionRecord,
    val count: Int? = null,
    val covers: List<String> = emptyList(),
    val local: PlaylistWithCount? = null,
    val synced: SyncedYouTubePlaylist? = null
) {
    val key get() = record.key
    val favourite get() = key == "favourites"
    val artist get() = record.kind == "artist"
    val album get() = record.kind == "album"
    val pinned get() = favourite || record.pinnedAt > 0
    fun subtitle(offline: Boolean): String {
        val type = when {
            artist -> "Artist"
            album -> "Album"
            else -> "Playlist"
        }
        val detail = when {
            offline && count != null -> "$count offline"
            artist -> ""
            record.creator.isNotBlank() -> record.creator
            count != null -> "$count " + if (count == 1) "song" else "songs"
            else -> ""
        }
        return if (detail.isBlank()) type else "$type · $detail"
    }
}

internal fun libraryItems(
    rows: List<CollectionRecord>, playlists: List<PlaylistWithCount>, images: Map<Long, List<String>>,
    synced: List<SyncedYouTubePlaylist>, account: YouTubeAccountInfo, favouriteCount: Int
): List<LibraryItem> = buildList {
    val index = rows.associateBy { it.key }
    add(LibraryItem(CollectionRecord("favourites", "Favourite Songs", creator = "You"), favouriteCount))
    playlists.forEach { item ->
        val p = item.playlist
        val key = "local:${p.id}"
        val record = (index[key] ?: CollectionRecord(key)).copy(
            title = p.name, artwork = p.coverImagePath.orEmpty(), creator = "You", savedAt = p.createdAt
        )
        add(LibraryItem(record, item.songCount, images[p.id].orEmpty(), local = item))
    }
    if (account.isLoggedIn) synced.distinctBy { it.browseId }.forEach { p ->
        val key = account.scopeKey + p.browseId
        val row = (index[key] ?: CollectionRecord(key)).copy(
            title = p.title, artwork = p.thumbnailUrl, creator = p.creatorName
        )
        add(LibraryItem(row, row.ids.size.takeIf { it > 0 }, synced = p))
    }
    rows.filter { it.kind in setOf("album", "artist", "playlist") && it.savedAt > 0 }
        .filterNot { row -> row.kind == "playlist" && synced.any { it.browseId == row.id } }
        .forEach { add(LibraryItem(it, it.ids.size.takeIf { n -> n > 0 })) }
}

internal fun visibleItems(
    items: List<LibraryItem>, filter: String?, query: String, sort: LibrarySort,
    offlineCounts: Map<String, Int>
): List<LibraryItem> {
    val search = query.trim()
    val order = when (sort) {
        LibrarySort.RECENT -> compareByDescending<LibraryItem> { it.record.lastPlayed.takeIf { t -> t > 0 } ?: it.record.savedAt }
        LibrarySort.ADDED -> compareByDescending { it.record.savedAt }
        LibrarySort.NAME -> compareBy { it.record.title.lowercase() }
        LibrarySort.CREATOR -> compareBy { it.record.creator.ifBlank { "\uffff" }.lowercase() }
    }
    return items.filter {
        (it.record.title.contains(search, true) || it.record.creator.contains(search, true)) && when (filter) {
            "Artists" -> it.artist
            "Albums" -> it.album
            "Playlists" -> !it.artist && !it.album
            "Downloaded" -> it.favourite || offlineCounts.getOrDefault(it.key, 0) > 0
            else -> true
        }
    }.map {
        if (filter == "Downloaded") it.copy(count = offlineCounts[it.key] ?: 0) else it
    }.sortedWith(compareByDescending<LibraryItem> { it.favourite }
        .thenByDescending { it.record.pinnedAt }.then(order)
        .thenBy { it.record.title.lowercase() }.thenBy { it.key })
}
