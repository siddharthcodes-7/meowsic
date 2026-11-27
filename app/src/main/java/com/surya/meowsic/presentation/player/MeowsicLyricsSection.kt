package com.surya.meowsic.presentation.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.lyrics.MeowsicLyricsParser
import com.surya.meowsic.domain.Song
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.meowsicBackdropSource
import com.surya.meowsic.ui.glass.meowsicLiquidGlass
import com.surya.meowsic.ui.glass.rememberMeowsicBackdropState
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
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
    val cardBackgroundColor = remember(palette.primary) {
        palette.primary.copy(alpha = 0.38f).compositeOver(Color(0xFF16161A))
    }
    val glassCardTint = remember(palette.primary) {
        palette.primary.copy(alpha = 0.22f).compositeOver(Color(0xFF0B0B10)).copy(alpha = 0.46f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .then(
                if (liquidGlassEnabled) {
                    Modifier.meowsicLiquidGlass(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        blurRadius = 12.dp,
                        refractionHeight = 20.dp,
                        refractionAmount = 20.dp,
                        chromaticAberration = true,
                        tintColor = glassCardTint,
                        interactivePress = false
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(28.dp),
        color = if (liquidGlassEnabled) Color.Transparent else cardBackgroundColor,
        border = if (liquidGlassEnabled) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.09f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // 1. Header Row: "Lyrics" + Romanization Toggle Pill + Tonal Expand Pill Button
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
                    // Compact Romanization Toggle Pill (only shown when lyrics contain non-Latin scripts)
                    if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showRomanized) palette.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (showRomanized) palette.primary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.15f)
                            ),
                            modifier = Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRomanized()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = "Toggle English Pronunciation",
                                    tint = if (showRomanized) palette.primary else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (showRomanized) "EN" else "Original",
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (showRomanized) Color.White else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.clickable { onExpandFullscreen() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Expand",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Expand",
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White
                            )
                        }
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
 * and a compact expandable SYNC offset adjuster per track.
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
    BackHandler(onBack = onClose)

    val topTint = remember(palette.primary) {
        palette.primary.copy(alpha = 0.55f).compositeOver(Color(0xFF0E0E12))
    }
    val bottomTint = Color(0xFF0B0B0E)

    // Per-track sync offset memory (resets cleanly to 0L for unadjusted tracks)
    val lyricsOffsetMap = remember { mutableStateMapOf<String, Long>() }
    val lyricsOffsetMs = lyricsOffsetMap[song.id] ?: 0L

    fun updateOffset(newOffsetMs: Long) {
        val clamped = newOffsetMs.coerceIn(-10_000L, 10_000L)
        if (clamped == 0L) {
            lyricsOffsetMap.remove(song.id)
        } else {
            lyricsOffsetMap[song.id] = clamped
        }
    }

    // 60 FPS interpolated playback clock between player position ticks
    var interpolatedPositionMs by remember(song.id) { mutableLongStateOf(currentPositionMs) }
    LaunchedEffect(song.id, isPlaying, currentPositionMs, durationMs) {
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

    // +180ms vocal anticipation + user per-track SYNC offset
    val effectiveSyncPosMs = (interpolatedPositionMs + lyricsOffsetMs + 180L).coerceAtLeast(0L)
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
    val lyricsBackdrop = rememberMeowsicBackdropState()

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Sibling 0: Immersive Gradient + Full-Bleed Lyrics Canvas (Backdrop Source when Liquid Glass is ON)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(topTint, bottomTint)
                    )
                )
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicBackdropSource(lyricsBackdrop)
                    } else Modifier
                )
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.06f to Color.Transparent,
                            0.15f to Color.Black,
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
                            top = statusBarTop + 100.dp,
                            bottom = navBarBottom + 140.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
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
                                    isPast -> 0.26f
                                    else -> 0.38f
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
                                    targetValue = if (isActive) 1.03f else 0.96f,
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
                                        onSeekTo((line.timeMs - lyricsOffsetMs).coerceAtLeast(0L))
                                    }
                                    .padding(vertical = 4.dp)

                                if (isActive && words.isNotEmpty()) {
                                    val lineDurationMs = (lineEndMs - lineStartMs).coerceAtLeast(800L).toFloat()
                                    val lineProgress = ((effectiveSyncPosMs - lineStartMs).toFloat() / lineDurationMs)
                                        .coerceIn(0f, 1f)
                                    val wordCount = words.size
                                    val dimWhite = Color.White.copy(alpha = 0.40f)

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
                                            fontSize = 29.sp,
                                            lineHeight = 38.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.4).sp
                                        ),
                                        modifier = lineModifier
                                    )
                                } else {
                                    Text(
                                        text = lineText,
                                        style = TextStyle(
                                            fontSize = if (isActive) 29.sp else 26.sp,
                                            lineHeight = if (isActive) 38.sp else 35.sp,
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

        // 2. Minimal Floating Top Bar (Close + Conditional Script Toggle | Rounded Album Art)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClose()
                    },
                    shape = CircleShape,
                    color = if (liquidGlassEnabled) Color.Transparent else Color.White.copy(alpha = 0.18f),
                    modifier = Modifier
                        .size(44.dp)
                        .then(
                            if (liquidGlassEnabled) {
                                Modifier.meowsicLiquidGlass(
                                    backdropOverride = lyricsBackdrop,
                                    shape = CircleShape,
                                    cornerRadius = 22.dp,
                                    blurRadius = 8.dp,
                                    refractionHeight = 14.dp,
                                    refractionAmount = 14.dp,
                                    tintColor = Color(0xFF0C0C10).copy(alpha = 0.34f)
                                )
                            } else Modifier
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close full-screen lyrics",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRomanized()
                        },
                        shape = CircleShape,
                        color = when {
                            liquidGlassEnabled -> Color.Transparent
                            showRomanized -> palette.primary.copy(alpha = 0.34f)
                            else -> Color.White.copy(alpha = 0.18f)
                        },
                        border = if (!liquidGlassEnabled && showRomanized) {
                            BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.80f))
                        } else null,
                        modifier = Modifier
                            .size(44.dp)
                            .then(
                                if (liquidGlassEnabled) {
                                    Modifier.meowsicLiquidGlass(
                                        backdropOverride = lyricsBackdrop,
                                        shape = CircleShape,
                                        cornerRadius = 22.dp,
                                        blurRadius = 8.dp,
                                        refractionHeight = 14.dp,
                                        refractionAmount = 14.dp,
                                        tintColor = if (showRomanized) {
                                            palette.primary.copy(alpha = 0.34f)
                                        } else {
                                            Color(0xFF0C0C10).copy(alpha = 0.34f)
                                        }
                                    )
                                } else Modifier
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = if (showRomanized) "Show original script" else "Show English pronunciation",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E172E))
            )
        }

        // 3. Compact Floating Bottom SYNC Auto-Adjust Pill
        var isSyncExpanded by remember { mutableStateOf(false) }
        val pillCornerRadius by animateDpAsState(
            targetValue = if (isSyncExpanded) 24.dp else 32.dp,
            label = "syncPillRadius"
        )

        val pillShape = RoundedCornerShape(pillCornerRadius)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .then(if (isSyncExpanded) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = lyricsBackdrop,
                            shape = pillShape,
                            cornerRadius = pillCornerRadius,
                            blurRadius = 10.dp,
                            refractionHeight = 16.dp,
                            refractionAmount = 16.dp,
                            tintColor = Color(0xFF1A1618).copy(alpha = 0.56f),
                            interactivePress = false
                        )
                    } else Modifier
                ),
            shape = pillShape,
            color = if (liquidGlassEnabled) Color.Transparent else Color(0xFF1A1618).copy(alpha = 0.88f),
            border = if (liquidGlassEnabled) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
        ) {
            if (!isSyncExpanded) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(18.dp)
                            .background(Color.White.copy(alpha = 0.16f))
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isSyncExpanded = true
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SYNC",
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = if (lyricsOffsetMs != 0L) palette.primary else Color.White.copy(alpha = 0.90f)
                        )
                        if (lyricsOffsetMs != 0L) {
                            Text(
                                text = formatSyncOffset(lyricsOffsetMs),
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Expand sync controls",
                            tint = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                var isDraggingScrubber by remember { mutableStateOf(false) }
                var dragPositionMs by remember { mutableFloatStateOf(0f) }
                val scrubberPosMs = if (isDraggingScrubber) dragPositionMs.toLong() else interpolatedPositionMs
                val progressFraction = if (durationMs > 0L) {
                    (scrubberPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayPause()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = formatTime(scrubberPosMs),
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.72f)
                        )

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .pointerInput(durationMs) {
                                    detectTapGestures { offset ->
                                        if (durationMs > 0L) {
                                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSeekTo((fraction * durationMs).toLong())
                                        }
                                    }
                                }
                                .pointerInput(durationMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isDraggingScrubber = true
                                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                            dragPositionMs = fraction * durationMs
                                        },
                                        onDragEnd = {
                                            onSeekTo(dragPositionMs.toLong())
                                            isDraggingScrubber = false
                                        },
                                        onDragCancel = {
                                            isDraggingScrubber = false
                                        }
                                    ) { change, _ ->
                                        change.consume()
                                        val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                        dragPositionMs = fraction * durationMs
                                    }
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val trackWidth = maxWidth
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = progressFraction)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(palette.primary)
                            )
                            val thumbOffset = (trackWidth - 10.dp).coerceAtLeast(0.dp) * progressFraction
                            Box(
                                modifier = Modifier
                                    .padding(start = thumbOffset)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }

                        Text(
                            text = formatTime(durationMs),
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.72f)
                        )

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isSyncExpanded = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse sync controls",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MeowsicSyncNudgeChip(
                            label = "-0.5s",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateOffset(lyricsOffsetMs - 500L)
                            }
                        )
                        MeowsicSyncNudgeChip(
                            label = "-0.1s",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateOffset(lyricsOffsetMs - 100L)
                            }
                        )
                        MeowsicSyncNudgeChip(
                            label = formatSyncOffset(lyricsOffsetMs),
                            isHighlighted = lyricsOffsetMs != 0L,
                            accentColor = palette.primary,
                            modifier = Modifier.weight(1.1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateOffset(0L)
                            }
                        )
                        MeowsicSyncNudgeChip(
                            label = "+0.1s",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateOffset(lyricsOffsetMs + 100L)
                            }
                        )
                        MeowsicSyncNudgeChip(
                            label = "+0.5s",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateOffset(lyricsOffsetMs + 500L)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeowsicSyncNudgeChip(
    label: String,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    accentColor: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isHighlighted) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
        border = if (isHighlighted) BorderStroke(1.dp, accentColor.copy(alpha = 0.60f)) else null,
        modifier = modifier.height(34.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatSyncOffset(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    return when {
        offsetMs > 0L -> String.format(Locale.US, "+%.1fs", sec)
        offsetMs < 0L -> String.format(Locale.US, "%.1fs", sec)
        else -> "0.0s"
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
