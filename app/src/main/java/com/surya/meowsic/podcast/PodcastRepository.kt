package com.surya.meowsic.podcast

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object PodcastRepository {

    private const val YTM_BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val YTM_SEARCH_URL = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20250219.01.00"
    private const val MAX_RESPONSE_BYTES = 6L * 1024L * 1024L
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private const val PARAM_SEARCH_PODCASTS = "EgWKAQJQAWoMEAMQBBAJEAoQBRAV"
    private const val PARAM_SEARCH_EPISODES = "EgWKAQJIAWoMEAMQBBAJEAoQBRAV"

    internal val durationRegex = Regex("""^\d{1,2}:\d{2}(:\d{2})?$""")

    suspend fun fetchPodcastHomeFeed(): List<PodcastShelf> = withContext(Dispatchers.IO) {
        val payload = buildContextBody().apply {
            put("browseId", "FEmusic_podcasts")
        }
        val response = postJson(YTM_BROWSE_URL, payload) ?: return@withContext emptyList()
        parsePodcastShelves(response)
    }

    suspend fun fetchShowDetail(show: PodcastShow): PodcastShowDetail = withContext(Dispatchers.IO) {
        val payload = buildContextBody().apply {
            put("browseId", show.browseId)
        }
        val response = postJson(YTM_BROWSE_URL, payload)
            ?: return@withContext PodcastShowDetail(show = show)

        val episodes = mutableListOf<PodcastEpisode>()
        var description = ""

        walkJson(response) { obj ->
            if (description.isBlank()) {
                obj.optJSONObject("musicResponsiveHeaderRenderer")?.let { header ->
                    val desc = extractRunsText(
                        header.optJSONObject("description")
                            ?.optJSONObject("musicDescriptionShelfRenderer")
                            ?.optJSONObject("description"),
                    )
                    if (desc.isNotBlank()) description = desc
                }
            }
            obj.optJSONObject("musicMultiRowListItemRenderer")?.let { item ->
                parseEpisodeFromMultiRow(item, fallbackShow = show.title)?.let { episodes.add(it) }
            }
            obj.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
                parseEpisodeFromResponsiveRow(item, fallbackShow = show.title)?.let { episodes.add(it) }
            }
        }

        PodcastShowDetail(
            show = show,
            description = description,
            episodes = episodes.distinctBy { it.videoId },
        )
    }

    suspend fun searchPodcasts(query: String): PodcastSearchResult = coroutineScope {
        val clean = query.trim()
        if (clean.isBlank()) return@coroutineScope PodcastSearchResult()

        val showsDeferred = async(Dispatchers.IO) { searchWithParam(clean, PARAM_SEARCH_PODCASTS, isShows = true) }
        val episodesDeferred = async(Dispatchers.IO) { searchWithParam(clean, PARAM_SEARCH_EPISODES, isShows = false) }

        val (shows, _) = showsDeferred.await()
        val (_, episodes) = episodesDeferred.await()

        PodcastSearchResult(
            shows = shows.distinctBy { it.browseId },
            episodes = episodes.distinctBy { it.videoId },
        )
    }

    private fun searchWithParam(
        query: String,
        params: String,
        isShows: Boolean,
    ): Pair<List<PodcastShow>, List<PodcastEpisode>> {
        val payload = buildContextBody().apply {
            put("query", query)
            put("params", params)
        }
        val response = postJson(YTM_SEARCH_URL, payload) ?: return emptyList<PodcastShow>() to emptyList()
        val shows = mutableListOf<PodcastShow>()
        val episodes = mutableListOf<PodcastEpisode>()

        walkJson(response) { obj ->
            obj.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
                if (isShows) {
                    parseShowFromResponsiveRow(item)?.let { shows.add(it) }
                } else {
                    parseEpisodeFromResponsiveRow(item, fallbackShow = "")?.let { episodes.add(it) }
                }
            }
            obj.optJSONObject("musicMultiRowListItemRenderer")?.let { item ->
                if (!isShows) {
                    parseEpisodeFromMultiRow(item, fallbackShow = "")?.let { episodes.add(it) }
                }
            }
        }
        return shows to episodes
    }

    private fun parsePodcastShelves(root: JSONObject): List<PodcastShelf> {
        val shelves = mutableListOf<PodcastShelf>()

        walkJson(root) { obj ->
            val carousel = obj.optJSONObject("musicCarouselShelfRenderer") ?: return@walkJson
            val headerTitle = extractRunsText(
                carousel.optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                    ?.optJSONObject("title"),
            ).ifBlank { return@walkJson }

            val contents = carousel.optJSONArray("contents") ?: return@walkJson
            val shows = mutableListOf<PodcastShow>()
            val episodes = mutableListOf<PodcastEpisode>()

            for (i in 0 until contents.length()) {
                val entry = contents.optJSONObject(i) ?: continue
                entry.optJSONObject("musicTwoRowItemRenderer")?.let { twoRow ->
                    val nav = twoRow.optJSONObject("navigationEndpoint")
                    val videoId = nav?.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty()
                    val browseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                    val title = extractRunsText(twoRow.optJSONObject("title"))
                    val subtitle = extractRunsText(twoRow.optJSONObject("subtitle"))
                    val thumb = extractBestThumbnail(twoRow.optJSONObject("thumbnailRenderer"))
                    val duration = extractDurationBadge(twoRow)

                    if (videoId.isNotBlank() && title.isNotBlank()) {
                        episodes.add(
                            PodcastEpisode(
                                videoId = videoId,
                                title = title,
                                subtitle = subtitle,
                                showName = extractShowNameFromSubtitle(subtitle, fallback = headerTitle),
                                durationText = duration,
                                thumbnailUrl = thumb,
                            ),
                        )
                    } else if (browseId.isNotBlank() && title.isNotBlank()) {
                        shows.add(
                            PodcastShow(
                                browseId = browseId,
                                title = title,
                                author = subtitle,
                                thumbnailUrl = thumb,
                            ),
                        )
                    }
                }
                entry.optJSONObject("musicMultiRowListItemRenderer")?.let { multiRow ->
                    parseEpisodeFromMultiRow(multiRow, fallbackShow = headerTitle)?.let { episodes.add(it) }
                }
            }

            if (episodes.isNotEmpty() && episodes.size >= shows.size) {
                shelves.add(
                    PodcastShelf(
                        title = headerTitle,
                        type = PodcastShelfType.EPISODES,
                        episodes = episodes.distinctBy { it.videoId },
                    ),
                )
            } else if (shows.isNotEmpty()) {
                shelves.add(
                    PodcastShelf(
                        title = headerTitle,
                        type = PodcastShelfType.SHOWS,
                        shows = shows.distinctBy { it.browseId },
                    ),
                )
            }
        }

        return shelves
    }

    internal fun extractShowNameFromSubtitle(subtitle: String, fallback: String): String {
        val candidate = subtitle.split("•")
            .lastOrNull()
            ?.trim()
            ?.takeUnless { durationRegex.matches(it) }
            .orEmpty()
        return candidate.ifBlank { fallback }
    }

    private fun parseShowFromResponsiveRow(item: JSONObject): PodcastShow? {
        val directBrowseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
        val browseId = directBrowseId.ifBlank {
            // Fallback to first flex column navigation link if row-level endpoint is absent
            item.optJSONArray("flexColumns")
                ?.optJSONObject(0)
                ?.let { findPodcastBrowseId(it) }
                .orEmpty()
        }
        if (browseId.isBlank()) return null

        val cols = item.optJSONArray("flexColumns") ?: return null
        val title = extractFlexColumnText(cols, 0)
        if (title.isBlank()) return null
        val author = extractFlexColumnText(cols, 1)
            .replace("Podcast • ", "", ignoreCase = true)
            .trim()
        val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))

        return PodcastShow(
            browseId = browseId,
            title = title,
            author = author,
            thumbnailUrl = thumb,
        )
    }

    private fun findPodcastBrowseId(node: JSONObject): String? {
        var found: String? = null
        walkJson(node) { obj ->
            if (found != null) return@walkJson
            val bid = obj.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            if (bid.startsWith("MPSPP") || bid.startsWith("VL")) {
                found = bid
            }
        }
        return found
    }

    private fun parseEpisodeFromResponsiveRow(item: JSONObject, fallbackShow: String): PodcastEpisode? {
        val videoId = findFirstVideoId(item) ?: return null
        val cols = item.optJSONArray("flexColumns") ?: return null
        val title = extractFlexColumnText(cols, 0)
        if (title.isBlank()) return null

        val subtitle = extractFlexColumnText(cols, 1)
        val duration = extractDurationFromSubtitleOrFixed(item, subtitle)
        val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))
        val showName = extractShowNameFromSubtitle(subtitle, fallback = fallbackShow)

        return PodcastEpisode(
            videoId = videoId,
            title = title,
            subtitle = subtitle,
            showName = showName,
            durationText = duration,
            thumbnailUrl = thumb,
        )
    }

    private fun parseEpisodeFromMultiRow(item: JSONObject, fallbackShow: String): PodcastEpisode? {
        val videoId = findFirstVideoId(item) ?: return null
        val title = extractRunsText(item.optJSONObject("title"))
        if (title.isBlank()) return null
        val subtitle = extractRunsText(item.optJSONObject("subtitle"))
        val secondTitle = extractRunsText(item.optJSONObject("secondTitle"))
        val meta = listOf(subtitle, secondTitle).filter { it.isNotBlank() }.joinToString(" • ")
        val duration = extractDurationBadge(item).ifBlank {
            subtitle.split("•").map { it.trim() }.firstOrNull { durationRegex.matches(it) }.orEmpty()
        }
        val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))

        return PodcastEpisode(
            videoId = videoId,
            title = title,
            subtitle = meta,
            showName = fallbackShow.ifBlank { secondTitle },
            durationText = duration,
            thumbnailUrl = thumb,
        )
    }

    private fun findFirstVideoId(root: JSONObject): String? {
        var found: String? = null
        walkJson(root) { obj ->
            if (found != null) return@walkJson
            val vid = obj.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty()
            if (vid.isNotBlank()) found = vid
        }
        return found
    }

    private fun extractDurationBadge(obj: JSONObject): String {
        var badge = ""
        walkJson(obj) { node ->
            if (badge.isNotBlank()) return@walkJson
            node.optJSONObject("thumbnailOverlayTimeStatusRenderer")?.let { overlay ->
                val text = extractRunsText(overlay.optJSONObject("text"))
                if (text.isNotBlank()) badge = text
            }
            if (badge.isBlank()) {
                val label = node.optString("label")
                if (durationRegex.matches(label.trim())) badge = label.trim()
            }
        }
        return badge
    }

    private fun extractDurationFromSubtitleOrFixed(item: JSONObject, subtitle: String): String {
        val fixedCols = item.optJSONArray("fixedColumns")
        if (fixedCols != null) {
            for (i in 0 until fixedCols.length()) {
                val text = extractRunsText(
                    fixedCols.optJSONObject(i)
                        ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                        ?.optJSONObject("text"),
                )
                if (text.isNotBlank()) return text
            }
        }
        return subtitle.split("•").map { it.trim() }.firstOrNull { durationRegex.matches(it) }.orEmpty()
    }

    private fun extractFlexColumnText(cols: JSONArray, index: Int): String {
        val col = cols.optJSONObject(index)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
        return extractRunsText(col)
    }

    private fun extractRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun extractBestThumbnail(container: JSONObject?): String {
        if (container == null) return ""
        var bestUrl = ""
        var bestWidth = -1
        walkJson(container) { node ->
            val thumbs = node.optJSONArray("thumbnails") ?: return@walkJson
            for (i in 0 until thumbs.length()) {
                val t = thumbs.optJSONObject(i) ?: continue
                val rawUrl = t.optString("url")
                val url = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
                val w = t.optInt("width", 0)
                if (url.startsWith("https://") && w >= bestWidth) {
                    bestWidth = w
                    bestUrl = url
                }
            }
        }
        return bestUrl
    }

    private fun buildContextBody(): JSONObject {
        val country = Locale.getDefault().country.ifBlank { "IN" }
        return JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", CLIENT_NAME)
                            put("clientVersion", CLIENT_VERSION)
                            put("hl", "en")
                            put("gl", country)
                        },
                    )
                },
            )
        }
    }

    private fun postJson(urlString: String, body: JSONObject): JSONObject? {
        if (!urlString.startsWith("https://")) return null
        val conn = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Origin", "https://music.youtube.com")
            conn.setRequestProperty("Referer", "https://music.youtube.com/")
            conn.outputStream.use { os ->
                os.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_RESPONSE_BYTES) return null
                        out.write(buffer, 0, read)
                    }
                    JSONObject(out.toString(Charsets.UTF_8.name()))
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun walkJson(node: Any?, visit: (JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                visit(node)
                val keys = node.keys()
                while (keys.hasNext()) {
                    walkJson(node.opt(keys.next()), visit)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkJson(node.opt(i), visit)
                }
            }
        }
    }
}
