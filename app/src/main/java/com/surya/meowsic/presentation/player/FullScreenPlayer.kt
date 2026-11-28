package com.surya.meowsic.presentation.player

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.presentation.library.AddToPlaylistSheet
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.search.RepeatMode
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.glass.AutoScrollingText
import com.surya.meowsic.ui.glass.GlassSlider
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.LocalMeowsicBackdrop
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.MeowsicBackdropState
import com.surya.meowsic.ui.glass.meowsicBackdropSource
import com.surya.meowsic.ui.glass.meowsicLiquidGlass
import com.surya.meowsic.ui.glass.rememberMeowsicBackdropState
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LastClickedControl { NONE, PREVIOUS, PLAY_PAUSE, NEXT }

/**
 * Meowsic full screen player implementation:
 * - presentation/components/player/FullPlayerContent.kt
 * - presentation/components/player/AnimatedPlaybackControls.kt
 * - presentation/components/player/BottomToggleRow.kt
 */
@Composable
fun FullScreenPlayer(
    viewModel: SearchViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val libraryViewModel: LibraryViewModel = viewModel()
    val song by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isResolving by viewModel.isResolving.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val positionMs by viewModel.playbackPosition.collectAsState()
    val durationMs by viewModel.duration.collectAsState()
    val isShuffle by viewModel.isShuffle.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val currentIndex by viewModel.currentIndex.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()

    val currentSong = song ?: return
    val isLiked by remember(currentSong.id) {
        libraryViewModel.isLiked(currentSong.id)
    }.collectAsState(initial = false)
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()

    var showQueueSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showFullscreenLyrics by rememberSaveable { mutableStateOf(false) }
    var showRomanized by rememberSaveable { mutableStateOf(true) }
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val downloadStates by viewModel.downloadStates.collectAsState()
    val downloadStatus = downloadStates[currentSong.id] ?: DownloadStatus.NotDownloaded
    LaunchedEffect(Unit) { MeowsicDownloadManager.init(context) }

    val palette = LocalAmbientPalette.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val playerBackdrop = rememberMeowsicBackdropState()
    val backgroundArtworkUrl = remember(currentSong.thumbnailUrl, currentSong.id) {
        SearchViewModel.upgradeToHighResArtwork(currentSong.thumbnailUrl, currentSong.id)
    }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playerDragY"
    )

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artworkScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
            }
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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
                    if (scrollState.value == 0 && (dragOffsetY + dragAmount >= 0f)) {
                        change.consume()
                        dragOffsetY += dragAmount
                    }
                }
            }
    ) {
        // Sibling 0: Dynamic gradient + atmospheric album-art backdrop source (captured when Liquid Glass is ON)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF120D1D))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.primaryContainer.copy(alpha = 1f),
                            palette.surfaceContainerHigh.copy(alpha = 1f),
                            palette.surfaceContainer.copy(alpha = 1f)
                        )
                    )
                )
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicBackdropSource(playerBackdrop)
                    } else Modifier
                )
        ) {
            if (liquidGlassEnabled) {
                if (backgroundArtworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = backgroundArtworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(42.dp) else Modifier)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(palette.primary.copy(alpha = 0.34f), Color.Transparent),
                                radius = 900f
                            )
                        )
                )
            }
        }

        // Sibling 1+: Foreground player controls & expandable sheets (NEVER nested inside playerBackdrop)
        CompositionLocalProvider(LocalMeowsicBackdrop provides playerBackdrop) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                ) {
                    // Main Player Viewport (100% identical in size and layout before scrolling)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(
                                top = statusBarPadding + 12.dp,
                                bottom = navBarPadding + 16.dp,
                                start = 24.dp,
                                end = 24.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // 1. Meowsic SubHeader Top Bar (Collapse button + Next Up Queue Pill)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismiss()
                                },
                                shape = CircleShape,
                                color = if (liquidGlassEnabled) Color.Transparent else palette.onPrimaryContainer.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .size(44.dp)
                                    .then(
                                        if (liquidGlassEnabled) {
                                            Modifier.meowsicLiquidGlass(
                                                backdropOverride = playerBackdrop,
                                                shape = CircleShape,
                                                cornerRadius = 22.dp,
                                                blurRadius = 8.dp,
                                                refractionHeight = 14.dp,
                                                refractionAmount = 14.dp,
                                                tintColor = Color(0xFF0C0C10).copy(alpha = 0.32f)
                                            )
                                        } else Modifier
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Collapse Player",
                                        tint = if (liquidGlassEnabled) Color.White else palette.onPrimaryContainer
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showQueueSheet = true
                                },
                                shape = CircleShape,
                                color = if (liquidGlassEnabled) Color.Transparent else palette.onPrimaryContainer.copy(alpha = 0.12f),
                                modifier = Modifier.then(
                                    if (liquidGlassEnabled) {
                                        Modifier.meowsicLiquidGlass(
                                            backdropOverride = playerBackdrop,
                                            shape = CircleShape,
                                            cornerRadius = 22.dp,
                                            blurRadius = 8.dp,
                                            refractionHeight = 16.dp,
                                            refractionAmount = 16.dp,
                                            tintColor = Color(0xFF0C0C10).copy(alpha = 0.34f)
                                        )
                                    } else Modifier
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Queue",
                                        tint = if (liquidGlassEnabled) Color.White else palette.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Playing Queue (${queue.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (liquidGlassEnabled) Color.White else palette.onPrimaryContainer
                                    )
                                }
                            }
                        }

            // 2. Expressive Album Cover Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = artworkScale
                            scaleY = artworkScale
                        }
                        .shadow(
                            elevation = if (isPlaying) 28.dp else 10.dp,
                            shape = RoundedCornerShape(32.dp),
                            spotColor = palette.primary
                        ),
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val context = LocalContext.current
                        val highResArtworkUrl = remember(currentSong.thumbnailUrl, currentSong.id) {
                            SearchViewModel.upgradeToHighResArtwork(currentSong.thumbnailUrl, currentSong.id)
                        }
                        val fallbackUrl = remember(currentSong.id) {
                            SearchViewModel.fallbackArtworkUrl(currentSong.id)
                        }
                        var currentArtworkUrl by remember(highResArtworkUrl) { mutableStateOf(highResArtworkUrl) }
                        var artworkFailed by remember(highResArtworkUrl) { mutableStateOf(false) }

                        if (currentArtworkUrl.isNotBlank() && !artworkFailed) {
                            AsyncImage(
                                model = coil.request.ImageRequest.Builder(context)
                                    .data(currentArtworkUrl)
                                    .addHeader(
                                        "User-Agent",
                                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                                    )
                                    .size(coil.size.Size.ORIGINAL)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = currentSong.title,
                                contentScale = ContentScale.Crop,
                                onError = {
                                    if (currentArtworkUrl != fallbackUrl && fallbackUrl.isNotBlank()) {
                                        currentArtworkUrl = fallbackUrl
                                    } else {
                                        artworkFailed = true
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = palette.onPrimaryContainer,
                                modifier = Modifier.size(84.dp)
                            )
                        }

                        if (isResolving || isBuffering) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.32f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = palette.primary,
                                    strokeWidth = 3.5.dp,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Song Metadata + Add to Playlist Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AutoScrollingText(
                        text = currentSong.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = palette.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    AutoScrollingText(
                        text = currentSong.artist,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.onPrimaryContainer.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isDownloaded = downloadStatus is DownloadStatus.Downloaded
                    val isDownloading = downloadStatus is DownloadStatus.Downloading
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when (downloadStatus) {
                                is DownloadStatus.NotDownloaded,
                                is DownloadStatus.Failed -> {
                                    MeowsicDownloadManager.downloadSong(context, currentSong, durationMs)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Downloading \"${currentSong.title}\"...")
                                    }
                                }
                                is DownloadStatus.Downloading -> {
                                    MeowsicDownloadManager.cancelDownload(currentSong.id)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Download cancelled")
                                    }
                                }
                                is DownloadStatus.Downloaded -> {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Saved for offline listening")
                                    }
                                }
                            }
                        },
                        shape = CircleShape,
                        color = when {
                            liquidGlassEnabled -> Color.Transparent
                            isDownloaded -> palette.primary.copy(alpha = 0.24f)
                            else -> palette.onPrimaryContainer.copy(alpha = 0.14f)
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .then(
                                if (liquidGlassEnabled) {
                                    Modifier.meowsicLiquidGlass(
                                        backdropOverride = playerBackdrop,
                                        shape = CircleShape,
                                        cornerRadius = 23.dp,
                                        blurRadius = 8.dp,
                                        refractionHeight = 12.dp,
                                        refractionAmount = 12.dp,
                                        tintColor = if (isDownloaded) {
                                            palette.primary.copy(alpha = 0.28f)
                                        } else {
                                            Color(0xFF0C0C10).copy(alpha = 0.34f)
                                        }
                                    )
                                } else Modifier
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val downloadContentTint = when {
                                isDownloaded -> palette.primary
                                liquidGlassEnabled -> Color.White
                                else -> palette.onPrimaryContainer
                            }
                            when (val status = downloadStatus) {
                                is DownloadStatus.Downloading -> {
                                    CircularProgressIndicator(
                                        progress = { status.progress.coerceIn(0f, 1f) },
                                        strokeWidth = 2.5.dp,
                                        color = palette.primary,
                                        trackColor = palette.onPrimaryContainer.copy(alpha = 0.22f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                is DownloadStatus.Downloaded -> {
                                    Icon(
                                        imageVector = Icons.Rounded.DownloadDone,
                                        contentDescription = "Downloaded for offline listening",
                                        tint = palette.primary
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = if (isDownloading) "Cancel Download" else "Download for offline listening",
                                        tint = downloadContentTint
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAddToPlaylistSheet = true
                        },
                        shape = CircleShape,
                        color = if (liquidGlassEnabled) Color.Transparent else palette.onPrimaryContainer.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(46.dp)
                            .then(
                                if (liquidGlassEnabled) {
                                    Modifier.meowsicLiquidGlass(
                                        backdropOverride = playerBackdrop,
                                        shape = CircleShape,
                                        cornerRadius = 23.dp,
                                        blurRadius = 8.dp,
                                        refractionHeight = 12.dp,
                                        refractionAmount = 12.dp,
                                        tintColor = Color(0xFF0C0C10).copy(alpha = 0.34f)
                                    )
                                } else Modifier
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = "Add to Playlist",
                                tint = if (liquidGlassEnabled) Color.White else palette.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Meowsic WavyMusicSlider Seek Bar
            GlassSlider(
                positionMs = positionMs,
                durationMs = durationMs,
                palette = palette,
                onSeek = { viewModel.seekTo(it) },
                isPlaying = isPlaying
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 5. Meowsic AnimatedPlaybackControls (Morphing Weights + Play/Pause Squircle)
            MeowsicAnimatedPlaybackControls(
                isPlaying = isPlaying,
                palette = palette,
                liquidGlassEnabled = liquidGlassEnabled,
                playerBackdrop = playerBackdrop,
                onPrevious = { viewModel.playPrevious() },
                onPlayPause = { viewModel.togglePlayPause() },
                onNext = { viewModel.playNext(true) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 6. Meowsic BottomToggleRow (Segmented Shuffle, Repeat, Like Bar)
            MeowsicBottomToggleRow(
                isShuffleEnabled = isShuffle,
                repeatMode = repeatMode,
                isFavorite = isLiked,
                palette = palette,
                liquidGlassEnabled = liquidGlassEnabled,
                playerBackdrop = playerBackdrop,
                onShuffleToggle = { viewModel.toggleShuffle() },
                onRepeatToggle = { viewModel.toggleRepeat() },
                onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) }
            )
        }

        // 7. Scroll-Down Lyrics Card
        MeowsicLyricsCard(
            lyricsState = lyricsState,
            currentPositionMs = positionMs,
            palette = palette,
            showRomanized = showRomanized,
            onToggleRomanized = { showRomanized = !showRomanized },
            onSeekTo = { viewModel.seekTo(it) },
            onRetry = { viewModel.retryLyrics() },
            onExpandFullscreen = { showFullscreenLyrics = true }
        )

        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
    }
}

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarPadding + 16.dp)
        )

        // Pinned top status-bar gradient scrim to prevent overlap when scrolling down
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarPadding + 20.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.75f),
                            Color.Transparent
                        )
                    )
                )
        )

        AnimatedVisibility(
            visible = showFullscreenLyrics,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            MeowsicFullscreenLyricsOverlay(
                song = currentSong,
                lyricsState = lyricsState,
                currentPositionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                palette = palette,
                showRomanized = showRomanized,
                onToggleRomanized = { showRomanized = !showRomanized },
                onSeekTo = { viewModel.seekTo(it) },
                onPlayPause = { viewModel.togglePlayPause() },
                onPrevious = { viewModel.playPrevious() },
                onNext = { viewModel.playNext(true) },
                onRetry = { viewModel.retryLyrics() },
                onClose = { showFullscreenLyrics = false }
            )
        }
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = queue,
            currentIndex = currentIndex,
            palette = palette,
            onSongClick = { clickedSong ->
                viewModel.playSong(clickedSong, queue)
            },
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showAddToPlaylistSheet) {
        AddToPlaylistSheet(
            song = currentSong,
            playlists = playlists,
            onAddToPlaylist = { playlistId ->
                libraryViewModel.addSongToPlaylist(playlistId, currentSong) { added ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (added) "Added to playlist" else "Song already in playlist"
                        )
                    }
                }
                showAddToPlaylistSheet = false
            },
            onDismiss = { showAddToPlaylistSheet = false },
            onCreatePlaylist = { newName ->
                scope.launch {
                    val newId = libraryViewModel.createPlaylist(newName, null)
                    libraryViewModel.addSongToPlaylist(newId, currentSong) {}
                    snackbarHostState.showSnackbar("Created '$newName' & added song")
                }
                showAddToPlaylistSheet = false
            }
        )
    }
}

