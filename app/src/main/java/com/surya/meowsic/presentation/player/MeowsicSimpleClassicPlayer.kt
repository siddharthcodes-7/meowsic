package com.surya.meowsic.presentation.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.R
import com.surya.meowsic.data.canvas.MeowsicVisualMedia
import com.surya.meowsic.data.canvas.VisualMediaKind
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.model.MeowsicTrackInfoData
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.home.SleepTimerCard
import com.surya.meowsic.presentation.search.RepeatMode
import com.surya.meowsic.presentation.search.SleepTimerUiState
import com.surya.meowsic.presentation.search.SongThumbnailImage
import com.surya.meowsic.ui.components.MeowsicAnimatedArtworkBox
import com.surya.meowsic.ui.components.MeowsicSpotifyCanvasBackdrop
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.formatDurationMs
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill

/**
 * Classic Clean full-screen player UI ("Simple UI 2") with album-art vertical gradient,
 * centered "NOW PLAYING" header, square cover, pure white circular Play/Pause, 5-icon
 * utility bar, and scroll-down album-tinted Lyrics card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeowsicSimpleClassicPlayer(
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
    lyricsState: LyricsUiState,
    showRomanized: Boolean,
    sleepTimerState: SleepTimerUiState,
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
    onToggleRomanized: () -> Unit,
    onRetryLyrics: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onStartSleepTimerEndOfTrack: () -> Unit,
    onAddFiveMinutesSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    isInAnyPlaylist: Boolean = false,
    isOverlayOpen: Boolean = false,
    trackInfo: MeowsicTrackInfoData? = null,
    onOpenArtist: (name: String, channelId: String?, thumbnailUrl: String?) -> Unit = { _, _, _ -> },
    visualMedia: MeowsicVisualMedia? = null,
    isArtworkVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalAmbientPalette.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val playerBackdrop = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    val isCanvasVideo = visualMedia?.kind == VisualMediaKind.SPOTIFY_CANVAS
    val isAnimatedCover = visualMedia?.kind == VisualMediaKind.ANIMATED_ARTWORK
    var isCanvasFrameReady by remember(visualMedia?.videoUrl, isCanvasVideo) {
        mutableStateOf(false)
    }
    val classicArtAlpha by animateFloatAsState(
        targetValue = if (isCanvasVideo && isCanvasFrameReady) 0f else 1f,
        animationSpec = tween(durationMillis = 350),
        label = "classicCanvasHideArt"
    )

    val accentDarkTint = palette.primaryContainer
    val accentBright = palette.primary

    MeowsicSwipeDownDismissContainer(
        enabled = !isOverlayOpen && !showSleepTimerSheet,
        onDismiss = onDismiss,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
        // Sibling 0: Dynamic album-art vertical gradient backdrop fading smoothly to #0A0A0D
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to accentDarkTint,
                        0.52f to Color(0xFF120C0E),
                        1.00f to Color(0xFF0A0A0D)
                    )
                )
                .layerBackdrop(playerBackdrop)
        ) {
            MeowsicSpotifyCanvasBackdrop(
                videoUrl = visualMedia?.videoUrl,
                enabled = isCanvasVideo,
                isPlayingMusic = isPlaying,
                isVisible = isArtworkVisible,
                modifier = Modifier.fillMaxSize(),
                onFirstFrameReadyChanged = { ready -> isCanvasFrameReady = ready }
            )
        }

        // Sibling 1: Scrollable Viewport 1 + Scroll-Down Lyrics Card
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val viewportHeight = maxHeight
                val density = LocalDensity.current
                val stickyThresholdPx = with(density) { (viewportHeight * 0.62f).toPx() }
                val showStickyHeader by remember(stickyThresholdPx) {
                    derivedStateOf { scrollState.value > stickyThresholdPx }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                ) {
                    // Viewport 1: Primary Classic Clean Player
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        ClassicTopBar(
                            songTitle = currentSong.title,
                            downloadStatus = downloadStatus,
                            isInAnyPlaylist = isInAnyPlaylist,
                            playerBackdrop = playerBackdrop,
                            liquidGlassEnabled = liquidGlassEnabled,
                            onDismiss = onDismiss,
                            onAddToPlaylistClick = onAddToPlaylistClick,
                            onDownloadClick = onDownloadClick,
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenLyrics = onOpenLyrics,
                            onOpenQueue = onOpenQueue
                        )

                        // Large crisp square album cover
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val artSize = minOf(maxWidth, maxHeight)
                            Box(
                                modifier = Modifier
                                    .size(artSize)
                                    .graphicsLayer { alpha = classicArtAlpha }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF18181D)),
                                contentAlignment = Alignment.Center
                            ) {
                                MeowsicAnimatedArtworkBox(
                                    videoUrl = visualMedia?.videoUrl,
                                    enabled = isAnimatedCover,
                                    isPlayingMusic = isPlaying,
                                    isVisible = isArtworkVisible,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    SongThumbnailImage(
                                        thumbnailUrl = currentSong.thumbnailUrl,
                                        videoId = currentSong.id,
                                        contentDescription = currentSong.title,
                                        iconTint = Color.White.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        ClassicSongHeader(
                            currentSong = currentSong,
                            isFavorite = isFavorite,
                            onFavoriteToggle = onFavoriteToggle
                        )

                        ClassicSeekbarSection(
                            songId = currentSong.id,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            isPlaying = isPlaying,
                            onSeekTo = onSeekTo
                        )

                        ClassicTransportControls(
                            isPlaying = isPlaying,
                            isLoading = isResolving || isBuffering,
                            isShuffleEnabled = isShuffleEnabled,
                            repeatMode = repeatMode,
                            accentBright = accentBright,
                            onShuffleToggle = onShuffleToggle,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onRepeatToggle = onRepeatToggle
                        )

                        ClassicUtilityRow(
                            downloadStatus = downloadStatus,
                            isInAnyPlaylist = isInAnyPlaylist,
                            accentBright = accentBright,
                            playerBackdrop = playerBackdrop,
                            liquidGlassEnabled = liquidGlassEnabled,
                            onDownloadClick = onDownloadClick,
                            onOpenLyrics = onOpenLyrics,
                            onAddToPlaylistClick = onAddToPlaylistClick,
                            onOpenQueue = onOpenQueue
                        )
                    }

                    // Viewport 2: Scroll-Down Liquid Glass Lyrics Card
                    MeowsicLyricsCard(
                        lyricsState = lyricsState,
                        currentPositionMs = positionMs,
                        palette = palette,
                        showRomanized = showRomanized,
                        onToggleRomanized = onToggleRomanized,
                        onSeekTo = onSeekTo,
                        onRetry = onRetryLyrics,
                        onExpandFullscreen = onOpenLyrics,
                        backdrop = playerBackdrop
                    )

                    AnimatedVisibility(
                        visible = trackInfo != null,
                        enter = fadeIn() + expandVertically()
                    ) {
                        trackInfo?.let { info ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                MeowsicNowPlayingArtistCard(
                                    info = info,
                                    backdrop = playerBackdrop,
                                    liquidGlassEnabled = liquidGlassEnabled,
                                    onOpenArtist = onOpenArtist
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                MeowsicNowPlayingStatsCard(
                                    info = info,
                                    durationMs = durationMs,
                                    backdrop = playerBackdrop,
                                    liquidGlassEnabled = liquidGlassEnabled,
                                    onSeekTo = onSeekTo
                                )
                            }
                        }
                    }

                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(20.dp)
                    )
                }

                MeowsicNowPlayingStickyHeader(
                    visible = showStickyHeader && !isOverlayOpen,
                    song = currentSong,
                    isPlaying = isPlaying,
                    isFavorite = isFavorite,
                    backdrop = playerBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    onFavoriteToggle = onFavoriteToggle,
                    onPlayPause = onPlayPause,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
    }

    if (showSleepTimerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSleepTimerSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF0E1116),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                SleepTimerCard(
                    sleepTimerState = sleepTimerState,
                    onStartTimer = onStartSleepTimer,
                    onStartEndOfTrack = onStartSleepTimerEndOfTrack,
                    onAddFiveMinutes = onAddFiveMinutesSleepTimer,
                    onCancelTimer = onCancelSleepTimer
                )
            }
        }
    }
}

@Composable
private fun ClassicTopBar(
    songTitle: String,
    downloadStatus: DownloadStatus,
    isInAnyPlaylist: Boolean,
    playerBackdrop: LayerBackdrop,
    liquidGlassEnabled: Boolean,
    onDismiss: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                    onDismiss()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize player",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = "NOW PLAYING",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
            Text(
                text = "\"$songTitle\" Radio",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        Box {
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
                        menuExpanded = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Song options",
                    tint = Color.White
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = Color(0xFF1A1B20)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isInAnyPlaylist) "Added to playlist" else "Add to playlist",
                            color = Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isInAnyPlaylist) {
                                MeowsicIcons.AddedToPlaylistCheckCircle
                            } else {
                                MeowsicIcons.AddToPlaylistCircle
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylistClick()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = when (downloadStatus) {
                                is DownloadStatus.Downloading -> "Cancel download"
                                is DownloadStatus.Downloaded -> "Downloaded"
                                else -> "Download song"
                            },
                            color = Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (downloadStatus is DownloadStatus.Downloaded) {
                                Icons.Rounded.DownloadDone
                            } else {
                                Icons.Rounded.Download
                            },
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDownloadClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Sleep timer", color = Color.White) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenSleepTimer()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Lyrics", color = Color.White) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_meowsic_lyrics),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenLyrics()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Playing queue", color = Color.White) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenQueue()
                    }
                )
            }
        }
    }
}

@Composable
private fun ClassicSongHeader(
    currentSong: Song,
    isFavorite: Boolean,
    onFavoriteToggle: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(14.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = currentSong.title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentSong.artist,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onFavoriteToggle()
                }
            ) {
                MeowsicFavouriteStarIcon(
                    isFavourite = isFavorite,
                    size = 24.dp
                )
            }
        }
    }
}

@Composable
private fun ClassicSeekbarSection(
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
            .padding(start = 24.dp, end = 24.dp, top = 14.dp)
    ) {
        MeowsicPlayerSeekbar(
            value = scrubFraction,
            valueRange = 0f..1f,
            isPlaying = isPlaying,
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.25f),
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
                color = Color.White.copy(alpha = 0.68f),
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

@Composable
private fun ClassicTransportControls(
    isPlaying: Boolean,
    isLoading: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    accentBright: Color,
    onShuffleToggle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeatToggle: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRepeatActive = repeatMode != RepeatMode.OFF

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShuffleToggle()
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = if (isShuffleEnabled) "Shuffle on" else "Shuffle off",
                tint = if (isShuffleEnabled) accentBright else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPrevious()
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPlayPause()
            },
            shape = CircleShape,
            color = Color.White,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = Color.Black.copy(alpha = 0.28f),
                        modifier = Modifier.size(54.dp)
                    )
                }
                Crossfade(
                    targetState = isPlaying,
                    animationSpec = tween(180),
                    label = "classicPlayPause"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNext()
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }

        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRepeatToggle()
            }
        ) {
            Icon(
                imageVector = if (repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = "Repeat mode",
                tint = if (isRepeatActive) accentBright else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ClassicUtilityRow(
    downloadStatus: DownloadStatus,
    isInAnyPlaylist: Boolean,
    accentBright: Color,
    playerBackdrop: LayerBackdrop,
    liquidGlassEnabled: Boolean,
    onDownloadClick: () -> Unit,
    onOpenLyrics: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val defaultTint = Color.White.copy(alpha = 0.90f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(44.dp)
                .liquidGlassPill(
                    backdrop = playerBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    transparentWhenDisabled = true,
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDownloadClick()
                },
                modifier = Modifier.size(40.dp)
            ) {
                when (downloadStatus) {
                    is DownloadStatus.Downloading -> {
                        CircularProgressIndicator(
                            progress = { downloadStatus.progress.coerceIn(0f, 1f) },
                            strokeWidth = 2.dp,
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    is DownloadStatus.Downloaded -> {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Downloaded for offline listening",
                            tint = accentBright,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download song",
                            tint = defaultTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenLyrics()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_meowsic_lyrics),
                    contentDescription = "Expanded lyrics",
                    tint = defaultTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .height(44.dp)
                .liquidGlassPill(
                    backdrop = playerBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    transparentWhenDisabled = true,
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddToPlaylistClick()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isInAnyPlaylist) {
                        MeowsicIcons.AddedToPlaylistCheckCircle
                    } else {
                        MeowsicIcons.AddToPlaylistCircle
                    },
                    contentDescription = if (isInAnyPlaylist) "Added to playlist" else "Add to playlist",
                    tint = if (isInAnyPlaylist) Color.White else defaultTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenQueue()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Playing queue",
                    tint = defaultTint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}
