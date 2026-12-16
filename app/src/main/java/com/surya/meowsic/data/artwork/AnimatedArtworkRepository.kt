package com.surya.meowsic.data.artwork

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class AnimatedArtworkResult(
    val hlsUrl: String,
    val previewImageUrl: String? = null,
)

object AnimatedArtworkRepository {

    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 6000
    private const val MAX_HTML_BYTES = 8L * 1024L * 1024L
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    // Sentinel to cache misses so albums without animated art are not re-fetched repeatedly
    private val NOT_FOUND = AnimatedArtworkResult(hlsUrl = "")

    // Cache up to 150 track/album lookups in memory
    private val cache = LruCache<String, AnimatedArtworkResult>(150)

    private val noiseRegex = Regex(
        pattern = "\\s*[(\\[](official\\s*(music\\s*)?video|official\\s*audio|lyric(s)?(\\s*video)?|audio|hd|4k|visualizer|remastered|explicit|clean|feat\\.?[^)\\]]*|ft\\.?[^)\\]]*)[)\\]]",
        option = RegexOption.IGNORE_CASE,
    )

    private val ampVideoSrcRegex = Regex(
        pattern = """<amp-ambient-video[^>]+src=["'](https://[^"']+\.m3u8[^"']*)["']""",
        option = RegexOption.IGNORE_CASE,
    )

    private val serializedDataRegex = Regex(
        pattern = """<script[^>]+id=["']serialized-server-data["'][^>]*>(.*?)</script>""",
        options = setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )

    private val mvodM3u8Regex = Regex(
        pattern = """https://mvod\.itunes\.apple\.com/[^\s"'<>\\]+\.m3u8""",
        option = RegexOption.IGNORE_CASE,
    )

    suspend fun fetchAnimatedArtwork(
        title: String,
        artist: String,
        album: String? = null,
    ): AnimatedArtworkResult? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQueryText(title)
        val cleanArtist = cleanArtistName(artist)
        val cleanAlbum = album?.let { cleanQueryText(it) }?.takeIf { it.isNotBlank() }

        if (cleanTitle.isBlank() && cleanAlbum.isNullOrBlank()) return@withContext null

        val cacheKey = buildCacheKey(cleanTitle, cleanArtist, cleanAlbum)
        cache.get(cacheKey)?.let { cached ->
            return@withContext if (cached.hlsUrl.isEmpty()) null else cached
        }

