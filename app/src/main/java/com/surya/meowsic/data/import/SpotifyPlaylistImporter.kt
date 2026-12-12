package com.surya.meowsic.data.import

import android.content.Context
import android.net.Uri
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
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class SpotifyImportProgress {
    data object Idle : SpotifyImportProgress()
    data object FetchingSpotify : SpotifyImportProgress()
    data class MatchingTracks(val playlistName: String, val current: Int, val total: Int) : SpotifyImportProgress()
    data class Completed(val playlistName: String, val importedCount: Int, val totalCount: Int) : SpotifyImportProgress()
    data class Error(val message: String) : SpotifyImportProgress()
}

object SpotifyPlaylistImporter {

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
    private val SPOTIFY_PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9]{6,40}$")

    private val httpClient = OkHttpClient.Builder()
        .dns(SecurityValidators.ssrfSafeDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val _progress = MutableStateFlow<SpotifyImportProgress>(SpotifyImportProgress.Idle)
    val progress: StateFlow<SpotifyImportProgress> = _progress.asStateFlow()

    fun resetState() {
        _progress.value = SpotifyImportProgress.Idle
    }

    suspend fun importPlaylist(
        context: Context,
        url: String,
        repository: LibraryRepository = LibraryRepository(MeowsicDatabase.getInstance(context))
    ) = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            _progress.value = SpotifyImportProgress.Error("Please enter a Spotify playlist link")
            return@withContext
        }

        if (SecurityValidators.parseAllowedHttpsUrl(trimmed, SecurityValidators.SPOTIFY_ALLOWED_HOSTS) == null) {
            _progress.value = SpotifyImportProgress.Error(
                "Invalid Spotify playlist link. Expected an HTTPS link from open.spotify.com, spotify.link, or spoti.fi."
            )
            return@withContext
        }

        _progress.value = SpotifyImportProgress.FetchingSpotify

        // 1. Resolve redirect safely if shortlink
        val finalUrl = resolveRedirectIfNeeded(trimmed)
        val playlistId = Regex("playlist/([A-Za-z0-9]+)").find(finalUrl)?.groupValues?.getOrNull(1)
            ?.takeIf { SPOTIFY_PLAYLIST_ID_REGEX.matches(it) }
        if (playlistId.isNullOrBlank()) {
            _progress.value = SpotifyImportProgress.Error("Invalid Spotify playlist link. Expected format: open.spotify.com/playlist/...")
            return@withContext
        }

        // 2. Fetch tracks from Spotify embed endpoint
        val spotifyData = fetchSpotifyEmbedData(playlistId)
        if (spotifyData == null) {
            _progress.value = SpotifyImportProgress.Error("Could not read playlist. Please verify the playlist is public and accessible.")
            return@withContext
        }

        val (playlistName, trackTuples) = spotifyData
        if (trackTuples.isEmpty()) {
            _progress.value = SpotifyImportProgress.Error("No tracks found in the Spotify playlist.")
            return@withContext
        }

        // 3. Create playlist in Room database
        val localPlaylistId = repository.createPlaylist(playlistName, null)
        val total = trackTuples.size
        var importedCount = 0

        // 4. Search and match each track on YouTube
        for ((index, track) in trackTuples.withIndex()) {
            _progress.value = SpotifyImportProgress.MatchingTracks(playlistName, index + 1, total)

            val query = "${track.first} ${track.second}".trim()
            val matchedSong = searchBestYouTubeMatch(query)

            if (matchedSong != null) {
                val added = repository.addSongToPlaylist(localPlaylistId, matchedSong)
                if (added) importedCount++
            }

            delay(120L) // Prevent aggressive YouTube rate limiting
        }

        _progress.value = SpotifyImportProgress.Completed(playlistName, importedCount, total)
    }

    private fun resolveRedirectIfNeeded(url: String): String {
        val parsed = SecurityValidators.parseAllowedHttpsUrl(
            url,
            SecurityValidators.SPOTIFY_ALLOWED_HOSTS
        ) ?: return ""
        return try {
            SecurityValidators.executeSafeHttpsRequest(
                client = httpClient,
                initialUrl = parsed.toString(),
                allowedHosts = SecurityValidators.SPOTIFY_ALLOWED_HOSTS,
                headers = mapOf("User-Agent" to USER_AGENT)
            )?.finalUrl.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun fetchSpotifyEmbedData(playlistId: String): Pair<String, List<Pair<String, String>>>? {
        if (!SPOTIFY_PLAYLIST_ID_REGEX.matches(playlistId)) return null
        return try {
            val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
            val html = SecurityValidators.executeSafeHttpsRequest(
                client = httpClient,
                initialUrl = embedUrl,
                allowedHosts = SecurityValidators.SPOTIFY_ALLOWED_HOSTS,
                headers = mapOf("User-Agent" to USER_AGENT)
            )?.body ?: return null

            val scriptMatch = Regex("<script id=\"__NEXT_DATA__\" type=\"application/json\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.getOrNull(1) ?: return null

            val rootJson = JSONObject(scriptMatch)
            val entity = rootJson
                .optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity") ?: return null

            val name = entity.optString("name", "Spotify Playlist").ifBlank { "Spotify Playlist" }
            val trackList = entity.optJSONArray("trackList") ?: return null

            val tracks = mutableListOf<Pair<String, String>>()
            for (i in 0 until trackList.length()) {
                val item = trackList.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                val subtitle = item.optString("subtitle", "").trim()
                if (title.isNotBlank()) {
                    tracks.add(title to subtitle)
                }
            }

            name to tracks
        } catch (e: Exception) {
            null
        }
    }

    private fun searchBestYouTubeMatch(query: String): Song? {
        return try {
            val musicExtractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                null
            )
            musicExtractor.fetchPage()
            val items = musicExtractor.initialPage.items.filterIsInstance<StreamInfoItem>()

            val candidate = items.firstOrNull { it.duration > 0L }
                ?: run {
                    val videoExtractor = ServiceList.YouTube.getSearchExtractor(
                        query,
                        listOf(YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS),
                        null
                    )
                    videoExtractor.fetchPage()
                    videoExtractor.initialPage.items.filterIsInstance<StreamInfoItem>().firstOrNull { it.duration > 0L }
                }

            if (candidate == null) return null

            val videoId = extractVideoId(candidate.url) ?: return null
            val rawThumb = candidate.thumbnails.lastOrNull()?.url ?: candidate.thumbnails.firstOrNull()?.url
            val highResThumb = SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
            val dur = if (candidate.duration > 0L) {
                String.format(Locale.US, "%d:%02d", candidate.duration / 60, candidate.duration % 60)
            } else ""

            Song(
                id = videoId,
                title = candidate.name ?: query,
                artist = candidate.uploaderName ?: "Unknown",
                duration = dur,
                thumbnailUrl = highResThumb
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractVideoId(url: String?): String? {
        if (url == null) return null
        return try {
            val uri = Uri.parse(url)
            uri.getQueryParameter("v")
                ?: if (uri.host?.contains("youtu.be") == true) uri.pathSegments.firstOrNull() else null
        } catch (_: Exception) {
            null
        }
    }
}
