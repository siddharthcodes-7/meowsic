package com.surya.meowsic.presentation.search

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.data.download.DownloadedSong
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.data.search.BrowseCategory
import com.surya.meowsic.data.search.MeowsicBrowseCategories
import com.surya.meowsic.data.canvas.MeowsicCanvasRepository
import com.surya.meowsic.data.canvas.MeowsicVisualMedia
import com.surya.meowsic.data.canvas.SpotifyAuthStore
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.together.MeowsicTogetherEngine
import com.surya.meowsic.data.together.RemoteSyncCommand
import com.surya.meowsic.data.together.TrackInfo
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.lyrics.MeowsicLyrics
import com.surya.meowsic.data.lyrics.MeowsicLyricsParser
import com.surya.meowsic.data.lyrics.MeowsicLyricsRepository
import com.surya.meowsic.data.model.MeowsicTrackInfoData
import com.surya.meowsic.data.player.MeowsicTrackInfoRepository
import com.surya.meowsic.data.stream.YouTubeMusicChartsClient
import com.surya.meowsic.data.stream.YouTubeStreamResolver
import com.surya.meowsic.domain.Song
import com.surya.meowsic.player.MeowsicAudioCache
import com.surya.meowsic.player.MeowsicStreamCache
import com.surya.meowsic.service.MusicService
import com.surya.meowsic.service.PlaybackCallbacks
import com.surya.meowsic.service.ServiceQueueSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import kotlin.math.abs

