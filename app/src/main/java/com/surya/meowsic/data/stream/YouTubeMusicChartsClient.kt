package com.surya.meowsic.data.stream

import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.home.LanguageChartItem
import com.surya.meowsic.presentation.search.SearchViewModel
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale
import java.util.concurrent.TimeUnit

data class HomeShelfCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val isPlaylist: Boolean,
    val browseOrPlaylistId: String = "",
    val videoId: String = "",
    val duration: String = ""
)

data class HomeShelf(
    val title: String,
    val strapline: String? = null,
    val isQuickPicksStyle: Boolean = false,
    val items: List<HomeShelfCard>
)

object YouTubeMusicChartsClient {

    private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val NEXT_URL = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20260213.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun countryNameToCode(country: String): String {
        return when (country) {
            "India" -> "IN"
            "United States" -> "US"
            "United Kingdom" -> "GB"
            "Canada" -> "CA"
            "Japan" -> "JP"
            "South Korea" -> "KR"
            else -> "IN" // Default to IN for Languages shelf (Tamil, International, Hindi, Telugu, etc.)
        }
    }

    // YouTube Music Home Mood params for Meowsic home feed navigation
    val HOME_MOOD_PARAMS: Map<String, String> = mapOf(
        "Relax" to "ggM8SgQIBxADSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Sleep" to "ggM8SgQIBxABSgQIBRADSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Energize" to "ggM8SgQIBxABSgQIBRABSgQICRADSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Sad" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChADSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Romance" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRADSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Feel good" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBADSgQIBBABSgQIDhABSgQIAxABSgQIBhAB",
        "Workout" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBADSgQIDhABSgQIAxABSgQIBhAB",
        "Party" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhADSgQIAxABSgQIBhAB",
        "Commute" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxADSgQIBhAB",
        "Focus" to "ggM8SgQIBxABSgQIBRABSgQICRABSgQIChABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIAxABSgQIBhAD"
    )

