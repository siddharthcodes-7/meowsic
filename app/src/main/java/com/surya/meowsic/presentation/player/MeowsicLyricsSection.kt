package com.surya.meowsic.presentation.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.surya.meowsic.data.lyrics.LyricsUiState
import com.surya.meowsic.data.lyrics.MeowsicLyrics
import com.surya.meowsic.data.lyrics.MeowsicLyricsParser
import com.surya.meowsic.domain.Song
import com.surya.meowsic.ui.theme.LiquidGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * Scroll-Down Lyrics Card:
 * Appears below the playback controls when scrolling down in FullScreenPlayer.
 * Spotify / Apple Music-grade readable lyrics with smooth top/bottom edge fade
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
    val cardBackgroundColor = remember(palette.primary) {
        palette.primary.copy(alpha = 0.38f).compositeOver(Color(0xFF16161A))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        shape = RoundedCornerShape(28.dp),
        color = cardBackgroundColor,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f))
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
                                    delay(4000L)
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
 * Flagship-grade readable typography, crisp depth-of-field hierarchy (zero muddy blur),
 * smart center auto-scroll with 4s drag pause, tap-to-seek, upgraded floating bottom control pill,
 * and one-tap English pronunciation (Romanization) toggle for all non-Latin languages.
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topTint, bottomTint)
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Clean Top Header Bar (with statusBarsPadding)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = song.thumbnailUrl,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E172E))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = song.title,
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = song.artist,
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Romanization Toggle Pill
                    if (lyricsState is LyricsUiState.Success && lyricsState.lyrics.hasRomanization) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showRomanized) palette.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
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

                    FilledIconButton(
                        onClick = onClose,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Close full-screen lyrics",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 2. Crisp, Effortlessly Readable Synced Lyrics LazyColumn with Top/Bottom Melt Fade
            val syncedLyrics = (lyricsState as? LyricsUiState.Success)?.lyrics?.takeIf { it.hasSynced }
            val activeSyncedIndex = remember(syncedLyrics, currentPositionMs) {
                if (syncedLyrics != null) {
                    MeowsicLyricsParser.findActiveLineIndex(syncedLyrics.syncedLines, currentPositionMs)
                } else -1
            }
            val listState = rememberLazyListState()
            val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
            var autoScrollPaused by remember(song.id) { mutableStateOf(false) }
            var hasSnappedInitially by remember(song.id) { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()
            var lastViewportHeightPx by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(isUserDragging) {
                if (isUserDragging) {
                    autoScrollPaused = true
                } else if (autoScrollPaused) {
                    delay(4000L)
                    autoScrollPaused = false
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { lastViewportHeightPx = it.height.toFloat() }
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.10f to Color.Black,
                                    0.86f to Color.Black,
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

                            // Snap immediately on expand, then smoothly auto-scroll on active line changes
                            LaunchedEffect(activeIndex, autoScrollPaused, viewportHeightPx) {
                                if (lyrics.hasSynced && activeIndex >= 0 && !autoScrollPaused && viewportHeightPx > 0f) {
                                    val centerOffset = -(viewportHeightPx * 0.32f).toInt()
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
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 140.dp),
                                verticalArrangement = Arrangement.spacedBy(22.dp)
                            ) {
                                if (lyrics.hasSynced) {
                                    itemsIndexed(
                                        items = lyrics.syncedLines,
                                        key = { idx, line -> "${line.timeMs}_$idx" }
                                    ) { idx, line ->
                                        val isActive = idx == activeIndex
                                        val distance = abs(idx - activeIndex)
                                        val isAdjacent = distance == 1

                                        val targetAlpha = when {
                                            isActive -> 1.0f
                                            isAdjacent -> 0.54f
                                            else -> 0.28f
                                        }
                                        val alpha by animateFloatAsState(
                                            targetValue = targetAlpha,
                                            label = "fullscreenAlpha"
                                        )
                                        val scale by animateFloatAsState(
                                            targetValue = if (isActive) 1.02f else 1f,
                                            label = "fullscreenScale"
                                        )

                                        val targetBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            when {
                                                isActive -> 0.dp
                                                isAdjacent -> 0.dp
                                                else -> 0.8.dp
                                            }
                                        } else 0.dp
                                        val blurRadius by animateDpAsState(
                                            targetValue = targetBlur,
                                            label = "fullscreenBlur"
                                        )

                                        val lineText = if (showRomanized && !line.romanizedText.isNullOrBlank()) {
                                            line.romanizedText
                                        } else {
                                            line.text
                                        }

                                        Text(
                                            text = lineText,
                                            style = TextStyle(
                                                fontSize = when {
                                                    isActive -> 27.sp
                                                    isAdjacent -> 23.sp
                                                    else -> 22.sp
                                                },
                                                lineHeight = when {
                                                    isActive -> 36.sp
                                                    isAdjacent -> 32.sp
                                                    else -> 30.sp
                                                },
                                                fontWeight = when {
                                                    isActive -> FontWeight.ExtraBold
                                                    isAdjacent -> FontWeight.Bold
                                                    else -> FontWeight.SemiBold
                                                },
                                                letterSpacing = when {
                                                    isActive -> (-0.3).sp
                                                    isAdjacent -> (-0.2).sp
                                                    else -> 0.sp
                                                }
                                            ),
                                            color = Color.White.copy(alpha = alpha),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                }
                                                .then(
                                                    if (blurRadius > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                        Modifier.blur(blurRadius)
                                                    } else Modifier
                                                )
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    autoScrollPaused = false
                                                    onSeekTo(line.timeMs)
                                                }
                                                .padding(vertical = 4.dp)
                                        )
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
                                                fontSize = 22.sp,
                                                lineHeight = 32.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = Color.White.copy(alpha = 0.88f),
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

                androidx.compose.animation.AnimatedVisibility(
                    visible = autoScrollPaused && syncedLyrics != null && activeSyncedIndex >= 0,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            autoScrollPaused = false
                            if (activeSyncedIndex >= 0 && lastViewportHeightPx > 0f) {
                                coroutineScope.launch {
                                    val centerOffset = -(lastViewportHeightPx * 0.32f).toInt()
                                    listState.animateScrollToItem(
                                        index = activeSyncedIndex,
                                        scrollOffset = centerOffset
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = palette.primary,
                        contentColor = palette.onPrimary,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Sync to current line",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Sync to current line",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // 3. Upgraded Floating Bottom Control Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    var isDraggingScrubber by remember { mutableStateOf(false) }
                    var dragPositionMs by remember { mutableFloatStateOf(0f) }
                    val effectivePositionMs = if (isDraggingScrubber) dragPositionMs.toLong() else currentPositionMs
                    val progressFraction = if (durationMs > 0L) {
                        (effectivePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    // Interactive Scrubber (4.dp rounded interactive progress track with subtle thumb)
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { offset ->
                                    if (durationMs > 0L) {
                                        val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                        val targetMs = (fraction * durationMs).toLong()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSeekTo(targetMs)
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
                        // Background Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                        )
                        // Active Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = progressFraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.primary)
                        )
                        // Subtle Thumb
                        val thumbOffset = (trackWidth - 12.dp) * progressFraction
                        Box(
                            modifier = Modifier
                                .padding(start = thumbOffset)
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Controls Row: Current Time | SkipPrevious | Play/Pause | SkipNext | Total Duration
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTime(effectivePositionMs),
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.72f)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPrevious()
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            FilledIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayPause()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                ),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNext()
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Text(
                            text = formatTime(durationMs),
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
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