private data class VisualMediaQueryState(
    val songId: String?,
    val animatedEnabled: Boolean,
    val canvasEnabled: Boolean,
    val spDc: String
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SearchFilterMode(val label: String) {
    MUSIC("Music"),
    PODCASTS("Podcasts")
}

// Artists, Albums, and Playlists are hidden in UI until Music Search backend returns those entity types.
enum class SearchScope(val label: String) {
    ALL("All"),
    SONGS("Songs")
}

data class SleepTimerUiState(
    val isActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val isEndOfTrackMode: Boolean = false,
    val selectedMinutes: Int = 30
)

class SearchViewModel(
    application: Application
) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "SearchViewModel"
        private val SEARCH_RESULTS_OPTIONS = QueryOptions(
            staleTimeMs = 5 * 60_000L,
            gcTimeMs = 20 * 60_000L,
            retryCount = 2
        )
        private val SUGGESTIONS_QUERY_OPTIONS = QueryOptions(
            staleTimeMs = 5 * 60_000L,
            gcTimeMs = 20 * 60_000L,
            retryCount = 0
        )

        private fun searchResultsKey(query: String, mode: SearchFilterMode): String {
            val base = MeowsicQueryKeys.searchResults(query)
            return if (mode == SearchFilterMode.MUSIC) base else "$base:${mode.name.lowercase()}"
        }

        fun upgradeToHighResArtwork(rawUrl: String?, videoId: String = ""): String {
            val url = rawUrl?.trim().orEmpty()
            val cleanId = videoId.trim()

            // 1. YouTube Music square album covers (lh3.googleusercontent.com / yt3.ggpht.com)
            // Always strip everything after the first '=' so calling this 1, 2, or 10 times
            // NEVER double-appends =w1200-h1200-l90-rj
            if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
                val baseUrl = url.substringBefore("=")
                return "$baseUrl=w1200-h1200-l90-rj"
            }

            // 2. Standard YouTube video thumbnails (i.ytimg.com / img.youtube.com)
            if (url.contains("ytimg.com") || url.contains("youtube.com")) {
                val idFromUrl = Regex("(?:vi|vi_webp)/([a-zA-Z0-9_-]{11})")
                    .find(url)?.groupValues?.getOrNull(1)
                    ?: cleanId
                if (idFromUrl.isNotBlank()) {
                    return "https://i.ytimg.com/vi/$idFromUrl/hqdefault.jpg"
                }
            }

            if (url.isNotEmpty()) return url
            return if (cleanId.isNotBlank()) "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" else ""
        }

        fun fallbackArtworkUrl(videoId: String): String {
            val cleanId = videoId.trim()
            return if (cleanId.isNotBlank()) "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" else ""
        }
    }

    // ------------------------------------------------
    // MEDIA CONTROLLER / SERVICE CONNECTION
    // ------------------------------------------------

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controllerDeferred = CompletableDeferred<MediaController>()

    var player: Player? = null
    @Volatile private var isApplyingRemoteSync = false
    @Volatile private var pendingGuestBufferTrackId: String? = null
    @Volatile private var pendingGuestBufferRevision: Long = 0L
    @Volatile private var lastBroadcastTrackId: String? = null
    @Volatile private var pendingTargetPositionMs: Long = 0L
    @Volatile private var pendingPlayAfterBuffer: Boolean = false

    // ------------------------------------------------
    // OBSERVABLE UI STATE
    // ------------------------------------------------

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _liveSongSuggestions = MutableStateFlow<List<Song>>(emptyList())
    val liveSongSuggestions: StateFlow<List<Song>> = _liveSongSuggestions.asStateFlow()

    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()
    val textSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

    private val _recentSearchSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSearchSongs: StateFlow<List<Song>> = _recentSearchSongs.asStateFlow()

    private val _recentSearchQueries = MutableStateFlow<List<String>>(emptyList())
    val recentSearchQueries: StateFlow<List<String>> = _recentSearchQueries.asStateFlow()

    private val _isSearchFocused = MutableStateFlow(false)
    val isSearchFocused: StateFlow<Boolean> = _isSearchFocused.asStateFlow()

    private val _searchScope = MutableStateFlow(SearchScope.ALL)
    val searchScope: StateFlow<SearchScope> = _searchScope.asStateFlow()

    val browseCategories: StateFlow<List<BrowseCategory>> = MeowsicBrowseCategories.categories

    private val _searchFilterMode = MutableStateFlow(SearchFilterMode.MUSIC)
    val searchFilterMode: StateFlow<SearchFilterMode> = _searchFilterMode.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isResolving = MutableStateFlow(false)
    val isResolving: StateFlow<Boolean> = _isResolving.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPosition = MutableStateFlow(0L)
    val playbackPosition: StateFlow<Long> = _playbackPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _isShuffle = MutableStateFlow(false)
    val isShuffle: StateFlow<Boolean> = _isShuffle.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isFullScreenOpen = MutableStateFlow(false)
    val isFullScreenOpen: StateFlow<Boolean> = _isFullScreenOpen.asStateFlow()

    private val _visualMedia = MutableStateFlow<MeowsicVisualMedia?>(null)
    val visualMedia: StateFlow<MeowsicVisualMedia?> = _visualMedia.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerUiState())
    val sleepTimerState: StateFlow<SleepTimerUiState> = _sleepTimerState.asStateFlow()

    val downloadedSongs: StateFlow<List<DownloadedSong>> = MeowsicDownloadManager.downloadedSongs
    val downloadStates: StateFlow<Map<String, DownloadStatus>> = MeowsicDownloadManager.downloadStates

    private val spotifyAuthStore = SpotifyAuthStore(application)

    // ------------------------------------------------
    // LYRICS ENGINE STATE
    // ------------------------------------------------

    private val lyricsRepository = MeowsicLyricsRepository()
    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()
    private var lyricsJob: Job? = null
    private var lastLyricsVideoId: String? = null

    private val _trackInfo = MutableStateFlow<MeowsicTrackInfoData?>(null)
    val trackInfo: StateFlow<MeowsicTrackInfoData?> = _trackInfo.asStateFlow()
    private var trackInfoJob: Job? = null

    // ------------------------------------------------
    // INTERNAL COROUTINE JOBS
    // ------------------------------------------------

    private var searchJob: Job? = null
    private var suggestionJob: Job? = null
    private var playSongJob: Job? = null
    private var playbackJob: Job? = null
    private var progressJob: Job? = null
    private var radioQueueJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerEndTimeElapsedMs: Long = 0L
    private var switchGeneration = 0L
    @Volatile private var isSwitchingTrack = false
    private var retriedVideoId: String? = null
    @Volatile private var isPlaylistContext = false
    @Volatile private var isAutoAdvancing = false
    private var consecutivePlaybackFailures = 0
    private var pendingShuffledNextIndex: Int? = null
    private var playbackSource: String? = null
    @Volatile private var isPodcastPlayback: Boolean = false

    // ------------------------------------------------
    // PLAYER LISTENER
    // ------------------------------------------------

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) {
                startProgressTracker()
            } else {
                stopProgressTracker()
            }
            if (MeowsicTogetherEngine.isHostInRoom() && !isApplyingRemoteSync && player?.playbackState == Player.STATE_READY) {
                val currentPos = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
                val trackId = _currentSong.value?.id.orEmpty()
                if (trackId.isNotBlank() && !MeowsicTogetherEngine.isControlCommandId(trackId)) {
                    if (isPlaying) {
                        MeowsicTogetherEngine.broadcastPlay(trackId, currentPos)
                    } else {
                        MeowsicTogetherEngine.broadcastPause(trackId, currentPos)
                    }
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    isSwitchingTrack = false
                    // The radio queue can arrive while the first track is buffering.
                    publishQueue(player?.currentMediaItem?.mediaId)
                    val realDuration = player?.duration?.coerceAtLeast(0L) ?: 0L
                    _duration.value = realDuration
                    _isResolving.value = false
                    _isBuffering.value = false
                    consecutivePlaybackFailures = 0
                    isAutoAdvancing = false

                    // Warm the next track stream URL in the background as soon as current track is ready
                    prefetchNextSong()

                    // Host Playback Sync: when Host player becomes ready
                    if (MeowsicTogetherEngine.isHostInRoom() && !isApplyingRemoteSync) {
                        val current = _currentSong.value
                        val p = player
                        if (current != null && p != null && !MeowsicTogetherEngine.isControlCommandId(current.id)) {
                            if (realDuration > 0L) {
                                MeowsicTogetherEngine.broadcastUpdateTrack(
                                    TrackInfo(
                                        id = current.id,
                                        title = current.title,
                                        artist = current.artist,
                                        thumbnail = current.thumbnailUrl,
                                        duration = realDuration
                                    )
                                )
                            }
                            if (p.isPlaying) {
                                MeowsicTogetherEngine.broadcastPlay(current.id, p.currentPosition.coerceAtLeast(0L))
                            }
                        }
                    }

                    // Guest Playback Sync: send buffer_ready on STATE_READY
                    if (MeowsicTogetherEngine.isGuestInRoom()) {
                        val current = _currentSong.value
                        val pendingId = pendingGuestBufferTrackId
                        if (current != null && pendingId != null && current.id == pendingId) {
                            if (pendingTargetPositionMs > 0L) {
                                player?.seekTo(pendingTargetPositionMs)
                                _playbackPosition.value = pendingTargetPositionMs
                                pendingTargetPositionMs = 0L
                            }
                            MeowsicTogetherEngine.sendBufferReady(pendingId, pendingGuestBufferRevision)
                            pendingGuestBufferTrackId = null
                        }
                        if (pendingPlayAfterBuffer) {
                            pendingPlayAfterBuffer = false
                            player?.play()
                        }
                    }
                }
                Player.STATE_BUFFERING -> {
                    _isBuffering.value = true
                }
                Player.STATE_ENDED -> {
                    _isBuffering.value = false
                    val activePlayer = player
                    if (shouldIgnorePlaybackEnded(
                            isSwitchingTrack = isSwitchingTrack,
                            durationMs = activePlayer?.duration ?: 0L,
                            positionMs = activePlayer?.currentPosition ?: 0L
                        )
                    ) {
                        Log.d(TAG, "Ignoring premature STATE_ENDED (switching=$isSwitchingTrack)")
                        isAutoAdvancing = false
                        return
                    }
                    // Respect Sleep Timer "End of Track" mode if active
                    if (_sleepTimerState.value.isEndOfTrackMode) {
                        _isPlaying.value = false
                        stopProgressTracker()
                        player?.pause()
                        cancelSleepTimer()
                        return
                    }

                    // Do not auto-advance locally if we are a Play Together Guest (Host drives track changes)
                    if (MeowsicTogetherEngine.isGuestInRoom()) {
                        _isPlaying.value = false
                        stopProgressTracker()
                        return
                    }

                    if (isAutoAdvancing) return
                    isAutoAdvancing = true

                    when (_repeatMode.value) {
                        RepeatMode.ONE -> {
                            player?.seekTo(0L)
                            player?.play()
                            isAutoAdvancing = false
                        }
                        else -> {
                            val hasNext = advanceToNextTrack(wrapAround = _repeatMode.value == RepeatMode.ALL)
                            if (!hasNext) {
                                isAutoAdvancing = false
                                _isPlaying.value = false
                                stopProgressTracker()
                            }
                        }
                    }
                }
                Player.STATE_IDLE -> {
                    if (playSongJob?.isActive != true) {
                        _isBuffering.value = false
                    }
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK &&
                MeowsicTogetherEngine.isHostInRoom() &&
                !isApplyingRemoteSync
            ) {
                val trackId = _currentSong.value?.id.orEmpty()
                if (trackId.isNotBlank() && !MeowsicTogetherEngine.isControlCommandId(trackId)) {
                    MeowsicTogetherEngine.broadcastSeek(trackId, newPosition.positionMs.coerceAtLeast(0L))
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (_sleepTimerState.value.isEndOfTrackMode && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                player?.let { p ->
                    p.pause()
                    p.seekTo(0L)
                    runCatching { p.volume = 1.0f }
                }
                _sleepTimerState.value = SleepTimerUiState()
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPlayerError(error: PlaybackException) {
            Log.e(
                "MeowsicPlayer",
                "Player error code=${error.errorCodeName} msg=${error.message} cause=${error.cause}",
                error
            )
            _isResolving.value = false
            _isBuffering.value = false
            _isPlaying.value = false
            stopProgressTracker()

            val track = _currentSong.value ?: run {
                isSwitchingTrack = false
                return
            }

            if (shouldAttemptPlaybackRetry(track.id, retriedVideoId)) {
                retriedVideoId = track.id
                val retryGen = switchGeneration
                isSwitchingTrack = true
                _isResolving.value = true
                _isBuffering.value = true
                Log.w("MeowsicPlayer", "Retrying playback once for: ${track.title} (${track.id})")
                MeowsicStreamCache.invalidate(track.id)
                MeowsicAudioCache.removeResource(getApplication(), track.id)
                YouTubeStreamResolver.invalidateCache(track.id)

                playSongJob?.cancel()
                playbackJob?.cancel()
                val retryJob = viewModelScope.launch {
                    try {
                        val freshUrl = withContext(Dispatchers.IO) {
                            YouTubeStreamResolver.resolveAudioUrl(
                                videoIdOrUrl = track.id,
                                forceRefresh = true,
                                forceFallback = true
                            )?.also { url ->
                                MeowsicStreamCache.putCachedUrl(track.id, url)
                            }
                        }
                        if (retryGen != switchGeneration || _currentSong.value?.id != track.id) {
                            return@launch
                        }
                        if (freshUrl.isNullOrBlank()) {
                            throw IllegalStateException("Unable to extract playable audio stream for ${track.title}")
                        }
                        val localThumbUri = withContext(Dispatchers.IO) {
                            MeowsicDownloadManager.getLocalArtworkUri(track.id)
                        }
                        val mediaItem = buildPlaybackMediaItem(
                            song = track,
                            audioUri = Uri.parse(freshUrl),
                            streamUrl = freshUrl,
                            localThumbUri = localThumbUri
                        )
                        val activePlayer = withContext(Dispatchers.Main) {
                            player ?: controllerDeferred.await()
                        }
                        if (retryGen != switchGeneration || _currentSong.value?.id != track.id) {
                            return@launch
                        }
                        startMediaItemPlayback(activePlayer, mediaItem)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("MeowsicPlayer", "Silent 1-time retry failed for ${track.title}", e)
                        if (retryGen == switchGeneration && _currentSong.value?.id == track.id) {
                            handleTrackPlaybackFailure(
                                failedSong = track,
                                errorText = "Cannot play ${track.title}: ${e.localizedMessage ?: e.message}"
                            )
                        }
                    }
                }
                playSongJob = retryJob
                playbackJob = retryJob
                return
            }

            isSwitchingTrack = false
            val httpStatus = generateSequence(error.cause) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .firstOrNull()
                ?.responseCode

            val errorText = if (httpStatus != null) {
                "Playback failed (HTTP $httpStatus)"
            } else {
                "Playback failed (${error.errorCodeName})"
            }

            handleTrackPlaybackFailure(track, errorText)
        }
    }

    init {
        MeowsicAppearancePrefs.ensureInit(application)
        MeowsicFeedQualityFilter.init(application)
        MeowsicRecommendationEngine.init(application)
        YouTubeStreamResolver.initialize()
        MeowsicDownloadManager.init(application)
        MeowsicTogetherEngine.initialize(application)
        MeowsicBrowseCategories.initializeFromCache(application)
        viewModelScope.launch(Dispatchers.IO) {
            MeowsicBrowseCategories.loadCategoriesIfNeeded(application)
        }
        _recentSearchSongs.value = loadRecentSearchSongsFromPrefs()
        _recentSearchQueries.value = MeowsicCacheManager.getRecentSearchQueries(application, limit = 10)
        setupTogetherSyncBridge()
        PlaybackCallbacks.onNext = { playNext(auto = false) }
        PlaybackCallbacks.onPrevious = { playPrevious() }
        PlaybackCallbacks.onToggle = ::togglePlayPause
        PlaybackCallbacks.onSelect = { snapshot, index ->
            if (snapshot == PlaybackCallbacks.queueSnapshot && !MeowsicTogetherEngine.isGuestInRoom()) {
                restoreSnapshot(snapshot)
                playFromQueue(index)
            } else {
                playFromPlaylist(snapshot.queue, index, snapshot.source)
            }
        }
        val live = PlaybackCallbacks.queueSnapshot
        restoreSnapshot(if (live.queue.isNotEmpty()) live else MeowsicCacheManager.restoredQueue(application))
        viewModelScope.launch {
            combine(_queue, _currentIndex, _repeatMode, _isShuffle) { _, _, _, _ -> Unit }
                .collect {
                    if (!isSwitchingTrack) publishQueue(player?.currentMediaItem?.mediaId)
                }
        }

        val sessionToken = SessionToken(
            application,
            ComponentName(application, MusicService::class.java)
        )
        val future = MediaController.Builder(application, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener({
            try {
                val controller = future.get()
                player = controller
                controller.addListener(playerListener)
                _isPlaying.value = controller.isPlaying
                if (controller.isPlaying) {
                    startProgressTracker()
                }
                val currentItem = controller.currentMediaItem
                val active = PlaybackCallbacks.queueSnapshot
                if (currentItem != null && !isSwitchingTrack && active.current?.id == currentItem.mediaId) {
                    restoreSnapshot(active)
                    _duration.value = controller.duration.coerceAtLeast(0)
                    _playbackPosition.value = controller.currentPosition.coerceAtLeast(0)
                } else if (currentItem != null && !isSwitchingTrack && _currentSong.value?.id != currentItem.mediaId) {
                    val meta = currentItem.mediaMetadata
                    val highResArt = upgradeToHighResArtwork(meta.artworkUri?.toString(), currentItem.mediaId)
                    _currentSong.value = Song(
                        id = currentItem.mediaId,
                        title = meta.title?.toString() ?: "Unknown",
                        artist = meta.artist?.toString() ?: "Unknown",
                        thumbnailUrl = highResArt,
                        duration = formatDuration(controller.duration / 1000L)
                    )
                    val recovered = ServiceQueueSnapshot(listOfNotNull(_currentSong.value), 0,
                        podcast = currentItem.mediaMetadata.extras?.getBoolean("meowsic_podcast") == true)
                    restoreSnapshot(recovered)
                    PlaybackCallbacks.queueSnapshot = recovered
                    _duration.value = controller.duration.coerceAtLeast(0L)
                    _playbackPosition.value = controller.currentPosition.coerceAtLeast(0L)
                }
                controllerDeferred.complete(controller)
                Log.d(TAG, "MediaController connected successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect MediaController", e)
                if (!controllerDeferred.isCompleted) {
                    controllerDeferred.completeExceptionally(e)
                }
            }
        }, ContextCompat.getMainExecutor(application))

        viewModelScope.launch {
            _currentSong.collectLatest { song ->
                if (song != null) {
                    if (isPodcastPlayback) {
                        lyricsJob?.cancel()
                        trackInfoJob?.cancel()
                        _lyricsState.value = LyricsUiState.Idle
                        _trackInfo.value = null
                    } else {
                        delay(250)
                        loadLyricsForSong(song)
                        loadTrackInfoForSong(song)
                    }
                } else {
                    trackInfoJob?.cancel()
                    _trackInfo.value = null
                }
            }
        }

        viewModelScope.launch {
            combine(
                _currentSong.map { it?.id }.distinctUntilChanged(),
                spotifyAuthStore.animatedArtworkEnabled,
                spotifyAuthStore.canvasEnabled,
                spotifyAuthStore.spDc
            ) { songId, animatedEnabled, canvasEnabled, spDc ->
                VisualMediaQueryState(songId, animatedEnabled, canvasEnabled, spDc)
            }.distinctUntilChanged().collectLatest { trigger ->
                val song = _currentSong.value
                _visualMedia.value = null
                if (song != null && !isPodcastPlayback &&
                    (trigger.animatedEnabled || trigger.canvasEnabled)
                ) {
                    delay(250)
                    val durSec = MeowsicLyricsParser.parseDurationStringToSeconds(song.duration)
                        .takeIf { it > 0 }
                        ?: (_duration.value / 1000L).toInt().takeIf { it > 0 }
                    _visualMedia.value = MeowsicCanvasRepository.resolveVisualMedia(
                        videoId = song.id,
                        title = song.title,
                        artist = song.artist,
                        durationSec = durSec,
                        animatedArtworkEnabled = trigger.animatedEnabled,
                        spotifyCanvasEnabled = trigger.canvasEnabled,
                        spotifySpDc = trigger.spDc
                    )
                }
            }
        }

        Log.d(TAG, "SearchViewModel initialized")
    }

    // ------------------------------------------------
    // LYRICS LOADING & RETRY
    // ------------------------------------------------

    fun loadLyricsForSong(song: Song, forceRefresh: Boolean = false) {
        if (!forceRefresh && song.id == lastLyricsVideoId && _lyricsState.value is LyricsUiState.Success) {
            return
        }
        lastLyricsVideoId = song.id
        lyricsJob?.cancel()
        _lyricsState.value = LyricsUiState.Loading

        lyricsJob = viewModelScope.launch {
            val durSec = if (_duration.value > 0L) {
                (_duration.value / 1000L).toInt()
            } else {
                MeowsicLyricsParser.parseDurationStringToSeconds(song.duration)
            }
            val lyrics = lyricsRepository.fetchLyrics(
                videoId = song.id,
                title = song.title,
                artist = song.artist,
                durationSeconds = durSec,
                forceRefresh = forceRefresh
            )
            if (lyrics != null && !lyrics.isEmpty) {
                _lyricsState.value = LyricsUiState.Success(lyrics)
            } else {
                _lyricsState.value = LyricsUiState.NotFound()
            }
        }
    }

    fun retryLyrics() {
        val song = _currentSong.value ?: return
        loadLyricsForSong(song, forceRefresh = true)
    }

    private fun loadTrackInfoForSong(song: Song) {
        trackInfoJob?.cancel()
        val cached = MeowsicTrackInfoRepository.getCached(song.id)
        if (cached != null) {
            _trackInfo.value = cached
            return
        }
        _trackInfo.value = null
        trackInfoJob = viewModelScope.launch {
            val info = MeowsicTrackInfoRepository.fetchTrackInfo(
                videoId = song.id,
                fallbackArtistName = song.artist,
                fallbackArtworkUrl = upgradeToHighResArtwork(song.thumbnailUrl, song.id)
            )
            if (_currentSong.value?.id == song.id && !isPodcastPlayback) {
                _trackInfo.value = info
            }
        }
    }

    // ------------------------------------------------
    // SEARCH OPERATION & SUGGESTIONS
    // ------------------------------------------------

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        suggestionJob?.cancel()

        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            _searchResults.value = emptyList()
            _isSearching.value = false
            _errorMessage.value = null
            _liveSongSuggestions.value = emptyList()
            _searchSuggestions.value = emptyList()
            return
        }

        suggestionJob = viewModelScope.launch {
            delay(250L)
            val filterMode = _searchFilterMode.value
            val resultsKey = searchResultsKey(trimmed, filterMode)
            val suggestKey = MeowsicQueryKeys.searchSuggestions(trimmed)
            coroutineScope {
                val songsDeferred = async(Dispatchers.IO) {
                    if (trimmed.length >= 2) {
                        MeowsicQueryClient.fetchQuery(
                            key = resultsKey,
                            options = SEARCH_RESULTS_OPTIONS
                        ) {
                            searchWithNewPipe(trimmed)
                        }.getOrDefault(emptyList()).take(8)
                    } else emptyList()
                }
                val textDeferred = async(Dispatchers.IO) {
                    MeowsicQueryClient.fetchQuery(
                        key = suggestKey,
                        options = SUGGESTIONS_QUERY_OPTIONS
                    ) {
                        MeowsicBrowseCategories.fetchSearchSuggestions(trimmed)
                    }.getOrDefault(emptyList())
                }

                _liveSongSuggestions.value = songsDeferred.await()
                _searchSuggestions.value = textDeferred.await()
            }
        }
    }

    fun selectBrowseCategory(category: BrowseCategory) {
        suggestionJob?.cancel()
        _liveSongSuggestions.value = emptyList()
        _searchSuggestions.value = emptyList()
        _searchQuery.value = category.title
        searchYouTube(category.searchQuery)
    }

    fun setSearchFocused(focused: Boolean) {
        _isSearchFocused.value = focused
    }

    fun setSearchScope(scope: SearchScope) {
        _searchScope.value = scope
    }

    fun clearSearch() {
        suggestionJob?.cancel()
        searchJob?.cancel()
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _isSearching.value = false
        _errorMessage.value = null
        _liveSongSuggestions.value = emptyList()
        _searchSuggestions.value = emptyList()
        _searchScope.value = SearchScope.ALL
        _isSearchFocused.value = false
    }

    fun recordRecentQuery(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        MeowsicCacheManager.recordSearchQuery(getApplication(), cleaned)
        _recentSearchQueries.value = MeowsicCacheManager.getRecentSearchQueries(getApplication(), limit = 10)
    }

    fun removeRecentQuery(query: String) {
        MeowsicCacheManager.removeRecentSearchQuery(getApplication(), query)
        _recentSearchQueries.value = MeowsicCacheManager.getRecentSearchQueries(getApplication(), limit = 10)
    }

    fun clearRecentQueries() {
        MeowsicCacheManager.clearRecentSearchQueries(getApplication())
        _recentSearchQueries.value = emptyList()
    }

    fun removeRecentSong(songId: String) {
        val updated = _recentSearchSongs.value.filterNot { it.id == songId }
        _recentSearchSongs.value = updated
        saveRecentSearchSongsToPrefs(updated)
    }

    fun clearRecents() {
        _recentSearchSongs.value = emptyList()
        saveRecentSearchSongsToPrefs(emptyList())
    }

    private fun recordRecentSearchSongInternal(song: Song) {
        val cleanSong = song.copy(
            thumbnailUrl = upgradeToHighResArtwork(song.thumbnailUrl, song.id)
        )
        val updated = (listOf(cleanSong) + _recentSearchSongs.value.filterNot { it.id == cleanSong.id })
            .take(6)
        _recentSearchSongs.value = updated
        saveRecentSearchSongsToPrefs(updated)
    }

    private fun loadRecentSearchSongsFromPrefs(): List<Song> {
        return runCatching {
            val prefs = getApplication<Application>().getSharedPreferences("meowsic_recent_search_songs", Context.MODE_PRIVATE)
            val raw = prefs.getString("recent_songs_json", null) ?: return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    if (id.isBlank()) continue
                    add(
                        Song(
                            id = id,
                            title = obj.optString("title", "Unknown"),
                            artist = obj.optString("artist", "Unknown"),
                            thumbnailUrl = obj.optString("thumbnailUrl", ""),
                            duration = obj.optString("duration", "")
                        )
                    )
                }
            }.take(6)
        }.getOrDefault(emptyList())
    }

    private fun saveRecentSearchSongsToPrefs(songs: List<Song>) {
        runCatching {
            val prefs = getApplication<Application>().getSharedPreferences("meowsic_recent_search_songs", Context.MODE_PRIVATE)
            val arr = JSONArray()
            songs.take(6).forEach { song ->
                arr.put(
                    JSONObject().apply {
                        put("id", song.id)
                        put("title", song.title)
                        put("artist", song.artist)
                        put("thumbnailUrl", song.thumbnailUrl)
                        put("duration", song.duration)
                    }
                )
            }
            prefs.edit().putString("recent_songs_json", arr.toString()).apply()
        }
    }

    fun setSearchFilterMode(mode: SearchFilterMode) {
        if (_searchFilterMode.value == mode) return
        _searchFilterMode.value = mode
        val currentQuery = _searchQuery.value.trim()
        if (currentQuery.isNotEmpty()) {
            searchYouTube(currentQuery)
        }
    }

    fun clearSuggestions() {
        suggestionJob?.cancel()
        _liveSongSuggestions.value = emptyList()
        _searchSuggestions.value = emptyList()
    }

    /**
     * Executes a YouTube search using NewPipe's InnerTube extractor.
     * Called from SearchScreen with 500ms debounce via LaunchedEffect.
     */
    fun searchYouTube(query: String) {
        searchJob?.cancel()
        _liveSongSuggestions.value = emptyList()
        _searchSuggestions.value = emptyList()

        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            _errorMessage.value = null
            return
        }

        recordRecentQuery(trimmed)

        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _errorMessage.value = null

            try {
                Log.d(TAG, "Searching YouTube via NewPipe InnerTube: $trimmed")
                val resultsKey = searchResultsKey(trimmed, _searchFilterMode.value)
                val songs = MeowsicQueryClient.fetchQuery(
                    key = resultsKey,
                    options = SEARCH_RESULTS_OPTIONS
                ) {
                    searchWithNewPipe(trimmed)
                }.getOrThrow()
                _searchResults.value = songs
                Log.d(TAG, "Search completed: ${songs.size} songs found")
                if (songs.isEmpty()) {
                    _errorMessage.value = "No songs found for '$trimmed'"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search failed", e)
                _errorMessage.value = "Search failed: ${e.localizedMessage ?: e.message}"
                _searchResults.value = emptyList()
            } finally {
                _isSearching.value = false
            }
        }
    }

    private suspend fun searchWithNewPipe(query: String): List<Song> = withContext(Dispatchers.IO) {
        val filterMode = _searchFilterMode.value
        val blockedKeywords = listOf(
            "breaking news", "live news", "news today", "news bulletin",
            "headline", "aaj tak", "abp news", "bbc news", "cnn", "ndtv",
            "republic tv", "times now", "zee news", "news18", "#shorts"
        )

        val rawItems: List<StreamInfoItem> = if (filterMode == SearchFilterMode.MUSIC) {
            val musicExtractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                null
            )
            musicExtractor.fetchPage()
            val songItems = musicExtractor.initialPage.items.filterIsInstance<StreamInfoItem>()
            if (songItems.isNotEmpty()) {
                songItems
            } else {
                val videoExtractor = ServiceList.YouTube.getSearchExtractor(
                    query,
                    listOf(YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS),
                    null
                )
                videoExtractor.fetchPage()
                videoExtractor.initialPage.items.filterIsInstance<StreamInfoItem>()
            }
        } else {
            val podcastQuery = if (query.contains("podcast", ignoreCase = true)) query else "$query podcast"
            val podcastExtractor = ServiceList.YouTube.getSearchExtractor(
                podcastQuery,
                listOf(YoutubeSearchQueryHandlerFactory.VIDEOS),
                null
            )
            podcastExtractor.fetchPage()
            podcastExtractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .filter { it.duration >= 180L } // 3+ minutes for real podcast episodes
        }

        val filteredItems = rawItems.filter { item ->
            val titleLower = (item.name ?: "").lowercase()
            val uploaderLower = (item.uploaderName ?: "").lowercase()
            item.duration > 0L && blockedKeywords.none { kw ->
                titleLower.contains(kw) || uploaderLower.contains(kw)
            }
        }

        filteredItems.mapNotNull { item ->
            try {
                val videoId = extractVideoId(item.url) ?: return@mapNotNull null
                val rawThumbUrl = item.thumbnails.lastOrNull()?.url
                    ?: item.thumbnails.firstOrNull()?.url
                val highResThumbUrl = upgradeToHighResArtwork(rawThumbUrl, videoId)
                val durationStr = formatDuration(item.duration)
                Song(
                    id = videoId,
                    title = item.name ?: "Unknown",
                    artist = item.uploaderName ?: "Unknown",
                    thumbnailUrl = highResThumbUrl,
                    duration = durationStr
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to map search result item: ${e.message}")
                null
            }
        }
    }

    private fun extractVideoId(url: String): String? {
        return try {
            val uri = Uri.parse(url)
            // Standard: https://www.youtube.com/watch?v=VIDEO_ID
            uri.getQueryParameter("v")
                // Short URL: https://youtu.be/VIDEO_ID
                ?: if (uri.host?.contains("youtu.be") == true) uri.pathSegments.firstOrNull() else null
                // Shorts: https://www.youtube.com/shorts/VIDEO_ID
                ?: if (url.contains("/shorts/")) uri.pathSegments.lastOrNull() else null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to extract video ID from URL: $url")
            null
        }
    }

    private fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return ""
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            "$hours:${String.format("%02d", minutes)}:${String.format("%02d", secs)}"
        } else {
            "$minutes:${String.format("%02d", secs)}"
        }
    }

    // ------------------------------------------------
    // PLAYBACK OPERATIONS
    // ------------------------------------------------

    fun openFullScreen() {
        _isFullScreenOpen.value = true
    }

    fun closeFullScreen() {
        _isFullScreenOpen.value = false
    }

    fun toggleShuffle() {
        _isShuffle.value = !_isShuffle.value
        pendingShuffledNextIndex = null
        if (player?.playbackState == Player.STATE_READY) {
            prefetchNextSong()
        }
    }

    fun toggleRepeat() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        if (player?.playbackState == Player.STATE_READY) {
            prefetchNextSong()
        }
    }

    fun playFromPlaylist(songs: List<Song>, startIndex: Int = 0, source: String? = null) {
        val cleanList = songs.filterNot { isControlSong(it) }
        if (cleanList.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, cleanList.lastIndex)
        isPlaylistContext = true
        radioQueueJob?.cancel()
        pendingShuffledNextIndex = null
        consecutivePlaybackFailures = 0
        isAutoAdvancing = false
        playSong(
            song = cleanList[safeIndex],
            playlist = cleanList,
            startIndex = safeIndex,
            preservePlaylistContext = true,
            source = source
        )
    }

    /**
     * Jumps directly to [index] inside the current Playing Queue without triggering a new Radio API fetch.
     */
    fun playFromQueue(index: Int, fallbackSong: Song? = null) {
        val currentList = _queue.value.filterNot { isControlSong(it) }
        val resolvedSong = currentList.getOrNull(index) ?: fallbackSong ?: return
        val safeIndex = if (index in currentList.indices && currentList[index].id == resolvedSong.id) {
            index
        } else {
            currentList.indexOfFirst { it.id == resolvedSong.id }
        }
        if (safeIndex in currentList.indices) {
            isPlaylistContext = true
            radioQueueJob?.cancel()
            pendingShuffledNextIndex = null
            consecutivePlaybackFailures = 0
            isAutoAdvancing = false
            _currentIndex.value = safeIndex
            playSong(
                song = currentList[safeIndex],
                playlist = null,
                startIndex = safeIndex,
                preservePlaylistContext = true,
                recordToMusicHistory = !isPodcastPlayback
            )
        } else {
            playSongWithRadio(resolvedSong)
        }
    }

    fun enqueueCollectionNext(songs: List<Song>, source: String) {
        if (MeowsicTogetherEngine.isGuestInRoom()) songs.forEach(::enqueueNext)
        else if (_currentSong.value == null || isPodcastPlayback) playFromPlaylist(songs, source = source)
        else {
            val ordered = songs.distinctBy { it.id }.filterNot { it.id == _currentSong.value?.id }
            if (ordered.isEmpty()) return
            radioQueueJob?.cancel()
            isPlaylistContext = true
            val index = (_currentIndex.value + 1).coerceIn(0, _queue.value.size)
            val ids = ordered.mapTo(hashSetOf()) { it.id }
            _queue.value = _queue.value.take(index) + ordered + _queue.value.drop(index).filterNot { it.id in ids }
            pendingShuffledNextIndex = index
            prefetchNextSong()
        }
    }

    fun enqueueNext(song: Song) {
        if (isControlSong(song)) return
        val highResSong = song.copy(
            thumbnailUrl = upgradeToHighResArtwork(song.thumbnailUrl, song.id)
        )
        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            MeowsicTogetherEngine.suggestTrack(
                TrackInfo(
                    id = highResSong.id,
                    title = highResSong.title,
                    artist = highResSong.artist,
                    thumbnail = highResSong.thumbnailUrl,
                    duration = 0L
                )
            )
            return
        }
        val cleanQueue = _queue.value.filterNot { isControlSong(it) }
        val curSong = _currentSong.value
        if (curSong == null && cleanQueue.isEmpty()) {
            playSong(
                song = highResSong,
                playlist = listOf(highResSong),
                startIndex = 0,
                preservePlaylistContext = true
            )
            return
        }
        isPlaylistContext = true
        radioQueueJob?.cancel()
        val mutated = computeQueuePlayNext(
            existingQueue = cleanQueue,
            currentIndex = _currentIndex.value,
            currentSong = curSong,
            newSong = highResSong
        )
        _queue.value = mutated.queue
        _currentIndex.value = mutated.currentIndex
        pendingShuffledNextIndex = mutated.nextIndex
        if (player?.playbackState == Player.STATE_READY) {
            prefetchNextSong()
        }
    }

    /**
     * Appends [song] to the end of the playing queue without interrupting playback.
     * Starts playback immediately if nothing is loaded yet.
     */
    fun addToQueue(song: Song) {
        addAllToQueue(listOf(song))
    }

    /**
     * Appends [songs] to the end of the playing queue without interrupting playback.
     */
    fun addAllToQueue(songs: List<Song>) {
        val cleanNew = songs.filterNot { isControlSong(it) }.map {
            it.copy(thumbnailUrl = upgradeToHighResArtwork(it.thumbnailUrl, it.id))
        }
        if (cleanNew.isEmpty()) return
        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            val first = cleanNew.first()
            MeowsicTogetherEngine.suggestTrack(
                TrackInfo(
                    id = first.id,
                    title = first.title,
                    artist = first.artist,
                    thumbnail = first.thumbnailUrl,
                    duration = 0L
                )
            )
            return
        }
        val cleanQueue = _queue.value.filterNot { isControlSong(it) }
        val curSong = _currentSong.value
        if (curSong == null && cleanQueue.isEmpty()) {
            playFromPlaylist(cleanNew, 0)
            return
        }
        isPlaylistContext = true
        radioQueueJob?.cancel()
        val mutated = computeQueueAppend(
            existingQueue = cleanQueue,
            currentIndex = _currentIndex.value,
            currentSong = curSong,
            newSongs = cleanNew
        )
        _queue.value = mutated.queue
        _currentIndex.value = mutated.currentIndex
        if (player?.playbackState == Player.STATE_READY) {
            prefetchNextSong()
        }
    }

    /**
     * Plays [song] immediately with 0ms delay, then asynchronously populates the Up Next queue
     * with vibe-matched YouTube Music Radio tracks (RDAMVM$videoId).
     */
    fun playSongWithRadio(song: Song) {
        radioQueueJob?.cancel()
        isPlaylistContext = false
        pendingShuffledNextIndex = null
        consecutivePlaybackFailures = 0
        isAutoAdvancing = false

        val highResSong = song.copy(
            thumbnailUrl = upgradeToHighResArtwork(song.thumbnailUrl, song.id)
        )
        // Start playback immediately with the tapped song at index 0
        playSong(
            song = highResSong,
            playlist = listOf(highResSong),
            startIndex = 0,
            preservePlaylistContext = false
        )

        // Fetch vibe-matched Up Next Radio queue in background without competing with audio startup
        radioQueueJob = viewModelScope.launch {
            delay(300)
            val radioTracks = withContext(Dispatchers.IO) {
                YouTubeMusicChartsClient.fetchSongRadioQueue(highResSong.id)
            }
            // Only apply if still in single-song radio context and user is still on the seed song
            if (!isPlaylistContext && radioTracks.isNotEmpty() && _currentSong.value?.id == highResSong.id) {
                val fullRadioQueue = buildList {
                    add(highResSong)
                    addAll(radioTracks.filter { it.id != highResSong.id })
                }.distinctBy { it.id }

                _queue.value = fullRadioQueue
                _currentIndex.value = 0
                pendingShuffledNextIndex = null

                if (player?.playbackState == Player.STATE_READY) {
                    prefetchNextSong()
                }
            }
        }
    }

    private fun isControlSong(song: Song): Boolean {
        return song.id.startsWith(MeowsicTogetherEngine.GUEST_CMD_PREFIX) ||
            song.id.equals("cmd", ignoreCase = true) ||
            (song.title.equals("cmd", ignoreCase = true) && song.artist.equals("meowsic", ignoreCase = true))
    }

    fun playSong(
        song: Song,
        playlist: List<Song>? = null,
        isRetry: Boolean = false,
        forceFallback: Boolean = false,
        startIndex: Int? = null,
        isAutoAdvance: Boolean = false,
        preservePlaylistContext: Boolean = true,
        recordToMusicHistory: Boolean = true,
        source: String? = null
    ) {
        if (isControlSong(song)) {
            return
        }

        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            MeowsicTogetherEngine.suggestTrack(
                TrackInfo(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
                    thumbnail = song.thumbnailUrl,
                    duration = 0L
                )
            )
            return
        }

        if (!isRetry && !isAutoAdvance) {
            if (playlist != null || !preservePlaylistContext) playbackSource = source
            isPodcastPlayback = !recordToMusicHistory
        }
        val shouldRecordHistory = recordToMusicHistory && !isPodcastPlayback
        if (!isAutoAdvance && !isRetry) {
            MeowsicRecommendationEngine.playback.requested(song.id.takeIf {
                shouldRecordHistory && !isApplyingRemoteSync && !forceFallback
            })
        }
        if (!shouldRecordHistory) {
            radioQueueJob?.cancel()
            _visualMedia.value = null
        }

        PlaybackCallbacks.cancelPending?.invoke()
        playSongJob?.cancel()
        playbackJob?.cancel()
        val myGen = if (!isRetry) {
            beginTrackSwitch()
        } else {
            isSwitchingTrack = true
            switchGeneration
        }
        if (!isRetry && !isAutoAdvance) {
            consecutivePlaybackFailures = 0
            isAutoAdvancing = false
        }
        pendingShuffledNextIndex = null

        val highResSong = song.copy(
            thumbnailUrl = upgradeToHighResArtwork(song.thumbnailUrl, song.id)
        )
        val estimatedDurationMs = (
            MeowsicLyricsParser.parseDurationStringToSeconds(highResSong.duration).coerceAtLeast(0) * 1000L
        )

        if (playlist != null && playlist.isNotEmpty()) {
            val filteredPlaylist = playlist.filterNot { isControlSong(it) }
            val highResPlaylist = filteredPlaylist.map {
                it.copy(thumbnailUrl = upgradeToHighResArtwork(it.thumbnailUrl, it.id))
            }
            if (highResPlaylist.isNotEmpty()) {
                if (highResPlaylist.size > 1) {
                    isPlaylistContext = true
                    radioQueueJob?.cancel()
                } else if (!preservePlaylistContext) {
                    isPlaylistContext = false
                } else if (isPlaylistContext) {
                    radioQueueJob?.cancel()
                }
                _queue.value = highResPlaylist
                val resolvedIdx = startIndex
                    ?.takeIf { it in highResPlaylist.indices && highResPlaylist[it].id == highResSong.id }
                    ?: highResPlaylist.indexOfFirst { it.id == highResSong.id }.coerceAtLeast(0)
                _currentIndex.value = resolvedIdx
            }
        } else {
            val currentList = _queue.value.filterNot { isControlSong(it) }
            val explicitIdx = startIndex?.takeIf { it in currentList.indices && currentList[it].id == highResSong.id }
            val idx = explicitIdx ?: currentList.indexOfFirst { it.id == highResSong.id }
            if (idx >= 0) {
                _currentIndex.value = idx
            } else {
                isPlaylistContext = false
                radioQueueJob?.cancel()
                if (currentList.isEmpty()) {
                    _queue.value = listOf(highResSong)
                    _currentIndex.value = 0
                } else {
                    _queue.value = currentList + highResSong
                    _currentIndex.value = _queue.value.lastIndex
                }
            }
        }

        // Stop old audio & clear timeline synchronously before stream extraction begins
        stopProgressTracker()
        if (!isRetry) {
            val isTrackChanged = _currentSong.value?.id != highResSong.id
            if (isTrackChanged) {
                lyricsJob?.cancel()
                _lyricsState.value = LyricsUiState.Idle
                _visualMedia.value = null
            }
            player?.let { active ->
                active.stop()
                active.clearMediaItems()
            }
            _isPlaying.value = false
            _isBuffering.value = true
            _isResolving.value = true
            _playbackPosition.value = 0L
            _duration.value = estimatedDurationMs
            _errorMessage.value = null
            _currentSong.value = highResSong
        } else {
            _isPlaying.value = false
            _isBuffering.value = true
            _isResolving.value = true
            _playbackPosition.value = 0L
            _errorMessage.value = null
        }

        Log.d(TAG, "Playing song: ${highResSong.title} (${highResSong.id}) at index ${_currentIndex.value}/${_queue.value.size} (playlist=$isPlaylistContext)")

        if (shouldRecordHistory) {

            if (_searchQuery.value.isNotBlank() || _recentSearchSongs.value.any { it.id == highResSong.id }) {
                recordRecentSearchSongInternal(highResSong)
                if (_searchQuery.value.isNotBlank()) {
                    recordRecentQuery(_searchQuery.value)
                }
            }
        }

        if (MeowsicTogetherEngine.isHostInRoom() && !isApplyingRemoteSync) {
            lastBroadcastTrackId = highResSong.id
            val upcomingQueue = _queue.value.drop(_currentIndex.value + 1).take(50).filterNot {
                isControlSong(it)
            }.map { qSong ->
                TrackInfo(
                    id = qSong.id,
                    title = qSong.title,
                    artist = qSong.artist,
                    thumbnail = qSong.thumbnailUrl,
                    duration = 0L
                )
            }
            MeowsicTogetherEngine.broadcastChangeTrack(
                track = TrackInfo(
                    id = highResSong.id,
                    title = highResSong.title,
                    artist = highResSong.artist,
                    thumbnail = highResSong.thumbnailUrl,
                    duration = _duration.value
                ),
                queue = upcomingQueue,
                positionMs = 0L
            )
        }

        val job = viewModelScope.launch(Dispatchers.Main) {
            MeowsicDownloadManager.init(getApplication())
            val localUri = if (!forceFallback) {
                MeowsicDownloadManager.getLocalAudioUri(highResSong.id)
            } else null
            val localThumbUri = MeowsicDownloadManager.getLocalArtworkUri(highResSong.id)
            val displaySong = if (localThumbUri != null) {
                highResSong.copy(thumbnailUrl = localThumbUri.toString())
            } else {
                highResSong
            }

            _isResolving.value = localUri == null
            if (_currentSong.value != displaySong) {
                _currentSong.value = displaySong
            }

            try {
                var resolvedAudioUrlString: String? = null
                val resolvedAudioUri: Uri = if (localUri != null) {
                    Log.d(TAG, "Playing offline downloaded song directly from local URI: $localUri")
                    localUri
                } else {
                    val audioUrl = withContext(Dispatchers.IO) {
                        if (isRetry || forceFallback) {
                            MeowsicStreamCache.invalidate(displaySong.id)
                            YouTubeStreamResolver.invalidateCache(displaySong.id)
                            YouTubeStreamResolver.resolveAudioUrl(
                                videoIdOrUrl = displaySong.id,
                                forceRefresh = true,
                                forceFallback = forceFallback
                            )?.also { freshUrl ->
                                MeowsicStreamCache.putCachedUrl(displaySong.id, freshUrl)
                            }
                        } else {
                            MeowsicStreamCache.getOrResolve(displaySong.id) { id ->
                                YouTubeStreamResolver.resolveAudioUrl(
                                    videoIdOrUrl = id,
                                    forceRefresh = false,
                                    forceFallback = false
                                )
                            }
                        }
                    }

                    if (audioUrl.isNullOrBlank()) {
                        throw IllegalStateException("Unable to extract playable audio stream for ${displaySong.title}")
                    }

                    resolvedAudioUrlString = audioUrl
                    Log.d(TAG, "Extracted audio stream URL successfully. Preparing MediaController.")
                    Uri.parse(audioUrl)
                }

                if (myGen != switchGeneration) {
                    return@launch
                }

                val mediaItem = buildPlaybackMediaItem(
                    song = displaySong,
                    audioUri = resolvedAudioUri,
                    streamUrl = resolvedAudioUrlString,
                    localThumbUri = localThumbUri
                )

                val activePlayer = withContext(Dispatchers.Main) {
                    player ?: controllerDeferred.await()
                }

                if (myGen != switchGeneration) {
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    startMediaItemPlayback(activePlayer, mediaItem)
                    prefetchNextSong()
                }

                Log.d(TAG, "Playback initiated")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to resolve and play song", e)
                if (myGen == switchGeneration) {
                    handleTrackPlaybackFailure(
                        failedSong = displaySong,
                        errorText = "Cannot play ${displaySong.title}: ${e.localizedMessage ?: e.message}"
                    )
                }
            }
        }
        playSongJob = job
        playbackJob = job
    }

    private fun beginTrackSwitch(): Long {
        val gen = ++switchGeneration
        isSwitchingTrack = true
        retriedVideoId = null
        return gen
    }

    private fun buildPlaybackMediaItem(
        song: Song,
        audioUri: Uri,
        streamUrl: String?,
        localThumbUri: Uri?
    ): MediaItem {
        val effectiveArtworkUri = localThumbUri ?: song.thumbnailUrl
            .takeIf { it.isNotBlank() }
            ?.let { Uri.parse(it) }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setArtworkUri(effectiveArtworkUri)
            .setExtras(android.os.Bundle().apply { putBoolean("meowsic_podcast", isPodcastPlayback) })
            .build()
        return MediaItem.Builder()
            .setUri(audioUri)
            .setMediaId(song.id)
            .setMediaMetadata(metadata)
            .apply {
                if (streamUrl != null) {
                    setCustomCacheKey(song.id)
                    YouTubeStreamResolver.getMimeTypeForUrl(streamUrl)?.let { setMimeType(it) }
                }
            }
            .build()
    }

    private fun restoreSnapshot(snapshot: ServiceQueueSnapshot) {
        val song = snapshot.current ?: return
        playbackSource = snapshot.source
        isPodcastPlayback = snapshot.podcast
        _queue.value = snapshot.queue
        _currentIndex.value = snapshot.currentIndex
        _currentSong.value = song
        _isShuffle.value = snapshot.isShuffle
        _repeatMode.value = RepeatMode.entries.firstOrNull { it.name == snapshot.repeatModeName } ?: RepeatMode.OFF
        isPlaylistContext = snapshot.queue.size > 1
    }

    private fun publishQueue(mediaId: String?) {
        val snapshot = ServiceQueueSnapshot(
            _queue.value, _currentIndex.value, _repeatMode.value.name, _isShuffle.value, isPodcastPlayback, playbackSource
        )
        if (mediaId != null && snapshot.current?.id == mediaId) PlaybackCallbacks.queueSnapshot = snapshot
    }

    private fun startMediaItemPlayback(activePlayer: Player, mediaItem: MediaItem) {
        activePlayer.setPlaybackParameters(PlaybackParameters.DEFAULT)
        runCatching { activePlayer.volume = 1.0f }
        publishQueue(mediaItem.mediaId)
        activePlayer.setMediaItem(mediaItem, true)
        activePlayer.prepare()
        activePlayer.play()
    }

    private fun resolveNextQueueIndex(currentList: List<Song>, wrapAround: Boolean): Int? {
        if (currentList.isEmpty()) return null
        val currentIdx = _currentIndex.value.coerceIn(0, currentList.lastIndex)
        if (_isShuffle.value && currentList.size > 1) {
            val cachedNext = pendingShuffledNextIndex
            if (cachedNext != null && cachedNext in currentList.indices && cachedNext != currentIdx) {
                return cachedNext
            }
            val validIndices = currentList.indices.filter { it != currentIdx }
            if (validIndices.isEmpty()) return null
            val picked = validIndices.random()
            pendingShuffledNextIndex = picked
            return picked
        }
        return when {
            currentIdx + 1 < currentList.size -> currentIdx + 1
            wrapAround -> 0
            else -> null
        }
    }

    private fun peekNextQueueSong(): Song? {
        if (_repeatMode.value == RepeatMode.ONE) return null
        val currentList = _queue.value
        if (currentList.isEmpty()) return null
        val nextIdx = resolveNextQueueIndex(
            currentList = currentList,
            wrapAround = _repeatMode.value == RepeatMode.ALL
        ) ?: return null
        return currentList.getOrNull(nextIdx)
    }

    private fun prefetchNextTrackLyrics() {
        val nextSong = peekNextQueueSong() ?: return
        if (nextSong.id.isBlank()) return
        val durSec = MeowsicLyricsParser.parseDurationStringToSeconds(nextSong.duration)
        lyricsRepository.prefetchLyrics(
            videoId = nextSong.id,
            title = nextSong.title,
            artist = nextSong.artist,
            durationSeconds = durSec
        )
    }

    private fun peekUpcomingQueueSongs(count: Int = 2): List<Song> {
        if (_repeatMode.value == RepeatMode.ONE) return emptyList()
        val currentList = _queue.value
        if (currentList.size <= 1) return emptyList()
        val currentIdx = _currentIndex.value.coerceIn(0, currentList.lastIndex)
        val firstNextIdx = resolveNextQueueIndex(
            currentList = currentList,
            wrapAround = _repeatMode.value == RepeatMode.ALL
        ) ?: return emptyList()

        val result = ArrayList<Song>(count)
        val seenIds = HashSet<String>(count + 1)
        seenIds.add(currentList[currentIdx].id)

        fun tryAdd(idx: Int) {
            val candidate = currentList.getOrNull(idx) ?: return
            if (candidate.id.isNotBlank() && !isControlSong(candidate) && seenIds.add(candidate.id)) {
                result.add(candidate)
            }
        }

        tryAdd(firstNextIdx)
        if (result.size < count) {
            val wrap = _repeatMode.value == RepeatMode.ALL
            val secondIdx = when {
                firstNextIdx + 1 < currentList.size -> firstNextIdx + 1
                wrap && currentList.size > 1 -> 0
                else -> -1
            }
            if (secondIdx >= 0 && secondIdx != currentIdx) {
                tryAdd(secondIdx)
            }
        }
        return result
    }

    private fun prefetchNextSong() {
        if (MeowsicTogetherEngine.isGuestInRoom()) return
        val upcomingSongs = peekUpcomingQueueSongs(count = 2)
        if (upcomingSongs.isEmpty()) return
        if (!isPodcastPlayback) {
            prefetchNextTrackLyrics()
        }
        val remoteIds = upcomingSongs
            .filter { MeowsicDownloadManager.getLocalAudioUri(it.id) == null }
            .map { it.id }
        if (remoteIds.isEmpty()) return

        MeowsicStreamCache.prefetchUpcoming(remoteIds) { videoId ->
            YouTubeStreamResolver.resolveAudioUrl(videoId, forceRefresh = false)
        }
    }

    private fun advanceToNextTrack(wrapAround: Boolean): Boolean {
        val currentList = _queue.value
        if (currentList.isEmpty()) return false
        val nextIdx = resolveNextQueueIndex(currentList, wrapAround) ?: return false
        if (nextIdx !in currentList.indices) return false

        pendingShuffledNextIndex = null
        _currentIndex.value = nextIdx
        playSong(
            song = currentList[nextIdx],
            playlist = null,
            startIndex = nextIdx,
            isAutoAdvance = true,
            preservePlaylistContext = true,
            recordToMusicHistory = !isPodcastPlayback
        )
        return true
    }

    private fun handleTrackPlaybackFailure(failedSong: Song, errorText: String) {
        if (_currentSong.value?.id != failedSong.id) return
        MeowsicRecommendationEngine.playback.requested(null)
        _isResolving.value = false
        _isBuffering.value = false
        _isPlaying.value = false
        stopProgressTracker()

        val isGuest = MeowsicTogetherEngine.isGuestInRoom()
        if (!isGuest && _queue.value.size > 1) {
            consecutivePlaybackFailures++
            if (consecutivePlaybackFailures <= 3) {
                Log.w(
                    TAG,
                    "Skipping unplayable track ${failedSong.title}, advancing to next ($consecutivePlaybackFailures/3)"
                )
                isAutoAdvancing = true
                if (advanceToNextTrack(wrapAround = _repeatMode.value == RepeatMode.ALL)) {
                    return
                }
            }
        }

        isSwitchingTrack = false
        isAutoAdvancing = false
        consecutivePlaybackFailures = 0
        _errorMessage.value = errorText
    }

    fun playNext(auto: Boolean = false) {
        if (!auto && MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            MeowsicTogetherEngine.sendGuestControlCommand("next")
            return
        }

        val currentList = _queue.value
        if (currentList.isEmpty()) {
            val current = _currentSong.value
            if (current != null) {
                seekTo(0)
                player?.play()
            }
            return
        }

        if (_repeatMode.value == RepeatMode.ONE && auto) {
            seekTo(0)
            player?.play()
            return
        }

        if (!auto) {
            consecutivePlaybackFailures = 0
            isAutoAdvancing = false
        }

        if (!auto && !isApplyingRemoteSync && !isPodcastPlayback) {
            MeowsicRecommendationEngine.playback.requestedNext()
        }
        val wrap = !auto || _repeatMode.value == RepeatMode.ALL
        if (!advanceToNextTrack(wrapAround = wrap)) {
            if (!auto) {
                pendingShuffledNextIndex = null
                _currentIndex.value = 0
                playSong(
                    song = currentList[0],
                    playlist = null,
                    startIndex = 0,
                    preservePlaylistContext = true,
                    recordToMusicHistory = !isPodcastPlayback
                )
            } else {
                isAutoAdvancing = false
                _isPlaying.value = false
                stopProgressTracker()
            }
        }
    }

    fun playPrevious() {
        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            MeowsicTogetherEngine.sendGuestControlCommand("prev")
            return
        }

        if ((player?.currentPosition ?: 0L) > 3000L) {
            seekTo(0)
            player?.play()
            return
        }

        val currentList = _queue.value
        if (currentList.isEmpty()) {
            seekTo(0)
            player?.play()
            return
        }

        val currentIdx = _currentIndex.value.coerceIn(0, currentList.lastIndex)
        val prevIdx = when {
            _isShuffle.value && currentList.size > 1 -> {
                val validIndices = currentList.indices.filter { it != currentIdx }
                if (validIndices.isNotEmpty()) validIndices.random() else currentIdx
            }
            currentIdx - 1 >= 0 -> currentIdx - 1
            _repeatMode.value == RepeatMode.ALL -> currentList.size - 1
            else -> 0
        }

        if (prevIdx in currentList.indices && prevIdx != currentIdx) {
            consecutivePlaybackFailures = 0
            isAutoAdvancing = false
            pendingShuffledNextIndex = null
            _currentIndex.value = prevIdx
            playSong(
                song = currentList[prevIdx],
                playlist = null,
                startIndex = prevIdx,
                preservePlaylistContext = true,
                recordToMusicHistory = !isPodcastPlayback
            )
        } else {
            seekTo(0)
            player?.play()
        }
    }

    fun togglePlayPause() {
        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            val isPlaying = player?.isPlaying ?: false
            MeowsicTogetherEngine.sendGuestControlCommand(if (isPlaying) "pause" else "play")
            return
        }

        val p = player
        if (p == null) {
            _currentSong.value?.let { playSong(it, recordToMusicHistory = !isPodcastPlayback) }
            return
        }
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_IDLE && _currentSong.value != null) {
                playSong(_currentSong.value!!, recordToMusicHistory = !isPodcastPlayback)
            } else {
                p.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        if (MeowsicTogetherEngine.isGuestInRoom() && !isApplyingRemoteSync) {
            MeowsicTogetherEngine.sendGuestControlCommand("seek", positionMs)
            return
        }

        player?.seekTo(positionMs)
        _playbackPosition.value = positionMs
        if (MeowsicTogetherEngine.isHostInRoom() && !isApplyingRemoteSync) {
            val trackId = _currentSong.value?.id.orEmpty()
            MeowsicTogetherEngine.broadcastSeek(trackId, positionMs)
        }
    }

    fun stopPlayback() {
        switchGeneration++
        isSwitchingTrack = false
        retriedVideoId = null
        playSongJob?.cancel()
        playbackJob?.cancel()
        isAutoAdvancing = false
        stopProgressTracker()
        player?.stop()
        player?.clearMediaItems()
        _isResolving.value = false
        _isBuffering.value = false
        _isPlaying.value = false
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun downloadSong(song: Song) {
        val dur = if (_currentSong.value?.id == song.id) _duration.value else 0L
        MeowsicDownloadManager.downloadSong(getApplication(), song, durationMs = dur)
    }

    fun cancelDownload(videoId: String) {
        MeowsicDownloadManager.cancelDownload(videoId)
    }

    fun deleteDownload(videoId: String) {
        MeowsicDownloadManager.deleteDownload(getApplication(), videoId)
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val activePlayer = player
                val activeMediaId = activePlayer?.currentMediaItem?.mediaId
                val currentTrackId = _currentSong.value?.id
                if (activePlayer == null || activeMediaId != currentTrackId) {
                    _playbackPosition.value = 0L
                    delay(200)
                    continue
                }
                val pos = activePlayer.currentPosition.coerceAtLeast(0L)
                val dur = activePlayer.duration.coerceAtLeast(0L)
                _playbackPosition.value = pos
                if (dur > 0L) {
                    _duration.value = dur
                }
                delay(200)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    // ------------------------------------------------
    // SLEEP TIMER
    // ------------------------------------------------

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val durationMs = minutes * 60_000L
        sleepTimerEndTimeElapsedMs = SystemClock.elapsedRealtime() + durationMs
        _sleepTimerState.value = SleepTimerUiState(
            isActive = true,
            remainingMillis = durationMs,
            isEndOfTrackMode = false,
            selectedMinutes = minutes
        )

        sleepTimerJob = viewModelScope.launch(Dispatchers.Main) {
            while (isActive) {
                val remaining = (sleepTimerEndTimeElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _sleepTimerState.value = _sleepTimerState.value.copy(
                    remainingMillis = remaining,
                    isActive = remaining > 0L
                )

                if (remaining <= 0L) {
                    player?.let { p ->
                        p.pause()
                        runCatching { p.volume = 1.0f }
                    }
                    _sleepTimerState.value = SleepTimerUiState(
                        isActive = false,
                        remainingMillis = 0L,
                        isEndOfTrackMode = false,
                        selectedMinutes = minutes
                    )
                    break
                } else if (remaining <= 5_000L) {
                    // Smooth 5-second fade-out from 1.0f to 0.0f
                    player?.let { p ->
                        if (p.isPlaying) {
                            val fraction = (remaining.toFloat() / 5_000f).coerceIn(0f, 1f)
                            runCatching { p.volume = fraction }
                        }
                    }
                    delay(250L)
                } else {
                    player?.let { p -> runCatching { p.volume = 1.0f } }
                    delay(1000L)
                }
            }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        player?.let { p -> runCatching { p.volume = 1.0f } }
        _sleepTimerState.value = SleepTimerUiState(
            isActive = true,
            remainingMillis = 0L,
            isEndOfTrackMode = true,
            selectedMinutes = _sleepTimerState.value.selectedMinutes
        )
    }

    fun addFiveMinutesToSleepTimer() {
        if (_sleepTimerState.value.isActive && !_sleepTimerState.value.isEndOfTrackMode) {
            val extensionMs = 5 * 60_000L
            sleepTimerEndTimeElapsedMs += extensionMs
            val remaining = (sleepTimerEndTimeElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            _sleepTimerState.value = _sleepTimerState.value.copy(
                remainingMillis = remaining,
                selectedMinutes = _sleepTimerState.value.selectedMinutes + 5
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        player?.let { p -> runCatching { p.volume = 1.0f } }
        _sleepTimerState.value = SleepTimerUiState(
            isActive = false,
            remainingMillis = 0L,
            isEndOfTrackMode = false,
            selectedMinutes = _sleepTimerState.value.selectedMinutes
        )
    }

    // ------------------------------------------------
    // PLAY TOGETHER SYNC BRIDGE
    // ------------------------------------------------

    private fun setupTogetherSyncBridge() {
        MeowsicTogetherEngine.onRemoteSyncCommand = { cmd ->
            handleRemoteSyncCommand(cmd)
        }
        MeowsicTogetherEngine.onHostInitialSyncRequired = {
            viewModelScope.launch(Dispatchers.Main) {
                broadcastCurrentPlaybackToRoom()
            }
        }
    }

    private fun broadcastCurrentPlaybackToRoom() {
        if (!MeowsicTogetherEngine.isHostInRoom()) return
        val current = _currentSong.value ?: return
        if (current.id.startsWith(MeowsicTogetherEngine.GUEST_CMD_PREFIX) ||
            current.id.equals("cmd", ignoreCase = true) ||
            (current.title.equals("cmd", ignoreCase = true) && current.artist.equals("meowsic", ignoreCase = true))
        ) {
            return
        }
        val p = player ?: return
        val currentPos = p.currentPosition.coerceAtLeast(0L)
        val dur = p.duration.coerceAtLeast(0L)
        val upcomingQueue = _queue.value.drop(_currentIndex.value + 1).take(50).filterNot {
            it.id.startsWith(MeowsicTogetherEngine.GUEST_CMD_PREFIX) ||
            it.id.equals("cmd", ignoreCase = true) ||
            (it.title.equals("cmd", ignoreCase = true) && it.artist.equals("meowsic", ignoreCase = true))
        }.map { qSong ->
            TrackInfo(
                id = qSong.id,
                title = qSong.title,
                artist = qSong.artist,
                thumbnail = qSong.thumbnailUrl,
                duration = 0L
            )
        }
        lastBroadcastTrackId = current.id
        MeowsicTogetherEngine.broadcastTrackChange(
            track = TrackInfo(
                id = current.id,
                title = current.title,
                artist = current.artist,
                thumbnail = current.thumbnailUrl,
                duration = dur
            ),
            queue = upcomingQueue,
            positionMs = currentPos
        )
        if (p.isPlaying) {
            MeowsicTogetherEngine.broadcastPlay(current.id, currentPos)
        } else {
            MeowsicTogetherEngine.broadcastPause(current.id, currentPos)
        }
    }

    private fun handleRemoteSyncCommand(command: RemoteSyncCommand) {
        if (!MeowsicTogetherEngine.isGuestInRoom() &&
            command !is RemoteSyncCommand.BufferComplete &&
            command !is RemoteSyncCommand.HostPlayParticipantTrack &&
            command !is RemoteSyncCommand.HostExecuteGuestControl
        ) {
            return
        }
        viewModelScope.launch(Dispatchers.Main) {
            when (command) {
                is RemoteSyncCommand.HostExecuteGuestControl -> {
                    if (MeowsicTogetherEngine.isHostInRoom()) {
                        when (command.command) {
                            "play" -> player?.play()
                            "pause" -> player?.pause()
                            "next" -> playNext(auto = false)
                            "prev" -> playPrevious()
                            "seek" -> seekTo(command.seekPositionMs)
                        }
                    }
                }
                is RemoteSyncCommand.HostPlayParticipantTrack -> {
                    if (MeowsicTogetherEngine.isHostInRoom()) {
                        if (MeowsicTogetherEngine.isControlCommandTrack(command.track) ||
                            MeowsicTogetherEngine.isControlCommandId(command.track.id)
                        ) {
                            return@launch
                        }
                        val targetSong = Song(
                            id = command.track.id,
                            title = command.track.title.ifEmpty { "Requested Song" },
                            artist = command.track.artist.ifEmpty { command.requestedBy.ifEmpty { "Participant" } },
                            thumbnailUrl = command.track.thumbnail
                        )
                        playSong(targetSong)
                    }
                }
                is RemoteSyncCommand.ChangeTrack -> {
                    if (MeowsicTogetherEngine.isControlCommandTrack(command.track) ||
                        MeowsicTogetherEngine.isControlCommandId(command.track.id)
                    ) {
                        return@launch
                    }
                    isApplyingRemoteSync = true
                    try {
                        val track = command.track
                        val targetSong = Song(
                            id = track.id,
                            title = track.title.ifEmpty { "Syncing Track" },
                            artist = track.artist.ifEmpty { "Live Sync" },
                            thumbnailUrl = track.thumbnail
                        )
                        pendingGuestBufferTrackId = track.id
                        pendingGuestBufferRevision = command.revision
                        pendingPlayAfterBuffer = command.shouldPlay
                        if (command.positionMs > 1000L) {
                            pendingTargetPositionMs = command.positionMs
                        }

                        if (_currentSong.value?.id != targetSong.id) {
                            playSong(targetSong)
                        } else {
                            val p = player
                            if (p != null && p.playbackState == Player.STATE_READY) {
                                if (command.positionMs > 0L && abs(p.currentPosition - command.positionMs) > 1200L) {
                                    p.seekTo(command.positionMs)
                                    _playbackPosition.value = command.positionMs
                                }
                                MeowsicTogetherEngine.sendBufferReady(track.id, command.revision)
                                pendingGuestBufferTrackId = null
                                if (command.shouldPlay) {
                                    p.play()
                                }
                            }
                        }
                    } finally {
                        delay(300L)
                        isApplyingRemoteSync = false
                    }
                }

                is RemoteSyncCommand.Play -> {
                    if (MeowsicTogetherEngine.isControlCommandId(command.trackId)) {
                        return@launch
                    }
                    isApplyingRemoteSync = true
                    try {
                        val p = player
                        val cur = _currentSong.value
                        if (command.trackId.isNotBlank() && cur?.id != command.trackId) {
                            val newSong = Song(
                                id = command.trackId,
                                title = "Syncing Track",
                                artist = "Live Sync",
                                thumbnailUrl = ""
                            )
                            pendingPlayAfterBuffer = true
                            playSong(newSong)
                        } else if (p != null) {
                            val currentPos = p.currentPosition.coerceAtLeast(0L)
                            val targetPos = command.positionMs.coerceAtLeast(0L)
                            if (abs(currentPos - targetPos) > 1200L) {
                                p.seekTo(targetPos)
                                _playbackPosition.value = targetPos
                            }
                            p.play()
                        }
                    } finally {
                        delay(300L)
                        isApplyingRemoteSync = false
                    }
                }

                is RemoteSyncCommand.Pause -> {
                    if (MeowsicTogetherEngine.isControlCommandId(command.trackId)) {
                        return@launch
                    }
                    isApplyingRemoteSync = true
                    try {
                        val p = player
                        if (p != null) {
                            val currentPos = p.currentPosition.coerceAtLeast(0L)
                            val targetPos = command.positionMs.coerceAtLeast(0L)
                            if (abs(currentPos - targetPos) > 1200L) {
                                p.seekTo(targetPos)
                                _playbackPosition.value = targetPos
                            }
                            p.pause()
                        }
                    } finally {
                        delay(300L)
                        isApplyingRemoteSync = false
                    }
                }

                is RemoteSyncCommand.Seek -> {
                    if (MeowsicTogetherEngine.isControlCommandId(command.trackId)) {
                        return@launch
                    }
                    isApplyingRemoteSync = true
                    try {
                        val p = player
                        if (p != null) {
                            p.seekTo(command.positionMs.coerceAtLeast(0L))
                            _playbackPosition.value = command.positionMs.coerceAtLeast(0L)
                        }
                    } finally {
                        delay(300L)
                        isApplyingRemoteSync = false
                    }
                }

                is RemoteSyncCommand.BufferComplete -> {
                    if (MeowsicTogetherEngine.isControlCommandId(command.trackId)) {
                        return@launch
                    }
                    if (MeowsicTogetherEngine.isHostInRoom()) {
                        val p = player
                        val cur = _currentSong.value
                        if (p != null && cur != null && cur.id == command.trackId && p.isPlaying) {
                            MeowsicTogetherEngine.broadcastPlay(cur.id, p.currentPosition.coerceAtLeast(0L))
                        }
                    } else if (MeowsicTogetherEngine.isGuestInRoom()) {
                        val cur = _currentSong.value
                        if (cur != null && cur.id == command.trackId) {
                            val p = player
                            if (p != null && p.playbackState == Player.STATE_READY) {
                                p.play()
                            } else {
                                pendingPlayAfterBuffer = true
                            }
                        }
                    }
                }

                is RemoteSyncCommand.FullSync -> {
                    val track = command.track
                    if (track != null && (MeowsicTogetherEngine.isControlCommandTrack(track) || MeowsicTogetherEngine.isControlCommandId(track.id))) {
                        return@launch
                    }
                    isApplyingRemoteSync = true
                    try {
                        val elapsed = if (command.isPlaying && command.lastUpdateMs > 0L) {
                            (System.currentTimeMillis() - command.lastUpdateMs).coerceIn(0L, 10_000L)
                        } else 0L
                        val compensatedPos = (command.positionMs + elapsed).coerceAtLeast(0L)

                        if (track != null && track.id.isNotBlank()) {
                            val cur = _currentSong.value
                            if (cur?.id != track.id) {
                                val newSong = Song(
                                    id = track.id,
                                    title = track.title.ifEmpty { "Syncing Track" },
                                    artist = track.artist.ifEmpty { "Live Sync" },
                                    thumbnailUrl = track.thumbnail
                                )
                                pendingGuestBufferTrackId = track.id
                                pendingGuestBufferRevision = command.revision
                                pendingPlayAfterBuffer = command.isPlaying
                                if (compensatedPos > 1000L) {
                                    pendingTargetPositionMs = compensatedPos
                                }
                                playSong(newSong)
                            } else {
                                val p = player
                                if (p != null) {
                                    if (abs(p.currentPosition - compensatedPos) > 1200L) {
                                        p.seekTo(compensatedPos)
                                        _playbackPosition.value = compensatedPos
                                    }
                                    if (command.isPlaying) {
                                        p.play()
                                    } else {
                                        p.pause()
                                    }
                                }
                            }
                        }
                    } finally {
                        delay(300L)
                        isApplyingRemoteSync = false
                    }
                }

                is RemoteSyncCommand.SetVolume -> {
                    if (MeowsicTogetherEngine.state.value.followHostVolume) {
                        player?.let { p ->
                            runCatching { p.volume = command.volume.coerceIn(0f, 1f) }
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        suggestionJob?.cancel()
        playSongJob?.cancel()
        playbackJob?.cancel()
        radioQueueJob?.cancel()
        sleepTimerJob?.cancel()
        player?.let { p -> runCatching { p.volume = 1.0f } }
        stopProgressTracker()
        _liveSongSuggestions.value = emptyList()
        _searchSuggestions.value = emptyList()
        PlaybackCallbacks.onNext = null
        PlaybackCallbacks.onPrevious = null
        PlaybackCallbacks.onToggle = null
        PlaybackCallbacks.onSelect = null
        MeowsicTogetherEngine.onRemoteSyncCommand = null
        MeowsicTogetherEngine.onHostInitialSyncRequired = null
        MeowsicTogetherEngine.onRemotePlaybackAction = null
        MeowsicTogetherEngine.onRemoteSyncState = null
        MeowsicTogetherEngine.onRemoteJoinApproved = null
        player?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        player = null
        Log.d(TAG, "SearchViewModel cleared and MediaController released")
        super.onCleared()
    }
}

internal data class QueueMutationResult(
    val queue: List<Song>,
    val currentIndex: Int,
    val nextIndex: Int
)

internal fun computeQueuePlayNext(
    existingQueue: List<Song>,
    currentIndex: Int,
    currentSong: Song?,
    newSong: Song
): QueueMutationResult {
    if (existingQueue.isEmpty()) {
        return if (currentSong != null) {
            QueueMutationResult(
                queue = listOf(currentSong, newSong),
                currentIndex = 0,
                nextIndex = 1
            )
        } else {
            QueueMutationResult(
                queue = listOf(newSong),
                currentIndex = 0,
                nextIndex = 0
            )
        }
    }
    val safeCurrentIdx = currentIndex.coerceIn(0, existingQueue.lastIndex)
    val mutable = existingQueue.toMutableList()
    var i = mutable.lastIndex
    while (i > safeCurrentIdx) {
        if (mutable[i].id == newSong.id) {
            mutable.removeAt(i)
        }
        i--
    }
    val insertIdx = (safeCurrentIdx + 1).coerceIn(0, mutable.size)
    mutable.add(insertIdx, newSong)
    return QueueMutationResult(
        queue = mutable,
        currentIndex = safeCurrentIdx,
        nextIndex = insertIdx
    )
}

internal fun computeQueueAppend(
    existingQueue: List<Song>,
    currentIndex: Int,
    currentSong: Song?,
    newSongs: List<Song>
): QueueMutationResult {
    if (newSongs.isEmpty()) {
        val safeIdx = if (existingQueue.isEmpty()) -1 else currentIndex.coerceIn(0, existingQueue.lastIndex)
        return QueueMutationResult(existingQueue, safeIdx, safeIdx)
    }
    if (existingQueue.isEmpty()) {
        return if (currentSong != null) {
            val combined = listOf(currentSong) + newSongs
            QueueMutationResult(
                queue = combined,
                currentIndex = 0,
                nextIndex = 1.coerceAtMost(combined.lastIndex)
            )
        } else {
            QueueMutationResult(
                queue = newSongs,
                currentIndex = 0,
                nextIndex = 0
            )
        }
    }
    val safeCurrentIdx = currentIndex.coerceIn(0, existingQueue.lastIndex)
    val combined = existingQueue + newSongs
    return QueueMutationResult(
        queue = combined,
        currentIndex = safeCurrentIdx,
        nextIndex = (safeCurrentIdx + 1).coerceIn(0, combined.lastIndex)
    )
}

internal fun shouldIgnorePlaybackEnded(
    isSwitchingTrack: Boolean,
    durationMs: Long,
    positionMs: Long
): Boolean {
    return isSwitchingTrack || (durationMs > 5_000L && positionMs < 1_500L)
}

internal fun shouldAttemptPlaybackRetry(
    trackId: String?,
    retriedVideoId: String?
): Boolean {
    return !trackId.isNullOrBlank() && retriedVideoId != trackId
}
