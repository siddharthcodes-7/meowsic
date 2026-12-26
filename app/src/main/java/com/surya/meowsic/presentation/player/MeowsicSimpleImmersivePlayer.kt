package com.surya.meowsic.presentation.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.surya.meowsic.R
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.canvas.MeowsicVisualMedia
import com.surya.meowsic.data.canvas.VisualMediaKind
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.search.RepeatMode
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.components.MeowsicAnimatedArtworkBox
import com.surya.meowsic.ui.components.MeowsicSpotifyCanvasBackdrop
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.formatDurationMs
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.rim
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"

enum class MeowsicSimpleUiVariant(val label: String, val subtitle: String) {
    SIMPLE_UI_1("UI 1", "Full-bleed melting artwork & volume bar"),
    SIMPLE_UI_2("UI 2", "Classic clean player with scroll-down lyrics")
}

/**
 * Persistent preference store for Meowsic's Simple UI theme toggle and selected player variant.
 */
object MeowsicSimpleUiPreferences {
    private const val PREFS_NAME = "meowsic_ui_prefs"
    private const val KEY_SIMPLE_UI_THEME = "simple_ui_theme_enabled"
    private const val KEY_SIMPLE_UI_VARIANT = "simple_ui_variant"

    @Volatile
    private var initialized = false
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _variant = MutableStateFlow(MeowsicSimpleUiVariant.SIMPLE_UI_1)
    val variant: StateFlow<MeowsicSimpleUiVariant> = _variant.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _enabled.value = prefs.getBoolean(KEY_SIMPLE_UI_THEME, false)
            val savedVariant = prefs.getString(KEY_SIMPLE_UI_VARIANT, MeowsicSimpleUiVariant.SIMPLE_UI_1.name)
            _variant.value = runCatching { MeowsicSimpleUiVariant.valueOf(savedVariant.orEmpty()) }
                .getOrDefault(MeowsicSimpleUiVariant.SIMPLE_UI_1)
            initialized = true
        }
    }

    fun setEnabled(context: Context, value: Boolean) {
        _enabled.value = value
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIMPLE_UI_THEME, value)
            .apply()
    }

    fun setVariant(context: Context, variant: MeowsicSimpleUiVariant) {
        _variant.value = variant
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SIMPLE_UI_VARIANT, variant.name)
            .apply()
    }
}

/**
 * Full-bleed immersive full-screen player UI rendered when Simple UI theme is enabled in Settings.
 */
@Composable
fun MeowsicSimpleImmersivePlayer(
    currentSong: Song,
    isPlaying: Boolean,
    isResolving: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    isFavorite: Boolean,
    downloadStatus: DownloadStatus,
    onDismiss: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    isInAnyPlaylist: Boolean = false,
    visualMedia: MeowsicVisualMedia? = null,
    isArtworkVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalAmbientPalette.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val playerBackdrop = rememberLayerBackdrop()
    val haptic = LocalHapticFeedback.current
    val artworkUrl = remember(currentSong.thumbnailUrl, currentSong.id) {
        SearchViewModel.upgradeToHighResArtwork(currentSong.thumbnailUrl, currentSong.id)
    }

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "simplePlayerDragY"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragOffsetY = 0f },
                    onDragEnd = {
                        if (dragOffsetY > 160f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        }
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f }
                ) { change, dragAmount ->
                    if (dragOffsetY + dragAmount >= 0f) {
                        change.consume()
                        dragOffsetY += dragAmount
                    }
                }
            }
    ) {
        SimpleImmersiveBackdrop(
            currentSong = currentSong,
            backgroundArtworkUrl = artworkUrl,
            palette = palette,
            playerBackdrop = playerBackdrop,
            isPlaying = isPlaying,
            visualMedia = visualMedia,
            isArtworkVisible = isArtworkVisible
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Spacer(modifier = Modifier.weight(1f))

            SimpleSongMetadataRow(
                currentSong = currentSong,
                isFavorite = isFavorite,
                downloadStatus = downloadStatus,
                isInAnyPlaylist = isInAnyPlaylist,
                onFavoriteToggle = onFavoriteToggle,
                onDownloadClick = onDownloadClick,
                onAddToPlaylistClick = onAddToPlaylistClick
            )

            SimpleSeekbarSection(
                songId = currentSong.id,
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                onSeekTo = onSeekTo
            )

            SimpleTransportControls(
                isPlaying = isPlaying,
                isLoading = isResolving || isBuffering,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext
            )

            SimpleSystemVolumeSlider()

            SimpleBottomDock(
                playerBackdrop = playerBackdrop,
                liquidGlassEnabled = liquidGlassEnabled,
                isShuffleEnabled = isShuffleEnabled,
                repeatMode = repeatMode,
                onOpenQueue = onOpenQueue,
                onShuffleToggle = onShuffleToggle,
                onRepeatToggle = onRepeatToggle,
                onOpenLyrics = onOpenLyrics
            )
        }
    }
}

