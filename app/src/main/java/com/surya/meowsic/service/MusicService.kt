package com.surya.meowsic.service

import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.surya.meowsic.MainActivity
import com.surya.meowsic.R
import com.surya.meowsic.data.audio.MeowsicEqualizerEngine
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.local.entities.SongEntity
import com.surya.meowsic.data.stream.YouTubeStreamResolver
import com.surya.meowsic.domain.Song
import com.surya.meowsic.player.MeowsicAudioCache
import com.surya.meowsic.player.MeowsicStreamCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import com.surya.meowsic.widget.MeowsicWidgetActions as Actions
import com.surya.meowsic.widget.MeowsicWidgetManager
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.together.MeowsicTogetherEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class ServiceQueueSnapshot(
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val repeatModeName: String = "OFF",
    val isShuffle: Boolean = false,
    val podcast: Boolean = false,
    val source: String? = null
) {
    val current get() = queue.getOrNull(currentIndex)
    val revision: Long by lazy {
        queue.fold(if (podcast) 3L else 1L) { hash, song ->
            song.id.fold(hash * 31) { h, char -> h * 31 + char.code }
        }
    }

    fun accepts(index: Int, id: String?, version: Long) =
        version == revision && id != null && queue.getOrNull(index)?.id == id
}

object PlaybackCallbacks {
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
    var onToggle: (() -> Unit)? = null
    var onSelect: ((ServiceQueueSnapshot, Int) -> Unit)? = null
    var cancelPending: (() -> Unit)? = null
    var widgetAction: ((Intent) -> Job?)? = null
    val snapshots = MutableStateFlow(ServiceQueueSnapshot())
    var queueSnapshot: ServiceQueueSnapshot
        get() = snapshots.value
        set(value) { snapshots.value = value }
}

internal fun resolveServiceStepIndex(
    snapshot: ServiceQueueSnapshot,
    forward: Boolean,
    automatic: Boolean = true,
    randomIndexProvider: (List<Int>) -> Int = { it.random() },
): Int? {
    val size = snapshot.queue.size
    if (size == 0) return null
    val currentIdx = snapshot.currentIndex.coerceIn(0, size - 1)
    if (automatic && forward && snapshot.repeatModeName == "ONE") return currentIdx
    if (snapshot.isShuffle && size > 1) {
        val candidates = (0 until size).filter { it != currentIdx }
        if (candidates.isNotEmpty()) return randomIndexProvider(candidates)
    }
    return if (forward) {
        when {
            currentIdx + 1 < size -> currentIdx + 1
            !automatic || snapshot.repeatModeName == "ALL" -> 0
            else -> null
        }
    } else {
        when {
            currentIdx - 1 >= 0 -> currentIdx - 1
            snapshot.repeatModeName == "ALL" -> size - 1
            else -> 0
        }
    }
}

class MusicService : MediaSessionService() {

    companion object {
        private const val TAG = "MeowsicMusicService"
        const val CMD_TOGGLE_FAVOURITE = "com.surya.meowsic.CMD_TOGGLE_FAVOURITE"
        const val CMD_TOGGLE_SHUFFLE = "com.surya.meowsic.CMD_TOGGLE_SHUFFLE"
    }

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var serviceAdvanceJob: Job? = null
    private val playbackError = kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
        Log.w(TAG, "Unable to load requested music", error)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val favouriteToggleMutex = Mutex()
    private var likedObserverJob: Job? = null
    private var observedMediaId: String? = null
    private var activeTrackId: String? = null
    private val retriedTrackIds = mutableSetOf<String>()
    private var currentIsFavourite: Boolean = false
    private var currentIsShuffle: Boolean = false

