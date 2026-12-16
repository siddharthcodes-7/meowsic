package com.surya.meowsic.data.canvas

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class VisualMediaKind {
    ANIMATED_ARTWORK, // Framed motion album cover inside the artwork card
    SPOTIFY_CANVAS,   // 9:16 fullscreen looping video behind the Now Playing screen
}

data class MeowsicVisualMedia(
    val videoUrl: String,
    val kind: VisualMediaKind,
    val trackId: String? = null,
    val previewImageUrl: String? = null,
)

sealed interface CanvasLookupResult {
    data class Found(val media: MeowsicVisualMedia) : CanvasLookupResult
    data object NoMatch : CanvasLookupResult
    data class Failed(val reason: String, val retryAfterSec: Long? = null) : CanvasLookupResult
}

internal val canvasHttpClient: OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .retryOnConnectionFailure(false)
    .callTimeout(6, TimeUnit.SECONDS)
    .build()

internal class CanvasHttpFailure(
    val status: Int,
    val retryAfterHeader: String?,
) : IOException("HTTP $status")

internal suspend fun OkHttpClient.fetchTextStrict(request: Request): String =
    suspendCancellableCoroutine { cont ->
        val call = newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val text = response.use { r ->
                        if (!r.isSuccessful) {
                            throw CanvasHttpFailure(r.code, r.header("Retry-After"))
                        }
                        val body = r.body ?: throw JSONException("Missing body")
                        if (body.source().request(1_048_577L)) throw JSONException("Oversized body")
                        body.string().trim()
                    }
                    if (cont.isActive) cont.resume(text)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }

object MeowsicCanvasRepository {

    // Bump version whenever lookup rules change so stale negative cache entries are invalidated
    private const val CACHE_VERSION = "v2_release_first"

    private val spacesRegex = Regex("""\s+""")
    private val trackIdPattern = Regex("[a-zA-Z0-9]{22}")

    // Matches "(From "Think Indie")", "[From "Think Indie"]", "– From "Think Indie"" even with trailing "(feat. ...)"
    private val fromReleaseRegex = Regex(
        """(?i)^(.+?)\s*(?:[-–—]|\(|\[)\s*from\s+["“]([^"”]+)["”]\s*[\])]?(?:\s*[\(\[](?:feat\.?|ft\.?)[^)\]]*[\)\]])?$""",
    )
    private val featSuffixRegex = Regex("""(?i)\s*[\(\[](?:feat\.?|ft\.?)[^)\]]*[\)\]]""")
    private val artistRoleNoiseRegex = Regex("""(?i)\b(?:singer|music\s*director|composer|lyricist|official|vevo)\b""")

    private val NOT_FOUND = MeowsicVisualMedia(videoUrl = "", kind = VisualMediaKind.SPOTIFY_CANVAS)
    private val mediaCache = LruCache<String, MeowsicVisualMedia>(250)

    @Volatile
    private var rateLimitedUntilMs: Long = 0L

    internal fun tidy(s: String): String = s.trim().replace(spacesRegex, " ")

    internal fun cleanPrimaryArtist(raw: String): String {
        val cleaned = raw
            .replace(" - Topic", "", ignoreCase = true)
            .split(",", "&", " feat.", " ft.", " x ", " X ", "•", ignoreCase = true)
            .map { tidy(it.replace(artistRoleNoiseRegex, "")) }
            .firstOrNull { it.isNotBlank() }
            ?: tidy(raw)
        return cleaned
    }

    internal fun baseTitle(raw: String): String {
        val t = tidy(raw)
        fromReleaseRegex.matchEntire(t)?.let { return tidy(it.groupValues[1]) }
        return tidy(t.replace(featSuffixRegex, "").substringBefore("|"))
    }

