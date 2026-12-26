package com.surya.meowsic.presentation.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.canvas.MeowsicVisualMedia
import com.surya.meowsic.data.canvas.VisualMediaKind
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.lyrics.MeowsicLyricsParser
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.components.MeowsicSpotifyCanvasBackdrop
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import com.surya.meowsic.ui.theme.rememberMeowsicGlassLuminance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val INSTRUMENTAL_GAP_THRESHOLD_MS = 5_000L

internal fun hasInstrumentalGap(startMs: Long, endMs: Long): Boolean {
    return (endMs - startMs) > INSTRUMENTAL_GAP_THRESHOLD_MS
}

internal fun resolveLyricDisplayText(
    originalText: String,
    translatedText: String?,
    isTranslationEnabled: Boolean
): String {
    return if (isTranslationEnabled) {
        translatedText?.takeIf { it.isNotBlank() } ?: originalText
    } else {
        originalText
    }
}

/**
 * Inline Liquid Glass Lyrics Card inside Meowsic's Now Playing screen.
 * Binds directly to the Now Playing [backdrop] so live Canvas / artwork refracts cleanly through
 * Pure Liquid Glass, Frosted Glass, or the clean dark translucent Off fallback.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MeowsicLyricsCard(
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    palette: LiquidGlassTokens.AmbientPalette,
    showRomanized: Boolean = true,
    onToggleRomanized: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    onExpandFullscreen: () -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val cardShape = RoundedCornerShape(28.dp)
    val glassLayer = rememberGraphicsLayer()
    val glassLuminance = rememberMeowsicGlassLuminance(
        source = glassLayer,
        enabled = liquidGlassEnabled && Glass.supportsBlur && backdrop != null
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .clip(cardShape)
            .meowsicNowPlayingGlassCard(
                backdrop = backdrop,
                shape = cardShape,
                enabled = liquidGlassEnabled,
                frostedLayer = glassLayer,
                frostedLuminance = { glassLuminance.value }
            )
    ) {
        // 1. Header Row: "Lyrics" + 36.dp circular glass Translate & Expand pills inside 48.dp touch targets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Lyrics",
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.35f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f
                    )
                ),
                color = Color.White
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                    LyricsGlassActionButton(
                        contentDescription = if (showRomanized) "Show original script" else "Show pronunciation",
                        isActive = showRomanized,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRomanized()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LyricsGlassActionButton(
                    contentDescription = "Expand full-screen lyrics",
                    isActive = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpandFullscreen()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // 2. Inline Lyrics Viewport with 16.dp top / 28.dp bottom DstIn edge fade
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .verticalEdgeFade(topFade = 16.dp, bottomFade = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            when (lyricsState) {
                is LyricsUiState.Loading -> {
                    LyricsShimmerBars(modifier = Modifier.fillMaxWidth())
                }
                is LyricsUiState.NotFound -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color(0x80FFFFFF),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Lyrics aren't available for this track",
                            color = Color(0xB3FFFFFF),
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onRetry) {
                            Text(
                                text = "Retry",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                is LyricsUiState.Success -> {
                    val lyrics = lyricsState.lyrics
                    if (lyrics.hasSynced) {
                        val activeIndex = remember(lyrics, currentPositionMs) {
                            MeowsicLyricsParser.findActiveLineIndex(lyrics.syncedLines, currentPositionMs)
                        }
                        val listState = rememberLazyListState()
                        val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
                        var autoScrollPaused by remember(lyrics) { mutableStateOf(false) }

                        LaunchedEffect(isUserDragging) {
                            if (isUserDragging) {
                                autoScrollPaused = true
                            } else if (autoScrollPaused) {
                                delay(2500L)
                                autoScrollPaused = false
                            }
                        }

                        LaunchedEffect(activeIndex, autoScrollPaused) {
                            if (activeIndex >= 0 && !autoScrollPaused) {
                                listState.animateScrollToItem(index = (activeIndex - 1).coerceAtLeast(0))
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = lyrics.syncedLines,
                                key = { idx, line -> "${line.timeMs}_$idx" }
                            ) { idx, line ->
                                val isActive = idx == activeIndex
                                val isPassed = activeIndex >= 0 && idx < activeIndex
                                val targetAlpha = when {
                                    isActive -> 1.0f
                                    isPassed -> 0.36f
                                    else -> 0.62f
                                }
                                val alpha by animateFloatAsState(
                                    targetValue = targetAlpha,
                                    animationSpec = tween(220),
                                    label = "inlineLyricAlpha"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.02f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "inlineLyricScale"
                                )
                                val lineText = resolveLyricDisplayText(
                                    originalText = line.text,
                                    translatedText = line.romanizedText,
                                    isTranslationEnabled = showRomanized
                                )

                                Text(
                                    text = lineText,
                                    style = TextStyle(
                                        fontSize = if (isActive) 20.sp else 19.sp,
                                        lineHeight = if (isActive) 28.sp else 26.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                        shadow = if (isActive) {
                                            Shadow(
                                                color = Color.White.copy(alpha = 0.28f),
                                                blurRadius = 10f
                                            )
                                        } else null
                                    ),
                                    color = Color.White.copy(alpha = alpha),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSeekTo(line.timeMs)
                                        }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    } else {
                        val displayLines = remember(lyrics, showRomanized) {
                            lyrics.plainLines.mapIndexed { idx, original ->
                                resolveLyricDisplayText(
                                    originalText = original,
                                    translatedText = lyrics.romanizedPlainLines.getOrNull(idx),
                                    isTranslationEnabled = showRomanized
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(onClick = onExpandFullscreen),
                            contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(displayLines) { _, lineText ->
                                Text(
                                    text = lineText,
                                    style = TextStyle(
                                        fontSize = 18.sp,
                                        lineHeight = 27.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                is LyricsUiState.Idle -> {
                    LyricsShimmerBars(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun LyricsGlassActionButton(
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "lyricsActionScale"
    )
    val bgColor = if (isActive) Color(0xCCDC2039) else Color.White.copy(alpha = 0.14f)

    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(bgColor)
                .border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}

@Composable
private fun LyricsShimmerBars(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "lyricsShimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lyricsShimmerAlpha"
    )
    val fractions = remember { listOf(0.86f, 0.64f, 0.92f, 0.56f) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.Start
    ) {
        fractions.forEach { widthFraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .height(20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = alpha))
            )
        }
    }
}

/**
 * Full-Screen Liquid Glass Lyrics Page:
 * Living Canvas / blurred album-art backdrop with vignette, floating Liquid Glass top header,
 * Apple Music-style synced lyrics stage (depth-of-field blur that clears immediately on scroll,
 * translation sub-lines, instrumental interlude dots, floating "Sync to playback" glass pill),
 * and floating Liquid Glass bottom playback dock with 5-point Star and persisted font-size toggle.
 */