@Composable
private fun SimpleImmersiveBackdrop(
    currentSong: Song,
    backgroundArtworkUrl: String,
    palette: LiquidGlassTokens.AmbientPalette,
    playerBackdrop: LayerBackdrop,
    isPlaying: Boolean,
    visualMedia: MeowsicVisualMedia?,
    isArtworkVisible: Boolean
) {
    val context = LocalContext.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isCanvasVideo = visualMedia?.kind == VisualMediaKind.SPOTIFY_CANVAS
    val isAnimatedCover = visualMedia?.kind == VisualMediaKind.ANIMATED_ARTWORK
    var isCanvasFrameReady by remember(visualMedia?.videoUrl, isCanvasVideo) {
        mutableStateOf(false)
    }
    val artLayerAlpha by animateFloatAsState(
        targetValue = if (isCanvasVideo && isCanvasFrameReady) 0f else 1f,
        animationSpec = tween(durationMillis = 350),
        label = "immersiveCanvasHideArt"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .layerBackdrop(playerBackdrop)
            .background(Color(0xFF0E0B14))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.primaryContainer,
                        palette.surfaceContainerHigh,
                        palette.surfaceContainer
                    )
                )
            )
    ) {
        // Layer 1: Soft ambient blurred artwork (API 31+) or dynamic palette crossfade (API 26-30)
        AnimatedContent(
            targetState = currentSong.thumbnailUrl,
            transitionSpec = { fadeIn(tween(900)).togetherWith(fadeOut(tween(900))) },
            label = "simpleBackdropCrossfade"
        ) { targetThumb ->
            val resolvedUrl = remember(targetThumb, currentSong.id) {
                SearchViewModel.upgradeToHighResArtwork(targetThumb, currentSong.id)
                    .ifBlank { backgroundArtworkUrl }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && resolvedUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(resolvedUrl)
                        .size(128, 128)
                        .allowHardware(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(120.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.primaryContainer,
                                    palette.surfaceContainerHigh,
                                    palette.surfaceContainer
                                )
                            )
                        )
                )
            }
        }

        // Subtle dark readability overlay across the entire screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
        )

        MeowsicSpotifyCanvasBackdrop(
            videoUrl = visualMedia?.videoUrl,
            enabled = isCanvasVideo,
            isPlayingMusic = isPlaying,
            isVisible = isArtworkVisible,
            modifier = Modifier.fillMaxSize(),
            onFirstFrameReadyChanged = { ready -> isCanvasFrameReady = ready }
        )

        // Layer 2: Full-width 1:1 artwork positioned below the status bar, melting top and bottom
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = statusBarTop + 36.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer(
                    compositingStrategy = CompositingStrategy.Offscreen,
                    alpha = artLayerAlpha
                )
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.10f to Color.Black,
                            0.76f to Color.Black,
                            0.92f to Color.Black.copy(alpha = 0.35f),
                            1.00f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            MeowsicAnimatedArtworkBox(
                videoUrl = visualMedia?.videoUrl,
                enabled = isAnimatedCover,
                isPlayingMusic = isPlaying,
                isVisible = isArtworkVisible,
                modifier = Modifier.fillMaxSize()
            ) {
                SimpleUncroppedArtwork(
                    thumbnailUrl = currentSong.thumbnailUrl,
                    videoId = currentSong.id,
                    contentDescription = currentSong.title,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Layer 3: Subtle top gradient so status bar & dismiss button stay legible
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun SimpleUncroppedArtwork(
    thumbnailUrl: String,
    videoId: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryUrl = remember(thumbnailUrl, videoId) {
        SearchViewModel.upgradeToHighResArtwork(thumbnailUrl, videoId)
    }
    val fallbackUrl = remember(videoId) {
        SearchViewModel.fallbackArtworkUrl(videoId)
    }

    var currentUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }
    var loadFailed by remember(primaryUrl) { mutableStateOf(false) }

    if (currentUrl.isNotBlank() && !loadFailed) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(currentUrl)
                .addHeader(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.Center,
            onError = {
                if (currentUrl != fallbackUrl && fallbackUrl.isNotBlank()) {
                    currentUrl = fallbackUrl
                } else {
                    loadFailed = true
                }
            },
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(64.dp)
            )
        }
    }
}

