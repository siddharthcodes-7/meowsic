package com.surya.meowsic.podcast

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PodcastStorage(context: Context) {

    // Completely isolated from Music Library, Liked Songs, and Music Search history
    private val prefs = context.applicationContext.getSharedPreferences(
        "meowsic_podcast_isolated_prefs",
        Context.MODE_PRIVATE,
    )

    companion object {
        private const val KEY_FAV_SHOWS = "fav_podcast_shows"
        private const val KEY_FAV_EPISODES = "fav_podcast_episodes"
        private const val KEY_RECENT_SEARCHES = "podcast_recent_searches"
        private const val MAX_RECENT_SEARCHES = 10

        internal fun mergeRecentSearch(
            existing: List<String>,
            query: String,
            limit: Int = MAX_RECENT_SEARCHES,
        ): List<String> {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return existing
            return (listOf(trimmed) + existing.filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(limit)
        }
    }

    fun getFavouriteShows(): List<PodcastShow> {
        val raw = prefs.getString(KEY_FAV_SHOWS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                PodcastShow(
                    browseId = o.optString("browseId"),
                    title = o.optString("title"),
                    author = o.optString("author"),
                    thumbnailUrl = o.optString("thumbnailUrl"),
                )
            }.filter { it.browseId.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveFavouriteShows(shows: List<PodcastShow>) {
        val arr = JSONArray()
        shows.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("browseId", s.browseId)
                    put("title", s.title)
                    put("author", s.author)
                    put("thumbnailUrl", s.thumbnailUrl)
                },
            )
        }
        prefs.edit().putString(KEY_FAV_SHOWS, arr.toString()).apply()
    }

    fun getFavouriteEpisodes(): List<PodcastEpisode> {
        val raw = prefs.getString(KEY_FAV_EPISODES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                PodcastEpisode(
                    videoId = o.optString("videoId"),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    showName = o.optString("showName"),
                    durationText = o.optString("durationText"),
                    thumbnailUrl = o.optString("thumbnailUrl"),
                )
            }.filter { it.videoId.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveFavouriteEpisodes(episodes: List<PodcastEpisode>) {
        val arr = JSONArray()
        episodes.forEach { ep ->
            arr.put(
                JSONObject().apply {
                    put("videoId", ep.videoId)
                    put("title", ep.title)
                    put("subtitle", ep.subtitle)
                    put("showName", ep.showName)
                    put("durationText", ep.durationText)
                    put("thumbnailUrl", ep.thumbnailUrl)
                },
            )
        }
        prefs.edit().putString(KEY_FAV_EPISODES, arr.toString()).apply()
    }

    fun getRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun addRecentSearch(query: String): List<String> {
        val updated = mergeRecentSearch(getRecentSearches(), query)
        prefs.edit().putString(KEY_RECENT_SEARCHES, JSONArray(updated).toString()).apply()
        return updated
    }

    fun removeRecentSearch(query: String): List<String> {
        val updated = getRecentSearches().filterNot { it.equals(query, ignoreCase = true) }
        prefs.edit().putString(KEY_RECENT_SEARCHES, JSONArray(updated).toString()).apply()
        return updated
    }
}
