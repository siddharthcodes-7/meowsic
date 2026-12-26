package com.surya.meowsic.presentation.player

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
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
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.canvas.MeowsicVisualMedia
import com.surya.meowsic.data.canvas.VisualMediaKind
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.presentation.components.MeowsicAddToPlaylistOverlay
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.components.MeowsicPlaylistPickerItem
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.library.PlaylistNameDialog
import com.surya.meowsic.presentation.search.RepeatMode
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.components.MeowsicAnimatedArtworkBox
import com.surya.meowsic.ui.components.MeowsicSpotifyCanvasBackdrop
import com.surya.meowsic.ui.glass.AutoScrollingText
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.formatDurationMs
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.liquidGlassSheet
import com.surya.meowsic.ui.theme.rim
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
    onOpenArtist: (name: String, channelId: String?, thumbnailUrl: String?) -> Unit = { _, _, _ -> },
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
    val trackInfo by viewModel.trackInfo.collectAsState()
    val lyricsFontScale by MeowsicAppearancePrefs.lyricsFontScale.collectAsState()

    val currentSong = song ?: return
    val isLiked by remember(currentSong.id) {
        libraryViewModel.isLiked(currentSong.id)
    }.collectAsState(initial = false)
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()
    val songIdsInAnyPlaylist by libraryViewModel.songIdsInAnyPlaylist.collectAsState()
    val playlistIdsBySong by libraryViewModel.playlistIdsBySong.collectAsState()
    val isInAnyPlaylist = currentSong.id in songIdsInAnyPlaylist

    var showQueueSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var showFullscreenLyrics by rememberSaveable { mutableStateOf(false) }
    var showRomanized by rememberSaveable { mutableStateOf(true) }
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val downloadStates by viewModel.downloadStates.collectAsState()
    val downloadStatus = downloadStates[currentSong.id] ?: DownloadStatus.NotDownloaded
    val sleepTimerState by viewModel.sleepTimerState.collectAsState()
    val simpleUiEnabled by MeowsicSimpleUiPreferences.enabled.collectAsState()
    val simpleUiVariant by MeowsicSimpleUiPreferences.variant.collectAsState()
    val isFullScreenOpen by viewModel.isFullScreenOpen.collectAsState()
    val visualMedia by viewModel.visualMedia.collectAsState()
    val isMediaVisible = isFullScreenOpen && !showFullscreenLyrics
    val isCanvasVideo = visualMedia?.kind == VisualMediaKind.SPOTIFY_CANVAS
    val isAnimatedCover = visualMedia?.kind == VisualMediaKind.ANIMATED_ARTWORK
    var isDefaultCanvasFrameReady by remember(visualMedia?.videoUrl, isCanvasVideo) {
        mutableStateOf(false)
    }
    val defaultArtCardAlpha by animateFloatAsState(
        targetValue = if (isCanvasVideo && isDefaultCanvasFrameReady) 0f else 1f,
        animationSpec = tween(durationMillis = 350),
        label = "defaultCanvasHideArt"
    )
    LaunchedEffect(Unit) {
        MeowsicDownloadManager.init(context)
        MeowsicSimpleUiPreferences.init(context)
        MeowsicAppearancePrefs.ensureInit(context)
    }

    val handleDownloadClick: () -> Unit = {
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
    }

    val palette = LocalAmbientPalette.current
    val tonalPalette = rememberDefaultPlayerTonalPalette(palette)
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val playerBackdrop = rememberLayerBackdrop()
    val queueBackdrop = rememberLayerBackdrop()
    val backgroundArtworkUrl = remember(currentSong.thumbnailUrl, currentSong.id) {
        SearchViewModel.upgradeToHighResArtwork(currentSong.thumbnailUrl, currentSong.id)
    }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isAnyPlayerOverlayOpen =
        showQueueSheet || showAddToPlaylistSheet || showNewPlaylistDialog || showFullscreenLyrics

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artworkScale"
    )

    Box(modifier = modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .layerBackdrop(queueBackdrop)
    ) {
    if (simpleUiEnabled) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (simpleUiVariant) {
                MeowsicSimpleUiVariant.SIMPLE_UI_1 -> {
                    MeowsicSimpleImmersivePlayer(
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isResolving = isResolving,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isShuffleEnabled = isShuffle,
                        repeatMode = repeatMode,
                        isFavorite = isLiked,
                        downloadStatus = downloadStatus,
                        onDismiss = onDismiss,
                        onSeekTo = { viewModel.seekTo(it) },
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrevious = { viewModel.playPrevious() },
                        onNext = { viewModel.playNext(true) },
                        onShuffleToggle = { viewModel.toggleShuffle() },
                        onRepeatToggle = { viewModel.toggleRepeat() },
                        onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) },
                        onDownloadClick = handleDownloadClick,
                        onAddToPlaylistClick = { showAddToPlaylistSheet = true },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenLyrics = { showFullscreenLyrics = true },
                        isInAnyPlaylist = isInAnyPlaylist,
                        visualMedia = visualMedia,
                        isArtworkVisible = isMediaVisible,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                MeowsicSimpleUiVariant.SIMPLE_UI_2 -> {
                    MeowsicSimpleClassicPlayer(
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isResolving = isResolving,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isShuffleEnabled = isShuffle,
                        repeatMode = repeatMode,
                        isFavorite = isLiked,
                        downloadStatus = downloadStatus,
                        lyricsState = lyricsState,
                        showRomanized = showRomanized,
                        sleepTimerState = sleepTimerState,
                        onDismiss = onDismiss,
                        onSeekTo = { viewModel.seekTo(it) },
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrevious = { viewModel.playPrevious() },
                        onNext = { viewModel.playNext(true) },
                        onShuffleToggle = { viewModel.toggleShuffle() },
                        onRepeatToggle = { viewModel.toggleRepeat() },
                        onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) },
                        onDownloadClick = handleDownloadClick,
                        onAddToPlaylistClick = { showAddToPlaylistSheet = true },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenLyrics = { showFullscreenLyrics = true },
                        onToggleRomanized = { showRomanized = !showRomanized },
                        onRetryLyrics = { viewModel.retryLyrics() },
                        onStartSleepTimer = { mins -> viewModel.startSleepTimer(mins) },
                        onStartSleepTimerEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                        onAddFiveMinutesSleepTimer = { viewModel.addFiveMinutesToSleepTimer() },
                        onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                        isInAnyPlaylist = isInAnyPlaylist,
                        isOverlayOpen = isAnyPlayerOverlayOpen,
                        trackInfo = trackInfo,
                        onOpenArtist = onOpenArtist,
                        visualMedia = visualMedia,
                        isArtworkVisible = isMediaVisible,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBarPadding + 16.dp)
            )

            FullscreenLyricsOverlayHost(
                visible = showFullscreenLyrics,
                song = currentSong,
                lyricsState = lyricsState,
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                palette = palette,
                showRomanized = showRomanized,
                isFavorite = isLiked,
                visualMedia = visualMedia,
                lyricsFontScale = lyricsFontScale,
                onToggleRomanized = { showRomanized = !showRomanized },
                onToggleLyricsFontScale = { MeowsicAppearancePrefs.toggleLyricsFontScale(context) },
                onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) },
                onSeekTo = { viewModel.seekTo(it) },
                onPlayPause = { viewModel.togglePlayPause() },
                onPrevious = { viewModel.playPrevious() },
                onNext = { viewModel.playNext(true) },
                onRetry = { viewModel.retryLyrics() },
                onClose = { showFullscreenLyrics = false }
            )
        }
    } else {
        MeowsicSwipeDownDismissContainer(
            enabled = !isAnyPlayerOverlayOpen,
            onDismiss = onDismiss,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
        // Sibling 0: Dynamic gradient + atmospheric album-art backdrop source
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
                .layerBackdrop(playerBackdrop)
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
            MeowsicSpotifyCanvasBackdrop(
                videoUrl = visualMedia?.videoUrl,
                enabled = isCanvasVideo,
                isPlayingMusic = isPlaying,
                isVisible = isMediaVisible,
                modifier = Modifier.fillMaxSize(),
                onFirstFrameReadyChanged = { ready -> isDefaultCanvasFrameReady = ready }
            )
        }

        // Sibling 1+: Foreground player controls & expandable sheets (NEVER nested inside playerBackdrop)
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .defaultPlayerSurface(
                                        backdrop = playerBackdrop,
                                        liquidGlassEnabled = liquidGlassEnabled,
                                        shape = CircleShape,
                                        tonalFill = tonalPalette.actionButtonTonalFill,
                                        isIconButton = true,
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
                                    contentDescription = "Collapse Player",
                                    tint = Color.White
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .height(44.dp)
                                    .defaultPlayerSurface(
                                        backdrop = playerBackdrop,
                                        liquidGlassEnabled = liquidGlassEnabled,
                                        shape = RoundedCornerShape(percent = 50),
                                        tonalFill = tonalPalette.actionButtonTonalFill,
                                    )
                                    .clip(RoundedCornerShape(percent = 50))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showQueueSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Queue",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Playing Queue (${queue.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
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
                            alpha = defaultArtCardAlpha
                        }
                        .shadow(
                            elevation = if (defaultArtCardAlpha > 0.05f) {
                                if (isPlaying) 28.dp else 10.dp
                            } else {
                                0.dp
                            },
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

                        MeowsicAnimatedArtworkBox(
                            videoUrl = visualMedia?.videoUrl,
                            enabled = isAnimatedCover,
                            isPlayingMusic = isPlaying,
                            isVisible = isMediaVisible,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                            }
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
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .defaultPlayerSurface(
                                backdrop = playerBackdrop,
                                liquidGlassEnabled = liquidGlassEnabled,
                                shape = CircleShape,
                                tonalFill = tonalPalette.actionButtonTonalFill,
                                isIconButton = true,
                            )
                            .clip(CircleShape)
                            .clickable(onClick = handleDownloadClick),
                        contentAlignment = Alignment.Center
                    ) {
                        val downloadContentTint = if (isDownloaded) palette.primary else Color.White
                        when (val status = downloadStatus) {
                            is DownloadStatus.Downloading -> {
                                CircularProgressIndicator(
                                    progress = { status.progress.coerceIn(0f, 1f) },
                                    strokeWidth = 2.5.dp,
                                    color = palette.primary,
                                    trackColor = Color.White.copy(alpha = 0.22f),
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

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .defaultPlayerSurface(
                                backdrop = playerBackdrop,
                                liquidGlassEnabled = liquidGlassEnabled,
                                shape = CircleShape,
                                tonalFill = tonalPalette.actionButtonTonalFill,
                                isIconButton = true,
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAddToPlaylistSheet = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isInAnyPlaylist) {
                                MeowsicIcons.AddedToPlaylistCheckCircle
                            } else {
                                MeowsicIcons.AddToPlaylistCircle
                            },
                            contentDescription = if (isInAnyPlaylist) "Added to playlist" else "Add to playlist",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Meowsic Player Seekbar (Bar, Wavy, Slim, Squiggly)
            val safeDuration = durationMs.coerceAtLeast(1L)
            var isScrubbing by remember(currentSong.id) { mutableStateOf(false) }
            var scrubFraction by remember(currentSong.id) { mutableFloatStateOf(0f) }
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

            Column(modifier = Modifier.fillMaxWidth()) {
                MeowsicPlayerSeekbar(
                    value = scrubFraction,
                    valueRange = 0f..1f,
                    isPlaying = isPlaying,
                    activeColor = palette.primary,
                    inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                    onValueChange = { frac ->
                        isScrubbing = true
                        scrubFraction = frac.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        val targetMs = (scrubFraction * safeDuration).toLong()
                        isScrubbing = false
                        viewModel.seekTo(targetMs)
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(displayedMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (durationMs > 0L) formatDurationMs(durationMs) else "--:--",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5. Meowsic AnimatedPlaybackControls (Morphing Weights + Play/Pause Squircle)
            MeowsicAnimatedPlaybackControls(
                isPlaying = isPlaying,
                tonalPalette = tonalPalette,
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
                tonalPalette = tonalPalette,
                liquidGlassEnabled = liquidGlassEnabled,
                playerBackdrop = playerBackdrop,
                onShuffleToggle = { viewModel.toggleShuffle() },
                onRepeatToggle = { viewModel.toggleRepeat() },
                onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) }
            )
        }

        // 7. Scroll-Down Liquid Glass Lyrics Card
        MeowsicLyricsCard(
            lyricsState = lyricsState,
            currentPositionMs = positionMs,
            palette = palette,
            showRomanized = showRomanized,
            onToggleRomanized = { showRomanized = !showRomanized },
            onSeekTo = { viewModel.seekTo(it) },
            onRetry = { viewModel.retryLyrics() },
            onExpandFullscreen = { showFullscreenLyrics = true },
            backdrop = playerBackdrop
        )

        // 8. Scroll-Down "Artists" Spotlight Card & Track Info / Description Card (Liquid Glass)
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
                        onSeekTo = { viewModel.seekTo(it) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.navigationBarsPadding().height(20.dp))
    }

    MeowsicNowPlayingStickyHeader(
        visible = showStickyHeader && !showFullscreenLyrics,
        song = currentSong,
        isPlaying = isPlaying,
        isFavorite = isLiked,
        backdrop = playerBackdrop,
        liquidGlassEnabled = liquidGlassEnabled,
        onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) },
        onPlayPause = { viewModel.togglePlayPause() },
        modifier = Modifier.align(Alignment.TopCenter)
    )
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

        FullscreenLyricsOverlayHost(
            visible = showFullscreenLyrics,
            song = currentSong,
            lyricsState = lyricsState,
            positionMs = positionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            palette = palette,
            showRomanized = showRomanized,
            isFavorite = isLiked,
            visualMedia = visualMedia,
            lyricsFontScale = lyricsFontScale,
            onToggleRomanized = { showRomanized = !showRomanized },
            onToggleLyricsFontScale = { MeowsicAppearancePrefs.toggleLyricsFontScale(context) },
            onFavoriteToggle = { libraryViewModel.toggleLike(currentSong) },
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
    }
    }

    // Sibling In-Window Playing Queue Overlay (blurs & refracts live backdrop across all 3 player modes)
    MeowsicPlayingQueueOverlay(
        visible = showQueueSheet,
        queue = queue,
        currentSongId = currentSong.id,
        currentIndex = currentIndex,
        isLiquidGlassEnabled = liquidGlassEnabled,
        liquidGlassSheetModifier = { mod, _ ->
            mod.liquidGlassSheet(
                backdrop = queueBackdrop,
                enabled = liquidGlassEnabled,
                isDark = true,
                cornerRadius = 28.dp
            )
        },
        onDismiss = { showQueueSheet = false },
        onSongClick = { clickedSong, clickedIndex ->
            viewModel.playFromQueue(clickedIndex, clickedSong)
            showQueueSheet = false
        },
        formatDuration = { it.duration }
    )

    val activeSongPlaylistIds = playlistIdsBySong[currentSong.id].orEmpty()
    val pickerPlaylists = remember(playlists, activeSongPlaylistIds) {
        playlists.map { item ->
            val idStr = item.playlist.id.toString()
            MeowsicPlaylistPickerItem(
                id = idStr,
                name = item.playlist.name,
                songCount = item.songCount,
                containsSong = idStr in activeSongPlaylistIds
            )
        }
    }
    MeowsicAddToPlaylistOverlay(
        song = if (showAddToPlaylistSheet) currentSong else null,
        playlists = pickerPlaylists,
        isLiquidGlassEnabled = liquidGlassEnabled,
        liquidGlassSheetModifier = { mod, _ ->
            mod.liquidGlassSheet(
                backdrop = queueBackdrop,
                enabled = liquidGlassEnabled,
                isDark = true,
                cornerRadius = 28.dp
            )
        },
        onDismiss = { showAddToPlaylistSheet = false },
        onCreateNewPlaylistClick = { showNewPlaylistDialog = true },
        onPlaylistClick = { playlistIdStr, alreadyContainsSong ->
            val playlistId = playlistIdStr.toLongOrNull() ?: return@MeowsicAddToPlaylistOverlay
            if (alreadyContainsSong) {
                libraryViewModel.removeSongFromPlaylist(playlistId, currentSong.id)
                scope.launch {
                    snackbarHostState.showSnackbar("Removed from playlist")
                }
            } else {
                libraryViewModel.addSongToPlaylist(playlistId, currentSong) { added ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (added) "Added to playlist" else "Song already in playlist"
                        )
                    }
                }
                showAddToPlaylistSheet = false
            }
        }
    )
    }

    if (showNewPlaylistDialog) {
        PlaylistNameDialog(
            title = "New Playlist",
            initialValue = "",
            onDismiss = { showNewPlaylistDialog = false },
            onConfirm = { newName ->
                showNewPlaylistDialog = false
                showAddToPlaylistSheet = false
                scope.launch {
                    val newId = libraryViewModel.createPlaylist(newName, null)
                    libraryViewModel.addSongToPlaylist(newId, currentSong) {}
                    snackbarHostState.showSnackbar("Created '$newName' & added song")
                }
            }
        )
    }
}