@Composable
private fun SimpleSongMetadataRow(
    currentSong: Song,
    isFavorite: Boolean,
    downloadStatus: DownloadStatus,
    isInAnyPlaylist: Boolean,
    onFavoriteToggle: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = currentSong.title,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = currentSong.artist,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Add to Playlist (⊕ -> Solid White Check-Circle when already in any playlist)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddToPlaylistClick()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (isInAnyPlaylist) {
                        MeowsicIcons.AddedToPlaylistCheckCircle
                    } else {
                        MeowsicIcons.AddToPlaylistCircle
                    },
                    contentDescription = if (isInAnyPlaylist) "Added to playlist" else "Add to playlist",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            // 2. Download
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDownloadClick()
                },
                modifier = Modifier.size(38.dp)
            ) {
                when (downloadStatus) {
                    is DownloadStatus.Downloading -> {
                        CircularProgressIndicator(
                            progress = { downloadStatus.progress.coerceIn(0f, 1f) },
                            strokeWidth = 2.2.dp,
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    is DownloadStatus.Downloaded -> {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Downloaded for offline listening",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download song",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // 3. Favourite Star (☆ -> ★ Solid White)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onFavoriteToggle()
                },
                modifier = Modifier.size(38.dp)
            ) {
                MeowsicFavouriteStarIcon(
                    isFavourite = isFavorite,
                    size = 26.dp
                )
            }
        }
    }
}

@Composable
private fun SimpleSeekbarSection(
    songId: String,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isScrubbing by remember(songId) { mutableStateOf(false) }
    var scrubFraction by remember(songId) { mutableFloatStateOf(0f) }
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    LaunchedEffect(liveFraction, isScrubbing) {
        if (!isScrubbing) {
            scrubFraction = liveFraction
        }
    }

    val displayedMs = if (isScrubbing) {
        (scrubFraction * safeDuration).toLong()
    } else {
        positionMs.coerceAtLeast(0L)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 18.dp)
    ) {
        MeowsicPlayerSeekbar(
            value = scrubFraction,
            valueRange = 0f..1f,
            isPlaying = isPlaying,
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.28f),
            onValueChange = { frac ->
                isScrubbing = true
                scrubFraction = frac.coerceIn(0f, 1f)
            },
            onValueChangeFinished = {
                val targetMs = (scrubFraction * safeDuration).toLong()
                isScrubbing = false
                onSeekTo(targetMs)
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val timestampStyle = TextStyle(
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.76f),
                fontFeatureSettings = "tnum"
            )
            Text(
                text = formatDurationMs(displayedMs),
                style = timestampStyle
            )
            Text(
                text = if (durationMs > 0L) formatDurationMs(durationMs) else "--:--",
                style = timestampStyle
            )
        }
    }
}

private val MeowsicConnectedPreviousIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MeowsicConnectedPrevious",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Two seamlessly connected left-pointing triangles (left tip at x=2, junction at x=12, right base at x=22)
        path(fill = SolidColor(Color.White)) {
            moveTo(2.4f, 11.2f)
            lineTo(11.1f, 5.5f)
            curveTo(11.7f, 5.1f, 12.2f, 5.5f, 12.2f, 6.2f)
            lineTo(12.2f, 17.8f)
            curveTo(12.2f, 18.5f, 11.7f, 18.9f, 11.1f, 18.5f)
            lineTo(2.4f, 12.8f)
            curveTo(1.8f, 12.4f, 1.8f, 11.6f, 2.4f, 11.2f)
            close()

            moveTo(12.0f, 11.2f)
            lineTo(20.9f, 5.5f)
            curveTo(21.5f, 5.1f, 22.0f, 5.5f, 22.0f, 6.2f)
            lineTo(22.0f, 17.8f)
            curveTo(22.0f, 18.5f, 21.5f, 18.9f, 20.9f, 18.5f)
            lineTo(12.0f, 12.8f)
            close()
        }
    }.build()
}

private val MeowsicConnectedNextIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MeowsicConnectedNext",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Two seamlessly connected right-pointing triangles (left base at x=2, junction at x=12, right tip at x=22)
        path(fill = SolidColor(Color.White)) {
            moveTo(12.0f, 11.2f)
            lineTo(3.1f, 5.5f)
            curveTo(2.5f, 5.1f, 2.0f, 5.5f, 2.0f, 6.2f)
            lineTo(2.0f, 17.8f)
            curveTo(2.0f, 18.5f, 2.5f, 18.9f, 3.1f, 18.5f)
            lineTo(12.0f, 12.8f)
            close()

            moveTo(21.6f, 11.2f)
            lineTo(12.9f, 5.5f)
            curveTo(12.3f, 5.1f, 11.8f, 5.5f, 11.8f, 6.2f)
            lineTo(11.8f, 17.8f)
            curveTo(11.8f, 18.5f, 12.3f, 18.9f, 12.9f, 18.5f)
            lineTo(21.6f, 12.8f)
            curveTo(22.2f, 12.4f, 22.2f, 11.6f, 21.6f, 11.2f)
            close()
        }
    }.build()
}