    private val sessionCallback = object : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val availableSessionCommands =
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(SessionCommand(CMD_TOGGLE_FAVOURITE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
                    .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(availableSessionCommands)
                .build()
        }

        @OptIn(UnstableApi::class)
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val updated = mediaItems.map { item ->
                val uriStr = item.localConfiguration?.uri?.toString().orEmpty()
                if (uriStr.startsWith("http", ignoreCase = true) &&
                    item.mediaId.isNotBlank() &&
                    item.localConfiguration?.customCacheKey.isNullOrBlank()
                ) {
                    val key = buildSongCacheKey(item.mediaId, uriStr) ?: item.mediaId
                    item.buildUpon().setCustomCacheKey(key).build()
                } else {
                    item
                }
            }.toMutableList()
            return Futures.immediateFuture(updated)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                CMD_TOGGLE_FAVOURITE -> {
                    handleToggleFavourite(session)
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                CMD_TOGGLE_SHUFFLE -> {
                    handleToggleShuffle(session)
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        MeowsicEqualizerEngine.init(this)
        if (PlaybackCallbacks.queueSnapshot.current == null) {
            PlaybackCallbacks.queueSnapshot = MeowsicCacheManager.restoredQueue(this)
        }
        PlaybackCallbacks.widgetAction = ::widgetAction
        PlaybackCallbacks.cancelPending = { serviceAdvanceJob?.cancel() }
        serviceScope.launch(Dispatchers.IO) {
            PlaybackCallbacks.snapshots.collect { snapshot ->
                MeowsicCacheManager.saveQueue(this@MusicService, snapshot)
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val lockedSpeedControl = DefaultLivePlaybackSpeedControl.Builder()
            .setFallbackMinPlaybackSpeed(1.0f)
            .setFallbackMaxPlaybackSpeed(1.0f)
            .build()

        // Inject exact per-URL User-Agent & Accept headers via ResolvingDataSource as the upstream
        // of SimpleCache, and route local file:// / content:// URIs cleanly around CacheDataSource.
        val upstreamHttpFactory = DataSource.Factory {
            val baseHttp = DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(6_000)
                .setReadTimeoutMs(6_000)
                .setAllowCrossProtocolRedirects(true)
                .setUserAgent(null)
                .createDataSource()

            ResolvingDataSource(baseHttp) { dataSpec ->
                val url = dataSpec.uri.toString()
                val matchedUa = YouTubeStreamResolver.getUserAgentForUrl(url)
                val headers = dataSpec.httpRequestHeaders.toMutableMap().apply {
                    put("User-Agent", matchedUa)
                    put("Accept", "*/*")
                }
                dataSpec.buildUpon()
                    .setHttpRequestHeaders(headers)
                    .build()
            }
        }

        val cacheDataSourceFactory = MeowsicAudioCache.buildCacheDataSourceFactory(
            context = this,
            upstreamFactory = upstreamHttpFactory,
            cacheKeyFactory = { dataSpec ->
                val uriStr = dataSpec.uri.toString()
                dataSpec.key
                    ?: buildSongCacheKey(YouTubeStreamResolver.getVideoIdForUrl(uriStr), uriStr)
                    ?: uriStr
            }
        )

        val dynamicDataSourceFactory = DefaultDataSource.Factory(this, cacheDataSourceFactory)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dynamicDataSourceFactory)

        val fastAudioLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                60_000,
                180_000,
                500,
                1_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(fastAudioLoadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLivePlaybackSpeedControl(lockedSpeedControl)
            .build()
            .apply {
                skipSilenceEnabled = false
                setPlaybackParameters(PlaybackParameters.DEFAULT)
                addListener(object : Player.Listener {
                    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                        if (playbackParameters.speed != 1.0f || playbackParameters.pitch != 1.0f) {
                            setPlaybackParameters(PlaybackParameters.DEFAULT)
                        }
                    }

                    override fun onEvents(player: Player, events: Player.Events) {
                        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_PLAYBACK_STATE_CHANGED)) {
                            history.sample(PlaybackCallbacks.queueSnapshot, player.currentMediaItem?.mediaId, player.isPlaying)
                            sampleMusic(player)
                        }
                        publishPlayback()
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        progressJob?.cancel()
                        if (isPlaying) progressJob = serviceScope.launch {
                            while (isActive) {
                                delay(15_000)
                                history.sample(PlaybackCallbacks.queueSnapshot, currentMediaItem?.mediaId, isPlaying)
                                exoPlayer?.let { sampleMusic(it) }
                                publishPlayback()
                            }
                        }
                        if (isPlaying) {
                            acquireWifiLock()
                        } else {
                            releaseWifiLock()
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            history.sample(PlaybackCallbacks.queueSnapshot, currentMediaItem?.mediaId, false, restart = true)
                            exoPlayer?.let { sampleMusic(it, ended = true) }
                        }
                        if (playbackState == Player.STATE_READY) {
                            retriedTrackIds.clear()
                            val params = playbackParameters
                            if (params.speed != 1.0f || params.pitch != 1.0f) {
                                setPlaybackParameters(PlaybackParameters.DEFAULT)
                            }
                        } else if (playbackState == Player.STATE_ENDED && PlaybackCallbacks.onNext == null) {
                            // UI Activity is destroyed in the background — advance queue inside serviceScope.
                            if (serviceAdvanceJob?.isActive != true) advanceQueueInService(forward = true, automatic = true)
                        }
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int
                    ) {
                        if (reason == Player.DISCONTINUITY_REASON_SEEK) MeowsicRecommendationEngine.playback.seek()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val nextId = mediaItem?.mediaId
                        MeowsicRecommendationEngine.playback.transition(nextId)
                        if (nextId != activeTrackId) {
                            activeTrackId = nextId
                            retriedTrackIds.clear()
                        }
                        if (playbackParameters.speed != 1.0f || playbackParameters.pitch != 1.0f) {
                            setPlaybackParameters(PlaybackParameters.DEFAULT)
                        }
                        val snapshot = PlaybackCallbacks.queueSnapshot
                        observeLikedStateForMediaId(nextId.takeUnless { snapshot.podcast })
                        val song = snapshot.current
                        if (song != null && song.id == nextId && !snapshot.podcast) {
                            serviceScope.launch(Dispatchers.IO) {
                                MeowsicCacheManager.recordSongPlayed(this@MusicService, song)
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        exoPlayer?.let { sampleMusic(it, failed = true) }
                        val httpCode = generateSequence(error.cause) { it.cause }
                            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                            .firstOrNull()
                            ?.responseCode
                        val failingItem = currentMediaItem
                        val trackId = failingItem?.mediaId.orEmpty()
                        val customKey = failingItem?.localConfiguration?.customCacheKey
                        val streamUrl = failingItem?.localConfiguration?.uri?.toString().orEmpty()

                        if (httpCode == 403 || httpCode == 410 ||
                            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                        ) {
                            // Evict stale SimpleCache chunks & URL resolver entries before recovery retry runs.
                            val inferredKey = buildSongCacheKey(trackId, streamUrl)
                            MeowsicAudioCache.removeResource(this@MusicService, customKey)
                            MeowsicAudioCache.removeResource(this@MusicService, inferredKey)
                            MeowsicAudioCache.removeResource(this@MusicService, trackId)
                            MeowsicAudioCache.removeResource(this@MusicService, streamUrl)
                            if (trackId.isNotBlank()) {
                                MeowsicStreamCache.invalidate(trackId)
                                YouTubeStreamResolver.invalidateCache(trackId)
                            }
                            if (streamUrl.isNotBlank()) YouTubeStreamResolver.invalidateCache(streamUrl)

                            // If no UI controller owns the retry callback, recover once cleanly in-service.
                            val resumePosMs = currentPosition.coerceAtLeast(0L)
                            if (PlaybackCallbacks.onNext == null && serviceAdvanceJob?.isActive != true &&
                                failingItem != null &&
                                trackId.isNotBlank() &&
                                retriedTrackIds.add(trackId)
                            ) {
                                serviceAdvanceJob = serviceScope.launch(playbackError) {
                                    val freshUrl = withContext(Dispatchers.IO) {
                                        YouTubeStreamResolver.resolveAudioStream(
                                            videoIdOrUrl = trackId,
                                            forceRefresh = true,
                                            forceFallback = true
                                        )
                                    }
                                    if (isActive && currentMediaItem == failingItem && !freshUrl.isNullOrBlank()) {
                                        val nextCacheKey = buildSongCacheKey(trackId, freshUrl) ?: trackId
                                        val rebuilt = failingItem.buildUpon()
                                            .setUri(Uri.parse(freshUrl))
                                            .setCustomCacheKey(nextCacheKey)
                                            .apply {
                                                YouTubeStreamResolver.getMimeTypeForUrl(freshUrl)?.let { setMimeType(it) }
                                            }
                                            .build()
                                        setMediaItem(rebuilt, resumePosMs)
                                        prepare()
                                        play()
                                    }
                                }
                            }
                        }
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        updateNotificationCustomLayout(
                            isFavourite = currentIsFavourite,
                            isShuffle = shuffleModeEnabled
                        )
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        MeowsicEqualizerEngine.attachToAudioSession(audioSessionId)
                    }
                })
            }

        this.exoPlayer = exoPlayer
        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            MeowsicEqualizerEngine.attachToAudioSession(exoPlayer.audioSessionId)
        }

        // ForwardingPlayer ensures Next/Previous buttons are always enabled in the
        // Android notification & lockscreen and route directly to SearchViewModel's
        // YouTube stream queue resolver.
        val forwardingPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun seekToNext() {
                PlaybackCallbacks.onNext?.invoke() ?: advanceQueueInService(forward = true)
            }

            override fun seekToNextMediaItem() {
                PlaybackCallbacks.onNext?.invoke() ?: advanceQueueInService(forward = true)
            }

            override fun seekToPrevious() {
                PlaybackCallbacks.onPrevious?.invoke() ?: advanceQueueInService(forward = false)
            }

            override fun seekToPreviousMediaItem() {
                PlaybackCallbacks.onPrevious?.invoke() ?: advanceQueueInService(forward = false)
            }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val initialShuffle = exoPlayer.shuffleModeEnabled
        val initialCustomLayout = buildCustomLayout(
            isFavourite = false,
            isShuffle = initialShuffle
        )

        ensureMediaNotificationChannel()
        setListener(object : Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                Log.w(TAG, "Foreground service start blocked by OS; playback will resume on next interaction")
            }
        })
        setMediaNotificationProvider(MeowsicMediaNotificationProvider(this))

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .setCustomLayout(initialCustomLayout)
            .build()

        updateNotificationCustomLayout(
            isFavourite = false,
            isShuffle = initialShuffle
        )
    }

