package com.surya.meowsic.data.stream

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.surya.meowsic.data.preferences.MeowsicDownloadQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Verified multi-client YouTube audio stream resolver:
 * 1. InnerTube ANDROID_VR (1.60.19, strictly anonymous / zero Cookie header)
 * 2. Anonymous NewPipeExtractor (StreamExtractor.fetchPage() with JS n-param & cipher decryption)
 * 3. InnerTube IOS (19.45.4, strictly anonymous / zero Cookie header)
 *
 * Every candidate URL MUST pass an HTTP `Range: bytes=0-1023` probe returning HTTP 200 or 206
 * using the exact extraction client's User-Agent before being returned to ExoPlayer.
 */
@OptIn(UnstableApi::class)
object YouTubeStreamResolver {

    private const val TAG = "YouTubeStreamResolver"
    private const val DEFAULT_CACHE_DURATION_MS = 20 * 60 * 1000L // 20 minutes
    private const val MAX_CACHE_TTL_MS = 90 * 60 * 1000L // Strictly capped at 90 minutes
    private const val VISITOR_DATA_TTL_MS = 30 * 60 * 1000L // 30 minutes
    private const val PLAYER_ENDPOINT =
        "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false"
    private const val VISITOR_ID_ENDPOINT =
        "https://youtubei.googleapis.com/youtubei/v1/visitor_id?prettyPrint=false"

    const val DEFAULT_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val UA_ANDROID_VR = DEFAULT_VR_USER_AGENT
    const val UA_IOS =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
    const val UA_ANDROID =
        "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"
    const val UA_DEFAULT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val ANDROID_VR_CLIENT_NAME_HEADER = "28"
    private const val ANDROID_VR_CLIENT_VERSION = "1.60.19"

    private const val IOS_CLIENT_NAME_HEADER = "5"
    private const val IOS_CLIENT_VERSION = "19.45.4"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private data class CachedStream(
        val videoId: String,
        val url: String,
        val userAgent: String,
        val mimeType: String,
        val timestamp: Long,
        val expiresAtMs: Long?
    ) {
        fun isExpired(): Boolean {
            val now = System.currentTimeMillis()
            if (expiresAtMs != null && now >= expiresAtMs) {
                return true
            }
            val effectiveTtlMs = minOf(DEFAULT_CACHE_DURATION_MS, MAX_CACHE_TTL_MS)
            return (now - timestamp) > effectiveTtlMs
        }
    }

    private data class FormatCandidate(
        val itag: Int,
        val mimeType: String,
        val mediaMimeType: String,
        val bitrate: Int,
        val url: String
    )

    private val streamCache = ConcurrentHashMap<String, CachedStream>()
    private val urlUserAgentMap = ConcurrentHashMap<String, String>()
    private val urlMimeTypeMap = ConcurrentHashMap<String, String>()
    private val urlVideoIdMap = ConcurrentHashMap<String, String>()
    private val videoLocks = ConcurrentHashMap<String, Mutex>()

    @Volatile
    var lastResolvedUserAgent: String = DEFAULT_VR_USER_AGENT
        private set

    @Volatile
    private var cachedVisitorData: String = ""

    @Volatile
    private var cachedVisitorDataAtMs: Long = 0L

    @Volatile
    private var initialized = false

    private val newPipeAndroidUa: String by lazy {
        runCatching { YoutubeParsingHelper.getAndroidUserAgent(Localization("en", "US")) }
            .getOrDefault(UA_ANDROID)
    }

    private val newPipeIosUa: String by lazy {
        runCatching { YoutubeParsingHelper.getIosUserAgent(Localization("en", "US")) }
            .getOrDefault(UA_IOS)
    }

    private val newPipeVisionOsUa: String by lazy {
        runCatching { YoutubeParsingHelper.getVisionOsUserAgent(Localization("en", "US")) }
            .getOrDefault(UA_IOS)
    }

