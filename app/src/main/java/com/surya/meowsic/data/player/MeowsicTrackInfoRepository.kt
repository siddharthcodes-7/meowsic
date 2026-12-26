package com.surya.meowsic.data.player

import android.util.Log
import com.surya.meowsic.data.model.MeowsicTrackInfoData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class TrackTimestampSpan(
    val start: Int,
    val end: Int,
    val timeMs: Long,
    val label: String
)

object MeowsicTrackInfoRepository {
    private const val TAG = "MeowsicTrackInfoRepo"
    private const val NEXT_URL = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false"
    private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val RYD_BASE_URL = "https://returnyoutubedislikeapi.com/votes?videoId="
    private const val WEB_CLIENT_NAME = "WEB"
    private const val WEB_CLIENT_VERSION = "2.20250101.00.00"
    private const val REMIX_CLIENT_NAME = "WEB_REMIX"
    private const val REMIX_CLIENT_VERSION = "1.20260213.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val MAX_CACHE_SIZE = 50

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val TIMESTAMP_REGEX = Regex("\\b(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})\\b")
    private val THUMB_RES_REGEX = Regex("=[sw]\\d+(?:-h\\d+)?[^&?]*")

    private val innertubeClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    // Strict 3-second timeout so Return YouTube Dislike never delays the rest of the card
    private val rydClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.SECONDS)
        .build()

    private val cache = object : LinkedHashMap<String, MeowsicTrackInfoData>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MeowsicTrackInfoData>?): Boolean {
            return size > MAX_CACHE_SIZE
        }
    }

    fun getCached(videoId: String): MeowsicTrackInfoData? = synchronized(cache) { cache[videoId] }

    private fun putCached(info: MeowsicTrackInfoData) {
        synchronized(cache) {
            cache[info.videoId] = info
        }
    }

    suspend fun fetchTrackInfo(
        videoId: String,
        fallbackArtistName: String,
        fallbackArtworkUrl: String? = null
    ): MeowsicTrackInfoData? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null
        getCached(cleanId)?.let { return@withContext it }

        coroutineScope {
            val nextDeferred = async { fetchInnertubeJson(NEXT_URL, cleanId) }
            val playerDeferred = async { fetchInnertubeJson(PLAYER_URL, cleanId) }
            val rydDeferred = async { fetchRydVotes(cleanId) }

            val nextJson = nextDeferred.await()
            val playerJson = playerDeferred.await()
            val rydJson = rydDeferred.await()

            var info = parseCombinedTrackInfo(
                videoId = cleanId,
                nextJson = nextJson,
                playerJson = playerJson,
                rydJson = rydJson,
                fallbackArtistName = fallbackArtistName,
                fallbackArtworkUrl = fallbackArtworkUrl
            ) ?: return@coroutineScope null

            // Fallback artist portrait + subscriber lookup when owner avatar is missing or looks generic/topic
            val channelId = info.authorChannelId
            if (!channelId.isNullOrBlank() && channelId.startsWith("UC") &&
                (info.authorThumbnailUrl.isNullOrBlank() ||
                    info.authorName.endsWith(" - Topic", ignoreCase = true) ||
                    info.subscribersText.isNullOrBlank())
            ) {
                val browseFallback = fetchArtistBrowseFallback(channelId)
                if (browseFallback != null) {
                    info = info.copy(
                        authorThumbnailUrl = browseFallback.first?.takeIf { it.isNotBlank() }
                            ?: info.authorThumbnailUrl,
                        subscribersText = info.subscribersText?.takeIf { it.isNotBlank() }
                            ?: browseFallback.second
                    )
                }
            }

            putCached(info)
            info
        }
    }

    private fun fetchInnertubeJson(url: String, videoId: String): JSONObject? = runCatching {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", WEB_CLIENT_NAME)
                            put("clientVersion", WEB_CLIENT_VERSION)
                            put("hl", "en")
                            put("gl", "US")
                        }
                    )
                }
            )
        }.toString()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/watch?v=$videoId")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        innertubeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }.onFailure { err ->
        Log.d(TAG, "Innertube lookup failed for $videoId ($url): ${err.message}")
    }.getOrNull()

    private fun fetchRydVotes(videoId: String): JSONObject? = runCatching {
        val request = Request.Builder()
            .url("$RYD_BASE_URL$videoId")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        rydClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }.onFailure { err ->
        Log.d(TAG, "RYD votes lookup skipped for $videoId: ${err.message}")
    }.getOrNull()

    private fun fetchArtistBrowseFallback(channelId: String): Pair<String?, String?>? = runCatching {
        val payload = JSONObject().apply {
            put("browseId", channelId)
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", REMIX_CLIENT_NAME)
                            put("clientVersion", REMIX_CLIENT_VERSION)
                            put("hl", "en")
                            put("gl", "US")
                        }
                    )
                }
            )
        }.toString()

        val request = Request.Builder()
            .url(BROWSE_URL)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        innertubeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return@use null
            val header = JSONObject(raw).optJSONObject("header")
            val musicHeader = header?.optJSONObject("musicImmersiveHeaderRenderer")
                ?: header?.optJSONObject("musicVisualHeaderRenderer")
                ?: return@use null
            val thumbs = musicHeader.optJSONObject("thumbnail")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
                ?: musicHeader.optJSONObject("foregroundThumbnail")
                    ?.optJSONObject("musicThumbnailRenderer")
                    ?.optJSONObject("thumbnail")
                    ?.optJSONArray("thumbnails")
            val avatar = pickBestThumbnailUrl(thumbs)?.let(::upgradeArtistThumbnailUrl)
            val subText = musicHeader.optJSONObject("subscriptionButton")
                ?.optJSONObject("subscribeButtonRenderer")
                ?.optJSONObject("subscriberCountText")
                ?.optString("simpleText")
                ?.takeIf { it.isNotBlank() }
                ?: musicHeader.optJSONObject("subscriptionButton")
                    ?.optJSONObject("subscribeButtonRenderer")
                    ?.optJSONObject("longSubscriberCountText")
                    ?.let(::extractRunsText)
            avatar to subText
        }
    }.onFailure { err ->
        Log.d(TAG, "Artist browse fallback failed for $channelId: ${err.message}")
    }.getOrNull()

    internal fun parseCombinedTrackInfo(
        videoId: String,
        nextJson: JSONObject?,
        playerJson: JSONObject?,
        rydJson: JSONObject?,
        fallbackArtistName: String,
        fallbackArtworkUrl: String? = null
    ): MeowsicTrackInfoData? {
        if (nextJson == null && playerJson == null && rydJson == null) return null

        val secondaryRenderer = findVideoSecondaryInfoRenderer(nextJson)
        val ownerRenderer = secondaryRenderer
            ?.optJSONObject("owner")
            ?.optJSONObject("videoOwnerRenderer")

        val videoDetails = playerJson?.optJSONObject("videoDetails")
        val microformat = playerJson?.optJSONObject("microformat")
            ?.optJSONObject("playerMicroformatRenderer")

        val rawAuthor = ownerRenderer?.optJSONObject("title")?.let(::extractRunsText)
            ?.takeIf { it.isNotBlank() }
            ?: videoDetails?.optString("author")?.takeIf { it.isNotBlank() }
            ?: fallbackArtistName
        val cleanAuthor = rawAuthor.removeSuffix(" - Topic").trim().ifBlank { fallbackArtistName }

        val channelId = ownerRenderer?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            ?.takeIf { it.isNotBlank() }
            ?: videoDetails?.optString("channelId")?.takeIf { it.isNotBlank() }

        val ownerThumbUrl = pickBestThumbnailUrl(
            ownerRenderer?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        )?.let(::upgradeArtistThumbnailUrl)
            ?: fallbackArtworkUrl?.takeIf { it.isNotBlank() }?.let(::upgradeArtistThumbnailUrl)

        val subscribersText = ownerRenderer?.optJSONObject("subscriberCountText")
            ?.let { obj ->
                obj.optString("simpleText").takeIf { it.isNotBlank() }
                    ?: extractRunsText(obj)?.takeIf { it.isNotBlank() }
            }

        val rawDate = microformat?.optString("publishDate")?.takeIf { it.isNotBlank() }
            ?: microformat?.optString("uploadDate")?.takeIf { it.isNotBlank() }
            ?: findVideoPrimaryInfoRenderer(nextJson)?.optJSONObject("dateText")
                ?.optString("simpleText")?.takeIf { it.isNotBlank() }
        val formattedDate = formatUploadDate(rawDate)

        val viewCount = videoDetails?.optString("viewCount")?.toLongOrNull()
            ?: microformat?.optString("viewCount")?.toLongOrNull()
            ?: rydJson?.takeIf { it.has("viewCount") && !it.isNull("viewCount") }
                ?.optLong("viewCount")?.takeIf { it >= 0L }

        val likeCount = rydJson?.takeIf { it.has("likes") && !it.isNull("likes") }
            ?.optLong("likes")?.takeIf { it >= 0L }
        val dislikeCount = rydJson?.takeIf { it.has("dislikes") && !it.isNull("dislikes") }
            ?.optLong("dislikes")?.takeIf { it >= 0L }

        val description = secondaryRenderer?.optJSONObject("attributedDescription")
            ?.optString("content")?.takeIf { it.isNotBlank() }
            ?: videoDetails?.optString("shortDescription")?.takeIf { it.isNotBlank() }
            ?: microformat?.optJSONObject("description")?.optString("simpleText")
                ?.takeIf { it.isNotBlank() }

        return MeowsicTrackInfoData(
            videoId = videoId,
            authorName = cleanAuthor,
            authorChannelId = channelId,
            authorThumbnailUrl = ownerThumbUrl,
            subscribersText = subscribersText,
            uploadDateFormatted = formattedDate,
            viewCount = viewCount,
            likeCount = likeCount,
            dislikeCount = dislikeCount,
            description = description
        )
    }

    internal fun upgradeArtistThumbnailUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return clean
        val normalized = if (clean.startsWith("//")) "https:$clean" else clean
        return when {
            THUMB_RES_REGEX.containsMatchIn(normalized) ->
                normalized.replace(THUMB_RES_REGEX, "=w720-h720-l90-rj")
            normalized.contains("googleusercontent.com") && !normalized.contains("=") ->
                "$normalized=w720-h720-l90-rj"
            else -> normalized
        }
    }

    internal fun formatUploadDate(rawDate: String?): String? {
        val clean = rawDate?.trim().orEmpty()
        if (clean.isBlank()) return null
        val normalized = clean.removePrefix("Premiered ").removePrefix("Published on ").trim()
        val output = SimpleDateFormat("MMM d, yyyy", Locale.US)

        // ISO-8601 date prefix (e.g. "2024-12-09" or "2024-12-09T12:00:00Z")
        val isoDatePart = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(normalized)?.groupValues?.get(1)
        if (isoDatePart != null) {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            runCatching { parser.parse(isoDatePart) }.getOrNull()?.let { parsed ->
                return output.format(parsed)
            }
        }
        return normalized
    }

    internal fun parseTrackTimestamps(text: String): List<TrackTimestampSpan> {
        if (text.isBlank()) return emptyList()
        return TIMESTAMP_REGEX.findAll(text).mapNotNull { match ->
            val hours = match.groupValues[1].toLongOrNull() ?: 0L
            val minutes = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val seconds = match.groupValues[3].toLongOrNull() ?: return@mapNotNull null
            if (seconds >= 60L) return@mapNotNull null
            val totalMs = (hours * 3600L + minutes * 60L + seconds) * 1000L
            TrackTimestampSpan(
                start = match.range.first,
                end = match.range.last + 1,
                timeMs = totalMs,
                label = match.value
            )
        }.toList()
    }

    private fun findVideoSecondaryInfoRenderer(nextJson: JSONObject?): JSONObject? {
        val contents = extractWatchNextContents(nextJson) ?: return null
        for (i in 0 until contents.length()) {
            contents.optJSONObject(i)?.optJSONObject("videoSecondaryInfoRenderer")?.let { return it }
        }
        return null
    }

    private fun findVideoPrimaryInfoRenderer(nextJson: JSONObject?): JSONObject? {
        val contents = extractWatchNextContents(nextJson) ?: return null
        for (i in 0 until contents.length()) {
            contents.optJSONObject(i)?.optJSONObject("videoPrimaryInfoRenderer")?.let { return it }
        }
        return null
    }

    private fun extractWatchNextContents(nextJson: JSONObject?): JSONArray? {
        return nextJson?.optJSONObject("contents")
            ?.optJSONObject("twoColumnWatchNextResults")
            ?.optJSONObject("results")
            ?.optJSONObject("results")
            ?.optJSONArray("contents")
    }

    private fun pickBestThumbnailUrl(thumbnails: JSONArray?): String? {
        if (thumbnails == null || thumbnails.length() == 0) return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until thumbnails.length()) {
            val item = thumbnails.optJSONObject(i) ?: continue
            val url = item.optString("url").trim()
            if (url.isBlank()) continue
            val width = item.optInt("width", 0)
            if (width >= bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun extractRunsText(container: JSONObject?): String? {
        val runs = container?.optJSONArray("runs") ?: return null
        val text = buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.trim()
        return text.takeIf { it.isNotBlank() }
    }
}
