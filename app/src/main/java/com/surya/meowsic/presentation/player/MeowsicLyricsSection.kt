package com.surya.meowsic.presentation.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.lyrics.MeowsicLyricsParser
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.rim
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Scroll-Down Lyrics Card:
 * Appears below the playback controls when scrolling down in FullScreenPlayer.
 * Crisp Meowsic editorial readable lyrics with smooth top/bottom edge fade
 * and automatic English pronunciation (Romanization) toggle for non-Latin songs.
 */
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
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val miniCardBackdrop = rememberLayerBackdrop()
    val cardShape = RoundedCornerShape(28.dp)
    val cardBackgroundColor = remember(palette.primary) {
        palette.primary.copy(alpha = 0.38f).compositeOver(Color(0xFF16161A))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .clip(cardShape)
    ) {
        // Sibling 0: Flat non-glass lyrics card background captured cleanly for mini buttons
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(cardBackgroundColor, cardShape)
                .layerBackdrop(miniCardBackdrop)
        )

        // Sibling 1: Header + lyrics column
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // 1. Header Row: "Lyrics" + Circular 36.dp Liquid Glass Romanization & Expand Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Lyrics",
                    style = TextStyle(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = Color.White
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .liquidGlassIconButton(
                                    backdrop = miniCardBackdrop,
                                    enabled = liquidGlassEnabled,
                                    isDark = true,
                                    lensHeight = 6.dp,
                                    lensAmount = 12.dp,
                                )
                                .then(
                                    if (showRomanized) Modifier.background(Glass.CapsuleFill, CircleShape)
                                    else Modifier
                                )
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleRomanized()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = if (showRomanized) "Show original script" else "Show English pronunciation",
                                tint = if (showRomanized) Color.White else Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .liquidGlassIconButton(
                                backdrop = miniCardBackdrop,
                                enabled = liquidGlassEnabled,
                                isDark = true,
                                lensHeight = 6.dp,
                                lensAmount = 12.dp,
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpandFullscreen()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand full-screen lyrics",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Lyrics Container (310.dp) with Smooth Top/Bottom Edge Fade
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.12f to Color.Black,
                                0.85f to Color.Black,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                when (lyricsState) {
                    is LyricsUiState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = palette.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Finding lyrics...",
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    is LyricsUiState.NotFound -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = lyricsState.message,
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onRetry) {
                                Text(
                                    text = "Retry",
                                    color = palette.primary,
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
                                contentPadding = PaddingValues(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = lyrics.syncedLines,
                                    key = { idx, line -> "${line.timeMs}_$idx" }
                                ) { idx, line ->
                                    val isActive = idx == activeIndex
                                    val alpha by animateFloatAsState(
                                        targetValue = if (isActive) 1.0f else 0.48f,
                                        label = "cardLineAlpha"
                                    )

                                    val lineText = if (showRomanized && !line.romanizedText.isNullOrBlank()) {
                                        line.romanizedText
                                    } else {
                                        line.text
                                    }

                                    Text(
                                        text = lineText,
                                        style = TextStyle(
                                            fontSize = if (isActive) 21.sp else 18.sp,
                                            lineHeight = if (isActive) 29.sp else 26.sp,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold
                                        ),
                                        color = Color.White.copy(alpha = alpha),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSeekTo(line.timeMs)
                                            }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        } else {
                            // Plain lyrics fallback inside card
                            val listState = rememberLazyListState()
                            val displayLines = if (showRomanized && lyrics.romanizedPlainLines.isNotEmpty()) {
                                lyrics.romanizedPlainLines
                            } else {
                                lyrics.plainLines
                            }

                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(onClick = onExpandFullscreen),
                                contentPadding = PaddingValues(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    is LyricsUiState.Idle -> {
                        // Empty in idle
                    }
                }
            }
        }
    }
}

/**
 * Full-Screen Immersive Synced Lyrics Overlay:
 * Editorial progressive word-by-word illumination sweep (60 FPS), crisp depth-of-field hierarchy,
 * automatic center scrolling with 2.5s drag recovery, tap-to-seek, minimal floating controls,
 * and a sleek single-row translucent playback scrubber capsule.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MeowsicFullscreenLyricsOverlay(
    song: Song,
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    palette: LiquidGlassTokens.AmbientPalette,
    showRomanized: Boolean = true,
    onToggleRomanized: () -> Unit = {},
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
    BackHandler(onBack = onClose)

    val meshArtworkUrl = remember(song.thumbnailUrl, song.id) {
        SearchViewModel.upgradeToHighResArtwork(song.thumbnailUrl, song.id)
    }
    val topButtonBg = remember(palette.primary) {
        palette.primary.copy(alpha = 0.55f).compositeOver(Color.Black.copy(alpha = 0.35f))
    }
    val topButtonActiveBg = remember(palette.primary) {
        palette.primary.copy(alpha = 0.78f).compositeOver(Color.Black.copy(alpha = 0.25f))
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
            withFrameMillis { frameMs ->
                startFrameMs = frameMs
            }
            while (true) {
                withFrameMillis { frameMs ->
                    val elapsed = (frameMs - startFrameMs).coerceAtLeast(0L)
                    val raw = basePosMs + elapsed
                    interpolatedPositionMs = if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
                }
            }
        }
    }

    // +180ms vocal anticipation for crisp active-line sweep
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
    var autoScrollPaused by remember(song.id) { mutableStateOf(false) }
    var hasSnappedInitially by remember(song.id) { mutableStateOf(false) }

    // Pause auto-scroll silently while dragging, then automatically glide back after 2.5s
    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            autoScrollPaused = true
        } else if (autoScrollPaused) {
            delay(2500L)
            autoScrollPaused = false
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val lyricsBackdrop = rememberLayerBackdrop()

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Sibling 0: Full-bleed song-bound album color mesh + DstIn-faded scrolling lyrics
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(lyricsBackdrop)
        ) {
            // Dynamic Song-Bound Blurred Album-Art Color Mesh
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
                                .blur(95.dp)
                        )
                    }
                }
            }

            // Contrast veil keeping white lyric typography sharp across bright album hues
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.06f to Color.Transparent,
                                0.16f to Color.Black,
                                0.84f to Color.Black,
                                0.94f to Color.Transparent,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val viewportHeightPx = with(density) { maxHeight.toPx() }

                when (lyricsState) {
                    is LyricsUiState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = palette.primary,
                                strokeWidth = 3.5.dp,
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Finding lyrics...",
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is LyricsUiState.NotFound -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = lyricsState.message,
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(onClick = onRetry) {
                                Text(
                                    text = "Retry",
                                    color = palette.primary,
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
                                val centerOffset = -(viewportHeightPx * 0.30f).toInt()
                                if (!hasSnappedInitially) {
                                    listState.scrollToItem(
                                        index = activeIndex,
                                        scrollOffset = centerOffset
                                    )
                                    hasSnappedInitially = true
                                } else {
                                    listState.animateScrollToItem(
                                        index = activeIndex,
                                        scrollOffset = centerOffset
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 24.dp,
                                end = 24.dp,
                                top = statusBarTop + 96.dp,
                                bottom = navBarBottom + 140.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            if (lyrics.hasSynced) {
                                itemsIndexed(
                                    items = lyrics.syncedLines,
                                    key = { idx, line -> "${line.timeMs}_$idx" }
                                ) { idx, line ->
                                    val isActive = idx == activeIndex
                                    val isPast = activeIndex >= 0 && idx < activeIndex

                                    val targetAlpha = when {
                                        isActive -> 1.0f
                                        isPast -> 0.52f
                                        activeIndex >= 0 && idx - activeIndex <= 2 -> 0.38f
                                        else -> 0.26f
                                    }
                                    val lineAlpha by animateFloatAsState(
                                        targetValue = targetAlpha,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        label = "lyricLineAlpha"
                                    )
                                    val scale by animateFloatAsState(
                                        targetValue = if (isActive) 1.03f else 0.97f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        label = "lyricLineScale"
                                    )

                                    val lineText = if (showRomanized && !line.romanizedText.isNullOrBlank()) {
                                        line.romanizedText
                                    } else {
                                        line.text
                                    }

                                    val words = remember(lineText) {
                                        lineText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                                    }
                                    val lineStartMs = line.timeMs
                                    val lineEndMs = remember(lyrics, idx) {
                                        lyrics.syncedLines.getOrNull(idx + 1)?.timeMs ?: (lineStartMs + 4500L)
                                    }

                                    val lineModifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            autoScrollPaused = false
                                            val targetMs = line.timeMs.coerceAtLeast(0L)
                                            pendingSeekTargetMs = targetMs
                                            onSeekTo(targetMs)
                                        }
                                        .padding(vertical = 4.dp)

                                    if (isActive && words.isNotEmpty()) {
                                        val lineDurationMs = (lineEndMs - lineStartMs).coerceAtLeast(800L).toFloat()
                                        val lineProgress = ((effectiveSyncPosMs - lineStartMs).toFloat() / lineDurationMs)
                                            .coerceIn(0f, 1f)
                                        val wordCount = words.size
                                        val dimWhite = Color.White.copy(alpha = 0.45f)

                                        val sweptLine = buildAnnotatedString {
                                            words.forEachIndexed { wIndex, word ->
                                                if (wIndex > 0) {
                                                    append(' ')
                                                }
                                                val wordStart = wIndex.toFloat() / wordCount.toFloat()
                                                val wordEnd = (wIndex + 1).toFloat() / wordCount.toFloat()
                                                val wordFraction = ((lineProgress - wordStart) / (wordEnd - wordStart))
                                                    .coerceIn(0f, 1f)
                                                val wordColor = lerp(dimWhite, Color.White, wordFraction)
                                                val activePeak = sin(wordFraction * PI).toFloat()
                                                val wordGlow = (wordFraction * 0.35f + activePeak * 0.65f).coerceIn(0f, 1f)

                                                withStyle(
                                                    SpanStyle(
                                                        color = wordColor,
                                                        shadow = if (wordGlow > 0.01f) {
                                                            Shadow(
                                                                color = Color.White.copy(alpha = 0.45f * wordGlow),
                                                                blurRadius = 14f
                                                            )
                                                        } else null
                                                    )
                                                ) {
                                                    append(word)
                                                }
                                            }
                                        }

                                        Text(
                                            text = sweptLine,
                                            style = TextStyle(
                                                fontSize = 28.sp,
                                                lineHeight = 36.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = (-0.4).sp
                                            ),
                                            modifier = lineModifier
                                        )
                                    } else {
                                        Text(
                                            text = lineText,
                                            style = TextStyle(
                                                fontSize = if (isActive) 28.sp else 26.sp,
                                                lineHeight = if (isActive) 36.sp else 34.sp,
                                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                                letterSpacing = if (isActive) (-0.4).sp else (-0.2).sp
                                            ),
                                            color = Color.White.copy(alpha = lineAlpha),
                                            modifier = lineModifier
                                        )
                                    }
                                }
                            } else {
                                val displayLines = if (showRomanized && lyrics.romanizedPlainLines.isNotEmpty()) {
                                    lyrics.romanizedPlainLines
                                } else {
                                    lyrics.plainLines
                                }

                                itemsIndexed(displayLines) { _, lineText ->
                                    Text(
                                        text = lineText,
                                        style = TextStyle(
                                            fontSize = 24.sp,
                                            lineHeight = 34.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color.White.copy(alpha = 0.86f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    is LyricsUiState.Idle -> {}
                }
            }
        }

        // 2. Minimal Floating Top Bar (Album-Tinted Close + Script Toggle | Rounded Album Art)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .liquidGlassIconButton(
                            backdrop = lyricsBackdrop,
                            enabled = liquidGlassEnabled,
                            isDark = true,
                        )
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close full-screen lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlassIconButton(
                                backdrop = lyricsBackdrop,
                                enabled = liquidGlassEnabled,
                                isDark = true,
                            )
                            .then(
                                if (showRomanized) {
                                    Modifier
                                        .background(Glass.CapsuleFill, CircleShape)
                                        .rim(CircleShape, isDark = true)
                                } else Modifier
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRomanized()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = if (showRomanized) "Show original script" else "Show English pronunciation",
                            tint = if (showRomanized) Color.White else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AsyncImage(
                model = meshArtworkUrl.ifBlank { song.thumbnailUrl },
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(62.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E172E))
            )
        }

        // 3. Sleek Single-Row Translucent Scrubber Capsule (Sibling of lyricsBackdrop)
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

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .liquidGlassPill(
                    backdrop = lyricsBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = true,
                    shape = RoundedCornerShape(28.dp),
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = if (isPlaying) MeowsicIcons.RoundedPause else MeowsicIcons.RoundedPlay,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = formatTime(displayedPosMs),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    softWrap = false
                )

                Slider(
                    value = sliderFraction,
                    onValueChange = { fraction ->
                        if (durationMs > 0L) {
                            isDraggingScrubber = true
                            dragFraction = fraction.coerceIn(0f, 1f)
                        }
                    },
                    onValueChangeFinished = {
                        if (durationMs > 0L && isDraggingScrubber) {
                            val targetMs = (dragFraction * durationMs).toLong()
                            pendingSeekTargetMs = targetMs
                            isDraggingScrubber = false
                            onSeekTo(targetMs)
                        }
                    },
                    enabled = durationMs > 0L,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                        disabledThumbColor = Color.White,
                        disabledActiveTrackColor = Color.White,
                        disabledInactiveTrackColor = Color.White.copy(alpha = 0.24f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                Text(
                    text = formatTime(durationMs),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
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