    /**
     * Ordered title candidates:
     * 1. "<song> - From \"<Release>\"" (preserves Think Indie / soundtrack release tags FIRST!)
     * 2. Original unchanged tidied title(s)
     * 3. Base title without release/feat tags
     * 4. Bilingual " - " / " / " segments (Latin/English first, e.g. "Shinunoga E-Wa")
     */
    internal fun buildLookupTitles(title: String, mappedTitle: String? = null): List<String> {
        val originals = listOfNotNull(title, mappedTitle)
            .map(::tidy)
            .filter { it.isNotEmpty() }

        val releaseNormalized = originals.mapNotNull { fromReleaseRegex.matchEntire(it) }.map { match ->
            val songName = tidy(match.groupValues[1])
            val releaseName = tidy(match.groupValues[2])
            "$songName - From \"$releaseName\""
        }

        val bases = originals.map(::baseTitle).filter { it.isNotEmpty() }

        val bilingualSegments = originals.flatMap { orig ->
            // Skip splitting if it's a "From ..." release title (already handled above)
            if (fromReleaseRegex.matches(orig)) {
                emptyList()
            } else {
                orig.split(" - ", " – ", " — ", " / ")
                    .map(::tidy)
                    .filter { it.length >= 2 && !it.equals(orig, ignoreCase = true) }
                    .sortedByDescending { seg -> seg.any { it in 'a'..'z' || it in 'A'..'Z' } }
            }
        }

        return (releaseNormalized + originals + bases + bilingualSegments)
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(5)
    }

    suspend fun resolveVisualMedia(
        videoId: String?,
        title: String,
        artist: String,
        durationSec: Int? = null,
        animatedArtworkEnabled: Boolean,
        spotifyCanvasEnabled: Boolean,
        spotifySpDc: String = "", // Unused; kept optional for signature compatibility
        mappedTitle: String? = null,
        http: OkHttpClient = canvasHttpClient,
    ): MeowsicVisualMedia? = withContext(Dispatchers.IO) {
        if (!animatedArtworkEnabled && !spotifyCanvasEnabled) return@withContext null
        if (System.currentTimeMillis() < rateLimitedUntilMs) return@withContext null

        val primaryArtist = cleanPrimaryArtist(artist)
        val titles = buildLookupTitles(title, mappedTitle)
        if (primaryArtist.isBlank() || titles.isEmpty()) return@withContext null

        val modeKey = "${animatedArtworkEnabled}_$spotifyCanvasEnabled"
        val trackKey = videoId?.takeIf { it.isNotBlank() }
            ?: "${primaryArtist.lowercase(Locale.ROOT)}|${titles.first().lowercase(Locale.ROOT)}"
        val cacheKey = "$CACHE_VERSION|$modeKey|$trackKey"

        mediaCache.get(cacheKey)?.let { cached ->
            return@withContext if (cached.videoUrl.isEmpty()) null else cached
        }

        var hadTransientFailure = false

        // 1. Try Apple Music Animated Artwork first when enabled
        if (animatedArtworkEnabled) {
            when (val art = lookupAnimatedArtwork(titles, primaryArtist, http)) {
                is CanvasLookupResult.Found -> {
                    mediaCache.put(cacheKey, art.media)
                    return@withContext art.media
                }
                is CanvasLookupResult.Failed -> {
                    if (art.reason == "http_429") applyBackoff(art.retryAfterSec)
                    hadTransientFailure = true
                }
                CanvasLookupResult.NoMatch -> Unit
            }
        }

        // 2. Try Spotify Canvas when enabled (zero login required!)
        if (spotifyCanvasEnabled) {
            when (val canvas = lookupSpotifyCanvas(titles, primaryArtist, http)) {
                is CanvasLookupResult.Found -> {
                    mediaCache.put(cacheKey, canvas.media)
                    return@withContext canvas.media
                }
                is CanvasLookupResult.Failed -> {
                    if (canvas.reason == "http_429") applyBackoff(canvas.retryAfterSec)
                    hadTransientFailure = true
                }
                CanvasLookupResult.NoMatch -> Unit
            }
        }

        // Only cache confirmed misses; NEVER cache 429s, timeouts, or network failures
        if (!hadTransientFailure) {
            mediaCache.put(cacheKey, NOT_FOUND)
        }
        null
    }

