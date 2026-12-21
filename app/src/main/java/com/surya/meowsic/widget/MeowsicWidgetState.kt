package com.surya.meowsic.widget

import com.surya.meowsic.service.ServiceQueueSnapshot
import com.surya.meowsic.data.local.dao.ListeningDay
import com.surya.meowsic.domain.Song

data class MeowsicWidgetState(
    val queue: ServiceQueueSnapshot,
    val isPlaying: Boolean = false,
    val isFavourite: Boolean = false,
    val durationMs: Long = 0,
    val positionMs: Long = 0,
) {
    val song get() = queue.current
    val title get() = song?.title ?: "Not Playing"
    val artist get() = song?.artist ?: "Tap to open Meowsic"
}

internal data class WidgetTileItem(val key: String, val title: String, val artwork: String?, val count: Int?)

internal data class Insights(val elapsed: Long, val plays: Int, val artist: String, val top: Song?)

internal fun weeklyInsights(rows: List<ListeningDay>): Insights {
    val artists = rows.groupBy { it.artist }.maxByOrNull { (_, days) -> days.sumOf { it.elapsed } }?.key
    val track = rows.groupBy { it.mediaId }.maxByOrNull { (_, days) -> days.sumOf { it.elapsed } }?.value?.first()
    return Insights(rows.sumOf { it.elapsed }, rows.sumOf { it.plays }, artists.orEmpty(),
        track?.let { Song(it.mediaId, it.title, it.artist, it.artwork) })
}

internal data class WidgetLibrary(
    val quick: List<WidgetTileItem>, val playlists: List<WidgetTileItem>, val insights: Insights
)

internal fun quickTileDp(width: Int, height: Int): Float {
    // Reserve 12 dp side insets, 6 dp gaps, a 96 dp player and 14 dp strip padding.
    if (width <= 0 || height <= 0) return 48f
    return minOf((width - 48) / 5, height - 110).coerceIn(36, 96).toFloat()
}

internal const val MAIN_ART_PX = 256
internal const val TILE_ART_PX = 144
internal const val QUEUE_ART_PX = 64
internal const val UPCOMING_LIMIT = 12