@Composable
fun MeowsicFullscreenLyricsOverlay(
    song: Song,
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    palette: LiquidGlassTokens.AmbientPalette,
    showRomanized: Boolean = true,
    isFavorite: Boolean = false,
    visualMedia: MeowsicVisualMedia? = null,
    lyricsFontScale: Float = 1.0f,
    onToggleRomanized: () -> Unit = {},
    onToggleLyricsFontScale: () -> Unit = {},
    onFavoriteToggle: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    val meshArtworkUrl = remember(song.thumbnailUrl, song.id) {
        SearchViewModel.upgradeToHighResArtwork(song.thumbnailUrl, song.id)
    }

    // 60 FPS interpolated playback clock between player position ticks
    var interpolatedPositionMs by remember(song.id) { mutableLongStateOf(currentPositionMs) }
    var pendingSeekTargetMs by remember(song.id) { mutableStateOf<Long?>(null) }

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            delay(600L)
            pendingSeekTargetMs = null
        }
    }

    LaunchedEffect(song.id, isPlaying, currentPositionMs, durationMs) {
        val pending = pendingSeekTargetMs
        if (pending != null && abs(currentPositionMs - pending) < 1500L) {
            pendingSeekTargetMs = null
        }
        interpolatedPositionMs = currentPositionMs
        if (isPlaying) {
            val basePosMs = currentPositionMs
            var startFrameMs = 0L
            withFrameMillis { frameMs -> startFrameMs = frameMs }
            while (true) {
                withFrameMillis { frameMs ->
                    val elapsed = (frameMs - startFrameMs).coerceAtLeast(0L)
                    val raw = basePosMs + elapsed
                    interpolatedPositionMs = if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
                }
            }
        }
    }

    val effectivePositionMs = pendingSeekTargetMs ?: interpolatedPositionMs
    val effectiveSyncPosMs = (effectivePositionMs + 180L).coerceAtLeast(0L)
    val syncedLyrics = (lyricsState as? LyricsUiState.Success)?.lyrics?.takeIf { it.hasSynced }
    val activeSyncedIndex = remember(syncedLyrics, effectiveSyncPosMs) {
        if (syncedLyrics != null) {
            MeowsicLyricsParser.findActiveLineIndex(syncedLyrics.syncedLines, effectiveSyncPosMs)
        } else {
            -1
        }
    }

    val listState = rememberLazyListState()
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val isScrollingManually = isUserDragging || listState.isScrollInProgress
    var autoScrollPaused by remember(song.id) { mutableStateOf(false) }
    var clearBlurForReading by remember(song.id) { mutableStateOf(false) }
    var hasSnappedInitially by remember(song.id) { mutableStateOf(false) }

    // Smoothly drop line blur to 0.dp whenever user scrolls and keep razor-sharp for 3 seconds after coast stops
    LaunchedEffect(isUserDragging, isScrollingManually) {
        if (isUserDragging) {
            autoScrollPaused = true
            clearBlurForReading = true
        } else if (!isScrollingManually && clearBlurForReading) {
            delay(3000L)
            clearBlurForReading = false
            autoScrollPaused = false
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val lyricsBackdrop = rememberLayerBackdrop()
    val topBarLayer = rememberGraphicsLayer()
    val topBarLuminance = rememberMeowsicGlassLuminance(
        source = topBarLayer,
        enabled = liquidGlassEnabled && Glass.supportsBlur
    )
    val bottomDockLayer = rememberGraphicsLayer()
    val bottomDockLuminance = rememberMeowsicGlassLuminance(
        source = bottomDockLayer,
        enabled = liquidGlassEnabled && Glass.supportsBlur
    )
    val syncPillLayer = rememberGraphicsLayer()
    val syncPillLuminance = rememberMeowsicGlassLuminance(
        source = syncPillLayer,
        enabled = autoScrollPaused && liquidGlassEnabled && Glass.supportsBlur
    )
    val isCanvasVideo = visualMedia?.kind == VisualMediaKind.SPOTIFY_CANVAS
    val fontScale = lyricsFontScale.coerceIn(0.95f, 1.25f)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Living Backdrop Canvas captured for floating glass top bar, sync pill, and bottom dock
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(lyricsBackdrop)
        ) {
            AnimatedContent(
                targetState = song.thumbnailUrl,
                transitionSpec = { fadeIn(tween(900)).togetherWith(fadeOut(tween(900))) },
                label = "lyricsColorMeshBackdrop"
            ) { targetThumb ->
                val resolvedUrl = remember(targetThumb, song.id) {
                    SearchViewModel.upgradeToHighResArtwork(targetThumb, song.id)
                        .ifBlank { meshArtworkUrl }
                }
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
                ) {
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
                                .graphicsLayer {
                                    scaleX = 1.35f
                                    scaleY = 1.35f
                                }
                                .blur(90.dp)
                        )
                    }
                }
            }

            if (isCanvasVideo) {
                MeowsicSpotifyCanvasBackdrop(
                    videoUrl = visualMedia?.videoUrl,
                    enabled = true,
                    isPlayingMusic = isPlaying,
                    isVisible = true,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Dynamic vertical vignette: #40000000 top -> #26000000 center -> #73000000 bottom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color(0x40000000),
                            0.50f to Color(0x26000000),
                            1.00f to Color(0x73000000)
                        )
                    )
            )
        }

        // 2. Center Apple Music-Style Synced Lyrics Stage (48.dp top / 64.dp bottom DstIn fade)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .verticalEdgeFade(topFade = 48.dp, bottomFade = 64.dp),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val viewportHeightPx = with(density) { maxHeight.toPx() }
            val sweetSpotOffsetPx = -(viewportHeightPx * 0.35f).toInt()

            when (lyricsState) {
                is LyricsUiState.Loading -> {
                    LyricsShimmerBars(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp)
                    )
                }
                is LyricsUiState.NotFound -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color(0x80FFFFFF),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Lyrics aren't available for this track",
                            color = Color(0xB3FFFFFF),
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = onRetry) {
                            Text(
                                text = "Retry",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
                is LyricsUiState.Success -> {
                    val lyrics = lyricsState.lyrics
                    val activeIndex = activeSyncedIndex

                    LaunchedEffect(activeIndex, autoScrollPaused, viewportHeightPx) {
                        if (lyrics.hasSynced && activeIndex >= 0 && !autoScrollPaused && viewportHeightPx > 0f) {
                            if (!hasSnappedInitially) {
                                listState.scrollToItem(index = activeIndex, scrollOffset = sweetSpotOffsetPx)
                                hasSnappedInitially = true
                            } else {
                                listState.animateScrollToItem(index = activeIndex, scrollOffset = sweetSpotOffsetPx)
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = statusBarTop + 100.dp,
                            bottom = navBarBottom + 178.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        if (lyrics.hasSynced) {
                            // Intro instrumental interlude dots when first lyric starts after 5s
                            val firstLineMs = lyrics.syncedLines.firstOrNull()?.timeMs ?: 0L
                            if (hasInstrumentalGap(0L, firstLineMs) && effectiveSyncPosMs < firstLineMs) {
                                item(key = "instrumental_intro") {
                                    InstrumentalInterludeDots(
                                        progress = (effectiveSyncPosMs.toFloat() / firstLineMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    )
                                }
                            }

                            itemsIndexed(
                                items = lyrics.syncedLines,
                                key = { idx, line -> "${line.timeMs}_$idx" }
                            ) { idx, line ->
                                val isActive = idx == activeIndex
                                val isPast = activeIndex >= 0 && idx < activeIndex
                                val distance = if (activeIndex >= 0) abs(idx - activeIndex) else 0

                                val targetAlpha = when {
                                    isActive -> 1.0f
                                    clearBlurForReading -> 0.78f
                                    isPast -> 0.32f
                                    else -> 0.56f
                                }
                                val lineAlpha by animateFloatAsState(
                                    targetValue = targetAlpha,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "fsLyricAlpha"
                                )
                                val targetBlur = when {
                                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> 0.dp
                                    clearBlurForReading || isActive -> 0.dp
                                    distance == 1 -> 1.0.dp
                                    else -> 2.0.dp
                                }
                                val blurRadius by animateDpAsState(
                                    targetValue = targetBlur,
                                    animationSpec = tween(durationMillis = 260),
                                    label = "fsLyricBlur"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.03f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "fsLyricScale"
                                )
                                val displayText = resolveLyricDisplayText(
                                    originalText = line.text,
                                    translatedText = line.romanizedText,
                                    isTranslationEnabled = showRomanized
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .then(
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.05.dp) {
                                                Modifier.blur(blurRadius)
                                            } else Modifier
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            autoScrollPaused = false
                                            clearBlurForReading = false
                                            val targetMs = line.timeMs.coerceAtLeast(0L)
                                            pendingSeekTargetMs = targetMs
                                            onSeekTo(targetMs)
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = displayText,
                                        style = TextStyle(
                                            fontSize = (if (isActive) 27f else 25f).sp * fontScale,
                                            lineHeight = (if (isActive) 36f else 34f).sp * fontScale,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                            letterSpacing = if (isActive) (-0.4).sp else (-0.2).sp,
                                            shadow = if (isActive) {
                                                Shadow(
                                                    color = Color.White.copy(alpha = 0.32f),
                                                    blurRadius = 14f
                                                )
                                            } else null
                                        ),
                                        color = Color.White.copy(alpha = lineAlpha)
                                    )
                                    val nextStartMs = lyrics.syncedLines.getOrNull(idx + 1)?.timeMs
                                    if (nextStartMs != null &&
                                        hasInstrumentalGap(line.timeMs, nextStartMs) &&
                                        effectiveSyncPosMs in line.timeMs until nextStartMs
                                    ) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        val gapProgress = ((effectiveSyncPosMs - line.timeMs).toFloat() /
                                            (nextStartMs - line.timeMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                                        InstrumentalInterludeDots(progress = gapProgress)
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(lyrics.plainLines) { idx, lineText ->
                                val displayText = resolveLyricDisplayText(
                                    originalText = lineText,
                                    translatedText = lyrics.romanizedPlainLines.getOrNull(idx),
                                    isTranslationEnabled = showRomanized
                                )
                                Text(
                                    text = displayText,
                                    style = TextStyle(
                                        fontSize = 23.sp * fontScale,
                                        lineHeight = 32.sp * fontScale,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                is LyricsUiState.Idle -> {}
            }
        }

        // 3. Floating Liquid Glass Top Header Bar (60.dp capsule, 40.dp art + title/artist + Translate + Collapse)
        val topShape = RoundedCornerShape(24.dp)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(60.dp)
                .clip(topShape)
                .meowsicNowPlayingGlassCard(
                    backdrop = lyricsBackdrop,
                    shape = topShape,
                    enabled = liquidGlassEnabled,
                    frostedLayer = topBarLayer,
                    frostedLuminance = { topBarLuminance.value }
                )
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = meshArtworkUrl.ifBlank { song.thumbnailUrl },
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E172E))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    color = Color(0xCCFFFFFF),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                LyricsGlassActionButton(
                    contentDescription = if (showRomanized) "Hide translation" else "Show translation",
                    isActive = showRomanized,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleRomanized()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LyricsGlassActionButton(
                contentDescription = "Collapse full-screen lyrics",
                isActive = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClose()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloseFullscreen,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 4. Floating "Sync to playback" Pill + Bottom Playback Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = autoScrollPaused && syncedLyrics != null && activeSyncedIndex >= 0,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                val pillShape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .clip(pillShape)
                        .meowsicNowPlayingGlassCard(
                            backdrop = lyricsBackdrop,
                            shape = pillShape,
                            enabled = liquidGlassEnabled,
                            frostedLayer = syncPillLayer,
                            frostedLuminance = { syncPillLuminance.value },
                            useLensRefraction = false
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            autoScrollPaused = false
                            clearBlurForReading = false
                            val idx = activeSyncedIndex.coerceAtLeast(0)
                            scope.launch {
                                listState.animateScrollToItem(index = idx)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sync to playback",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Floating Liquid Glass Bottom Playback Dock
            val dockShape = RoundedCornerShape(28.dp)
            var isDraggingScrubber by remember(song.id) { mutableStateOf(false) }
            var dragFraction by remember(song.id) { mutableFloatStateOf(0f) }
            val displayedPosMs = if (isDraggingScrubber && durationMs > 0L) {
                (dragFraction * durationMs).toLong()
            } else {
                effectivePositionMs.coerceAtLeast(0L)
            }
            val sliderFraction = when {
                isDraggingScrubber -> dragFraction
                durationMs > 0L -> (effectivePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(dockShape)
                    .meowsicNowPlayingGlassCard(
                        backdrop = lyricsBackdrop,
                        shape = dockShape,
                        enabled = liquidGlassEnabled,
                        frostedLayer = bottomDockLayer,
                        frostedLuminance = { bottomDockLuminance.value }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Compact Scrubbable Progress Row: slim 3.dp track + 10.dp thumb on drag + 11.sp tnum timestamps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(displayedPosMs),
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        softWrap = false
                    )
                    CompactScrubTrack(
                        fraction = sliderFraction,
                        isDragging = isDraggingScrubber,
                        enabled = durationMs > 0L,
                        onScrub = { next ->
                            isDraggingScrubber = true
                            dragFraction = next
                        },
                        onScrubEnd = {
                            if (durationMs > 0L) {
                                val targetMs = (dragFraction * durationMs).toLong()
                                pendingSeekTargetMs = targetMs
                                onSeekTo(targetMs)
                            }
                            isDraggingScrubber = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    Text(
                        text = formatTime(durationMs),
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Transport Row: 5-Point Star, Previous, Play/Pause, Next, Font-Size Toggle (A- / A+)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // 5-Point Star Favourite Toggle (zero hearts)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFavoriteToggle()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        MeowsicFavouriteStarIcon(
                            isFavourite = isFavorite,
                            size = 24.dp,
                            tint = if (isFavorite) Color(0xFFFA243C) else Color(0xE6FFFFFF)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayPause()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xF2FFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color(0xFF141418),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Persisted Lyrics Font-Size Toggle (A / A+)
                    val isLargeFont = fontScale >= 1.1f
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLyricsFontScale()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLargeFont) Color.White.copy(alpha = 0.22f)
                                    else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isLargeFont) "A−" else "A+",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactScrubTrack(
    fraction: Float,
    isDragging: Boolean,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "lyricsScrubThumb"
    )
    Box(
        modifier = modifier
            .height(28.dp)
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                onScrub((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                onScrubEnd()
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = onScrubEnd,
                                onDragCancel = onScrubEnd
                            ) { change, _ ->
                                change.consume()
                                onScrub((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                            }
                        }
                } else Modifier
            )
            .drawWithContent {
                val trackH = 3.dp.toPx()
                val centerY = size.height / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)
                drawRoundRect(
                    color = Color(0x4DFFFFFF),
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )
                val activeW = (size.width * fraction.coerceIn(0f, 1f))
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = corner
                )
                val r = thumbRadius.toPx()
                if (r > 0.5f) {
                    drawCircle(
                        color = Color.White,
                        radius = r,
                        center = Offset(activeW.coerceIn(r, (size.width - r).coerceAtLeast(r)), centerY)
                    )
                }
            }
    )
}

@Composable
private fun InstrumentalInterludeDots(
    progress: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val phase = ((progress * 3f) - index).coerceIn(0f, 1f)
            val pulse = 0.72f + 0.36f * sin(phase * PI).toFloat()
            val alpha = 0.32f + 0.58f * phase
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alpha))
            )
        }
    }
}

private fun Modifier.verticalEdgeFade(topFade: Dp, bottomFade: Dp): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val topPx = topFade.toPx().coerceAtMost(size.height / 2f)
        val bottomPx = bottomFade.toPx().coerceAtMost(size.height / 2f)
        if (topPx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx
                ),
                size = Size(size.width, topPx),
                blendMode = BlendMode.DstIn
            )
        }
        if (bottomPx > 0f) {
            val startY = (size.height - bottomPx).coerceAtLeast(0f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = startY,
                    endY = size.height
                ),
                topLeft = Offset(0f, startY),
                size = Size(size.width, bottomPx),
                blendMode = BlendMode.DstIn
            )
        }
    }

private fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