    private fun handleToggleFavourite(session: MediaSession) {
        if (PlaybackCallbacks.queueSnapshot.podcast) return
        val activePlayer = session.player
        val currentItem = activePlayer.currentMediaItem ?: return
        val mediaId = currentItem.mediaId
        if (mediaId.isBlank()) return

        val metadata = currentItem.mediaMetadata
        val durationMs = activePlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        val songEntity = SongEntity(
            songId = mediaId,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
            thumbnailUrl = metadata.artworkUri?.toString().orEmpty(),
            duration = formatDurationMs(durationMs),
            durationMs = durationMs
        )

        serviceScope.launch {
            val newFav = favouriteToggleMutex.withLock {
                withContext(Dispatchers.IO) {
                    val likedDao = MeowsicDatabase.getInstance(this@MusicService).likedSongDao()
                    if (likedDao.isLikedDirect(mediaId)) {
                        likedDao.unlikeSong(mediaId)
                        false
                    } else {
                        likedDao.likeSong(songEntity)
                        true
                    }
                }
            }
            if (exoPlayer?.currentMediaItem?.mediaId == mediaId) {
                updateNotificationCustomLayout(
                    isFavourite = newFav,
                    isShuffle = exoPlayer?.shuffleModeEnabled ?: currentIsShuffle
                )
            }
        }
    }

