package com.surya.meowsic.data.home

import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.domain.Song
import com.surya.meowsic.data.stream.YouTubeMusicChartsClient
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import java.io.IOException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class HomeShelfLayout {
    SONG_LIST,
    CAROUSEL_PLAYLIST, TYPED, MIX, RADIO, ARTISTS, SEED, EDITORIAL, RECENTS
}

sealed class HomeFeedItem {
    abstract val id: String
    abstract val title: String
    abstract val subtitle: String
    abstract val thumbnailUrl: String

    data class Track(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val thumbnailUrl: String,
        val isExplicit: Boolean = false,
        val durationMs: Long = 0L,
        val duration: String = "",
        val artistId: String = "",
        val albumId: String = "",
        val albumName: String = ""
    ) : HomeFeedItem() {
        fun toSong(): Song = Song(
            id = id,
            title = title,
            artist = subtitle,
            thumbnailUrl = thumbnailUrl,
            duration = duration
        )
    }

    data class Collection(
        override val id: String, // Exact YouTube Music browseId (VL..., PL..., RDCLAK..., OLAK5uy_..., MPREb_...)
        override val title: String,
        override val subtitle: String,
        override val thumbnailUrl: String,
        val isAlbum: Boolean = false,
        val queue: List<Track> = emptyList(),
        val portraits: List<String> = emptyList(),
        val source: String = "",
        val year: Int? = null
    ) : HomeFeedItem()

    data class Artist(
        override val id: String, // Exact YouTube Music channel browseId (UC...)
        override val title: String,
        override val subtitle: String,
        override val thumbnailUrl: String
    ) : HomeFeedItem()
}

data class HomeFeedSection(
    val key: String,
    val title: String,
    val strapline: String? = null,
    val headerThumbnailUrl: String? = null,
    val browseMoreId: String? = null,
    val layout: HomeShelfLayout,
    val items: List<HomeFeedItem>,
    val seed: String = ""
)

data class HomeFeedPage(
    val sections: List<HomeFeedSection>,
    val continuation: String? = null
)

/**
 * Direct YouTube Music FEmusic_home, FEmusic_explore & collection tracklist client for Meowsic.
 */
object MeowsicHomeFeedClient {
    private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val VISITOR_ID_URL = "https://music.youtube.com/youtubei/v1/visitor_id?prettyPrint=false"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_ID = "67"
    private const val CLIENT_VERSION = "1.20260213.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    @Volatile
    private var cachedVisitorData: String? = null
    private val visitorLock = Mutex()