@Composable
private fun SimpleTransportControls(
    isPlaying: Boolean,
    isLoading: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SimpleBouncyControlBox(
            touchSize = 56.dp,
            onClick = onPrevious
        ) {
            Icon(
                imageVector = MeowsicConnectedPreviousIcon,
                contentDescription = "Previous track",
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }

        SimpleBouncyControlBox(
            touchSize = 72.dp,
            onClick = onPlayPause
        ) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(180),
                label = "simplePlayPauseIcon"
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = if (isLoading && !playing) Color.White.copy(alpha = 0.78f) else Color.White,
                    modifier = Modifier.size(56.dp)
                )
            }
        }

        SimpleBouncyControlBox(
            touchSize = 56.dp,
            onClick = onNext
        ) {
            Icon(
                imageVector = MeowsicConnectedNextIcon,
                contentDescription = "Next track",
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
private fun SimpleBouncyControlBox(
    touchSize: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "transportScale"
    )

    Box(
        modifier = Modifier
            .size(touchSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SimpleSystemVolumeSlider() {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var isDragging by remember { mutableStateOf(false) }
    var currentStep by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume))
    }
    var sliderFraction by remember {
        mutableFloatStateOf(currentStep.toFloat() / maxVolume.toFloat())
    }

    DisposableEffect(context, audioManager, maxVolume) {
        val initial = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        currentStep = initial
        if (!isDragging) {
            sliderFraction = initial.toFloat() / maxVolume.toFloat()
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val latest = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
                currentStep = latest
                if (!isDragging) {
                    sliderFraction = latest.toFloat() / maxVolume.toFloat()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(VOLUME_CHANGED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "volumeBarHeight"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (sliderFraction <= 0.01f) {
                Icons.AutoMirrored.Rounded.VolumeMute
            } else {
                Icons.AutoMirrored.Rounded.VolumeDown
            },
            contentDescription = "Minimum volume",
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(audioManager, maxVolume) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true

                        fun updateFromX(x: Float) {
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val frac = (x / width).coerceIn(0f, 1f)
                            sliderFraction = frac
                            val targetStep = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                            if (targetStep != currentStep) {
                                currentStep = targetStep
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                            }
                        }

                        updateFromX(down.position.x)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || change.changedToUpIgnoreConsumed() || !change.pressed) {
                                break
                            }
                            updateFromX(change.position.x)
                            change.consume()
                        }
                        isDragging = false
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(sliderFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.82f))
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "Maximum volume",
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SimpleBottomDock(
    playerBackdrop: LayerBackdrop,
    liquidGlassEnabled: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onOpenQueue: () -> Unit,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onOpenLyrics: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRepeatActive = repeatMode != RepeatMode.OFF
    val pillShape = RoundedCornerShape(percent = 50)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .liquidGlassIconButton(
                    backdrop = playerBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    transparentWhenDisabled = true,
                )
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenQueue()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                contentDescription = "Playing queue",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Row(
            modifier = Modifier
                .height(44.dp)
                .liquidGlassPill(
                    backdrop = playerBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    shape = pillShape,
                    transparentWhenDisabled = true,
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(
                        if (isShuffleEnabled && liquidGlassEnabled) Glass.CapsuleFill else Color.Transparent,
                        pillShape
                    )
                    .then(
                        if (isShuffleEnabled && liquidGlassEnabled) Modifier.rim(pillShape, isDark = true) else Modifier
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShuffleToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                val shuffleTint = when {
                    isShuffleEnabled && !liquidGlassEnabled -> MeowsicNavTokens.AppleRed
                    isShuffleEnabled -> Color.White
                    !liquidGlassEnabled -> Color.White.copy(alpha = 0.65f)
                    else -> Color.White.copy(alpha = 0.78f)
                }
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = if (isShuffleEnabled) "Shuffle on" else "Shuffle off",
                    tint = shuffleTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(58.dp)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(
                        if (isRepeatActive && liquidGlassEnabled) Glass.CapsuleFill else Color.Transparent,
                        pillShape
                    )
                    .then(
                        if (isRepeatActive && liquidGlassEnabled) Modifier.rim(pillShape, isDark = true) else Modifier
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRepeatToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                val repeatTint = when {
                    isRepeatActive && !liquidGlassEnabled -> MeowsicNavTokens.AppleRed
                    isRepeatActive -> Color.White
                    !liquidGlassEnabled -> Color.White.copy(alpha = 0.65f)
                    else -> Color.White.copy(alpha = 0.78f)
                }
                Icon(
                    imageVector = if (repeatMode == RepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Repeat mode",
                    tint = repeatTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .liquidGlassIconButton(
                    backdrop = playerBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    transparentWhenDisabled = true,
                )
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenLyrics()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_meowsic_lyrics),
                contentDescription = "Fullscreen lyrics",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