@Composable
private fun FullscreenLyricsOverlayHost(
    visible: Boolean,
    song: com.surya.meowsic.domain.Song,
    lyricsState: com.surya.meowsic.data.lyrics.LyricsUiState,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    palette: LiquidGlassTokens.AmbientPalette,
    showRomanized: Boolean,
    isFavorite: Boolean,
    visualMedia: MeowsicVisualMedia?,
    lyricsFontScale: Float,
    onToggleRomanized: () -> Unit,
    onToggleLyricsFontScale: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut() + slideOutVertically { it / 6 }
    ) {
        MeowsicFullscreenLyricsOverlay(
            song = song,
            lyricsState = lyricsState,
            currentPositionMs = positionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            palette = palette,
            showRomanized = showRomanized,
            isFavorite = isFavorite,
            visualMedia = visualMedia,
            lyricsFontScale = lyricsFontScale,
            onToggleRomanized = onToggleRomanized,
            onToggleLyricsFontScale = onToggleLyricsFontScale,
            onFavoriteToggle = onFavoriteToggle,
            onSeekTo = onSeekTo,
            onPlayPause = onPlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onRetry = onRetry,
            onClose = onClose
        )
    }
}

@Immutable
private data class DefaultPlayerTonalPalette(
    val playPauseTonalFill: Color,
    val skipTonalFill: Color,
    val bottomBarContainerFill: Color,
    val bottomSegmentIdleFill: Color,
    val bottomSegmentActiveFill: Color,
    val actionButtonTonalFill: Color,
)