    /**
     * Fetches YouTube Music's real dynamic Home Feed (FEmusic_home).
     * Returns rotating shelves like Quick picks, Easy Evenings, Romance Right Now,
     * Trending community playlists, Song mixes, etc. Automatically excludes Music video shelves.
     */
    fun fetchDynamicHomeFeed(
        moodName: String? = null,
        countryCode: String = "IN"
    ): List<HomeShelf> {
        return runCatching {
            val moodParams = moodName?.let { HOME_MOOD_PARAMS[it] }
            val bodyJson = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", CLIENT_NAME)
                                put("clientVersion", CLIENT_VERSION)
                                put("gl", countryCode)
                                put("hl", "en")
                            }
                        )
                    }
                )
                put("browseId", "FEmusic_home")
                if (!moodParams.isNullOrBlank()) {
                    put("params", moodParams)
                }
            }

            val responseText = postBrowse(bodyJson) ?: return emptyList()
            val root = JSONObject(responseText)
            val sections = root
                .optJSONObject("contents")
                ?.optJSONObject("singleColumnBrowseResultsRenderer")
                ?.optJSONArray("tabs")
                ?.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?: return emptyList()

            val shelves = mutableListOf<HomeShelf>()
            for (i in 0 until sections.length()) {
                val shelf = sections.optJSONObject(i)?.optJSONObject("musicCarouselShelfRenderer")
                    ?: continue

                val header = shelf
                    .optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                val title = extractRunsText(header?.optJSONObject("title"))
                val strapline = extractRunsText(header?.optJSONObject("strapline"))
                    .takeIf { it.isNotBlank() }

                if (title.isBlank()) continue
                // Strictly exclude Music video shelves as requested by the user
                if (title.contains("Music video", ignoreCase = true) ||
                    title.contains("Recommended music videos", ignoreCase = true)
                ) {
                    continue
                }

                val contents = shelf.optJSONArray("contents") ?: continue
                val cards = mutableListOf<HomeShelfCard>()
                var responsiveCount = 0

                for (j in 0 until contents.length()) {
                    val entry = contents.optJSONObject(j) ?: continue
                    val responsive = entry.optJSONObject("musicResponsiveListItemRenderer")
                    if (responsive != null) {
                        responsiveCount++
                        val song = parseResponsiveSongItem(responsive)
                        if (song != null) {
                            cards.add(
                                HomeShelfCard(
                                    id = song.id,
                                    title = song.title,
                                    subtitle = song.artist,
                                    thumbnailUrl = song.thumbnailUrl,
                                    isPlaylist = false,
                                    videoId = song.id,
                                    duration = song.duration
                                )
                            )
                        }
                        continue
                    }

                    val twoRow = entry.optJSONObject("musicTwoRowItemRenderer") ?: continue
                    parseTwoRowHomeCard(twoRow)?.let { cards.add(it) }
                }

                if (cards.isNotEmpty()) {
                    val isQuickPicks = title.equals("Quick picks", ignoreCase = true) ||
                        responsiveCount > cards.size / 2
                    shelves.add(
                        HomeShelf(
                            title = title,
                            strapline = strapline,
                            isQuickPicksStyle = isQuickPicks,
                            items = cards.distinctBy { it.id }
                        )
                    )
                }
            }
            shelves
        }.getOrDefault(emptyList())
    }

    private fun parseTwoRowHomeCard(twoRow: JSONObject): HomeShelfCard? {
        val title = extractRunsText(twoRow.optJSONObject("title"))
        if (title.isBlank()) return null
        val subtitle = extractRunsText(twoRow.optJSONObject("subtitle"))

        val navEndpoint = twoRow.optJSONObject("navigationEndpoint")
        val videoId = navEndpoint
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId", "")
            .orEmpty()
        val watchPlaylistId = navEndpoint
            ?.optJSONObject("watchEndpoint")
            ?.optString("playlistId", "")
            .orEmpty()
        val browseId = navEndpoint
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId", "")
            .orEmpty()
        val overlayPlaylistId = twoRow
            .optJSONObject("thumbnailOverlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchPlaylistEndpoint")
            ?.optString("playlistId", "")
            .orEmpty()

        val thumbs = twoRow
            .optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = pickLargestThumbnailUrl(thumbs)

        // Case 1: Official Playlist or Album (browseId starts with VL, PL, RDCLAK, OLAK, MPREb_)
        if (videoId.isBlank() && (browseId.isNotBlank() || overlayPlaylistId.isNotBlank())) {
            val targetId = when {
                browseId.startsWith("MPREb_") -> browseId
                browseId.startsWith("VL") -> browseId
                overlayPlaylistId.isNotBlank() -> overlayPlaylistId
                browseId.isNotBlank() -> browseId
                else -> ""
            }
            if (targetId.isBlank() || targetId.startsWith("UC")) return null
            return HomeShelfCard(
                id = "pl_$targetId",
                title = title,
                subtitle = subtitle.ifBlank { "Playlist" },
                thumbnailUrl = rawThumb,
                isPlaylist = true,
                browseOrPlaylistId = targetId
            )
        }

        // Case 2: Direct Song / Mix track (has videoId)
        if (videoId.isNotBlank()) {
            val highResThumb = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
            return HomeShelfCard(
                id = videoId,
                title = title,
                subtitle = subtitle.ifBlank { "Song" },
                thumbnailUrl = highResThumb,
                isPlaylist = false,
                browseOrPlaylistId = watchPlaylistId,
                videoId = videoId
            )
        }

        return null
    }

    /**
     * Fetches all songs from either a YouTube Music Playlist (VL... / PL... / RDCLAK...)
     * or an Album (MPREb_...).
     */
    fun fetchPlaylistOrAlbumSongs(browseOrPlaylistId: String): List<Song> {
        val raw = browseOrPlaylistId.trim()
        if (raw.isBlank()) return emptyList()

        val browseId = when {
            raw.startsWith("MPREb_") -> raw
            raw.startsWith("VL") -> raw
            else -> "VL$raw"
        }

        val fromInnerTube = runCatching {
            val bodyJson = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", CLIENT_NAME)
                                put("clientVersion", CLIENT_VERSION)
                                put("gl", "IN")
                                put("hl", "en")
                            }
                        )
                    }
                )
                put("browseId", browseId)
            }
            val responseText = postBrowse(bodyJson) ?: return@runCatching emptyList<Song>()
            val root = JSONObject(responseText)
            val songs = mutableListOf<Song>()
            collectPlaylistSongsRecursive(root, songs)
            songs.distinctBy { it.id }
        }.getOrDefault(emptyList())

        if (fromInnerTube.isNotEmpty()) return fromInnerTube

        val cleanPlaylistId = raw.removePrefix("VL")
        return if (!cleanPlaylistId.startsWith("MPREb_")) {
            runCatching { fetchPlaylistViaNewPipe(cleanPlaylistId) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    /**
     * Calls YouTube Music's official FEmusic_charts endpoint
     * and extracts the "Languages" carousel playlists with their official poster thumbnails and playlistIds.
     */
    fun fetchLanguageCharts(countryCode: String = "IN"): List<LanguageChartItem> {
        val primary = fetchChartsForRegion(countryCode)
        if (primary.isNotEmpty()) return primary
        if (countryCode != "IN") {
            return fetchChartsForRegion("IN")
        }
        return emptyList()
    }

    private fun fetchChartsForRegion(regionCode: String): List<LanguageChartItem> {
        return runCatching {
            val bodyJson = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", CLIENT_NAME)
                                put("clientVersion", CLIENT_VERSION)
                                put("gl", regionCode)
                                put("hl", "en")
                            }
                        )
                    }
                )
                put("browseId", "FEmusic_charts")
                put(
                    "formData",
                    JSONObject().apply {
                        put("selectedValues", JSONArray().put(regionCode))
                    }
                )
            }

            val responseText = postBrowse(bodyJson) ?: return emptyList()
            val root = JSONObject(responseText)
            val sections = root
                .optJSONObject("contents")
                ?.optJSONObject("singleColumnBrowseResultsRenderer")
                ?.optJSONArray("tabs")
                ?.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?: return emptyList()

            val languageItems = mutableListOf<LanguageChartItem>()
            val fallbackPlaylistItems = mutableListOf<LanguageChartItem>()

            for (i in 0 until sections.length()) {
                val shelf = sections.optJSONObject(i)?.optJSONObject("musicCarouselShelfRenderer")
                    ?: continue
                val headerTitle = shelf
                    .optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                    ?.optJSONObject("title")
                    ?.optJSONArray("runs")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    .orEmpty()

                val contents = shelf.optJSONArray("contents") ?: continue
                val parsedCards = mutableListOf<LanguageChartItem>()

                for (j in 0 until contents.length()) {
                    val twoRow = contents.optJSONObject(j)?.optJSONObject("musicTwoRowItemRenderer")
                        ?: continue
                    val title = extractRunsText(twoRow.optJSONObject("title"))
                    val subtitle = extractRunsText(twoRow.optJSONObject("subtitle"))
                        .ifBlank { "Chart • YouTube Charts" }

                    val browseId = twoRow
                        .optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId", "")
                        .orEmpty()
                    val watchPlaylistId = twoRow
                        .optJSONObject("thumbnailOverlay")
                        ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                        ?.optJSONObject("content")
                        ?.optJSONObject("musicPlayButtonRenderer")
                        ?.optJSONObject("playNavigationEndpoint")
                        ?.optJSONObject("watchPlaylistEndpoint")
                        ?.optString("playlistId", "")
                        .orEmpty()

                    val playlistId = when {
                        watchPlaylistId.isNotBlank() -> watchPlaylistId.removePrefix("VL")
                        browseId.startsWith("VL") -> browseId.removePrefix("VL")
                        browseId.startsWith("PL") || browseId.startsWith("RD") -> browseId
                        else -> ""
                    }
                    if (title.isBlank() || playlistId.isBlank()) continue

                    val thumbs = twoRow
                        .optJSONObject("thumbnailRenderer")
                        ?.optJSONObject("musicThumbnailRenderer")
                        ?.optJSONObject("thumbnail")
                        ?.optJSONArray("thumbnails")
                    val bestThumbUrl = pickLargestThumbnailUrl(thumbs)

                    parsedCards.add(
                        LanguageChartItem(
                            languageName = title,
                            subtitle = subtitle,
                            playlistId = playlistId,
                            thumbnailUrl = bestThumbUrl
                        )
                    )
                }

                if (headerTitle.contains("Language", ignoreCase = true)) {
                    languageItems.addAll(parsedCards)
                } else if (
                    headerTitle.contains("Chart", ignoreCase = true) ||
                    headerTitle.contains("Video", ignoreCase = true) ||
                    headerTitle.contains("Daily", ignoreCase = true)
                ) {
                    fallbackPlaylistItems.addAll(parsedCards)
                }
            }

            if (languageItems.isNotEmpty()) languageItems else fallbackPlaylistItems
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches the EXACT official 100 tracks inside a YouTube Charts playlist (e.g. Top Weekly Videos Tamil).
     * Tries YouTube Music InnerTube browse("VL$playlistId") first, with NewPipe PlaylistExtractor fallback.
     */
    fun fetchChartPlaylistSongs(playlistId: String): List<Song> {
        val cleanId = playlistId.removePrefix("VL").trim()
        if (cleanId.isBlank()) return emptyList()

        val fromInnerTube = runCatching { fetchPlaylistViaInnerTube(cleanId) }.getOrDefault(emptyList())
        if (fromInnerTube.isNotEmpty()) return fromInnerTube

        return runCatching { fetchPlaylistViaNewPipe(cleanId) }.getOrDefault(emptyList())
    }

    private fun fetchPlaylistViaInnerTube(playlistId: String): List<Song> {
        val bodyJson = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", CLIENT_NAME)
                            put("clientVersion", CLIENT_VERSION)
                            put("gl", "IN")
                            put("hl", "en")
                        }
                    )
                }
            )
            put("browseId", "VL$playlistId")
        }

        val responseText = postBrowse(bodyJson) ?: return emptyList()
        val root = JSONObject(responseText)
        val songs = mutableListOf<Song>()
        collectPlaylistSongsRecursive(root, songs)
        return songs.distinctBy { it.id }
    }

    private fun collectPlaylistSongsRecursive(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                val item = node.optJSONObject("musicResponsiveListItemRenderer")
                if (item != null) {
                    parseResponsiveSongItem(item)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer") {
                        collectPlaylistSongsRecursive(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistSongsRecursive(node.opt(i), out)
                }
            }
        }
    }

    private fun parseResponsiveSongItem(item: JSONObject): Song? {
        val videoId = item
            .optJSONObject("playlistItemData")
            ?.optString("videoId", "")
            ?.takeIf { it.isNotBlank() }
            ?: item
                .optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId", "")
                ?.takeIf { it.isNotBlank() }
            ?: return null

        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        val title = flexColumns
            .optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let { extractRunsText(it) }
            .orEmpty()
        if (title.isBlank()) return null

        val rawSubtitle = flexColumns
            .optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let { extractRunsText(it) }
            .orEmpty()

        // Strip trailing view counts or duration segments so artist line stays clean
        val artist = rawSubtitle
            .split("•")
            .firstOrNull()
            ?.trim()
            ?.ifBlank { "Unknown Artist" }
            ?: "Unknown Artist"

        val fixedDuration = item
            .optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
            ?.let { extractRunsText(it) }
            .orEmpty()

        val thumbs = item
            .optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = pickLargestThumbnailUrl(thumbs)
        val highResThumb = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            duration = fixedDuration,
            thumbnailUrl = highResThumb
        )
    }

    private fun fetchPlaylistViaNewPipe(playlistId: String): List<Song> {
        val extractor = ServiceList.YouTube.getPlaylistExtractor(
            "https://www.youtube.com/playlist?list=$playlistId"
        )
        extractor.fetchPage()
        val items = extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
        return items.mapNotNull { item ->
            val url = item.url ?: return@mapNotNull null
            val videoId = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(url)?.groupValues?.getOrNull(1)
                ?: return@mapNotNull null
            val rawThumb = item.thumbnails.lastOrNull()?.url ?: item.thumbnails.firstOrNull()?.url
            val dur = if (item.duration > 0L) {
                String.format(Locale.US, "%d:%02d", item.duration / 60, item.duration % 60)
            } else ""
            Song(
                id = videoId,
                title = item.name ?: return@mapNotNull null,
                artist = item.uploaderName ?: "Unknown Artist",
                duration = dur,
                thumbnailUrl = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
            )
        }.distinctBy { it.id }
    }

    /**
     * Calls YouTube Music's official /youtubei/v1/next endpoint with playlistId = "RDAMVM$videoId"
     * (Meowsic's Radio / Up Next queue engine).
     * Returns 25-50 vibe-matched songs tailored to the played track.
     */
    fun fetchSongRadioQueue(videoId: String, countryCode: String = "IN"): List<Song> {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return emptyList()

        return runCatching {
            val bodyJson = radioBody(cleanId, countryCode)
            val responseText = postInnerTube(NEXT_URL, bodyJson) ?: return emptyList()
            val root = JSONObject(responseText)
            radioItems(root).mapNotNull(::parsePlaylistPanelVideo).distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    internal fun radioBody(cleanId: String, countryCode: String = "IN"): JSONObject =
        JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", CLIENT_NAME)
                            put("clientVersion", CLIENT_VERSION)
                            put("gl", countryCode)
                            put("hl", "en")
                        }
                    )
                }
            )
            put("videoId", cleanId)
            put("playlistId", "RDAMVM$cleanId")
            put("enablePersistentPlaylistPanel", true)
            put("isAudioOnly", true)
        }

    internal fun radioItems(root: JSONObject): List<JSONObject> = buildList {
        collectRadioPanelSongsRecursive(root, this)
    }

    private fun postInnerTube(url: String, jsonBody: JSONObject): String? {
        val requestBody = jsonBody.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val requestBuilder = Request.Builder()
            .url(url)
            .post(requestBody)
            .header("User-Agent", USER_AGENT)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)

        val authHeaders = com.surya.meowsic.data.auth.YouTubeAccountManager.getAuthHeaders()
        authHeaders.forEach { (name, value) ->
            requestBuilder.header(name, value)
        }

        val request = requestBuilder.build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    private fun collectRadioPanelSongsRecursive(node: Any?, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                val panelItem = node.optJSONObject("playlistPanelVideoRenderer")
                if (panelItem != null) {
                    out.add(panelItem)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "playlistPanelVideoRenderer") {
                        collectRadioPanelSongsRecursive(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectRadioPanelSongsRecursive(node.opt(i), out)
                }
            }
        }
    }

    internal fun parsePlaylistPanelVideo(item: JSONObject): Song? {
        val videoId = item.optString("videoId", "").trim()
        if (videoId.isBlank()) return null

        val title = extractRunsText(item.optJSONObject("title"))
        if (title.isBlank()) return null

        val longByline = extractRunsText(item.optJSONObject("longBylineText"))
        val shortByline = extractRunsText(item.optJSONObject("shortBylineText"))
        val rawArtist = longByline.ifBlank { shortByline }
        val artist = rawArtist
            .split("•")
            .firstOrNull()
            ?.trim()
            ?.ifBlank { "Unknown Artist" }
            ?: "Unknown Artist"

        val duration = extractRunsText(item.optJSONObject("lengthText"))

        val thumbs = item
            .optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = pickLargestThumbnailUrl(thumbs)
        val highResThumb = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            duration = duration,
            thumbnailUrl = highResThumb
        )
    }

    private fun postBrowse(jsonBody: JSONObject): String? {
        return postInnerTube(BROWSE_URL, jsonBody)
    }

    private fun extractRunsText(textObj: JSONObject?): String {
        val runs = textObj?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun pickLargestThumbnailUrl(thumbs: JSONArray?): String {
        if (thumbs == null || thumbs.length() == 0) return ""
        var bestUrl = ""
        var bestArea = -1
        for (i in 0 until thumbs.length()) {
            val obj = thumbs.optJSONObject(i) ?: continue
            val url = obj.optString("url", "")
            val area = obj.optInt("width", 0) * obj.optInt("height", 0)
            if (url.isNotBlank() && area >= bestArea) {
                bestArea = area
                bestUrl = url
            }
        }
        return if (bestUrl.contains("googleusercontent.com") || bestUrl.contains("ggpht.com")) {
            "${bestUrl.substringBefore("=")}=w544-h544-l90-rj"
        } else {
            bestUrl
        }
    }
}
