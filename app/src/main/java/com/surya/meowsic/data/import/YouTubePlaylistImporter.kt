package com.surya.meowsic.data.import

import android.content.Context
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.repository.LibraryRepository
import com.surya.meowsic.data.security.SecurityValidators
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class YouTubeImportProgress {
    data object Idle : YouTubeImportProgress()
    data object FetchingPlaylist : YouTubeImportProgress()
    data class SavingTracks(val playlistName: String, val current: Int, val total: Int) : YouTubeImportProgress()
    data class Completed(val playlistName: String, val importedCount: Int) : YouTubeImportProgress()
    data class Error(val message: String) : YouTubeImportProgress()
}

object YouTubePlaylistImporter {

    private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20250101.01.00"

    private val PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,64}$")
    private val RAW_PLAYLIST_ID_REGEX = Regex("^(?:PL|RD|OLAK|VL)[A-Za-z0-9_-]{6,64}$")

    private val httpClient = OkHttpClient.Builder()
        .dns(SecurityValidators.ssrfSafeDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val _progress = MutableStateFlow<YouTubeImportProgress>(YouTubeImportProgress.Idle)
    val progress: StateFlow<YouTubeImportProgress> = _progress.asStateFlow()

    fun resetState() {
        _progress.value = YouTubeImportProgress.Idle
    }

    fun extractPlaylistId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (RAW_PLAYLIST_ID_REGEX.matches(trimmed)) {
            return trimmed.removePrefix("VL")
        }
        val parsed = SecurityValidators.parseAllowedHttpsUrl(
            trimmed,
            SecurityValidators.YOUTUBE_PLAYLIST_ALLOWED_HOSTS
        ) ?: return null
        val listId = parsed.queryParameter("list")?.trim()?.removePrefix("VL").orEmpty()
        return if (PLAYLIST_ID_REGEX.matches(listId)) listId else null
    }

    suspend fun importPlaylist(
        context: Context,
        url: String,
        repository: LibraryRepository = LibraryRepository(MeowsicDatabase.getInstance(context))
    ) = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            _progress.value = YouTubeImportProgress.Error("Please enter a YouTube Music playlist link")
            return@withContext
        }

        val listId = extractPlaylistId(trimmed)
        if (listId.isNullOrBlank()) {
            _progress.value = YouTubeImportProgress.Error("Invalid YouTube / YouTube Music playlist link")
            return@withContext
        }

        _progress.value = YouTubeImportProgress.FetchingPlaylist

        // 1. Try InnerTube
        var playlistData = fetchFromInnerTube(listId)

        // 2. Fallback to NewPipe if InnerTube returned no tracks
        if (playlistData == null || playlistData.songs.isEmpty()) {
            playlistData = fetchFromNewPipe(listId)
        }

        if (playlistData == null || playlistData.songs.isEmpty()) {
            _progress.value = YouTubeImportProgress.Error("Could not load playlist tracks. Verify the link is accessible.")
            return@withContext
        }

        val (playlistName, songs) = playlistData
        val localPlaylistId = repository.createPlaylist(playlistName, null)
        val total = songs.size
        var importedCount = 0

        for ((index, song) in songs.withIndex()) {
            _progress.value = YouTubeImportProgress.SavingTracks(playlistName, index + 1, total)
            val added = repository.addSongToPlaylist(localPlaylistId, song)
            if (added) importedCount++
            delay(20L)
        }

        _progress.value = YouTubeImportProgress.Completed(playlistName, importedCount)
    }

    data class ExtractedPlaylist(
        val title: String,
        val songs: List<Song>
    )

    private fun fetchFromInnerTube(listId: String): ExtractedPlaylist? {
        return runCatching {
            val browseId = if (listId.startsWith("VL")) listId else "VL$listId"
            val contextJson = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", CLIENT_NAME)
                                put("clientVersion", CLIENT_VERSION)
                                put("gl", "US")
                                put("hl", "en")
                            }
                        )
                    }
                )
                put("browseId", browseId)
            }

            val requestBuilder = Request.Builder()
                .url(BROWSE_URL)
                .header("User-Agent", USER_AGENT)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(contextJson.toString().toRequestBody("application/json".toMediaType()))

            YouTubeAccountManager.getAuthHeaders().forEach { (k, v) ->
                requestBuilder.header(k, v)
            }

            val body = httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                SecurityValidators.readBoundedUtf8(response.body).orEmpty()
            }
            if (body.isBlank()) return null

            val root = JSONObject(body)
            val playlistTitle = extractPlaylistTitle(root).ifBlank { "YouTube Playlist" }
            val songs = mutableListOf<Song>()
            collectResponsiveSongs(root, songs)

            // Follow continuation tokens up to 5 pages
            var continuationToken = extractContinuationToken(root)
            var pages = 0
            while (!continuationToken.isNullOrBlank() && pages < 5) {
                pages++
                val contResponse = fetchContinuation(continuationToken) ?: break
                val contRoot = JSONObject(contResponse)
                collectResponsiveSongs(contRoot, songs)
                continuationToken = extractContinuationToken(contRoot)
            }

            val distinctSongs = songs.distinctBy { it.id }
            if (distinctSongs.isNotEmpty()) {
                ExtractedPlaylist(playlistTitle, distinctSongs)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun fetchContinuation(continuationToken: String): String? {
        return runCatching {
            val contextJson = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", CLIENT_NAME)
                                put("clientVersion", CLIENT_VERSION)
                                put("gl", "US")
                                put("hl", "en")
                            }
                        )
                    }
                )
            }

            val url = "$BROWSE_URL&continuation=$continuationToken"
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(contextJson.toString().toRequestBody("application/json".toMediaType()))

            YouTubeAccountManager.getAuthHeaders().forEach { (k, v) ->
                requestBuilder.header(k, v)
            }

            httpClient.newCall(requestBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) SecurityValidators.readBoundedUtf8(resp.body) else null
            }
        }.getOrNull()
    }

    private fun extractPlaylistTitle(root: JSONObject): String {
        return runCatching {
            val header = root.optJSONObject("header")
            val detail = header?.optJSONObject("musicDetailHeaderRenderer")
                ?: header?.optJSONObject("musicEditablePlaylistHeaderRenderer")?.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer")
                ?: header?.optJSONObject("musicResponsiveHeaderRenderer")

            val titleObj = detail?.optJSONObject("title")
            val runs = titleObj?.optJSONArray("runs")
            if (runs != null && runs.length() > 0) {
                return runs.getJSONObject(0).optString("text", "")
            }
            ""
        }.getOrDefault("")
    }

    private fun collectResponsiveSongs(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                val item = node.optJSONObject("musicResponsiveListItemRenderer")
                if (item != null) {
                    parseSongItem(item)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer") {
                        collectResponsiveSongs(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectResponsiveSongs(node.opt(i), out)
                }
            }
        }
    }

    private fun parseSongItem(item: JSONObject): Song? {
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
        val title = extractRunsText(flexColumns.optJSONObject(0)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))
        if (title.isBlank()) return null

        val artist = extractRunsText(flexColumns.optJSONObject(1)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))
            .ifBlank { "Unknown" }

        val duration = extractRunsText(flexColumns.optJSONObject(2)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))

        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val rawThumb = if (thumbs != null && thumbs.length() > 0) {
            thumbs.getJSONObject(thumbs.length() - 1).optString("url", "")
        } else ""

        val highResThumb = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = highResThumb,
            duration = duration
        )
    }

    private fun extractContinuationToken(node: Any?): String? {
        return when (node) {
            is JSONObject -> {
                val nextData = node.optJSONObject("nextContinuationData")
                if (nextData != null) {
                    val token = nextData.optString("continuation", "")
                    if (token.isNotBlank()) return token
                }
                val contCmd = node.optJSONObject("continuationEndpoint")?.optJSONObject("continuationCommand")
                if (contCmd != null) {
                    val token = contCmd.optString("token", "")
                    if (token.isNotBlank()) return token
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val res = extractContinuationToken(node.opt(key))
                    if (!res.isNullOrBlank()) return res
                }
                null
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val res = extractContinuationToken(node.opt(i))
                    if (!res.isNullOrBlank()) return res
                }
                null
            }
            else -> null
        }
    }

    private fun extractRunsText(textObj: JSONObject?): String {
        val runs = textObj?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val text = runs.optJSONObject(i)?.optString("text", "")
            if (!text.isNullOrBlank()) sb.append(text)
        }
        return sb.toString().trim()
    }

    private fun fetchFromNewPipe(listId: String): ExtractedPlaylist? {
        return runCatching {
            val playlistUrl = "https://www.youtube.com/playlist?list=$listId"
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
            val playlistTitle = info.name.ifBlank { "YouTube Playlist" }
            val songs = info.relatedItems.filterIsInstance<StreamInfoItem>().map { stream ->
                val videoId = stream.url.substringAfter("v=").substringBefore("&").ifBlank { stream.name }
                val dur = if (stream.duration > 0) {
                    val m = stream.duration / 60
                    val s = stream.duration % 60
                    String.format(Locale.US, "%d:%02d", m, s)
                } else ""
                val rawThumb = stream.thumbnails.lastOrNull()?.url ?: stream.thumbnails.firstOrNull()?.url
                Song(
                    id = videoId,
                    title = stream.name ?: "Unknown Track",
                    artist = stream.uploaderName ?: "Unknown Artist",
                    thumbnailUrl = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId),
                    duration = dur
                )
            }
            if (songs.isNotEmpty()) {
                ExtractedPlaylist(playlistTitle, songs)
            } else {
                null
            }
        }.getOrNull()
    }
}