/**
 * Meowsic AnimatedPlaybackControls: presentation/components/player/AnimatedPlaybackControls.kt
 */
@Composable
private fun MeowsicAnimatedPlaybackControls(
    isPlaying: Boolean,
    palette: LiquidGlassTokens.AmbientPalette,
    liquidGlassEnabled: Boolean,
    playerBackdrop: MeowsicBackdropState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    height: Dp = 86.dp
) {
    val haptic = LocalHapticFeedback.current
    var lastClicked by remember { mutableStateOf<LastClickedControl>(LastClickedControl.NONE) }

    LaunchedEffect(lastClicked) {
        if (lastClicked != LastClickedControl.NONE) {
            delay(280L)
            lastClicked = LastClickedControl.NONE
        }
    }

    val weightSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val prevWeight by animateFloatAsState(
        targetValue = when (lastClicked) {
            LastClickedControl.PREVIOUS -> 1.18f
            LastClickedControl.NONE -> 1f
            else -> 0.72f
        },
        animationSpec = weightSpec,
        label = "prevWeight"
    )
    val playWeight by animateFloatAsState(
        targetValue = when (lastClicked) {
            LastClickedControl.PLAY_PAUSE -> 1.22f
            LastClickedControl.NONE -> 1.08f
            else -> 0.78f
        },
        animationSpec = weightSpec,
        label = "playWeight"
    )
    val nextWeight by animateFloatAsState(
        targetValue = when (lastClicked) {
            LastClickedControl.NEXT -> 1.18f
            LastClickedControl.NONE -> 1f
            else -> 0.72f
        },
        animationSpec = weightSpec,
        label = "nextWeight"
    )

    val playCorner by animateDpAsState(
        targetValue = if (!isPlaying) 50.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "playCorner"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Previous Button
        Box(
            modifier = Modifier
                .weight(prevWeight)
                .fillMaxHeight()
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = playerBackdrop,
                            shape = CircleShape,
                            cornerRadius = 43.dp,
                            blurRadius = 8.dp,
                            refractionHeight = 16.dp,
                            refractionAmount = 16.dp,
                            tintColor = palette.secondary.copy(alpha = 0.28f)
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(palette.secondary)
                    }
                )
                .clickable {
                    lastClicked = LastClickedControl.PREVIOUS
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = if (liquidGlassEnabled) Color.White else Color(0xFF281020),
                modifier = Modifier.size(34.dp)
            )
        }

        // Play / Pause Morphing Squircle Button
        val playShape = RoundedCornerShape(playCorner)
        Box(
            modifier = Modifier
                .weight(playWeight)
                .fillMaxHeight()
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = playerBackdrop,
                            shape = playShape,
                            cornerRadius = playCorner,
                            blurRadius = 8.dp,
                            refractionHeight = 18.dp,
                            refractionAmount = 18.dp,
                            tintColor = palette.primary.copy(alpha = 0.42f)
                        )
                    } else {
                        Modifier
                            .clip(playShape)
                            .background(palette.primary)
                    }
                )
                .clickable {
                    lastClicked = LastClickedControl.PLAY_PAUSE
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayPause()
                },
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "playPauseCrossfade"
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = if (liquidGlassEnabled) Color.White else palette.onPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // Next Button
        Box(
            modifier = Modifier
                .weight(nextWeight)
                .fillMaxHeight()
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = playerBackdrop,
                            shape = CircleShape,
                            cornerRadius = 43.dp,
                            blurRadius = 8.dp,
                            refractionHeight = 16.dp,
                            refractionAmount = 16.dp,
                            tintColor = palette.secondary.copy(alpha = 0.28f)
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(palette.secondary)
                    }
                )
                .clickable {
                    lastClicked = LastClickedControl.NEXT
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = if (liquidGlassEnabled) Color.White else Color(0xFF281020),
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

/**
 * Meowsic BottomToggleRow: presentation/components/player/BottomToggleRow.kt
 */
@Composable
private fun MeowsicBottomToggleRow(
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    isFavorite: Boolean,
    palette: LiquidGlassTokens.AmbientPalette,
    liquidGlassEnabled: Boolean,
    playerBackdrop: MeowsicBackdropState,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRepeatActive = repeatMode != RepeatMode.OFF

    val leftSegmentShape = remember {
        RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 10.dp, bottomEnd = 10.dp)
    }
    val middleSegmentShape = remember {
        RoundedCornerShape(10.dp)
    }
    val rightSegmentShape = remember {
        RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 20.dp, bottomEnd = 20.dp)
    }

    val selectedSegColor = if (liquidGlassEnabled) {
        palette.primary.copy(alpha = 0.36f)
    } else {
        palette.primaryContainer
    }
    val unselectedSegColor = if (liquidGlassEnabled) {
        Color.White.copy(alpha = 0.04f)
    } else {
        Color.White.copy(alpha = 0.06f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .then(
                if (liquidGlassEnabled) {
                    Modifier.meowsicLiquidGlass(
                        backdropOverride = playerBackdrop,
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        blurRadius = 10.dp,
                        refractionHeight = 18.dp,
                        refractionAmount = 18.dp,
                        tintColor = Color(0xFF0C0C10).copy(alpha = 0.34f)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(24.dp),
        color = if (liquidGlassEnabled) Color.Transparent else Color.Black.copy(alpha = 0.28f),
        border = if (liquidGlassEnabled) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isShuffleEnabled,
                shape = leftSegmentShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                showGlassBorder = liquidGlassEnabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShuffleToggle()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = when {
                        liquidGlassEnabled && isShuffleEnabled -> Color.White
                        isShuffleEnabled -> palette.onPrimaryContainer
                        else -> Color.White.copy(alpha = 0.78f)
                    },
                    modifier = Modifier.size(23.dp)
                )
            }

            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isRepeatActive,
                shape = middleSegmentShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                showGlassBorder = liquidGlassEnabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRepeatToggle()
                }
            ) {
                val repeatIcon = when (repeatMode) {
                    RepeatMode.ONE -> Icons.Rounded.RepeatOne
                    else -> Icons.Rounded.Repeat
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = "Repeat",
                    tint = when {
                        liquidGlassEnabled && isRepeatActive -> Color.White
                        isRepeatActive -> palette.onPrimaryContainer
                        else -> Color.White.copy(alpha = 0.78f)
                    },
                    modifier = Modifier.size(23.dp)
                )
            }

            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isFavorite,
                shape = rightSegmentShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                showGlassBorder = liquidGlassEnabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onFavoriteToggle()
                }
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) palette.secondary else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun MeowsicConcentricToggleSegment(
    selected: Boolean,
    shape: RoundedCornerShape,
    selectedContainerColor: Color,
    unselectedContainerColor: Color,
    showGlassBorder: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "concentricSegmentBg"
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(bgColor)
            .then(
                if (showGlassBorder && selected) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), shape)
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