@Composable
private fun rememberDefaultPlayerTonalPalette(
    palette: LiquidGlassTokens.AmbientPalette
): DefaultPlayerTonalPalette {
    val isMonochrome = LocalMeowsicMonochromeTheme.current
    val rawDominant = lerp(palette.primaryContainer, palette.primary, 0.40f)
    val songDominantColor = if (rawDominant.luminance() > 0.42f) {
        lerp(rawDominant, palette.surfaceContainer, 0.42f)
    } else {
        rawDominant
    }
    val hasSongColor = !isMonochrome && songDominantColor.luminance() >= 0.015f

    val animSpec = tween<Color>(durationMillis = 380, easing = FastOutSlowInEasing)
    val playPauseTonalFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(songDominantColor, Color.White, 0.24f).copy(alpha = 0.78f)
        } else {
            Color.White.copy(alpha = 0.22f)
        },
        animationSpec = animSpec,
        label = "tonalPlayPause"
    )
    val skipTonalFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(songDominantColor, Color.White, 0.12f).copy(alpha = 0.56f)
        } else {
            Color.White.copy(alpha = 0.14f)
        },
        animationSpec = animSpec,
        label = "tonalSkip"
    )
    val bottomBarContainerFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(palette.surfaceContainer, Color.Black, 0.28f).copy(alpha = 0.65f)
        } else {
            Color.White.copy(alpha = 0.10f)
        },
        animationSpec = animSpec,
        label = "tonalBottomBar"
    )
    val bottomSegmentIdleFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(songDominantColor, Color.White, 0.10f).copy(alpha = 0.26f)
        } else {
            Color.White.copy(alpha = 0.12f)
        },
        animationSpec = animSpec,
        label = "tonalSegIdle"
    )
    val bottomSegmentActiveFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(songDominantColor, Color.White, 0.26f).copy(alpha = 0.62f)
        } else {
            Color.White.copy(alpha = 0.24f)
        },
        animationSpec = animSpec,
        label = "tonalSegActive"
    )
    val actionButtonTonalFill by animateColorAsState(
        targetValue = if (hasSongColor) {
            lerp(songDominantColor, Color.White, 0.14f).copy(alpha = 0.34f)
        } else {
            Color.White.copy(alpha = 0.14f)
        },
        animationSpec = animSpec,
        label = "tonalActionBtn"
    )

    return DefaultPlayerTonalPalette(
        playPauseTonalFill = playPauseTonalFill,
        skipTonalFill = skipTonalFill,
        bottomBarContainerFill = bottomBarContainerFill,
        bottomSegmentIdleFill = bottomSegmentIdleFill,
        bottomSegmentActiveFill = bottomSegmentActiveFill,
        actionButtonTonalFill = actionButtonTonalFill,
    )
}

