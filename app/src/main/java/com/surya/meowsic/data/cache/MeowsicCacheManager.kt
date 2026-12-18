package com.surya.meowsic.data.cache

import android.content.Context
import com.surya.meowsic.service.ServiceQueueSnapshot
import com.surya.meowsic.domain.Song
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ArtistChartItem(
    val rank: String,
    val name: String,
    val subscribers: String,
    val thumbnailUrl: String,
    val sampleSong: Song? = null
)

data class CachedHomeFeed(
    val quickPicks: List<Song>,
    val songMixes: List<Song>,
    val romanceMixes: List<Song>,
    val trendingNow: List<Song>,
    val musicVideos: List<Song>,
    val chartSongs: List<Song>,
    val topArtists: List<ArtistChartItem>,
    val selectedCountry: String,
    val selectedMood: String?,
    val timestampMs: Long
)

internal fun playbackWindow(queue: List<Song>, index: Int): Pair<List<Song>, Int> {
    if (index !in queue.indices) return emptyList<Song>() to -1
    val start = (index - 20).coerceIn(0, (queue.size - 50).coerceAtLeast(0))
    return queue.subList(start, minOf(queue.size, start + 50)) to (index - start)
}

object MeowsicCacheManager {
    private const val PREFS_NAME = "meowsic_persistent_store"
    private const val HOME_CACHE_FILE = "meowsic_home_feed_cache_v2.json"
    private const val HISTORY_CACHE_FILE = "meowsic_user_taste_v2.json"

    private const val KEY_LAST_SONG_JSON = "last_song_json"
    private const val KEY_LAST_QUEUE_JSON = "last_queue_json"
    private const val KEY_LAST_INDEX = "last_index"
    private const val KEY_CHART_COUNTRY = "chart_country"

