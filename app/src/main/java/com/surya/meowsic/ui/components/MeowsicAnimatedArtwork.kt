package com.surya.meowsic.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.surya.meowsic.R

/**
 * Overlays a muted, looping animated album cover on top of [staticArtwork].
 * Supports both progressive `.mp4` and HLS `.m3u8` streams via [MeowsicCanvasVideoPlayer].
 */
@Composable
fun MeowsicAnimatedArtworkBox(
    videoUrl: String?,
    enabled: Boolean,
    isPlayingMusic: Boolean,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier,
    staticArtwork: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        // Always render static cover underneath (preserves palette extraction + instant fallback)
        staticArtwork()

        if (enabled && !videoUrl.isNullOrBlank() && isVisible) {
            MeowsicCanvasVideoPlayer(
                videoUrl = videoUrl,
                isPlayingMusic = isPlayingMusic,
                isVisible = isVisible,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Fullscreen vertical Spotify Canvas backdrop with vertical dark readability scrim.
 * Keeps static/blurred layers underneath untouched until the first Canvas frame renders.
 */
@Composable
fun MeowsicSpotifyCanvasBackdrop(
    videoUrl: String?,
    enabled: Boolean,
    isPlayingMusic: Boolean,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier,
    onFirstFrameReadyChanged: ((Boolean) -> Unit)? = null,
) {
    var isFrameReady by remember(videoUrl, enabled, isVisible) { mutableStateOf(false) }
    val latestCallback by rememberUpdatedState(onFirstFrameReadyChanged)
    val shouldShow = enabled && !videoUrl.isNullOrBlank() && isVisible

    LaunchedEffect(shouldShow, videoUrl) {
        if (!shouldShow) {
            isFrameReady = false
            latestCallback?.invoke(false)
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (shouldShow && isFrameReady) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "spotifyCanvasScrimFade",
    )

    if (shouldShow) {
        Box(modifier = modifier) {
            MeowsicCanvasVideoPlayer(
                videoUrl = videoUrl!!,
                isPlayingMusic = isPlayingMusic,
                isVisible = isVisible,
                modifier = Modifier.fillMaxSize(),
                onFirstFrameReadyChanged = { ready ->
                    isFrameReady = ready
                    latestCallback?.invoke(ready)
                },
            )
            if (scrimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(scrimAlpha)
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Black.copy(alpha = 0.35f),
                                0.45f to Color.Black.copy(alpha = 0.15f),
                                1.00f to Color.Black.copy(alpha = 0.78f),
                            ),
                        ),
                )
            }
        }
    }
}

/**
 * Muted, looping Media3 TextureView video player supporting both `.mp4` and `.m3u8` streams.
 * Never requests audio focus so Meowsic's music playback is never interrupted or ducked.
 */
@OptIn(UnstableApi::class)
@Composable
fun MeowsicCanvasVideoPlayer(
    videoUrl: String,
    isPlayingMusic: Boolean,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier,
    onFirstFrameReadyChanged: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestReadyCallback by rememberUpdatedState(onFirstFrameReadyChanged)

    var hasFirstFrame by remember(videoUrl) { mutableStateOf(false) }
    var hasError by remember(videoUrl) { mutableStateOf(false) }
    var isAppInForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    val shouldPlay = isPlayingMusic && isVisible

    val videoAlpha by animateFloatAsState(
        targetValue = if (hasFirstFrame && !hasError) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "canvasVideoFade",
    )

    LaunchedEffect(videoUrl, hasFirstFrame, hasError) {
        latestReadyCallback?.invoke(hasFirstFrame && !hasError)
    }

    DisposableEffect(videoUrl) {
        onDispose {
            latestReadyCallback?.invoke(false)
        }
    }

    val exoPlayer = remember(context) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        // Fast-start buffer for looping Canvas/Artwork clips (starts in ~250ms instead of 2.5s)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1500,
                /* maxBufferMs = */ 8000,
                /* bufferForPlaybackMs = */ 250,
                /* bufferForPlaybackAfterRebufferMs = */ 500,
            )
            .build()

        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            // handleAudioFocus = false so Meowsic's music playback never pauses or ducks
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ALL
                playWhenReady = true
            }
    }

    LaunchedEffect(videoUrl) {
        hasFirstFrame = false
        hasError = false
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)

        val mediaItem = MediaItem.fromUri(videoUrl)
        val mediaSource = if (videoUrl.contains(".m3u8", ignoreCase = true)) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(mediaItem)
        }

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        // Decode & paint the first frame immediately even when music starts paused
        exoPlayer.playWhenReady = isAppInForeground
    }

    LaunchedEffect(hasFirstFrame, shouldPlay, isAppInForeground, hasError) {
        if (!hasError) {
            exoPlayer.playWhenReady = if (hasFirstFrame) {
                isAppInForeground && shouldPlay
            } else {
                isAppInForeground
            }
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasFirstFrame = true
            }

            override fun onPlayerError(error: PlaybackException) {
                hasError = true
                hasFirstFrame = false
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isAppInForeground = true
                    if (!hasError && (!hasFirstFrame || shouldPlay)) {
                        exoPlayer.playWhenReady = true
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppInForeground = false
                    exoPlayer.playWhenReady = false
                    exoPlayer.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    if (!hasError) {
        AndroidView(
            modifier = modifier.alpha(videoAlpha),
            factory = { ctx ->
                val view = LayoutInflater.from(ctx)
                    .inflate(R.layout.meowsic_animated_artwork_player_view, null, false) as PlayerView
                view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                view.useController = false
                view.player = exoPlayer
                view
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
            },
            onRelease = { playerView ->
                playerView.player = null
            },
        )
    }
}
