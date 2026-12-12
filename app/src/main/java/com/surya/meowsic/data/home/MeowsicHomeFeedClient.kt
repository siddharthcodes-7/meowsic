package com.surya.meowsic.data.home

import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class HomeShelfLayout {
    SONG_LIST,
    CAROUSEL_PLAYLIST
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
        val duration: String = ""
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
        val isAlbum: Boolean = false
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
    val items: List<HomeFeedItem>
)

data class HomeFeedPage(
    val heroTracks: List<HomeFeedItem.Track>,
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
    private val visitorLock = Any()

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

    private fun ensureVisitorData(): String? {
        cachedVisitorData?.takeIf { it.isNotBlank() }?.let { return it }
        return synchronized(visitorLock) {
            cachedVisitorData?.takeIf { it.isNotBlank() }?.let { return@synchronized it }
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

    private fun executeInnerTubePost(
        url: String,
        payload: JSONObject,
        visitorData: String?,
        includeAuth: Boolean = true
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

        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return null
                val json = JSONObject(raw)
                json.optJSONObject("responseContext")
                    ?.optString("visitorData")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { cachedVisitorData = it }
                json
            }
        }.getOrNull()
    }

    private fun postBrowse(
        browseId: String? = null,
        continuation: String? = null,
        params: String? = null
    ): JSONObject? {
        val visitorData = ensureVisitorData()
        val body = JSONObject().apply {
            put("context", buildContextJson(visitorData))
            if (!browseId.isNullOrBlank()) put("browseId", browseId)
            if (!continuation.isNullOrBlank()) put("continuation", continuation)
            if (!params.isNullOrBlank()) put("params", params)
        }
        return executeInnerTubePost(
            url = BROWSE_URL,
            payload = body,
            visitorData = visitorData,
            includeAuth = true
        )
    }

    suspend fun fetchHomeFeed(
        initialContinuationPages: Int = 5
    ): HomeFeedPage = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val allSections = mutableListOf<HomeFeedSection>()
        val seenKeys = mutableSetOf<String>()

        var currentJson = postBrowse(browseId = "FEmusic_home", params = null)
        var nextToken: String? = null
        var pageIndex = 0

        while (currentJson != null) {
            val sectionList = extractSectionList(currentJson)
            allSections.addAll(
                parseShelvesFromSectionList(
                    sectionList = sectionList,
                    startIndex = allSections.size,
                    seenKeys = seenKeys
                )
            )

            nextToken = extractNextContinuation(sectionList)
            if (nextToken == null || pageIndex >= initialContinuationPages) break
            pageIndex++
            currentJson = postBrowse(continuation = nextToken)
        }

        // Ensure "New releases" from FEmusic_explore appears when absent from FEmusic_home
        if (allSections.none { it.title.equals("New releases", ignoreCase = true) }) {
            fetchExploreNewReleasesSection(allSections.size)?.let { newRel ->
                val featuredIdx = allSections.indexOfFirst {
                    it.title.contains("Featured playlists for you", ignoreCase = true)
                }
                val insertIdx = when {
                    featuredIdx >= 0 -> featuredIdx + 1
                    else -> allSections.indexOfLast { it.layout == HomeShelfLayout.CAROUSEL_PLAYLIST }
                        .let { if (it >= 0) it + 1 else allSections.size }
                }
                allSections.add(insertIdx, newRel)
            }
        }

        // Ensure a "Popular artists" circular shelf is available via FEmusic_charts fallback
        if (allSections.none { it.items.any { item -> item is HomeFeedItem.Artist } }) {
            fetchPopularArtistsSection(allSections.size)?.let { artistsSection ->
                allSections.add(artistsSection)
            }
        }

        val firstSongShelf = allSections.firstOrNull { it.layout == HomeShelfLayout.SONG_LIST }
        val heroSourceTracks = firstSongShelf?.items
            ?.filterIsInstance<HomeFeedItem.Track>()
            ?.takeIf { it.isNotEmpty() }
            ?: allSections.asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<HomeFeedItem.Track>()
                .toList()

        val heroTracks = heroSourceTracks
            .take(10)
            .map { it.copy(thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(it.thumbnailUrl)) }

        HomeFeedPage(
            heroTracks = heroTracks,
            sections = allSections,
            continuation = nextToken
        )
    }

    /** Called automatically when the user scrolls near the bottom of HomeScreen to load more shelves. */
    suspend fun fetchHomeContinuation(
        continuation: String,
        startIndex: Int
    ): Pair<List<HomeFeedSection>, String?> = withContext(Dispatchers.IO) {
        val json = postBrowse(continuation = continuation) ?: return@withContext emptyList<HomeFeedSection>() to null
        val sectionList = extractSectionList(json)
        val newSections = parseShelvesFromSectionList(sectionList = sectionList, startIndex = startIndex)
        newSections to extractNextContinuation(sectionList)
    }

    /** Fetches the official "New releases" album carousel from FEmusic_explore. */
    private fun fetchExploreNewReleasesSection(index: Int): HomeFeedSection? {
        val json = postBrowse(browseId = "FEmusic_explore") ?: return null
        val contents = extractSectionList(json)?.optJSONArray("contents") ?: return null
        for (i in 0 until contents.length()) {
            val shelf = contents.optJSONObject(i)?.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val headerRenderer = shelf.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
            val moreBrowseId = headerRenderer?.optJSONObject("moreContentButton")
                ?.optJSONObject("buttonRenderer")
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
            val title = extractRunsText(headerRenderer?.optJSONObject("title"))
            if (moreBrowseId == "FEmusic_new_releases_albums" || title.equals("New releases", ignoreCase = true)) {
                val parsed = parseCarouselShelf(shelf, index) ?: continue
                return parsed.copy(
                    key = "explore_new_releases",
                    title = "New releases",
                    items = parsed.items.map { item ->
                        if (item is HomeFeedItem.Collection) item.copy(isAlbum = true) else item
                    }
                )
            }
        }
        return null
    }

    /** Fetches top artists from FEmusic_charts when FEmusic_home does not include an artist shelf. */
    private fun fetchPopularArtistsSection(index: Int): HomeFeedSection? {
        val json = postBrowse(browseId = "FEmusic_charts") ?: return null
        val contents = extractSectionList(json)?.optJSONArray("contents") ?: return null
        for (i in 0 until contents.length()) {
            val shelf = contents.optJSONObject(i)?.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val headerRenderer = shelf.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
            val title = extractRunsText(headerRenderer?.optJSONObject("title")).trim()
            if (!title.contains("artist", ignoreCase = true)) continue

            val shelfItems = shelf.optJSONArray("contents") ?: continue
            val artists = mutableListOf<HomeFeedItem.Artist>()
            for (j in 0 until shelfItems.length()) {
                val entry = shelfItems.optJSONObject(j) ?: continue
                entry.optJSONObject("musicTwoRowItemRenderer")?.let { twoRow ->
                    (parseTwoRowItem(twoRow) as? HomeFeedItem.Artist)?.let(artists::add)
                }
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { resp ->
                    parseResponsiveArtist(resp)?.let(artists::add)
                }
            }
            if (artists.isNotEmpty()) {
                return HomeFeedSection(
                    key = "charts_popular_artists_$index",
                    title = "Popular artists",
                    layout = HomeShelfLayout.CAROUSEL_PLAYLIST,
                    items = artists.distinctBy { it.id }
                )
            }
        }
        return null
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

    private fun parseShelvesFromSectionList(
        sectionList: JSONObject?,
        startIndex: Int,
        seenKeys: MutableSet<String>? = null
    ): List<HomeFeedSection> {
        val contents = sectionList?.optJSONArray("contents") ?: return emptyList()
        val sections = mutableListOf<HomeFeedSection>()
        for (i in 0 until contents.length()) {
            val shelf = contents.optJSONObject(i)
                ?.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val parsed = parseCarouselShelf(shelf, startIndex + sections.size) ?: continue
            val dedupeKey = "${parsed.title.lowercase()}_${parsed.items.firstOrNull()?.id}"
            if (seenKeys == null || seenKeys.add(dedupeKey)) {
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
    ): List<Song> = withContext(Dispatchers.IO) {
        val cleanId = browseId.trim()
        if (cleanId.isBlank()) return@withContext emptyList()

        val normalizedId = normalizeCollectionBrowseId(cleanId)
        val json = postBrowse(browseId = normalizedId) ?: return@withContext emptyList()
        val headerArtist = extractCollectionHeaderArtist(json)
        val songs = mutableListOf<Song>()
        val seenIds = mutableSetOf<String>()

        fun collectFromNode(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val item = node.optJSONObject("musicResponsiveListItemRenderer")
                    if (item != null) {
                        val track = parseResponsiveTrack(item, fallbackCoverUrl, headerArtist)
                        if (track != null && seenIds.add(track.id)) {
                            songs.add(track.toSong())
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
            ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer") ?: return null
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
                parseResponsiveTrack(r)?.let { items.add(it) }
            }
            entry.optJSONObject("musicTwoRowItemRenderer")?.let { r ->
                parseTwoRowItem(r)?.let { items.add(it) }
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
        fallbackArtist: String = ""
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

        val subtitlePrimary = fullSubtitle.split("•").firstOrNull()?.trim().orEmpty()

        val artist = when {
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
            duration = durationText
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

        val validBrowseId = navBrowseId.takeIf { it.isNotBlank() && !it.startsWith("UC") }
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
                    isAlbum = collectionBrowseId.startsWith("MPREb_") ||
                        subtitle.contains("Album", ignoreCase = true) ||
                        subtitle.contains("Single", ignoreCase = true) ||
                        subtitle.contains("EP", ignoreCase = true)
                )
            }
            videoId.isNotBlank() -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(videoId, title, subtitle)) return null
                val cleanArtist = subtitle.split("•").firstOrNull()?.trim().orEmpty().ifBlank { "Song" }
                HomeFeedItem.Track(
                    id = videoId,
                    title = title,
                    subtitle = cleanArtist,
                    thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                    isExplicit = isExplicit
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