    fun saveQueue(context: Context, snapshot: ServiceQueueSnapshot) {
        if (snapshot.podcast) return
        val (queue, index) = playbackWindow(snapshot.queue, snapshot.currentIndex)
        val song = queue.getOrNull(index) ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_SONG_JSON, songToJson(song).toString())
            .putString(KEY_LAST_QUEUE_JSON, songsToJsonArray(queue).toString())
            .putInt(KEY_LAST_INDEX, index)
            .putString("repeat_mode", snapshot.repeatModeName)
            .putString("queue_source", snapshot.source)
            .putBoolean("shuffle", snapshot.isShuffle)
            .apply()
    }

    fun restoredQueue(context: Context): ServiceQueueSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val (song, queue, index) = getLastPlaybackState(context)
        if (song == null) return ServiceQueueSnapshot()
        val valid = queue.getOrNull(index)?.id == song.id
        return ServiceQueueSnapshot(
            if (valid) queue else listOf(song), if (valid) index else 0,
            prefs.getString("repeat_mode", "OFF") ?: "OFF", prefs.getBoolean("shuffle", false),
            source = prefs.getString("queue_source", null)
        )
    }

    @Synchronized
    fun recordSongPlayed(context: Context, song: Song) {
        runCatching {
            val tasteObj = readTasteJson(context)
            val recentArr = tasteObj.optJSONArray("recentlyPlayed") ?: JSONArray()
            val currentRecent = jsonArrayToSongs(recentArr).toMutableList()
            currentRecent.removeAll { it.id == song.id }
            currentRecent.add(0, song)
            val trimmedRecent = currentRecent.take(60)

            val artistScores = tasteObj.optJSONObject("artistScores") ?: JSONObject()
            val primaryArtist = song.artist
                .split(",", "&", "feat.", "ft.", "•")
                .firstOrNull()
                ?.trim()
                .orEmpty()
            if (primaryArtist.length >= 2 && !primaryArtist.equals("Unknown", ignoreCase = true)) {
                val oldScore = artistScores.optInt(primaryArtist, 0)
                artistScores.put(primaryArtist, oldScore + 3)
            }

            tasteObj.put("recentlyPlayed", songsToJsonArray(trimmedRecent))
            tasteObj.put("artistScores", artistScores)
            writeTasteJson(context, tasteObj)
        }
    }

    @Synchronized
    fun recordSearchQuery(context: Context, query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        runCatching {
            val tasteObj = readTasteJson(context)
            val queriesArr = tasteObj.optJSONArray("recentQueries") ?: JSONArray()
            val queries = mutableListOf<String>()
            for (i in 0 until queriesArr.length()) {
                val q = queriesArr.optString(i)
                if (q.isNotBlank() && !q.equals(cleaned, ignoreCase = true)) {
                    queries.add(q)
                }
            }
            queries.add(0, cleaned)
            val newArr = JSONArray()
            queries.take(20).forEach { newArr.put(it) }
            tasteObj.put("recentQueries", newArr)
            writeTasteJson(context, tasteObj)
        }
    }

    fun getRecentlyPlayed(context: Context): List<Song> {
        return runCatching {
            val tasteObj = readTasteJson(context)
            jsonArrayToSongs(tasteObj.optJSONArray("recentlyPlayed"))
        }.getOrDefault(emptyList())
    }

    fun getTopArtistsByAffinity(context: Context, limit: Int = 6): List<String> {
        return runCatching {
            val tasteObj = readTasteJson(context)
            val scoresObj = tasteObj.optJSONObject("artistScores") ?: return emptyList()
            val pairs = mutableListOf<Pair<String, Int>>()
            val keys = scoresObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                pairs.add(k to scoresObj.optInt(k, 0))
            }
            pairs.sortedByDescending { it.second }.take(limit).map { it.first }
        }.getOrDefault(emptyList())
    }

    fun getRecentSearchQueries(context: Context, limit: Int = 5): List<String> {
        return runCatching {
            val tasteObj = readTasteJson(context)
            val arr = tasteObj.optJSONArray("recentQueries") ?: return emptyList()
            val list = mutableListOf<String>()
            for (i in 0 until minOf(arr.length(), limit)) {
                val q = arr.optString(i)
                if (q.isNotBlank()) list.add(q)
            }
            list
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun removeRecentSearchQuery(context: Context, query: String) {
        val target = query.trim()
        if (target.isBlank()) return
        runCatching {
            val tasteObj = readTasteJson(context)
            val arr = tasteObj.optJSONArray("recentQueries") ?: return
            val kept = JSONArray()
            for (i in 0 until arr.length()) {
                val q = arr.optString(i)
                if (q.isNotBlank() && !q.equals(target, ignoreCase = true)) {
                    kept.put(q)
                }
            }
            tasteObj.put("recentQueries", kept)
            writeTasteJson(context, tasteObj)
        }
    }

    @Synchronized
    fun clearRecentSearchQueries(context: Context) {
        runCatching {
            val tasteObj = readTasteJson(context)
            tasteObj.put("recentQueries", JSONArray())
            writeTasteJson(context, tasteObj)
        }
    }

    fun getLastPlaybackState(context: Context): Triple<Song?, List<Song>, Int> {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val songStr = prefs.getString(KEY_LAST_SONG_JSON, null) ?: return Triple(null, emptyList(), 0)
            val queueStr = prefs.getString(KEY_LAST_QUEUE_JSON, null)
            val idx = prefs.getInt(KEY_LAST_INDEX, 0)
            val song = jsonToSong(JSONObject(songStr))
            val queue = if (!queueStr.isNullOrBlank()) jsonArrayToSongs(JSONArray(queueStr)) else listOfNotNull(song)
            Triple(song, queue, idx.coerceIn(0, (queue.size - 1).coerceAtLeast(0)))
        }.getOrDefault(Triple(null, emptyList(), 0))
    }

    fun getSavedChartCountry(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CHART_COUNTRY, "Global") ?: "Global"
    }

    fun saveChartCountry(context: Context, country: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_CHART_COUNTRY, country).apply()
    }

    @Synchronized
    fun saveHomeFeed(context: Context, feed: CachedHomeFeed) {
        runCatching {
            val root = JSONObject().apply {
                put("quickPicks", songsToJsonArray(feed.quickPicks))
                put("songMixes", songsToJsonArray(feed.songMixes))
                put("romanceMixes", songsToJsonArray(feed.romanceMixes))
                put("trendingNow", songsToJsonArray(feed.trendingNow))
                put("musicVideos", songsToJsonArray(feed.musicVideos))
                put("chartSongs", songsToJsonArray(feed.chartSongs))
                put("topArtists", artistsToJsonArray(feed.topArtists))
                put("selectedCountry", feed.selectedCountry)
                put("selectedMood", feed.selectedMood ?: "")
                put("timestampMs", feed.timestampMs)
            }
            File(context.filesDir, HOME_CACHE_FILE).writeText(root.toString())
        }
    }

    @Synchronized
    fun loadHomeFeed(context: Context): CachedHomeFeed? {
        return runCatching {
            val file = File(context.filesDir, HOME_CACHE_FILE)
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
            CachedHomeFeed(
                quickPicks = jsonArrayToSongs(root.optJSONArray("quickPicks")),
                songMixes = jsonArrayToSongs(root.optJSONArray("songMixes")),
                romanceMixes = jsonArrayToSongs(root.optJSONArray("romanceMixes")),
                trendingNow = jsonArrayToSongs(root.optJSONArray("trendingNow")),
                musicVideos = jsonArrayToSongs(root.optJSONArray("musicVideos")),
                chartSongs = jsonArrayToSongs(root.optJSONArray("chartSongs")),
                topArtists = jsonArrayToArtists(root.optJSONArray("topArtists")),
                selectedCountry = root.optString("selectedCountry", "Global"),
                selectedMood = root.optString("selectedMood", "").takeIf { it.isNotBlank() },
                timestampMs = root.optLong("timestampMs", 0L)
            )
        }.getOrNull()
    }

    private fun readTasteJson(context: Context): JSONObject {
        return runCatching {
            val file = File(context.filesDir, HISTORY_CACHE_FILE)
            if (file.exists()) JSONObject(file.readText()) else JSONObject()
        }.getOrDefault(JSONObject())
    }

    private fun writeTasteJson(context: Context, obj: JSONObject) {
        runCatching {
            File(context.filesDir, HISTORY_CACHE_FILE).writeText(obj.toString())
        }
    }

    private fun songToJson(song: Song): JSONObject {
        return JSONObject().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("duration", song.duration)
            put("thumbnailUrl", song.thumbnailUrl)
        }
    }

    private fun jsonToSong(obj: JSONObject): Song? {
        val id = obj.optString("id", "")
        if (id.isBlank()) return null
        return Song(
            id = id,
            title = obj.optString("title", "Unknown"),
            artist = obj.optString("artist", "Unknown"),
            duration = obj.optString("duration", ""),
            thumbnailUrl = obj.optString("thumbnailUrl", "")
        )
    }

    private fun songsToJsonArray(songs: List<Song>): JSONArray {
        val arr = JSONArray()
        songs.forEach { arr.put(songToJson(it)) }
        return arr
    }

    private fun jsonArrayToSongs(arr: JSONArray?): List<Song> {
        if (arr == null) return emptyList()
        val list = mutableListOf<Song>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            jsonToSong(obj)?.let { list.add(it) }
        }
        return list
    }

    private fun artistsToJsonArray(artists: List<ArtistChartItem>): JSONArray {
        val arr = JSONArray()
        artists.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("rank", a.rank)
                    put("name", a.name)
                    put("subscribers", a.subscribers)
                    put("thumbnailUrl", a.thumbnailUrl)
                    a.sampleSong?.let { put("sampleSong", songToJson(it)) }
                }
            )
        }
        return arr
    }

    private fun jsonArrayToArtists(arr: JSONArray?): List<ArtistChartItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ArtistChartItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                ArtistChartItem(
                    rank = obj.optString("rank", "${i + 1}"),
                    name = obj.optString("name", "Artist"),
                    subscribers = obj.optString("subscribers", ""),
                    thumbnailUrl = obj.optString("thumbnailUrl", ""),
                    sampleSong = obj.optJSONObject("sampleSong")?.let { jsonToSong(it) }
                )
            )
        }
        return list
    }
}