    private fun handleToggleShuffle(session: MediaSession) {
        val targetPlayer = exoPlayer ?: session.player
        val newShuffle = !targetPlayer.shuffleModeEnabled
        targetPlayer.shuffleModeEnabled = newShuffle
        updateNotificationCustomLayout(
            isFavourite = currentIsFavourite,
            isShuffle = newShuffle
        )
    }

    private fun observeLikedStateForMediaId(mediaId: String?) {
        val cleanId = mediaId?.takeIf { it.isNotBlank() }
        if (cleanId == null) {
            observedMediaId = null
            likedObserverJob?.cancel()
            likedObserverJob = null
            updateNotificationCustomLayout(
                isFavourite = false,
                isShuffle = exoPlayer?.shuffleModeEnabled ?: currentIsShuffle
            )
            return
        }
        if (cleanId == observedMediaId && likedObserverJob?.isActive == true) {
            return
        }
        observedMediaId = cleanId
        likedObserverJob?.cancel()
        likedObserverJob = serviceScope.launch {
            MeowsicDatabase.getInstance(this@MusicService)
                .likedSongDao()
                .isLiked(cleanId)
                .collectLatest { isLiked ->
                    if (observedMediaId == cleanId) {
                        updateNotificationCustomLayout(
                            isFavourite = isLiked,
                            isShuffle = exoPlayer?.shuffleModeEnabled ?: currentIsShuffle
                        )
                    }
                }
        }
    }