    fun getUserAgentForUrl(url: String?): String {
        if (url.isNullOrBlank()) return lastResolvedUserAgent
        urlUserAgentMap[url]?.let { return it }
        if (url.contains("c=ANDROID_VR", ignoreCase = true)) return DEFAULT_VR_USER_AGENT
        if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) return newPipeVisionOsUa
        if (YoutubeParsingHelper.isIosStreamingUrl(url) || url.contains("c=IOS", ignoreCase = true)) return newPipeIosUa
        if (YoutubeParsingHelper.isAndroidStreamingUrl(url) || url.contains("c=ANDROID", ignoreCase = true)) return newPipeAndroidUa
        if (YoutubeParsingHelper.isWebStreamingUrl(url) || url.contains("c=WEB", ignoreCase = true)) {
            return NewPipeDownloader.DEFAULT_USER_AGENT
        }
        return lastResolvedUserAgent
    }

    fun getMimeTypeForUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return urlMimeTypeMap[url]
    }

    fun getVideoIdForUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return urlVideoIdMap[url]
    }

    /**
     * Initializes NewPipe exactly once with US localization.
     */
    fun initialize() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            try {
                NewPipe.init(
                    NewPipeDownloader(),
                    Localization("en", "US"),
                    ContentCountry("US")
                )
                initialized = true
                Log.d(TAG, "NewPipe initialized successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize NewPipe", e)
            }
        }
    }

    /**
     * Extracts a clean 11-character YouTube video ID from a raw ID or full URL.
     */
    private fun extractCleanVideoId(videoIdOrUrl: String): String {
        val trimmed = videoIdOrUrl.trim()
        if (trimmed.isBlank()) return ""

        Regex("^[a-zA-Z0-9_-]{11}$").find(trimmed)?.let { return it.value }

        runCatching {
            val uri = Uri.parse(trimmed)
            uri.getQueryParameter("v")?.trim()?.let { vParam ->
                Regex("[a-zA-Z0-9_-]{11}").find(vParam)?.let { return it.value }
            }
            if (uri.host?.contains("youtu.be", ignoreCase = true) == true) {
                uri.pathSegments.firstOrNull()?.let { seg ->
                    Regex("[a-zA-Z0-9_-]{11}").find(seg)?.let { return it.value }
                }
            }
            val segments = uri.pathSegments
            val markerIdx = segments.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
            if (markerIdx >= 0 && markerIdx + 1 < segments.size) {
                Regex("[a-zA-Z0-9_-]{11}").find(segments[markerIdx + 1])?.let { return it.value }
            }
        }

        Regex("(?:v=|youtu\\.be/|shorts/|embed/|live/)([a-zA-Z0-9_-]{11})")
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { return it }

        return trimmed
    }

    /**
     * Normalizes a video ID or URL into a canonical YouTube watch URL.
     */
    fun toCanonicalUrl(videoIdOrUrl: String): String {
        val trimmed = videoIdOrUrl.trim()
        if (trimmed.startsWith("http://", ignoreCase = true)) return ""
        val cleanId = extractCleanVideoId(trimmed)
        return when {
            cleanId.length == 11 && !cleanId.contains("/") -> "https://www.youtube.com/watch?v=$cleanId"
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://www.youtube.com/watch?v=$trimmed"
        }
    }

    /**
     * Preserved public signature for callers such as MeowsicDownloadManager.
     */
    suspend fun resolveAudioUrl(
        videoIdOrUrl: String,
        forceRefresh: Boolean = false,
        downloadQuality: MeowsicDownloadQuality? = null
    ): String? = resolveAudioStream(
        videoIdOrUrl = videoIdOrUrl,
        forceRefresh = forceRefresh,
        forceFallback = false,
        downloadQuality = downloadQuality
    )

    suspend fun resolveAudioUrl(
        videoIdOrUrl: String,
        forceRefresh: Boolean,
        forceFallback: Boolean
    ): String? = resolveAudioStream(
        videoIdOrUrl = videoIdOrUrl,
        forceRefresh = forceRefresh,
        forceFallback = forceFallback,
        downloadQuality = null
    )

    /**
     * Resolves the best verified HTTP 200/206 playable stream URL for [videoIdOrUrl].
     */
    suspend fun resolveAudioStream(
        videoIdOrUrl: String,
        forceRefresh: Boolean = false,
        forceFallback: Boolean = false,
        downloadQuality: MeowsicDownloadQuality? = null
    ): String? = withContext(Dispatchers.IO) {
        val cleanVideoId = extractCleanVideoId(videoIdOrUrl)
        val canonicalUrl = toCanonicalUrl(cleanVideoId.ifBlank { videoIdOrUrl })
        val cacheKey = if (downloadQuality != null) "$canonicalUrl|dl=${downloadQuality.name}" else canonicalUrl
        initialize()

        if (!forceRefresh && !forceFallback) {
            val cached = streamCache[cacheKey]
            if (cached != null) {
                if (!cached.isExpired()) {
                    urlUserAgentMap[cached.url] = cached.userAgent
                    lastResolvedUserAgent = cached.userAgent
                    urlMimeTypeMap[cached.url] = cached.mimeType
                    urlVideoIdMap[cached.url] = cached.videoId
                    Log.d(TAG, "Using valid cached audio URL for: $cleanVideoId (quality=${downloadQuality?.name})")
                    return@withContext cached.url
                } else {
                    Log.d(TAG, "Cached audio URL expired for: $cleanVideoId")
                }
            }
        }

        if (cleanVideoId.isBlank() || canonicalUrl.isBlank()) {
            Log.e(TAG, "Empty or disallowed video URL provided for extraction: $videoIdOrUrl")
            return@withContext null
        }

        val lock = videoLocks.computeIfAbsent(cacheKey) { Mutex() }
        return@withContext lock.withLock {
            if (!forceRefresh && !forceFallback) {
                val warmed = streamCache[cacheKey]
                if (warmed != null && !warmed.isExpired()) {
                    urlUserAgentMap[warmed.url] = warmed.userAgent
                    lastResolvedUserAgent = warmed.userAgent
                    urlMimeTypeMap[warmed.url] = warmed.mimeType
                    urlVideoIdMap[warmed.url] = warmed.videoId
                    Log.d(TAG, "Using valid cached audio URL after lock for: $cleanVideoId")
                    return@withLock warmed.url
                }
            } else {
                invalidate(canonicalUrl)
            }

            if (!forceFallback) {
                // Tier 1: InnerTube ANDROID_VR (strictly anonymous - no Cookie header)
                resolveViaAndroidVr(cleanVideoId, cacheKey, downloadQuality)
                    ?.let { return@withLock it }
            }

            // Tier 2: Clean anonymous NewPipeExtractor (real JS n-param & cipher decryption)
            resolveViaNewPipe(
                canonicalUrl = canonicalUrl,
                cacheKey = cacheKey,
                cleanVideoId = cleanVideoId,
                preferM4aFirst = forceFallback,
                downloadQuality = downloadQuality
            )?.let { return@withLock it }

            // Tier 3: InnerTube IOS (strictly anonymous - no Cookie header)
            resolveViaIos(
                cleanVideoId = cleanVideoId,
                cacheKey = cacheKey,
                preferM4aFirst = forceFallback,
                downloadQuality = downloadQuality
            )?.let { return@withLock it }

            Log.e(TAG, "All extraction tiers failed HTTP 200/206 probe verification for videoId=$cleanVideoId")
            null
        }
    }

    /**
     * Strict HTTP 200/206 range probe (`Range: bytes=0-1023`, `Accept` + matching `User-Agent`).
     * Never accepts 403 or HTML error responses.
     */
    private fun probeStreamUrl(url: String, userAgent: String): Boolean {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-1023")
                .header("Accept", "*/*")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                val isHttpOk = response.code == 200 || response.code == 206
                val isMedia = !contentType.startsWith("text/", ignoreCase = true) &&
                    !contentType.contains("html", ignoreCase = true)
                val ok = isHttpOk && isMedia
                if (!ok) {
                    Log.w(
                        TAG,
                        "Probe rejected HTTP ${response.code} ct=$contentType for UA=${userAgent.substringBefore(" ")}"
                    )
                } else {
                    Log.d(
                        TAG,
                        "Probe PASSED HTTP ${response.code} ct=$contentType for UA=${userAgent.substringBefore(" ")}"
                    )
                }
                ok
            }
        } catch (e: Exception) {
            Log.w(TAG, "Probe exception: ${e.message}")
            false
        }
    }

    private fun getVisitorData(): String {
        val now = System.currentTimeMillis()
        val existing = cachedVisitorData
        if (existing.isNotBlank() && (now - cachedVisitorDataAtMs) < VISITOR_DATA_TTL_MS) {
            return existing
        }

        val fetched = runCatching {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "ANDROID_VR")
                                put("clientVersion", ANDROID_VR_CLIENT_VERSION)
                                put("hl", "en")
                                put("gl", "IN")
                            }
                        )
                    }
                )
            }
            val req = Request.Builder()
                .url(VISITOR_ID_ENDPOINT)
                .header("Content-Type", "application/json")
                .header("User-Agent", DEFAULT_VR_USER_AGENT)
                .header("X-YouTube-Client-Name", ANDROID_VR_CLIENT_NAME_HEADER)
                .header("X-YouTube-Client-Version", ANDROID_VR_CLIENT_VERSION)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@use ""
                JSONObject(raw).optJSONObject("responseContext")?.optString("visitorData").orEmpty()
            }
        }.getOrDefault("")

        if (fetched.isNotBlank()) {
            cachedVisitorData = fetched
            cachedVisitorDataAtMs = now
        }
        return fetched
    }

    private fun resolveViaAndroidVr(
        cleanVideoId: String,
        cacheKey: String,
        downloadQuality: MeowsicDownloadQuality?
    ): String? {
        val visitorData = getVisitorData()
        val bodyJson = JSONObject().apply {
            put("videoId", cleanVideoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", "ANDROID_VR")
                            put("clientVersion", ANDROID_VR_CLIENT_VERSION)
                            put("deviceMake", "Oculus")
                            put("deviceModel", "Quest 3")
                            put("osName", "Android")
                            put("osVersion", "12L")
                            put("androidSdkVersion", 32)
                            put("hl", "en")
                            put("gl", "IN")
                            if (visitorData.isNotBlank()) {
                                put("visitorData", visitorData)
                            }
                        }
                    )
                }
            )
        }

        // Strictly anonymous (zero Cookie header) so web cookies cannot trigger 403 on ANDROID_VR streams
        return executeAnonymousInnerTubeRequest(
            tierName = "ANDROID_VR",
            cleanVideoId = cleanVideoId,
            cacheKey = cacheKey,
            userAgent = DEFAULT_VR_USER_AGENT,
            clientNameHeader = ANDROID_VR_CLIENT_NAME_HEADER,
            clientVersionHeader = ANDROID_VR_CLIENT_VERSION,
            visitorDataHeader = visitorData,
            bodyJson = bodyJson,
            preferM4aFirst = false,
            downloadQuality = downloadQuality
        )
    }

    private fun resolveViaIos(
        cleanVideoId: String,
        cacheKey: String,
        preferM4aFirst: Boolean,
        downloadQuality: MeowsicDownloadQuality?
    ): String? {
        val bodyJson = JSONObject().apply {
            put("videoId", cleanVideoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", "IOS")
                            put("clientVersion", IOS_CLIENT_VERSION)
                            put("deviceMake", "Apple")
                            put("deviceModel", "iPhone16,2")
                            put("osName", "iPhone")
                            put("osVersion", "18.1.0.22B83")
                            put("hl", "en")
                            put("gl", "IN")
                        }
                    )
                }
            )
        }

        // Strictly anonymous (zero Cookie header)
        return executeAnonymousInnerTubeRequest(
            tierName = "IOS",
            cleanVideoId = cleanVideoId,
            cacheKey = cacheKey,
            userAgent = UA_IOS,
            clientNameHeader = IOS_CLIENT_NAME_HEADER,
            clientVersionHeader = IOS_CLIENT_VERSION,
            visitorDataHeader = "",
            bodyJson = bodyJson,
            preferM4aFirst = preferM4aFirst,
            downloadQuality = downloadQuality
        )
    }

    private fun executeAnonymousInnerTubeRequest(
        tierName: String,
        cleanVideoId: String,
        cacheKey: String,
        userAgent: String,
        clientNameHeader: String,
        clientVersionHeader: String,
        visitorDataHeader: String,
        bodyJson: JSONObject,
        preferM4aFirst: Boolean,
        downloadQuality: MeowsicDownloadQuality?
    ): String? {
        return try {
            val reqBuilder = Request.Builder()
                .url(PLAYER_ENDPOINT)
                .header("Content-Type", "application/json")
                .header("User-Agent", userAgent)
                .header("X-YouTube-Client-Name", clientNameHeader)
                .header("X-YouTube-Client-Version", clientVersionHeader)
            if (visitorDataHeader.isNotBlank()) {
                reqBuilder.header("X-Goog-Visitor-Id", visitorDataHeader)
            }

            val request = reqBuilder
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Tier=$tierName HTTP ${response.code} for $cleanVideoId")
                    return null
                }
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    Log.w(TAG, "Tier=$tierName empty response body for $cleanVideoId")
                    return null
                }

                val root = JSONObject(rawBody)
                val playability = root.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                val reason = playability?.optString("reason").orEmpty()

                if (!status.equals("OK", ignoreCase = true)) {
                    Log.w(TAG, "Tier=$tierName failed for $cleanVideoId: playabilityStatus=$status, reason=$reason")
                    return null
                }

                val streamingData = root.optJSONObject("streamingData")
                if (streamingData == null) {
                    Log.w(TAG, "Tier=$tierName missing streamingData for $cleanVideoId")
                    return null
                }

                val candidates = collectRankedFormatCandidates(
                    adaptiveFormats = streamingData.optJSONArray("adaptiveFormats"),
                    progressiveFormats = streamingData.optJSONArray("formats"),
                    preferM4aFirst = preferM4aFirst,
                    downloadQuality = downloadQuality
                )

                for (candidate in candidates) {
                    if (probeStreamUrl(candidate.url, userAgent)) {
                        Log.d(
                            TAG,
                            "Tier=$tierName succeeded for $cleanVideoId: itag=${candidate.itag}, mimeType=${candidate.mimeType}, bitrate=${candidate.bitrate}"
                        )
                        recordResolvedStream(
                            cleanVideoId = cleanVideoId,
                            cacheKey = cacheKey,
                            url = candidate.url,
                            userAgent = userAgent,
                            mimeType = candidate.mediaMimeType
                        )
                        return candidate.url
                    }
                }

                Log.w(TAG, "Tier=$tierName had ${candidates.size} candidates but none passed HTTP 200/206 probe for $cleanVideoId")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tier=$tierName exception for $cleanVideoId: ${e.message}", e)
            null
        }
    }

    private fun collectRankedFormatCandidates(
        adaptiveFormats: JSONArray?,
        progressiveFormats: JSONArray?,
        preferM4aFirst: Boolean,
        downloadQuality: MeowsicDownloadQuality? = null
    ): List<FormatCandidate> {
        val allowLowOpusOrAnyStream = downloadQuality == null || downloadQuality == MeowsicDownloadQuality.LOW_66
        val adaptiveAudio = mutableListOf<FormatCandidate>()
        if (adaptiveFormats != null) {
            for (i in 0 until adaptiveFormats.length()) {
                val obj = adaptiveFormats.optJSONObject(i) ?: continue
                val mimeType = obj.optString("mimeType").orEmpty()
                val directUrl = obj.optString("url").orEmpty().trim()
                if (!mimeType.startsWith("audio/", ignoreCase = true) || directUrl.isBlank()) continue

                val itag = obj.optInt("itag", -1)
                val bitrate = obj.optInt("bitrate", obj.optInt("averageBitrate", 0))
                if (isHeAacOrLowSampleRate(mimeType, itag, bitrate, allowLowOpusOrAnyStream)) continue
                if (downloadQuality == null && bitrate <= 0) continue

                val mediaMime = when {
                    mimeType.contains("webm", ignoreCase = true) || mimeType.contains("opus", ignoreCase = true) ->
                        MimeTypes.AUDIO_WEBM
                    else -> MimeTypes.AUDIO_MP4
                }

                adaptiveAudio.add(
                    FormatCandidate(
                        itag = itag,
                        mimeType = mimeType,
                        mediaMimeType = mediaMime,
                        bitrate = bitrate,
                        url = directUrl
                    )
                )
            }
        }

        val opusRanked = adaptiveAudio
            .filter { it.itag == 251 || it.itag == 250 || it.itag == 249 || it.mimeType.contains("opus", ignoreCase = true) }
            .sortedWith(
                compareByDescending<FormatCandidate> { it.itag == 251 }
                    .thenByDescending { it.itag == 250 }
                    .thenByDescending { it.itag == 249 }
                    .thenByDescending { it.bitrate }
            )

        val aacRanked = adaptiveAudio
            .filter { it.itag == 140 || it.mimeType.contains("mp4a.40.2", ignoreCase = true) }
            .sortedWith(
                compareByDescending<FormatCandidate> { it.itag == 140 }
                    .thenByDescending { it.bitrate }
            )

        val otherAudioRanked = adaptiveAudio
            .filter { it !in opusRanked && it !in aacRanked }
            .sortedByDescending { it.bitrate }

        val progressiveList = mutableListOf<FormatCandidate>()
        if (progressiveFormats != null) {
            for (i in 0 until progressiveFormats.length()) {
                val obj = progressiveFormats.optJSONObject(i) ?: continue
                val mimeType = obj.optString("mimeType").orEmpty()
                val directUrl = obj.optString("url").orEmpty().trim()
                if (directUrl.isBlank()) continue

                val itag = obj.optInt("itag", -1)
                val bitrate = obj.optInt("bitrate", 0)
                val mediaMime = if (mimeType.contains("webm", ignoreCase = true)) {
                    MimeTypes.VIDEO_WEBM
                } else {
                    MimeTypes.VIDEO_MP4
                }
                progressiveList.add(
                    FormatCandidate(
                        itag = itag,
                        mimeType = mimeType,
                        mediaMimeType = mediaMime,
                        bitrate = bitrate,
                        url = directUrl
                    )
                )
            }
        }

        val progressiveRanked = progressiveList
            .sortedWith(
                compareByDescending<FormatCandidate> { it.itag == 18 }
                    .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                    .thenByDescending { it.bitrate }
            )

        return rankByDownloadQuality(
            adaptiveAudio = adaptiveAudio,
            opusRanked = opusRanked,
            aacRanked = aacRanked,
            otherAudioRanked = otherAudioRanked,
            progressiveRanked = progressiveRanked,
            preferM4aFirst = preferM4aFirst,
            downloadQuality = downloadQuality
        )
    }

    private fun rankByDownloadQuality(
        adaptiveAudio: List<FormatCandidate>,
        opusRanked: List<FormatCandidate>,
        aacRanked: List<FormatCandidate>,
        otherAudioRanked: List<FormatCandidate>,
        progressiveRanked: List<FormatCandidate>,
        preferM4aFirst: Boolean,
        downloadQuality: MeowsicDownloadQuality?
    ): List<FormatCandidate> {
        if (downloadQuality != null) {
            val preferredByItag = downloadQuality.preferredItags.flatMap { targetItag ->
                adaptiveAudio.filter { it.itag == targetItag }
            }
            return buildList {
                addAll(preferredByItag)
                if (downloadQuality.preferOpus) {
                    addAll(opusRanked)
                    addAll(aacRanked)
                } else {
                    addAll(aacRanked)
                    addAll(opusRanked)
                }
                addAll(otherAudioRanked)
                addAll(progressiveRanked)
            }.distinctBy { it.url }
        }

        if (preferM4aFirst) {
            return buildList {
                addAll(aacRanked)
                addAll(progressiveRanked)
                addAll(opusRanked)
                addAll(otherAudioRanked)
            }.distinctBy { it.url }
        }

        // Standard online playback order: 251 -> 140 -> 250 -> 249 -> remaining audio/* -> progressive
        return buildList {
            addAll(adaptiveAudio.filter { it.itag == 251 }.sortedByDescending { it.bitrate })
            addAll(adaptiveAudio.filter { it.itag == 140 }.sortedByDescending { it.bitrate })
            addAll(adaptiveAudio.filter { it.itag == 250 }.sortedByDescending { it.bitrate })
            addAll(adaptiveAudio.filter { it.itag == 249 }.sortedByDescending { it.bitrate })
            addAll(opusRanked)
            addAll(aacRanked)
            addAll(otherAudioRanked)
            addAll(progressiveRanked)
        }.distinctBy { it.url }
    }

    private fun resolveViaNewPipe(
        canonicalUrl: String,
        cacheKey: String,
        cleanVideoId: String,
        preferM4aFirst: Boolean,
        downloadQuality: MeowsicDownloadQuality?
    ): String? {
        return try {
            Log.d(
                TAG,
                "Tier=NewPipe extracting audio stream for: $canonicalUrl (preferM4a=$preferM4aFirst, quality=${downloadQuality?.name})"
            )
            val extractor = ServiceList.YouTube.getStreamExtractor(canonicalUrl)
            extractor.fetchPage()

            val playableAudio = runCatching { extractor.audioStreams }.getOrDefault(emptyList())
                .orEmpty()
                .filter { !it.content.isNullOrBlank() }
            val allowLowOpusOrAnyStream = downloadQuality == null || downloadQuality == MeowsicDownloadQuality.LOW_66

            val opusAudio = playableAudio
                .filter { s ->
                    (s.itag == 251 || s.itag == 250 || s.itag == 249 ||
                        s.codec?.contains("opus", ignoreCase = true) == true ||
                        s.format?.suffix.equals("webm", ignoreCase = true)) &&
                        !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate, allowLowOpusOrAnyStream)
                }
                .sortedWith(
                    compareByDescending<AudioStream> { it.itag == 251 }
                        .thenByDescending { it.itag == 250 }
                        .thenByDescending { it.itag == 249 }
                        .thenByDescending { it.averageBitrate }
                )
                .map { s ->
                    FormatCandidate(
                        itag = s.itag,
                        mimeType = s.format?.mimeType ?: MimeTypes.AUDIO_WEBM,
                        mediaMimeType = MimeTypes.AUDIO_WEBM,
                        bitrate = s.averageBitrate,
                        url = s.content!!
                    )
                }

            val aacAudio = playableAudio
                .filter { s ->
                    (s.itag == 140 || s.codec?.contains("mp4a.40.2", ignoreCase = true) == true || s.format?.suffix.equals("m4a", ignoreCase = true)) &&
                        !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate, allowLowOpusOrAnyStream)
                }
                .sortedWith(
                    compareByDescending<AudioStream> { it.itag == 140 }
                        .thenByDescending { it.averageBitrate }
                )
                .map { s ->
                    FormatCandidate(
                        itag = s.itag,
                        mimeType = s.format?.mimeType ?: MimeTypes.AUDIO_MP4,
                        mediaMimeType = MimeTypes.AUDIO_MP4,
                        bitrate = s.averageBitrate,
                        url = s.content!!
                    )
                }

            val otherAudio = playableAudio
                .filter { s ->
                    !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate, allowLowOpusOrAnyStream) &&
                        opusAudio.none { it.url == s.content } &&
                        aacAudio.none { it.url == s.content }
                }
                .sortedByDescending { it.averageBitrate }
                .map { s ->
                    val mediaMime = if (s.format?.suffix.equals("webm", ignoreCase = true)) {
                        MimeTypes.AUDIO_WEBM
                    } else {
                        MimeTypes.AUDIO_MP4
                    }
                    FormatCandidate(
                        itag = s.itag,
                        mimeType = s.format?.mimeType ?: mediaMime,
                        mediaMimeType = mediaMime,
                        bitrate = s.averageBitrate,
                        url = s.content!!
                    )
                }

            @Suppress("DEPRECATION")
            val progressiveVideo = runCatching { extractor.videoStreams }.getOrDefault(emptyList())
                .orEmpty()
                .filter { !it.content.isNullOrBlank() && !it.isVideoOnly }
                .sortedWith(
                    compareByDescending<VideoStream> { it.itag == 18 }
                        .thenByDescending { it.format == MediaFormat.MPEG_4 }
                        .thenBy { abs((it.resolution.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 360) - 360) }
                )
                .map { v ->
                    val mediaMime = if (v.format == MediaFormat.WEBM) {
                        MimeTypes.VIDEO_WEBM
                    } else {
                        MimeTypes.VIDEO_MP4
                    }
                    FormatCandidate(
                        itag = v.itag,
                        mimeType = v.format?.mimeType ?: mediaMime,
                        mediaMimeType = mediaMime,
                        bitrate = 0,
                        url = v.content!!
                    )
                }

            val allAudio = (opusAudio + aacAudio + otherAudio).distinctBy { it.url }
            val orderedCandidates = rankByDownloadQuality(
                adaptiveAudio = allAudio,
                opusRanked = opusAudio,
                aacRanked = aacAudio,
                otherAudioRanked = otherAudio,
                progressiveRanked = progressiveVideo,
                preferM4aFirst = preferM4aFirst,
                downloadQuality = downloadQuality
            )

            for (candidate in orderedCandidates) {
                val hintedUa = when {
                    candidate.url.contains("c=ANDROID_VR", ignoreCase = true) -> DEFAULT_VR_USER_AGENT
                    YoutubeParsingHelper.isVisionOsStreamingUrl(candidate.url) -> newPipeVisionOsUa
                    YoutubeParsingHelper.isIosStreamingUrl(candidate.url) ||
                        candidate.url.contains("c=IOS", ignoreCase = true) -> newPipeIosUa
                    YoutubeParsingHelper.isAndroidStreamingUrl(candidate.url) ||
                        candidate.url.contains("c=ANDROID", ignoreCase = true) -> newPipeAndroidUa
                    else -> NewPipeDownloader.DEFAULT_USER_AGENT
                }
                val candidateUserAgents = listOf(
                    hintedUa,
                    NewPipeDownloader.DEFAULT_USER_AGENT,
                    newPipeIosUa,
                    newPipeAndroidUa,
                    newPipeVisionOsUa,
                    UA_DEFAULT,
                    UA_IOS,
                    UA_ANDROID
                ).distinct()

                for (ua in candidateUserAgents) {
                    if (probeStreamUrl(candidate.url, ua)) {
                        Log.d(
                            TAG,
                            "Tier=NewPipe succeeded for $cleanVideoId: itag=${candidate.itag}, mimeType=${candidate.mimeType}, bitrate=${candidate.bitrate}"
                        )
                        recordResolvedStream(
                            cleanVideoId = cleanVideoId,
                            cacheKey = cacheKey,
                            url = candidate.url,
                            userAgent = ua,
                            mimeType = candidate.mediaMimeType
                        )
                        return candidate.url
                    }
                }
            }

            Log.w(TAG, "Tier=NewPipe had ${orderedCandidates.size} streams but none passed HTTP 200/206 probe for $cleanVideoId")
            null
        } catch (e: Exception) {
            Log.e(TAG, "Tier=NewPipe extraction failed for $cleanVideoId: ${e.message}", e)
            null
        }
    }

    private fun recordResolvedStream(
        cleanVideoId: String,
        cacheKey: String,
        url: String,
        userAgent: String,
        mimeType: String
    ) {
        urlUserAgentMap[url] = userAgent
        lastResolvedUserAgent = userAgent
        urlMimeTypeMap[url] = mimeType
        urlVideoIdMap[url] = cleanVideoId
        cacheResolvedUrl(cleanVideoId, cacheKey, url, userAgent, mimeType)
    }

    private fun cacheResolvedUrl(
        cleanVideoId: String,
        cacheKey: String,
        url: String,
        userAgent: String,
        mimeType: String
    ) {
        val expiresAtMs = parseExpirationTimestamp(url)
        streamCache[cacheKey] = CachedStream(
            videoId = cleanVideoId,
            url = url,
            userAgent = userAgent,
            mimeType = mimeType,
            timestamp = System.currentTimeMillis(),
            expiresAtMs = expiresAtMs
        )
    }

    // Helper to reject HE-AAC / 22.05 kHz SBR streams that trigger 2x speed AudioTrack bugs on Android
    private fun isHeAacOrLowSampleRate(
        codecOrMime: String?,
        itag: Int,
        bitrateValue: Int,
        allowLowBitrate: Boolean = false
    ): Boolean {
        val normalized = codecOrMime?.lowercase().orEmpty()
        // Strictly reject HE-AAC / itag 139 regardless of quality setting.
        if (itag == 139 || normalized.contains("mp4a.40.5") || normalized.contains("mp4a.40.29")) {
            return true
        }
        if (allowLowBitrate) {
            return false
        }
        // NewPipe averageBitrate is in kbps (e.g. 48, 128), while InnerTube bitrate is in bps (e.g. 48000, 128000).
        val isLowBitrate = when {
            bitrateValue <= 0 -> false
            bitrateValue < 1000 -> bitrateValue < 64
            else -> bitrateValue < 64_000
        }
        return isLowBitrate
    }

    private fun parseExpirationTimestamp(url: String): Long? {
        return try {
            val uri = Uri.parse(url)
            val expireParam = uri.getQueryParameter("expire")
            if (!expireParam.isNullOrBlank()) {
                // expire param is in seconds; leave 60s margin
                val expireSec = expireParam.toLong()
                (expireSec * 1000L) - 60_000L
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evicts a URL from the cache, e.g. when ExoPlayer reports a playback failure.
     */
    fun invalidate(videoIdOrUrl: String) {
        val cleanId = extractCleanVideoId(videoIdOrUrl)
        val canonicalUrl = toCanonicalUrl(cleanId.ifBlank { videoIdOrUrl })
        val matchingKeys = streamCache.keys.filter { it == canonicalUrl || it.startsWith("$canonicalUrl|dl=") }
        for (key in matchingKeys) {
            val removed = streamCache.remove(key)
            removed?.url?.let { oldUrl ->
                urlUserAgentMap.remove(oldUrl)
                urlMimeTypeMap.remove(oldUrl)
                urlVideoIdMap.remove(oldUrl)
            }
        }
        if (videoIdOrUrl.startsWith("http", ignoreCase = true)) {
            urlUserAgentMap.remove(videoIdOrUrl)
            urlMimeTypeMap.remove(videoIdOrUrl)
            urlVideoIdMap.remove(videoIdOrUrl)
        }
        Log.d(TAG, "Invalidated cache for: $canonicalUrl")
    }

    fun invalidateCache(videoIdOrUrl: String) = invalidate(videoIdOrUrl)

    fun clearCache() {
        streamCache.clear()
        urlUserAgentMap.clear()
        urlMimeTypeMap.clear()
        urlVideoIdMap.clear()
        Log.d(TAG, "Stream cache cleared completely")
    }
}
