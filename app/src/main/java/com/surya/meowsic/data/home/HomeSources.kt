package com.surya.meowsic.data.home

import com.surya.meowsic.data.recommendation.MeowsicTasteProfile
import com.surya.meowsic.data.recommendation.artistKey
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal suspend fun <T> optionalHomeSource(block: suspend () -> T): T? =
    try {
        withTimeoutOrNull(10_000) { block() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

internal fun chartPlaylist(rows: List<HomeFeedSection>): HomeFeedItem.Collection? {
    if (rows.any { row -> row.items.any { it is HomeFeedItem.Track } }) return null
    return rows.flatMap { it.items }.filterIsInstance<HomeFeedItem.Collection>().firstOrNull {
        !it.isAlbum && listOf("top songs", "trending", "top 100").any { tag -> it.title.contains(tag, true) }
    }
}

// Only continuation tokens depend on the preceding page. Await independent sources in
// a fixed order so that different response times cannot change the ranking.
internal suspend fun expandHome(
    first: HomeFeedPage, profile: MeowsicTasteProfile
): HomeFeedPage = coroutineScope {
    val slots = Semaphore(3)
    val client = MeowsicHomeFeedClient
    fun request(fetch: suspend () -> List<HomeFeedSection>) = async(Dispatchers.IO) {
        slots.withPermit { optionalHomeSource(fetch).orEmpty() }
    }
    val continuation = async(Dispatchers.IO) {
        var token = first.continuation
        val extra = mutableListOf<HomeFeedSection>()
        val visited = mutableSetOf<String>()
        repeat(2) {
            val next = token ?: return@repeat
            if (!visited.add(next)) return@repeat
            val result = slots.withPermit {
                optionalHomeSource { client.fetchHomeContinuation(next, first.sections.size + extra.size) }
            }
            extra.addAll(result?.first.orEmpty())
            token = result?.second
        }
        extra
    }
    val charts = request { client.browseShelves("FEmusic_charts") }
    val stations = profile.seeds.take(3).map { song ->
        request {
            val tracks = client.radio(song)
            if (tracks.isEmpty()) emptyList() else listOf(HomeFeedSection(
                key = "radio:${song.id}", title = song.artist, layout = HomeShelfLayout.SONG_LIST,
                items = tracks, seed = song.artist
            ))
        }
    }
    val releases = request { client.browseShelves("FEmusic_explore") }
    val chartRows = charts.await()
    val chartTracks = chartPlaylist(chartRows)?.let { chart ->
        request {
            val tracks = client.collectionItems(chart.id, chart.thumbnailUrl).take(40)
            if (tracks.isEmpty()) emptyList() else listOf(HomeFeedSection(
                "FEmusic_charts:tracks", chart.title, layout = HomeShelfLayout.SONG_LIST, items = tracks
            ))
        }
    }
    val base = first.sections + continuation.await() + chartRows + stations.awaitAll().flatten()
    val artistIds = buildMap {
        for (item in base.flatMap { it.items }) when (item) {
            is HomeFeedItem.Artist -> put(artistKey(item.title), item.id)
            is HomeFeedItem.Track -> if (item.artistId.isNotBlank()) putIfAbsent(artistKey(item.subtitle), item.artistId)
            else -> Unit
        }
    }
    val related = profile.seeds.mapNotNull { seed ->
        artistIds[artistKey(seed.artist)]?.takeIf { it.startsWith("UC") }?.let { it to seed.artist }
    }.distinctBy { it.first }.take(2).map { (id, artist) ->
        request { client.browseShelves(id).map { it.copy(seed = artist) } }
    }
    first.copy(sections = (base + releases.await() + chartTracks?.await().orEmpty() + related.awaitAll().flatten()).distinctBy { it.key },
        continuation = null)
}
