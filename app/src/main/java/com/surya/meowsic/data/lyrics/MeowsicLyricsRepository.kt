package com.surya.meowsic.data.lyrics

import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class MeowsicLyricsRepository(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private companion object {
        val LYRICS_QUERY_OPTIONS = QueryOptions(
            staleTimeMs = 24 * 60 * 60_000L,
            gcTimeMs = 24 * 60 * 60_000L,
            retryCount = 1
        )
    }

    suspend fun fetchLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationSeconds: Int = 0,
        forceRefresh: Boolean = false
    ): MeowsicLyrics? = withContext(Dispatchers.IO) {
        val cleanVideoId = videoId.trim()
        if (cleanVideoId.isBlank()) return@withContext null

        MeowsicQueryClient.fetchQuery(
            key = MeowsicQueryKeys.lyrics(cleanVideoId),
            options = LYRICS_QUERY_OPTIONS,
            forceRefresh = forceRefresh
        ) {
            fetchLyricsUncached(cleanVideoId, title, artist, durationSeconds)
        }.getOrNull()
    }

    fun prefetchLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationSeconds: Int = 0
    ) {
        val cleanVideoId = videoId.trim()
        if (cleanVideoId.isBlank()) return
        MeowsicQueryClient.prefetchQuery(
            key = MeowsicQueryKeys.lyrics(cleanVideoId),
            options = LYRICS_QUERY_OPTIONS
        ) {
            fetchLyricsUncached(cleanVideoId, title, artist, durationSeconds)
        }
    }

    private fun fetchLyricsUncached(
        cleanVideoId: String,
        title: String,
        artist: String,
        durationSeconds: Int
    ): MeowsicLyrics? {
        val cleanTitle = MeowsicLyricsParser.cleanTrackTitle(title)
        val cleanArtist = MeowsicLyricsParser.cleanArtistName(artist)

        // 1. Try LRCLIB exact match
        var lyrics = fetchFromLrclibGet(cleanTitle, cleanArtist, durationSeconds)

        // 2. Try LRCLIB fuzzy search fallback
        if (lyrics == null || lyrics.isEmpty) {
            lyrics = fetchFromLrclibSearch(cleanTitle, cleanArtist, durationSeconds)
        }

        // 3. Fallback to YouTube Music official lyrics (InnerTube)
        if (lyrics == null || lyrics.isEmpty) {
            lyrics = fetchFromYouTubeMusicInnerTube(cleanVideoId)
        }

        if (lyrics != null && !lyrics.isEmpty) {
            return MeowsicLyricsRomanizer.romanizeLyrics(lyrics)
        }

        return null
    }

    private fun fetchFromLrclibGet(
        title: String,
        artist: String,
        durationSeconds: Int
    ): MeowsicLyrics? {
        if (title.isBlank()) return null
        return runCatching {
            val encodedTitle = URLEncoder.encode(title, "UTF-8")
            val encodedArtist = URLEncoder.encode(artist, "UTF-8")
            var url = "https://lrclib.net/api/get?track_name=$encodedTitle&artist_name=$encodedArtist"
            if (durationSeconds > 0) {
                url += "&duration=$durationSeconds"
            }

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Meowsic/1.0 (Android)")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                val json = JSONObject(body)

                val synced = json.optString("syncedLyrics", "").trim()
                if (synced.isNotBlank()) {
                    return MeowsicLyricsParser.parseLrc(synced, "LRCLIB")
                }

                val plain = json.optString("plainLyrics", "").trim()
                if (plain.isNotBlank()) {
                    return MeowsicLyricsParser.parsePlain(plain, "LRCLIB")
                }
                null
            }
        }.getOrNull()
    }

    private fun fetchFromLrclibSearch(
        title: String,
        artist: String,
        durationSeconds: Int
    ): MeowsicLyrics? {
        if (title.isBlank()) return null
        return runCatching {
            val encodedTitle = URLEncoder.encode(title, "UTF-8")
            val encodedArtist = URLEncoder.encode(artist, "UTF-8")

            val primaryUrl = "https://lrclib.net/api/search?track_name=$encodedTitle&artist_name=$encodedArtist"
            var results = executeSearchUrl(primaryUrl)

            if (results.isEmpty()) {
                val queryUrl = "https://lrclib.net/api/search?q=${URLEncoder.encode("$title $artist", "UTF-8")}"
                results = executeSearchUrl(queryUrl)
            }

            if (results.isEmpty()) return null

            // Pick candidate: prefer synced lyrics with closest duration (within 10s), else first synced, else plain
            val withSynced = results.filter { it.optString("syncedLyrics", "").isNotBlank() }
            val bestSynced = if (durationSeconds > 0 && withSynced.isNotEmpty()) {
                withSynced.minByOrNull { item ->
                    val dur = item.optDouble("duration", 0.0).toInt()
                    if (dur > 0) abs(dur - durationSeconds) else 999
                }?.takeIf { item ->
                    val dur = item.optDouble("duration", 0.0).toInt()
                    dur <= 0 || abs(dur - durationSeconds) <= 10
                } ?: withSynced.firstOrNull()
            } else {
                withSynced.firstOrNull()
            }

            if (bestSynced != null) {
                val syncedLrc = bestSynced.optString("syncedLyrics", "").trim()
                if (syncedLrc.isNotBlank()) {
                    return MeowsicLyricsParser.parseLrc(syncedLrc, "LRCLIB")
                }
            }

            val bestPlain = results.firstOrNull { it.optString("plainLyrics", "").isNotBlank() }
            if (bestPlain != null) {
                val plainText = bestPlain.optString("plainLyrics", "").trim()
                if (plainText.isNotBlank()) {
                    return MeowsicLyricsParser.parsePlain(plainText, "LRCLIB")
                }
            }

            null
        }.getOrNull()
    }

    private fun executeSearchUrl(url: String): List<JSONObject> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Meowsic/1.0 (Android)")
            .get()
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()
            val array = JSONArray(body)
            val list = mutableListOf<JSONObject>()
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { list.add(it) }
            }
            list
        }
    }

    private fun fetchFromYouTubeMusicInnerTube(videoId: String): MeowsicLyrics? {
        return runCatching {
            // Step 1: Call InnerTube /next to find the lyrics browseId (starting with MPLYt)
            val nextPayload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20260213.01.00")
                        put("hl", "en")
                    })
                })
                put("videoId", videoId)
            }.toString()

            val nextBuilder = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(nextPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")

            YouTubeAccountManager.getAuthHeaders().forEach { (k, v) ->
                nextBuilder.header(k, v)
            }

            val nextResponse = httpClient.newCall(nextBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }

            if (nextResponse.isBlank()) return null
            val nextJson = JSONObject(nextResponse)
            val lyricsBrowseId = findLyricsBrowseIdRecursive(nextJson) ?: return null

            // Step 2: Call InnerTube /browse with the lyrics browseId
            val browsePayload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20260213.01.00")
                        put("hl", "en")
                    })
                })
                put("browseId", lyricsBrowseId)
            }.toString()

            val browseBuilder = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(browsePayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")

            YouTubeAccountManager.getAuthHeaders().forEach { (k, v) ->
                browseBuilder.header(k, v)
            }

            val browseResponse = httpClient.newCall(browseBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }

            if (browseResponse.isBlank()) return null
            val browseJson = JSONObject(browseResponse)
            val lyricsText = findDescriptionRunsTextRecursive(browseJson) ?: return null

            MeowsicLyricsParser.parsePlain(lyricsText, "YouTube Music")
        }.getOrNull()
    }

    private fun findLyricsBrowseIdRecursive(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = node.opt(key)
                    if (value is String && value.startsWith("MPLYt")) {
                        return value
                    }
                    val found = findLyricsBrowseIdRecursive(value)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findLyricsBrowseIdRecursive(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findDescriptionRunsTextRecursive(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val shelf = node.optJSONObject("musicDescriptionShelfRenderer")
                if (shelf != null) {
                    val runs = shelf.optJSONObject("description")?.optJSONArray("runs")
                    if (runs != null && runs.length() > 0) {
                        val sb = StringBuilder()
                        for (i in 0 until runs.length()) {
                            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
                        }
                        val text = sb.toString().trim()
                        if (text.isNotBlank()) return text
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val found = findDescriptionRunsTextRecursive(node.opt(key))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findDescriptionRunsTextRecursive(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }
}
