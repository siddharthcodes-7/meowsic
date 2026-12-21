package com.surya.meowsic.widget

import android.content.Context
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.home.MeowsicHomeFeedClient
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.repository.LibraryRepository
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.library.asSong
import com.surya.meowsic.service.weekStart
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Duration
import kotlinx.coroutines.delay

private val currentWeek = flow {
    while (true) {
        val now = ZonedDateTime.now()
        val monday = weekStart(now.toLocalDate())
        emit(monday)
        val next = LocalDate.ofEpochDay(monday + 7).atStartOfDay(now.zone)
        delay(Duration.between(now, next).toMillis().coerceAtLeast(1000L))
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun observeWidgetLibrary(context: Context, repo: LibraryRepository): Flow<WidgetLibrary> {
    val dao = MeowsicDatabase.getInstance(context).collectionDao()
    val remote = combine(dao.observe(), YouTubeAccountManager.accountState, YouTubeAccountManager.syncedPlaylists) {
        records, account, synced ->
        val ids = synced.mapTo(hashSetOf()) { it.browseId }
        val known = records.filter { it.kind != "synced" || (account.isLoggedIn &&
            it.key.startsWith(account.scopeKey) && (synced.isEmpty() || it.id in ids)) }.associateBy { it.key }.toMutableMap()
        if (account.isLoggedIn) synced.forEach { p ->
            val key = account.scopeKey + p.browseId
            known[key] = (known[key] ?: CollectionRecord(key)).copy(title = p.title, artwork = p.thumbnailUrl)
        }
        known.values.toList()
    }
    val tiles = combine(remote, repo.observePlaylistsWithCount(), repo.observePlaylistThumbnails(), repo.observeLikedCount()) {
        records, playlists, images, count ->
        val known = records.associateBy { it.key }
        val fav = WidgetTileItem("favourites", "Favourite Songs", null, count)
        val local = playlists.map { (p, total) ->
            WidgetTileItem("local:${p.id}", p.name, p.coverImagePath ?: images[p.id]?.firstOrNull(), total)
        }
        val recent = records.filter { it.kind in listOf("synced", "playlist", "album") && it.title.isNotBlank() &&
            (it.kind == "synced" || it.savedAt > 0 || it.lastPlayed > 0) }
            .sortedByDescending { it.lastPlayed }
        val candidates = (local + recent.map {
            WidgetTileItem(it.key, it.title, it.artwork, it.ids.size.takeIf { n -> n > 0 })
        }).sortedByDescending { known[it.key]?.lastPlayed ?: 0L }
        val grid = listOf(fav) + candidates.filter { item ->
            val row = known[item.key]
            row == null || row.kind == "local" || row.kind == "synced" || (row.kind == "playlist" && row.savedAt > 0)
        }.take(5)
        val mix = buildList {
            if (count > 0) add(fav)
            addAll(candidates.filter { it.count != 0 })
            if (size < 5) {
                val feed = MeowsicCacheManager.loadHomeFeed(context)
                for ((key, title, songs) in listOf(
                    Triple("mix:songs", "Song Mix", feed?.songMixes),
                    Triple("mix:romance", "Romance Mix", feed?.romanceMixes),
                    Triple("mix:recent", "Recently played", MeowsicCacheManager.getRecentlyPlayed(context))
                )) if (!songs.isNullOrEmpty()) add(WidgetTileItem(key, title, songs.first().thumbnailUrl, songs.size))
            }
        }.take(5)
        mix to grid
    }
    return combine(tiles, currentWeek.flatMapLatest(dao::week)) { lists, rows ->
        WidgetLibrary(lists.first, lists.second, weeklyInsights(rows))
    }.distinctUntilChanged()
}

internal suspend fun widgetTracks(context: Context, key: String): List<Song> {
    val db = MeowsicDatabase.getInstance(context)
    val repo = LibraryRepository(db)
    val dao = db.collectionDao()
    return when (key.substringBefore(':')) {
        "local" -> key.substringAfter(':').toLongOrNull()?.let { repo.observePlaylistSongs(it).first() }.orEmpty()
        "favourites" -> repo.observeLikedSongs().first()
        "mix" -> when (key) {
            "mix:songs" -> MeowsicCacheManager.loadHomeFeed(context)?.songMixes.orEmpty()
            "mix:romance" -> MeowsicCacheManager.loadHomeFeed(context)?.romanceMixes.orEmpty()
            "mix:recent" -> MeowsicCacheManager.getRecentlyPlayed(context)
            else -> emptyList()
        }
        "top" -> listOfNotNull(weeklyInsights(dao.week(weekStart(LocalDate.now())).first()).top?.takeIf { it.id == key.substringAfter(':') })
        "playlist", "album", "synced" -> {
            val account = YouTubeAccountManager.accountState.value
            if (key.startsWith("synced:") && (!account.isLoggedIn || !key.startsWith(account.scopeKey))) return emptyList()
            val synced = YouTubeAccountManager.syncedPlaylists.value
            if (key.startsWith("synced:") && synced.isNotEmpty() && synced.none { account.scopeKey + it.browseId == key }) return emptyList()
            val row = dao.get(key) ?: synced.firstOrNull {
                key == account.scopeKey + it.browseId
            }?.let { CollectionRecord(key, it.title, it.thumbnailUrl) } ?: return emptyList()
            val tracks = try {
                MeowsicHomeFeedClient.fetchCollectionTracks(row.id, row.artwork)
            } catch (_: java.io.IOException) {
                emptyList()
            }
            if (account != YouTubeAccountManager.accountState.value && row.kind == "synced") return emptyList()
            if (tracks.isNotEmpty()) {
                dao.remember(row.copy(trackIds = tracks.joinToString(",") { it.id }))
                tracks
            } else {
                val downloaded = MeowsicDownloadManager.downloadedSongs.value.associateBy { it.id }
                row.ids.mapNotNull { downloaded[it]?.asSong() }
            }
        }
        else -> emptyList()
    }
}
