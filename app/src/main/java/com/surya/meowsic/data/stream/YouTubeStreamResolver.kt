package com.surya.meowsic.data.stream

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * High-performance audio stream extractor and URL resolver powered by NewPipe Extractor.
 *
 * Key Capabilities:
 * - Single-instance thread-safe initialization with US English localization.
 * - In-memory stream caching with smart URL expiration tracking (20-minute safety TTL).
 * - Priority-based stream format selection preferring M4A over WebM for hardware-accelerated decoding.
 * - Dispatchers.IO isolation to prevent blocking the main thread during stream extraction.
 */
object YouTubeStreamResolver {

    private const val TAG = "YouTubeStreamResolver"
    private const val DEFAULT_CACHE_DURATION_MS = 20 * 60 * 1000L // 20 minutes

    private data class CachedStream(
        val url: String,
        val timestamp: Long,
        val expiresAtMs: Long?
    ) {
        fun isExpired(): Boolean {
            val now = System.currentTimeMillis()
            if (expiresAtMs != null && now >= expiresAtMs) {
                return true
            }
            return (now - timestamp) > DEFAULT_CACHE_DURATION_MS
        }
    }

    private val streamCache = ConcurrentHashMap<String, CachedStream>()

    @Volatile
    private var initialized = false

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
     * Normalizes a video ID or URL into a canonical YouTube watch URL.
     */
    fun toCanonicalUrl(videoIdOrUrl: String): String {
        val trimmed = videoIdOrUrl.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            else -> "https://www.youtube.com/watch?v=$trimmed"
        }
    }

    /**
     * Resolves the best playable stream URL for a given YouTube video ID or URL.
     */
    suspend fun resolveAudioUrl(videoIdOrUrl: String, forceRefresh: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            val canonicalUrl = toCanonicalUrl(videoIdOrUrl)
            initialize()

            if (!forceRefresh) {
                val cached = streamCache[canonicalUrl]
                if (cached != null) {
                    if (!cached.isExpired()) {
                        Log.d(TAG, "Using valid cached audio URL for: $canonicalUrl")
                        return@withContext cached.url
                    } else {
                        Log.d(TAG, "Cached audio URL expired for: $canonicalUrl")
                        streamCache.remove(canonicalUrl)
                    }
                }
            } else {
                streamCache.remove(canonicalUrl)
            }

            try {
                Log.d(TAG, "Extracting audio stream for: $canonicalUrl")

                val service = NewPipe.getServiceByUrl(canonicalUrl)
                val streamInfo = StreamInfo.getInfo(service, canonicalUrl)

                // 1. Try dedicated audio streams first
                val playableStreams = streamInfo.audioStreams.orEmpty().filter { !it.content.isNullOrBlank() }
                var selectedUrl: String? = null

                if (playableStreams.isNotEmpty()) {
                    // Tier 1 (Highest Free Quality — 48 kHz Opus, up to ~160 kbps VBR):
                    val tier1 = playableStreams
                        .filter { s ->
                            (s.itag == 251 || s.codec?.contains("opus", ignoreCase = true) == true || s.format?.suffix.equals("webm", ignoreCase = true)) &&
                                !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate)
                        }
                        .maxByOrNull { it.averageBitrate }

                    // Tier 2 (Standard Fallback — 44.1 kHz AAC-LC, ~128 kbps):
                    val tier2 = if (tier1 == null) {
                        playableStreams
                            .filter { s ->
                                (s.itag == 140 || s.codec?.contains("mp4a.40.2", ignoreCase = true) == true || s.format?.suffix.equals("m4a", ignoreCase = true)) &&
                                    !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate)
                            }
                            .maxByOrNull { it.averageBitrate }
                    } else null

                    // Tier 3 (Safe Non-HE-AAC Fallback):
                    val tier3 = if (tier1 == null && tier2 == null) {
                        playableStreams
                            .filter { s -> !isHeAacOrLowSampleRate(s.codec, s.itag, s.averageBitrate) }
                            .maxByOrNull { it.averageBitrate }
                    } else null

                    // Tier 4 (Last-Resort Fallback):
                    val stream = tier1 ?: tier2 ?: tier3 ?: playableStreams.maxByOrNull { it.averageBitrate }

                    selectedUrl = stream?.content
                    if (!selectedUrl.isNullOrBlank()) {
                        Log.d(TAG, "Selected dedicated audio stream: format=${stream?.format}, itag=${stream?.itag}, codec=${stream?.codec}, bitrate=${stream?.averageBitrate}")
                    }
                }

                // 2. Fallback to progressive video streams (contains complete audio track) if audioStreams is empty
                if (selectedUrl.isNullOrBlank()) {
                    val videoStreams = streamInfo.videoStreams.orEmpty().filter { !it.content.isNullOrBlank() }
                    if (videoStreams.isNotEmpty()) {
                        val progressiveStream = selectBestProgressiveStream(videoStreams)
                        selectedUrl = progressiveStream?.content
                        Log.d(TAG, "Falling back to progressive stream with audio track: ${progressiveStream?.resolution}")
                    }
                }

                if (selectedUrl.isNullOrBlank()) {
                    Log.e(TAG, "No playable audio or progressive stream found for: $canonicalUrl")
                    return@withContext null
                }

                val expiresAtMs = parseExpirationTimestamp(selectedUrl)
                streamCache[canonicalUrl] = CachedStream(
                    url = selectedUrl,
                    timestamp = System.currentTimeMillis(),
                    expiresAtMs = expiresAtMs
                )

                Log.d(TAG, "Audio stream successfully extracted")
                return@withContext selectedUrl

            } catch (e: Exception) {
                Log.e(TAG, "Audio extraction failed for $canonicalUrl: ${e.message}", e)
                return@withContext null
            }
        }

    // Helper to reject HE-AAC / 22.05 kHz SBR streams that trigger 2x speed AudioTrack bugs on Android
    private fun isHeAacOrLowSampleRate(codec: String?, itag: Int, averageBitrate: Int): Boolean {
        val normalizedCodec = codec?.lowercase().orEmpty()
        return itag == 139 ||
            normalizedCodec.contains("mp4a.40.5") ||
            normalizedCodec.contains("mp4a.40.29") ||
            (averageBitrate in 1..63)
    }

    private fun selectBestProgressiveStream(streams: List<VideoStream>): VideoStream? {
        val mp4Streams = streams.filter { it.format == MediaFormat.MPEG_4 }
        val candidateStreams = if (mp4Streams.isNotEmpty()) mp4Streams else streams
        return candidateStreams.minByOrNull { stream ->
            val resNumber = stream.resolution.filter { it.isDigit() }.toIntOrNull() ?: 360
            abs(resNumber - 360)
        } ?: streams.firstOrNull()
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
        val canonicalUrl = toCanonicalUrl(videoIdOrUrl)
        streamCache.remove(canonicalUrl)
        Log.d(TAG, "Invalidated cache for: $canonicalUrl")
    }

    fun clearCache() {
        streamCache.clear()
        Log.d(TAG, "Stream cache cleared completely")
    }
}