@Composable
private fun Modifier.defaultPlayerSurface(
    backdrop: Backdrop,
    liquidGlassEnabled: Boolean,
    shape: CornerBasedShape,
    tonalFill: Color,
    isIconButton: Boolean = false,
    lensHeight: Dp = if (isIconButton) Glass.TopButtonLensHeight else Glass.LensHeight,
    lensAmount: Dp = if (isIconButton) Glass.TopButtonLensAmount else Glass.LensAmount,
): Modifier = if (liquidGlassEnabled) {
    if (isIconButton) {
        this.liquidGlassIconButton(
            backdrop = backdrop,
            enabled = true,
            isDark = true,
            lensHeight = lensHeight,
            lensAmount = lensAmount,
        )
    } else {
        this.liquidGlassPill(
            backdrop = backdrop,
            enabled = true,
            isDark = true,
            shape = shape,
            lensHeight = lensHeight,
            lensAmount = lensAmount,
        )
    }
} else {
    this.background(tonalFill, shape)
}

/**
 * Meowsic AnimatedPlaybackControls: presentation/components/player/AnimatedPlaybackControls.kt
 */
@Composable
private fun MeowsicAnimatedPlaybackControls(
    isPlaying: Boolean,
    tonalPalette: DefaultPlayerTonalPalette,
    liquidGlassEnabled: Boolean,
    playerBackdrop: Backdrop,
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
                .defaultPlayerSurface(
                    backdrop = playerBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    shape = CircleShape,
                    tonalFill = tonalPalette.skipTonalFill,
                    isIconButton = true,
                    lensHeight = 10.dp,
                    lensAmount = 20.dp,
                )
                .clip(CircleShape)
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
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }

        // Play / Pause Morphing Squircle Button
        val playShape = RoundedCornerShape(playCorner)
        Box(
            modifier = Modifier
                .weight(playWeight)
                .fillMaxHeight()
                .defaultPlayerSurface(
                    backdrop = playerBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    shape = playShape,
                    tonalFill = tonalPalette.playPauseTonalFill,
                    lensHeight = 10.dp,
                    lensAmount = 20.dp,
                )
                .clip(playShape)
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
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // Next Button
        Box(
            modifier = Modifier
                .weight(nextWeight)
                .fillMaxHeight()
                .defaultPlayerSurface(
                    backdrop = playerBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    shape = CircleShape,
                    tonalFill = tonalPalette.skipTonalFill,
                    isIconButton = true,
                    lensHeight = 10.dp,
                    lensAmount = 20.dp,
                )
                .clip(CircleShape)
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
                tint = Color.White,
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
    tonalPalette: DefaultPlayerTonalPalette,
    liquidGlassEnabled: Boolean,
    playerBackdrop: Backdrop,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRepeatActive = repeatMode != RepeatMode.OFF

    val pillShape = RoundedCornerShape(percent = 50)
    val selectedSegColor = if (liquidGlassEnabled) Glass.CapsuleFill else tonalPalette.bottomSegmentActiveFill
    val unselectedSegColor = if (liquidGlassEnabled) Color.Transparent else tonalPalette.bottomSegmentIdleFill

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .defaultPlayerSurface(
                backdrop = playerBackdrop,
                liquidGlassEnabled = liquidGlassEnabled,
                shape = pillShape,
                tonalFill = tonalPalette.bottomBarContainerFill,
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(if (liquidGlassEnabled) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isShuffleEnabled,
                showSelectionRim = liquidGlassEnabled,
                shape = pillShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShuffleToggle()
                }
            ) {
                val shuffleTint = when {
                    isShuffleEnabled -> Color.White
                    !liquidGlassEnabled -> Color.White.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.78f)
                }
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = shuffleTint,
                    modifier = Modifier.size(23.dp)
                )
            }

            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isRepeatActive,
                showSelectionRim = liquidGlassEnabled,
                shape = pillShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRepeatToggle()
                }
            ) {
                val repeatIcon = when (repeatMode) {
                    RepeatMode.ONE -> Icons.Rounded.RepeatOne
                    else -> Icons.Rounded.Repeat
                }
                val repeatTint = when {
                    isRepeatActive -> Color.White
                    !liquidGlassEnabled -> Color.White.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.78f)
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = "Repeat",
                    tint = repeatTint,
                    modifier = Modifier.size(23.dp)
                )
            }

            MeowsicConcentricToggleSegment(
                modifier = Modifier.weight(1f),
                selected = isFavorite,
                showSelectionRim = liquidGlassEnabled,
                shape = pillShape,
                selectedContainerColor = selectedSegColor,
                unselectedContainerColor = unselectedSegColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onFavoriteToggle()
                }
            ) {
                val starTint = if (isFavorite || liquidGlassEnabled) Color.White else Color.White.copy(alpha = 0.85f)
                MeowsicFavouriteStarIcon(
                    isFavourite = isFavorite,
                    size = 23.dp,
                    tint = starTint
                )
            }
        }
    }
}

@Composable
private fun MeowsicConcentricToggleSegment(
    selected: Boolean,
    showSelectionRim: Boolean,
    shape: RoundedCornerShape,
    selectedContainerColor: Color,
    unselectedContainerColor: Color,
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
                if (selected && showSelectionRim) {
                    Modifier.rim(shape, isDark = true)
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