        runCatching {
            val albumUrl = findAppleMusicAlbumUrl(cleanTitle, cleanArtist, cleanAlbum)
                ?: return@runCatching null
            val html = httpGet(albumUrl) ?: return@runCatching null
            extractAnimatedArtworkFromHtml(html)
        }.fold(
            onSuccess = { result ->
                cache.put(cacheKey, result ?: NOT_FOUND)
                result
            },
            onFailure = {
                // Transient transport/HTTP error: leave uncached so playback retries cleanly once online.
                null
            },
        )
    }

    fun clearCache() {
        cache.evictAll()
    }

    internal fun buildCacheKey(title: String, artist: String, album: String?): String {
        val base = if (!album.isNullOrBlank()) "$artist|$album" else "$artist|$title"
        return base.lowercase(Locale.ROOT).trim()
    }

    internal fun cleanQueryText(raw: String): String {
        return raw
            .replace(noiseRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun cleanArtistName(raw: String): String {
        return raw
            .split(",", "&", " feat.", " ft.", " x ", " X ", ignoreCase = true)
            .firstOrNull()
            .orEmpty()
            .replace(" - Topic", "", ignoreCase = true)
            .trim()
    }

    private fun findAppleMusicAlbumUrl(
        title: String,
        artist: String,
        album: String?,
    ): String? {
        val term = listOfNotNull(
            title.takeIf { it.isNotBlank() },
            artist.takeIf { it.isNotBlank() },
        ).joinToString(" ")

        val encoded = URLEncoder.encode(term, "UTF-8")
        val searchUrl = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=6&country=us"
        val body = httpGet(searchUrl) ?: return null

        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return null
        if (results.length() == 0) return null

        var bestUrl: String? = null
        // Require at least one track title or primary artist match (>= 4) to avoid unrelated covers.
        var bestScore = 3

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val collectionViewUrl = item.optString("collectionViewUrl")
                .takeIf { it.startsWith("https://") }
                ?: continue
            val trackName = item.optString("trackName").lowercase(Locale.ROOT)
            val artistName = item.optString("artistName").lowercase(Locale.ROOT)
            val collectionName = item.optString("collectionName").lowercase(Locale.ROOT)

            var score = 0
            if (title.isNotBlank() && trackName.contains(title.lowercase(Locale.ROOT))) score += 4
            if (artist.isNotBlank() && artistName.contains(artist.lowercase(Locale.ROOT))) score += 4
            if (!album.isNullOrBlank() && collectionName.contains(album.lowercase(Locale.ROOT))) score += 3
            if (score > bestScore) {
                bestScore = score
                bestUrl = collectionViewUrl
            }
        }

        return bestUrl?.substringBefore("?")
    }

    internal fun extractAnimatedArtworkFromHtml(html: String): AnimatedArtworkResult? {
        val scriptMatch = serializedDataRegex.find(html)
        if (scriptMatch != null) {
            val jsonText = scriptMatch.groupValues[1].trim()
            val parsed = parseEditorialVideoFromSerializedJson(jsonText)
            if (parsed != null) return parsed
        }

        ampVideoSrcRegex.find(html)?.groupValues?.getOrNull(1)?.let { hls ->
            return AnimatedArtworkResult(hlsUrl = unescapeJsonUrl(hls))
        }

        mvodM3u8Regex.find(html)?.value?.let { hls ->
            return AnimatedArtworkResult(hlsUrl = unescapeJsonUrl(hls))
        }

        return null
    }

    private fun parseEditorialVideoFromSerializedJson(jsonText: String): AnimatedArtworkResult? {
        val preferredKeys = listOf(
            "motionSquareVideo1x1",
            "motionDetailSquare",
            "motionDetailTall",
        )

        val candidates = mutableMapOf<String, AnimatedArtworkResult>()

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val editorial = node.optJSONObject("editorialVideo")
                    if (editorial != null) {
                        for (key in preferredKeys) {
                            val variant = editorial.optJSONObject(key) ?: continue
                            val videoUrl = variant.optString("video")
                                .takeIf { it.startsWith("https://") && it.contains(".m3u8") }
                                ?: continue
                            val preview = variant.optJSONObject("previewFrame")
                                ?.optString("url")
                                ?.replace("{w}", "600")
                                ?.replace("{h}", "600")
                                ?.replace("{f}", "jpg")
                                ?.takeIf { it.startsWith("https://") }
                            candidates.putIfAbsent(key, AnimatedArtworkResult(videoUrl, preview))
                        }
                    }

                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        walk(node.opt(k))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        walk(node.opt(i))
                    }
                }
            }
        }

        runCatching {
            val trimmed = jsonText.trim()
            if (trimmed.startsWith("[")) {
                walk(JSONArray(trimmed))
            } else if (trimmed.startsWith("{")) {
                walk(JSONObject(trimmed))
            }
        }

        for (key in preferredKeys) {
            candidates[key]?.let { return it }
        }
        return null
    }

    private fun unescapeJsonUrl(url: String): String =
        url.replace("\\/", "/").replace("\\u0026", "&")

    private fun httpGet(urlString: String): String? {
        if (!urlString.startsWith("https://")) return null
        val conn = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
            conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_HTML_BYTES) return null
                        out.write(buffer, 0, read)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            } else if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND ||
                conn.responseCode == HttpURLConnection.HTTP_GONE
            ) {
                null
            } else {
                throw IOException("Transient HTTP status ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }
}