    internal suspend fun lookupSpotifyCanvas(
        titles: List<String>,
        artist: String,
        http: OkHttpClient = canvasHttpClient,
    ): CanvasLookupResult {
        try {
            for (candidateTitle in titles) {
                val url = "https://artwork.boidu.dev/canvas".toHttpUrl().newBuilder()
                    .addQueryParameter("s", candidateTitle)
                    .addQueryParameter("a", artist)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()

                val text = http.fetchTextStrict(request)
                if (text == "null" || text.isEmpty()) continue

                val row = JSONObject(text)
                if (row.optString("error") == "No matching tracks found") continue
                if (row.has("error")) return CanvasLookupResult.Failed("provider")

                val id = row.optString("trackId")
                if (!trackIdPattern.matches(id) || !row.has("videoUrl")) {
                    return CanvasLookupResult.Failed("schema")
                }
                if (row.isNull("videoUrl")) continue

                val mp4Url = row.getString("videoUrl").toHttpUrlOrNull()
                if (mp4Url == null ||
                    !mp4Url.isHttps ||
                    mp4Url.host != "canvaz.scdn.co" ||
                    mp4Url.port != 443 ||
                    mp4Url.username.isNotEmpty() ||
                    mp4Url.password.isNotEmpty() ||
                    !mp4Url.encodedPath.endsWith(".mp4", ignoreCase = true)
                ) {
                    return CanvasLookupResult.Failed("media_url")
                }

                return CanvasLookupResult.Found(
                    MeowsicVisualMedia(
                        videoUrl = mp4Url.toString(), // Preserves signed query parameters
                        kind = VisualMediaKind.SPOTIFY_CANVAS,
                        trackId = id,
                    ),
                )
            }
        } catch (e: CanvasHttpFailure) {
            val retrySec = e.retryAfterHeader?.toLongOrNull()?.coerceIn(1L, 300L)
            return CanvasLookupResult.Failed("http_${e.status}", retrySec)
        } catch (_: JSONException) {
            return CanvasLookupResult.Failed("schema")
        } catch (_: IOException) {
            return CanvasLookupResult.Failed("network")
        }
        return CanvasLookupResult.NoMatch
    }

    private suspend fun lookupAnimatedArtwork(
        titles: List<String>,
        artist: String,
        http: OkHttpClient = canvasHttpClient,
    ): CanvasLookupResult {
        try {
            for (candidateTitle in titles.take(3)) {
                val url = "https://artwork.boidu.dev/".toHttpUrl().newBuilder()
                    .addQueryParameter("s", candidateTitle)
                    .addQueryParameter("a", artist)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()

                val text = http.fetchTextStrict(request)
                if (text == "null" || text.isEmpty()) continue

                val row = JSONObject(text)
                if (row.has("error")) continue

                val videoUrl = listOf(
                    row.optString("videoUrl"),
                    row.optString("animated"),
                    row.optString("videoUrlVertical"),
                    row.optString("animatedVertical"),
                ).firstOrNull { it.startsWith("https://") } ?: continue

                val preview = row.optString("static").takeIf { it.startsWith("https://") }
                return CanvasLookupResult.Found(
                    MeowsicVisualMedia(
                        videoUrl = videoUrl,
                        kind = VisualMediaKind.ANIMATED_ARTWORK,
                        previewImageUrl = preview,
                    ),
                )
            }
        } catch (e: CanvasHttpFailure) {
            val retrySec = e.retryAfterHeader?.toLongOrNull()?.coerceIn(1L, 300L)
            return CanvasLookupResult.Failed("http_${e.status}", retrySec)
        } catch (_: JSONException) {
            return CanvasLookupResult.Failed("schema")
        } catch (_: IOException) {
            return CanvasLookupResult.Failed("network")
        }
        return CanvasLookupResult.NoMatch
    }

    private fun applyBackoff(retryAfterSec: Long?) {
        val waitMs = (retryAfterSec ?: 30L) * 1000L
        rateLimitedUntilMs = System.currentTimeMillis() + waitMs
    }

    fun clearCache() {
        mediaCache.evictAll()
        rateLimitedUntilMs = 0L
    }
}
