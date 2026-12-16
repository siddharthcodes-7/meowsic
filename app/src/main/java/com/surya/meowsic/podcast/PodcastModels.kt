package com.surya.meowsic.podcast

import com.surya.meowsic.domain.Song

enum class PodcastShelfType {
    SHOWS,    // 1:1 square cards (e.g., Popular shows)
    EPISODES, // 16:9 wide cards with duration badge (e.g., Popular episodes, Bollywood, Soap operas, Late-night talk shows)
}

data class PodcastShow(
    val browseId: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String,
)

data class PodcastEpisode(
    val videoId: String,
    val title: String,
    val subtitle: String,
    val showName: String,
    val durationText: String,
    val thumbnailUrl: String,
)

data class PodcastShelf(
    val title: String,
    val type: PodcastShelfType,
    val shows: List<PodcastShow> = emptyList(),
    val episodes: List<PodcastEpisode> = emptyList(),
)

data class PodcastShowDetail(
    val show: PodcastShow,
    val description: String = "",
    val episodes: List<PodcastEpisode> = emptyList(),
)

data class PodcastSearchResult(
    val shows: List<PodcastShow> = emptyList(),
    val episodes: List<PodcastEpisode> = emptyList(),
)

internal fun PodcastEpisode.toPlayableSong(): Song = Song(
    id = videoId,
    title = title,
    artist = showName.ifBlank { subtitle.substringAfterLast("•").trim() },
    thumbnailUrl = thumbnailUrl,
    duration = durationText,
)
