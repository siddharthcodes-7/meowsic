package com.surya.meowsic.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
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
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.local.entities.SongEntity
import com.surya.meowsic.data.stream.YouTubeStreamResolver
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

object PlaybackCallbacks {
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
}

class MusicService : MediaSessionService() {

    companion object {
        const val CMD_TOGGLE_FAVOURITE = "com.surya.meowsic.CMD_TOGGLE_FAVOURITE"
        const val CMD_TOGGLE_SHUFFLE = "com.surya.meowsic.CMD_TOGGLE_SHUFFLE"
    }

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val favouriteToggleMutex = Mutex()
    private var likedObserverJob: Job? = null
    private var observedMediaId: String? = null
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

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val lockedSpeedControl = DefaultLivePlaybackSpeedControl.Builder()
            .setFallbackMinPlaybackSpeed(1.0f)
            .setFallbackMaxPlaybackSpeed(1.0f)
            .build()

        // Dynamically binds the exact per-URL User-Agent directly on DefaultHttpDataSource.Factory
        // for http/https URIs while delegating local file:// URIs to DefaultDataSource.
        val dynamicDataSourceFactory = DataSource.Factory {
            object : DataSource {
                private val transferListeners = mutableListOf<TransferListener>()
                private var activeDelegate: DataSource? = null

                override fun addTransferListener(transferListener: TransferListener) {
                    transferListeners.add(transferListener)
                    activeDelegate?.addTransferListener(transferListener)
                }

                override fun open(dataSpec: DataSpec): Long {
                    val uriString = dataSpec.uri.toString()
                    val delegate: DataSource = if (uriString.startsWith("http", ignoreCase = true)) {
                        val ua = YouTubeStreamResolver.getUserAgentForUrl(uriString)
                        DefaultHttpDataSource.Factory()
                            .setAllowCrossProtocolRedirects(true)
                            .setConnectTimeoutMs(15_000)
                            .setReadTimeoutMs(20_000)
                            .setUserAgent(ua)
                            .createDataSource()
                    } else {
                        DefaultDataSource.Factory(this@MusicService).createDataSource()
                    }
                    transferListeners.forEach { delegate.addTransferListener(it) }
                    activeDelegate = delegate
                    return delegate.open(dataSpec)
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    return activeDelegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
                }

                override fun getUri(): Uri? = activeDelegate?.uri

                override fun getResponseHeaders(): Map<String, List<String>> {
                    return activeDelegate?.responseHeaders ?: emptyMap()
                }

                override fun close() {
                    try {
                        activeDelegate?.close()
                    } finally {
                        activeDelegate = null
                    }
                }
            }
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dynamicDataSourceFactory)

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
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

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            val params = playbackParameters
                            if (params.speed != 1.0f || params.pitch != 1.0f) {
                                setPlaybackParameters(PlaybackParameters.DEFAULT)
                            }
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        if (playbackParameters.speed != 1.0f || playbackParameters.pitch != 1.0f) {
                            setPlaybackParameters(PlaybackParameters.DEFAULT)
                        }
                        observeLikedStateForMediaId(mediaItem?.mediaId)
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
                PlaybackCallbacks.onNext?.invoke()
            }

            override fun seekToNextMediaItem() {
                PlaybackCallbacks.onNext?.invoke()
            }

            override fun seekToPrevious() {
                PlaybackCallbacks.onPrevious?.invoke()
            }

            override fun seekToPreviousMediaItem() {
                PlaybackCallbacks.onPrevious?.invoke()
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        MeowsicEqualizerEngine.releaseEffects()
        likedObserverJob?.cancel()
        likedObserverJob = null
        observedMediaId = null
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
