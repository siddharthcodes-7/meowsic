package com.surya.meowsic.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.surya.meowsic.MainActivity
import com.surya.meowsic.data.stream.YouTubeStreamResolver

object PlaybackCallbacks {
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
}

class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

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
            .setWakeMode(C.WAKE_MODE_LOCAL)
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
                    }
                })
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

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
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
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