    private val PLAY_COUNT_OR_DURATION_REGEX = Regex("^(\\d+[:.]\\d+|\\d+[\\d.,]*[KMB]?\\s+plays?)$", RegexOption.IGNORE_CASE)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun buildContextJson(visitorData: String? = cachedVisitorData): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", CLIENT_NAME)
            put("clientVersion", CLIENT_VERSION)
            put("hl", "en")
            put("gl", "IN")
            if (!visitorData.isNullOrBlank()) {
                put("visitorData", visitorData)
            }
        })
    }

    private suspend fun ensureVisitorData(): String? {
        cachedVisitorData?.takeIf { it.isNotBlank() }?.let { return it }
        return visitorLock.withLock {
            cachedVisitorData?.takeIf { it.isNotBlank() }?.let { return@withLock it }
            val payload = JSONObject().apply {
                put("context", buildContextJson(visitorData = null))
            }
            val json = executeInnerTubePost(
                url = VISITOR_ID_URL,
                payload = payload,
                visitorData = null,
                includeAuth = false
            )
            if (cachedVisitorData.isNullOrBlank() && json != null) {
                json.optString("visitorData")
                    .trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { cachedVisitorData = it }
            }
            cachedVisitorData
        }
    }

    private suspend fun executeInnerTubePost(
        url: String,
        payload: JSONObject,
        visitorData: String?,
        includeAuth: Boolean = true,
        feedRequest: Boolean = true
    ): JSONObject? {
        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", USER_AGENT)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", CLIENT_ID)
            .header("X-YouTube-Client-Version", CLIENT_VERSION)

        if (!visitorData.isNullOrBlank()) {
            reqBuilder.header("X-Goog-Visitor-Id", visitorData)
        }

        if (includeAuth) {
            YouTubeAccountManager.getAuthHeaders().forEach { (k, v) ->
                val safe = v.replace("\r", "").replace("\n", "").trim()
                if (safe.isNotEmpty()) reqBuilder.header(k, safe)
            }
        }

        val call = client.newCall(reqBuilder.build())
        if (feedRequest) call.timeout().timeout(if (url == VISITOR_ID_URL) 2 else 8, TimeUnit.SECONDS)
        val raw = suspendCancellableCoroutine<String?> { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = continuation.resume(null)
                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(runCatching {
                        response.use { if (it.isSuccessful) it.body?.string() else null }
                    }.getOrNull())
                }
            })
        } ?: return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        json.optJSONObject("responseContext")?.optString("visitorData")?.trim()
            ?.takeIf { it.isNotBlank() }?.let { cachedVisitorData = it }
        return json
    }

    private suspend fun postBrowse(
        browseId: String? = null,
        continuation: String? = null,
        feedRequest: Boolean = true
    ): JSONObject? {
        val visitorData = ensureVisitorData()
        val body = JSONObject().apply {
            put("context", buildContextJson(visitorData))
            if (!browseId.isNullOrBlank()) put("browseId", browseId)
            if (!continuation.isNullOrBlank()) put("continuation", continuation)
        }
        return executeInnerTubePost(
            url = BROWSE_URL,
            payload = body,
            visitorData = visitorData,
            includeAuth = true, feedRequest = feedRequest
        )
    }

    suspend fun fetchHomeFeed(): HomeFeedPage = withContext(Dispatchers.IO) {
        val data = postBrowse(browseId = "FEmusic_home")?.let(::extractSectionList)
        val shelves = parseShelvesFromSectionList(data, 0)
        HomeFeedPage(shelves, extractNextContinuation(data))
    }

    suspend fun browseShelves(id: String): List<HomeFeedSection> = withContext(Dispatchers.IO) {
        val json = postBrowse(browseId = id) ?: return@withContext emptyList()
        val rows = parseShelvesFromSectionList(extractSectionList(json), 0).map { it.copy(key = "$id:${it.key}") }
        if (!id.startsWith("UC")) return@withContext rows
        val header = json.optJSONObject("header")
        val renderer = header?.optJSONObject("musicImmersiveHeaderRenderer")
            ?: header?.optJSONObject("musicVisualHeaderRenderer") ?: return@withContext rows
        val name = extractRunsText(renderer.optJSONObject("title"))
        val art = extractBestThumbnail(renderer.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer"))
        if (name.isBlank() || art.isNullOrBlank()) return@withContext rows
        rows + HomeFeedSection("portrait:$id", name, layout = HomeShelfLayout.ARTISTS,
            items = listOf(HomeFeedItem.Artist(id, name, "Artist", art)))
    }

    suspend fun radio(song: Song): List<HomeFeedItem.Track> = withContext(Dispatchers.IO) {
        val json = executeInnerTubePost(BROWSE_URL.replace("/browse?", "/next?"),
            YouTubeMusicChartsClient.radioBody(song.id), cachedVisitorData) ?: return@withContext emptyList()
        YouTubeMusicChartsClient.radioItems(json).mapNotNull { row ->
            if (!playableMusic(row)) return@mapNotNull null
            val t = YouTubeMusicChartsClient.parsePlaylistPanelVideo(row) ?: return@mapNotNull null
            val credits = row.optJSONObject("longBylineText")
            val artist = credit(credits, "UC")
            val album = credit(credits, "MPRE")
            HomeFeedItem.Track(t.id, t.title, t.artist, t.thumbnailUrl,
                isExplicit = row.optJSONArray("badges")?.toString()?.contains("EXPLICIT") == true,
                duration = t.duration, artistId = artist.first, albumId = album.first, albumName = album.second)
        }.distinctBy { it.id }
    }

    suspend fun fetchHomeContinuation(
        continuation: String,
        startIndex: Int
    ): Pair<List<HomeFeedSection>, String?> = withContext(Dispatchers.IO) {
        val json = postBrowse(continuation = continuation) ?: return@withContext emptyList<HomeFeedSection>() to null
        val sectionList = extractSectionList(json)
        val newSections = parseShelvesFromSectionList(sectionList = sectionList, startIndex = startIndex)
        newSections to extractNextContinuation(sectionList)
    }

    internal fun playableMusic(row: JSONObject): Boolean {
        if (!row.optBoolean("isPlayable", true) || row.optString("musicItemRendererDisplayPolicy").contains("GREY_OUT")) return false
        val type = row.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
            ?.optJSONObject("browseEndpointContextSupportedConfigs")?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType").orEmpty()
        if (type.contains("PODCAST") || type.contains("EPISODE")) return false
        val data = row.toString()
        return !data.contains("MUSIC_VIDEO_TYPE_PODCAST") && !data.contains("MUSIC_PAGE_TYPE_PODCAST") &&
            !data.contains("MUSIC_PAGE_TYPE_EPISODE") && !data.contains("MUSIC_VIDEO_TYPE_EPISODE") &&
            !row.optString("playabilityStatus").contains("UNPLAYABLE")
    }

    private fun credit(text: JSONObject?, prefix: String): Pair<String, String> {
        val runs = text?.optJSONArray("runs") ?: return "" to ""
        for (i in 0 until runs.length()) {
            val run = runs.optJSONObject(i) ?: continue
            val id = run.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                ?.optString("browseId").orEmpty()
            if (id.startsWith(prefix)) return id to run.optString("text").trim()
        }
        return "" to ""
    }

    private fun parseResponsiveArtist(renderer: JSONObject): HomeFeedItem.Artist? {
        val flexCols = renderer.optJSONArray("flexColumns") ?: return null
        val name = extractRunsText(
            flexCols.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).trim()
        if (name.isBlank()) return null

        val browseId = renderer.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            ?.takeIf { it.startsWith("UC") }
            ?: flexCols.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.startsWith("UC") }
            ?: return null

        val subtitle = extractRunsText(
            flexCols.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).trim().ifBlank { "Artist" }

        if (!MeowsicFeedQualityFilter.isGenuineItem(browseId, name, subtitle, browseId)) return null

        val rawThumb = extractBestThumbnail(
            renderer.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
        ).orEmpty()
        val thumb = if (rawThumb.isNotBlank()) upgradeThumbnail(rawThumb, 544) else ""
        if (thumb.isBlank()) return null

        return HomeFeedItem.Artist(
            id = browseId,
            title = name,
            subtitle = subtitle,
            thumbnailUrl = thumb
        )
    }

    private fun extractNextContinuation(sectionList: JSONObject?): String? {
        val conts = sectionList?.optJSONArray("continuations") ?: return null
        for (i in 0 until conts.length()) {
            val token = conts.optJSONObject(i)
                ?.optJSONObject("nextContinuationData")
                ?.optString("continuation")
                ?.takeIf { it.isNotBlank() }
            if (token != null) return token
        }
        return null
    }

    internal fun parseShelvesFromSectionList(
        sectionList: JSONObject?,
        startIndex: Int
    ): List<HomeFeedSection> {
        val contents = sectionList?.optJSONArray("contents") ?: return emptyList()
        val sections = mutableListOf<HomeFeedSection>()
        val seenKeys = mutableSetOf<String>()
        for (i in 0 until contents.length()) {
            val entry = contents.optJSONObject(i) ?: continue
            val shelf = entry.optJSONObject("musicCarouselShelfRenderer") ?: entry.optJSONObject("musicShelfRenderer") ?: continue
            val parsed = parseCarouselShelf(shelf, startIndex + sections.size) ?: continue
            val dedupeKey = "${parsed.title.lowercase()}_${parsed.items.firstOrNull()?.id}"
            if (seenKeys.add(dedupeKey)) {
                sections.add(parsed)
            }
        }
        return sections
    }

    /**
     * Loads the exact tracklist for any tapped playlist or album card using its exact browseId.
     * Never falls back to a generic text search so songs and order match YouTube Music 1:1.
     */
    suspend fun fetchCollectionTracks(
        browseId: String,
        fallbackCoverUrl: String = ""
    ): List<Song> = collectionItems(browseId, fallbackCoverUrl, feedRequest = false).map { it.toSong() }

    internal suspend fun collectionItems(
        browseId: String, fallbackCoverUrl: String, feedRequest: Boolean = true
    ): List<HomeFeedItem.Track> = withContext(Dispatchers.IO) {
        val cleanId = browseId.trim()
        if (cleanId.isBlank()) return@withContext emptyList()

        val normalizedId = if (feedRequest && cleanId.startsWith("UC")) cleanId else normalizeCollectionBrowseId(cleanId)
        val json = postBrowse(browseId = normalizedId, feedRequest = feedRequest) ?: return@withContext emptyList()
        val headerArtist = extractCollectionHeaderArtist(json)
        val songs = mutableListOf<HomeFeedItem.Track>()
        val seenIds = mutableSetOf<String>()

        fun collectFromNode(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val item = node.optJSONObject("musicResponsiveListItemRenderer")
                    if (item != null && (!feedRequest || playableMusic(item))) {
                        val track = parseResponsiveTrack(item, fallbackCoverUrl, headerArtist, feedRequest)
                        if (track != null && seenIds.add(track.id)) {
                            songs.add(track)
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "musicResponsiveListItemRenderer") {
                            collectFromNode(node.opt(key))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        collectFromNode(node.opt(i))
                    }
                }
            }
        }
        collectFromNode(json)
        songs
    }

    private fun extractCollectionHeaderArtist(root: JSONObject): String {
        val header = root.optJSONObject("contents")
            ?.optJSONObject("twoColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveHeaderRenderer")
            ?: root.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer")
            ?: return ""

        val strapline = extractRunsText(header.optJSONObject("straplineTextOne")).trim()
        if (strapline.isNotBlank()) return strapline

        return extractRunsText(header.optJSONObject("subtitle"))
            .split("•")
            .map { it.trim() }
            .firstOrNull {
                it.isNotBlank() &&
                    !it.equals("Album", ignoreCase = true) &&
                    !it.equals("Single", ignoreCase = true) &&
                    !it.equals("EP", ignoreCase = true) &&
                    !it.equals("Playlist", ignoreCase = true) &&
                    it.toIntOrNull() == null
            }
            .orEmpty()
    }

    private fun extractSectionList(root: JSONObject): JSONObject? {
        return root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?: root.optJSONObject("continuationContents")
                ?.optJSONObject("sectionListContinuation")
    }

    private fun parseCarouselShelf(shelf: JSONObject, index: Int): HomeFeedSection? {
        val header = shelf.optJSONObject("header")
            ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer") ?: shelf
        val title = extractRunsText(header.optJSONObject("title")).trim()
        if (title.isBlank()) return null

        val lower = title.lowercase()
        if (!MeowsicFeedQualityFilter.isAllowedShelf(title) ||
            lower == "moods & genres" ||
            lower == "moods and genres"
        ) return null

        val strapline = extractRunsText(header.optJSONObject("strapline")).trim().takeIf { it.isNotBlank() }
        val browseMoreId = header.optJSONObject("moreContentButton")
            ?.optJSONObject("buttonRenderer")
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            ?.takeIf { it.isNotBlank() }

        val rawHeaderThumb = extractBestThumbnail(
            header.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
        )

        val contents = shelf.optJSONArray("contents") ?: return null
        val items = mutableListOf<HomeFeedItem>()

        for (i in 0 until contents.length()) {
            val entry = contents.optJSONObject(i) ?: continue
            entry.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                if (playableMusic(r)) (parseResponsiveArtist(r) ?: parseResponsiveTrack(r))?.let { items.add(it) }
            }
            entry.optJSONObject("musicTwoRowItemRenderer")?.let { r ->
                if (playableMusic(r)) parseTwoRowItem(r)?.let { items.add(it) }
            }
        }
        if (items.isEmpty()) return null

        val trackCount = items.count { it is HomeFeedItem.Track }
        val layout = if (trackCount * 100 / items.size >= 60) {
            HomeShelfLayout.SONG_LIST
        } else {
            HomeShelfLayout.CAROUSEL_PLAYLIST
        }

        val effectiveHeaderThumb = when {
            !rawHeaderThumb.isNullOrBlank() -> upgradeThumbnail(rawHeaderThumb, 256)
            !strapline.isNullOrBlank() -> items.firstOrNull()?.thumbnailUrl
            else -> null
        }

        return HomeFeedSection(
            key = "shelf_${index}_${title.hashCode()}",
            title = title,
            strapline = strapline,
            headerThumbnailUrl = effectiveHeaderThumb,
            browseMoreId = browseMoreId,
            layout = layout,
            items = items
        )
    }

    private fun parseResponsiveTrack(
        renderer: JSONObject,
        fallbackThumb: String = "",
        fallbackArtist: String = "",
        feedRequest: Boolean = true
    ): HomeFeedItem.Track? {
        val flexCols = renderer.optJSONArray("flexColumns") ?: return null

        val videoId = renderer.optJSONObject("playlistItemData")?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: renderer.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.isNotBlank() }
            ?: flexCols.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.isNotBlank() }
            ?: return null

        val title = extractRunsText(
            flexCols.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).trim()
        if (title.isBlank()) return null

        val fullSubtitle = extractRunsText(
            flexCols.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).trim()

        if (!MeowsicFeedQualityFilter.isGenuineItem(videoId, title, fullSubtitle)) return null

        fun column(index: Int) = flexCols.optJSONObject(index)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
        val credited = credit(column(1), "UC")
        val album = credit(column(1), "MPRE").takeIf { it.first.isNotEmpty() } ?: credit(column(2), "MPRE")
        val subtitlePrimary = fullSubtitle.split("•").firstOrNull()?.trim().orEmpty()

        val artist = when {
            feedRequest && credited.second.isNotBlank() -> credited.second
            subtitlePrimary.isNotBlank() && !PLAY_COUNT_OR_DURATION_REGEX.matches(subtitlePrimary) -> subtitlePrimary
            fallbackArtist.isNotBlank() -> fallbackArtist
            else -> "Unknown Artist"
        }

        val rawThumb = extractBestThumbnail(
            renderer.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
        )
        val thumb = when {
            !rawThumb.isNullOrBlank() -> upgradeThumbnail(rawThumb, 544)
            fallbackThumb.isNotBlank() -> MeowsicFeedQualityFilter.crispSquareThumbnailUrl(fallbackThumb)
            else -> "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        }

        val isExplicit = renderer.optJSONArray("badges")?.toString()?.contains("EXPLICIT") == true

        val durationText = extractRunsText(
            renderer.optJSONArray("fixedColumns")
                ?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                ?.optJSONObject("text")
        ).trim()

        return HomeFeedItem.Track(
            id = videoId,
            title = title,
            subtitle = artist,
            thumbnailUrl = thumb,
            isExplicit = isExplicit,
            durationMs = parseDurationMs(durationText),
            duration = durationText, artistId = credited.first, albumId = album.first, albumName = album.second
        )
    }

    private fun parseTwoRowItem(renderer: JSONObject): HomeFeedItem? {
        val title = extractRunsText(renderer.optJSONObject("title")).trim()
        if (title.isBlank()) return null

        val subtitle = extractRunsText(renderer.optJSONObject("subtitle")).trim()
        val rawThumb = extractBestThumbnail(
            renderer.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")
        ).orEmpty()
        val thumb = if (rawThumb.isNotBlank()) upgradeThumbnail(rawThumb, 544) else ""

        val nav = renderer.optJSONObject("navigationEndpoint")
        val navBrowseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
        val videoId = nav?.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty()
        val watchPlaylistId = nav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId").orEmpty()
            .ifBlank { nav?.optJSONObject("watchEndpoint")?.optString("playlistId").orEmpty() }
        val overlayPlaylistId = renderer.optJSONObject("thumbnailOverlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.let { ep ->
                ep.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId").orEmpty()
                    .ifBlank { ep.optJSONObject("watchEndpoint")?.optString("playlistId").orEmpty() }
            }
            .orEmpty()

        val validBrowseId = navBrowseId.takeIf { it.startsWith("VL") || it.startsWith("MPRE") ||
            it.startsWith("PL") || it.startsWith("OLAK") || it.startsWith("RD") }
        val fallbackPlaylistId = watchPlaylistId.ifBlank { overlayPlaylistId }
        val rawCollectionId = when {
            validBrowseId != null && videoId.isBlank() -> validBrowseId
            videoId.isBlank() && fallbackPlaylistId.isNotBlank() -> fallbackPlaylistId
            else -> ""
        }
        val collectionBrowseId = if (rawCollectionId.isNotBlank()) {
            normalizeCollectionBrowseId(rawCollectionId)
        } else {
            ""
        }

        val isExplicit = renderer.optJSONArray("subtitleBadges")?.toString()?.contains("EXPLICIT") == true

        return when {
            navBrowseId.startsWith("UC") && videoId.isBlank() -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(navBrowseId, title, subtitle, navBrowseId)) return null
                HomeFeedItem.Artist(
                    id = navBrowseId,
                    title = title,
                    subtitle = subtitle.ifBlank { "Artist" },
                    thumbnailUrl = thumb
                )
            }
            collectionBrowseId.isNotBlank() -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(collectionBrowseId, title, subtitle, collectionBrowseId)) return null
                HomeFeedItem.Collection(
                    id = collectionBrowseId,
                    title = title,
                    subtitle = subtitle.ifBlank { "Playlist" },
                    thumbnailUrl = thumb,
                    year = subtitle.split('•').mapNotNull { it.trim().toIntOrNull() }.firstOrNull { it in 1900..2100 },
                    isAlbum = collectionBrowseId.startsWith("MPREb_") ||
                        subtitle.substringBefore("•").trim().lowercase() in setOf("album", "single", "ep")
                )
            }
            videoId.isNotBlank() -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(videoId, title, subtitle)) return null
                val cleanArtist = credit(renderer.optJSONObject("subtitle"), "UC").second.ifBlank {
                    subtitle.split("•").map { it.trim() }.firstOrNull { it.isNotBlank() &&
                        it.lowercase() !in setOf("song", "video", "single") } ?: "Unknown Artist"
                }
                HomeFeedItem.Track(
                    id = videoId,
                    title = title,
                    subtitle = cleanArtist,
                    thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                    isExplicit = isExplicit,
                    artistId = credit(renderer.optJSONObject("subtitle"), "UC").first,
                    albumId = credit(renderer.optJSONObject("subtitle"), "MPRE").first,
                    albumName = credit(renderer.optJSONObject("subtitle"), "MPRE").second
                )
            }
            else -> null
        }
    }

    private fun normalizeCollectionBrowseId(rawId: String): String {
        val clean = rawId.trim()
        return when {
            clean.isBlank() -> ""
            clean.startsWith("VL") || clean.startsWith("MPREb_") || clean.startsWith("FE") -> clean
            else -> "VL$clean"
        }
    }

    private fun extractRunsText(obj: JSONObject?): String {
        val runs = obj?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun extractBestThumbnail(musicThumbRenderer: JSONObject?): String? {
        val arr = musicThumbRenderer?.optJSONObject("thumbnail")?.optJSONArray("thumbnails") ?: return null
        if (arr.length() == 0) return null
        return arr.optJSONObject(arr.length() - 1)?.optString("url")?.takeIf { it.isNotBlank() }
    }

    private fun upgradeThumbnail(url: String, sizePx: Int): String {
        if (!url.contains("googleusercontent.com") && !url.contains("ggpht.com")) return url
        if (url.contains("?") && !url.contains("=")) return url
        val upgraded = "${url.substringBefore("=")}=w$sizePx-h$sizePx-l90-rj"
        return if (sizePx == 544) MeowsicFeedQualityFilter.crispSquareThumbnailUrl(upgraded) else upgraded
    }

    private fun parseDurationMs(text: String): Long {
        val parts = text.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }
}