    private fun buildCustomLayout(isFavourite: Boolean, isShuffle: Boolean): List<CommandButton> {
        val favButton = CommandButton.Builder()
            .setSessionCommand(SessionCommand(CMD_TOGGLE_FAVOURITE, Bundle.EMPTY))
            .setIconResId(
                if (isFavourite) R.drawable.ic_notif_star_filled
                else R.drawable.ic_notif_star_outline
            )
            .setDisplayName(
                if (isFavourite) "Remove from Favourites"
                else "Add to Favourites"
            )
            .setEnabled(true)
            .build()

        val shuffleButton = CommandButton.Builder()
            .setSessionCommand(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .setIconResId(
                if (isShuffle) R.drawable.ic_notif_shuffle_on
                else R.drawable.ic_notif_shuffle_off
            )
            .setDisplayName(
                if (isShuffle) "Shuffle on"
                else "Shuffle off"
            )
            .setEnabled(true)
            .build()

        return listOf(favButton, shuffleButton)
    }

    private fun updateNotificationCustomLayout(isFavourite: Boolean, isShuffle: Boolean) {
        currentIsFavourite = isFavourite
        publishPlayback()
        currentIsShuffle = isShuffle
        mediaSession?.setCustomLayout(buildCustomLayout(isFavourite, isShuffle))
    }

    private fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    private fun buildSongCacheKey(trackId: String?, uriString: String): String? {
        val cleanId = trackId?.takeIf { it.isNotBlank() } ?: return null
        val itag = runCatching { Uri.parse(uriString).getQueryParameter("itag") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        return if (itag != null) "$cleanId:$itag" else cleanId
    }

    private fun ensureMediaNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channelId = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
            if (nm.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId,
                    "Now Playing",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Meowsic background audio playback controls"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun acquireWifiLock() {
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(WifiManager::class.java)
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(mode, "meowsic:playback_wifi_lock")?.apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        }
    }

    private fun releaseWifiLock() {
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    private fun sampleMusic(player: Player, ended: Boolean = false, failed: Boolean = false) {
        val snapshot = PlaybackCallbacks.queueSnapshot
        val song = snapshot.current?.takeIf { !snapshot.podcast && it.id == player.currentMediaItem?.mediaId }
        MeowsicRecommendationEngine.playback.sample(song, player.isPlaying, player.duration.coerceAtLeast(0),
            snapshot.source, android.os.SystemClock.elapsedRealtime(), System.currentTimeMillis(), ended, failed)
    }

    private val history by lazy { ListeningHistory(MeowsicDatabase.getInstance(this).collectionDao()) }
    private var progressJob: Job? = null

    private fun publishPlayback() {
        val p = exoPlayer ?: return
        MeowsicWidgetManager.playback(p.currentMediaItem?.mediaId, p.isPlaying,
            p.currentPosition.coerceAtLeast(0), p.duration.coerceAtLeast(0))
    }

    private fun widgetAction(intent: Intent): Job? {
        val p = exoPlayer ?: return null
        val snapshot = PlaybackCallbacks.queueSnapshot
        val id = intent.getStringExtra(Actions.EXTRA_ITEM_ID)
        when (intent.action) {
            Actions.ACTION_PLAY_PAUSE -> {
                serviceAdvanceJob?.cancel()
                PlaybackCallbacks.onToggle?.let { it(); return null }
                if (MeowsicTogetherEngine.isGuestInRoom()) {
                    MeowsicTogetherEngine.sendGuestControlCommand(if (p.isPlaying) "pause" else "play")
                } else if (p.currentMediaItem == null || p.playbackState == Player.STATE_IDLE) {
                    return select(snapshot, snapshot.currentIndex)
                } else if (p.playWhenReady && p.playbackState != Player.STATE_ENDED) p.pause()
                else {
                    if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                    p.play()
                }
            }
            Actions.ACTION_NEXT -> PlaybackCallbacks.onNext?.invoke() ?: return advanceQueueInService(true)
            Actions.ACTION_PREV -> PlaybackCallbacks.onPrevious?.invoke() ?: return advanceQueueInService(false)
            Actions.ACTION_TOGGLE_FAVOURITE -> {
                if (snapshot.podcast || id != snapshot.current?.id) return null
                if (id == p.currentMediaItem?.mediaId) mediaSession?.let(::handleToggleFavourite)
                else if (p.currentMediaItem == null) return serviceScope.launch {
                    val song = snapshot.current ?: return@launch
                    favouriteToggleMutex.withLock {
                        com.surya.meowsic.data.repository.LibraryRepository(
                            MeowsicDatabase.getInstance(this@MusicService)
                        ).toggleLike(song)
                    }
                }
            }
            Actions.ACTION_PLAY_QUEUE_ITEM -> {
                val index = intent.getIntExtra(Actions.EXTRA_QUEUE_INDEX, -1)
                if (snapshot.accepts(index, id, intent.getLongExtra(Actions.REVISION, 0))) return select(snapshot, index)
            }
            Actions.ACTION_PLAY_QUICK_MIX -> {
                serviceAdvanceJob?.cancel()
                return serviceScope.launch(playbackError) {
                    val songs = MeowsicWidgetManager.tracks(this@MusicService, id ?: return@launch)
                    if (songs.isNotEmpty() && isActive) {
                        serviceAdvanceJob = null
                        select(ServiceQueueSnapshot(songs, 0, source = id.takeUnless { it.startsWith("top:") }), 0)?.join()
                    }
                }.also { serviceAdvanceJob = it }
            }
        }
        return null
    }

    private fun advanceQueueInService(forward: Boolean, automatic: Boolean = false): Job? {
        if (MeowsicTogetherEngine.isGuestInRoom()) {
            if (!automatic) MeowsicTogetherEngine.sendGuestControlCommand(if (forward) "next" else "prev")
            return null
        }
        val snapshot = PlaybackCallbacks.queueSnapshot
        val index = resolveServiceStepIndex(snapshot, forward, automatic) ?: return null
        return select(snapshot, index, manual = !automatic)
    }

    private fun select(snapshot: ServiceQueueSnapshot, nextIndex: Int, manual: Boolean = true): Job? {
        val nextSong = snapshot.queue.getOrNull(nextIndex) ?: return null
        serviceAdvanceJob?.cancel()
        PlaybackCallbacks.onSelect?.let { it(snapshot, nextIndex); return null }
        if (MeowsicTogetherEngine.isGuestInRoom()) return null
        return serviceScope.launch(playbackError) {
            val activePlayer = exoPlayer ?: return@launch
            val (resolvedUri, streamUrl) = withContext(Dispatchers.IO) {
                MeowsicDownloadManager.init(this@MusicService)
                val localUri = MeowsicDownloadManager.getLocalAudioUri(nextSong.id)
                if (localUri != null) {
                    localUri to null
                } else {
                    val url = MeowsicStreamCache.getOrResolve(nextSong.id) { id ->
                        YouTubeStreamResolver.resolveAudioUrl(id, forceRefresh = false)
                    } ?: YouTubeStreamResolver.resolveAudioStream(
                        videoIdOrUrl = nextSong.id,
                        forceRefresh = true,
                        forceFallback = true
                    )
                    if (url.isNullOrBlank()) null to null else Uri.parse(url) to url
                }
            }
            if (resolvedUri == null) {
                Log.w(TAG, "Service queue advance failed to resolve stream for ${nextSong.id}")
                return@launch
            }
            val metadata = MediaMetadata.Builder()
                .setTitle(nextSong.title)
                .setArtist(nextSong.artist)
                .setExtras(Bundle().apply { putBoolean("meowsic_podcast", snapshot.podcast) })
                .setArtworkUri(nextSong.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
                .build()
            val item = MediaItem.Builder()
                .setUri(resolvedUri)
                .setMediaId(nextSong.id)
                .setMediaMetadata(metadata)
                .apply {
                    if (streamUrl != null) {
                        setCustomCacheKey(nextSong.id)
                        YouTubeStreamResolver.getMimeTypeForUrl(streamUrl)?.let { setMimeType(it) }
                    }
                }
                .build()
            if (!isActive) return@launch
            activePlayer.setPlaybackParameters(PlaybackParameters.DEFAULT)
            PlaybackCallbacks.onSelect?.let { it(snapshot, nextIndex); return@launch }
            MeowsicRecommendationEngine.playback.requested(nextSong.id.takeIf { manual && !snapshot.podcast })
            PlaybackCallbacks.queueSnapshot = snapshot.copy(currentIndex = nextIndex)
            activePlayer.setMediaItem(item, true)
            activePlayer.prepare()
            activePlayer.play()
        }.also { serviceAdvanceJob = it }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        val isActivelyPlaying = p != null && p.playWhenReady &&
            p.playbackState != Player.STATE_IDLE &&
            p.playbackState != Player.STATE_ENDED
        if (!isActivelyPlaying) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        MeowsicRecommendationEngine.playback.sample(null, false, 0, null,
            android.os.SystemClock.elapsedRealtime(), System.currentTimeMillis(), stop = true)
        history.sample(PlaybackCallbacks.queueSnapshot, null, false)
        releaseWifiLock()
        serviceAdvanceJob?.cancel()
        MeowsicEqualizerEngine.releaseEffects()
        likedObserverJob?.cancel()
        likedObserverJob = null
        observedMediaId = null
        PlaybackCallbacks.widgetAction = null
        PlaybackCallbacks.cancelPending = null
        MeowsicWidgetManager.playback(null, false, 0, 0)
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }

    @UnstableApi
    private inner class MeowsicMediaNotificationProvider(
        context: Context
    ) : DefaultMediaNotificationProvider(context) {
        override fun getMediaButtons(
            session: MediaSession,
            playerCommands: Player.Commands,
            customLayout: ImmutableList<CommandButton>,
            showPauseButton: Boolean
        ): ImmutableList<CommandButton> {
            val baseButtons = super.getMediaButtons(
                session,
                playerCommands,
                customLayout,
                showPauseButton
            )
            val updated = ImmutableList.builder<CommandButton>()
            for (button in baseButtons) {
                val iconOverride = when (button.playerCommand) {
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> R.drawable.ic_notif_prev_rounded
                    Player.COMMAND_PLAY_PAUSE ->
                        if (showPauseButton) R.drawable.ic_notif_pause_rounded
                        else R.drawable.ic_notif_play_rounded
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> R.drawable.ic_notif_next_rounded
                    else -> button.iconResId
                }
                if (iconOverride != button.iconResId && button.playerCommand != Player.COMMAND_INVALID) {
                    updated.add(
                        CommandButton.Builder()
                            .setPlayerCommand(button.playerCommand)
                            .setDisplayName(button.displayName)
                            .setIconResId(iconOverride)
                            .setEnabled(button.isEnabled)
                            .setExtras(button.extras)
                            .build()
                    )
                } else {
                    updated.add(button)
                }
            }
            return updated.build()
        }
    }
}
