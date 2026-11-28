package com.surya.meowsic.presentation.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.search.SongThumbnailImage
import com.surya.meowsic.ui.glass.AutoScrollingText
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.meowsicLiquidGlass

private val MiniPlayerHeight = 64.dp

/**
 * Meowsic MiniPlayer: Unified mini player content component
 */
@Composable
fun MiniPlayer(
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
    onOpenFullScreen: () -> Unit = { viewModel.openFullScreen() }
) {
    val song by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isResolving by viewModel.isResolving.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()

    val currentSong = song ?: return
    val palette = LocalAmbientPalette.current
    val haptic = LocalHapticFeedback.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current

    val isPreparingPlayback = isResolving || isBuffering
    val controlsEnabled = !isResolving

    val previousInteraction = remember { MutableInteractionSource() }
    val playPauseInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val miniPlayerIndication = remember { ripple(bounded = false) }

    val containerBg by animateColorAsState(
        targetValue = palette.primaryContainer.copy(alpha = 1f),
        animationSpec = tween(400),
        label = "miniPlayerBg"
    )
    val playButtonBg by animateColorAsState(
        targetValue = palette.primary.copy(alpha = 1f),
        animationSpec = tween(400),
        label = "miniPlayerPlayBg"
    )
    val playButtonIcon by animateColorAsState(
        targetValue = palette.onPrimary.copy(alpha = 1f),
        animationSpec = tween(400),
        label = "miniPlayerPlayIcon"
    )
    val contentTextColor by animateColorAsState(
        targetValue = palette.onPrimaryContainer.copy(alpha = 1f),
        animationSpec = tween(400),
        label = "miniPlayerContent"
    )

    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    var verticalDrag by remember { mutableFloatStateOf(0f) }

    val pillShape = if (liquidGlassEnabled) RoundedCornerShape(28.dp) else RoundedCornerShape(32.dp)
    val resolvedTextColor = if (liquidGlassEnabled) Color.White else contentTextColor
    val glassCircleBg = Color.White.copy(alpha = 0.14f)
    val glassCircleBorder = Color.White.copy(alpha = 0.26f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(MiniPlayerHeight)
            .then(
                if (liquidGlassEnabled) {
                    Modifier.meowsicLiquidGlass(
                        shape = pillShape,
                        cornerRadius = 28.dp,
                        blurRadius = 8.dp,
                        refractionHeight = 20.dp,
                        refractionAmount = 20.dp,
                        chromaticAberration = true,
                        tintColor = Color(0xFF0B0B10).copy(alpha = 0.42f)
                    )
                } else Modifier
            )
            .clip(pillShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenFullScreen()
            }
            .pointerInput(currentSong.id) {
                detectHorizontalDragGestures(
                    onDragStart = { horizontalDrag = 0f },
                    onDragEnd = {
                        if (horizontalDrag < -90f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playNext(true)
                        } else if (horizontalDrag > 90f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playPrevious()
                        }
                        horizontalDrag = 0f
                    }
                ) { change, dragAmount ->
                    change.consume()
                    horizontalDrag += dragAmount
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDrag = 0f },
                    onDragEnd = {
                        if (verticalDrag < -45f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenFullScreen()
                        }
                        verticalDrag = 0f
                    }
                ) { change, dragAmount ->
                    change.consume()
                    verticalDrag += dragAmount
                }
            },
        shape = pillShape,
        color = if (liquidGlassEnabled) Color.Transparent else containerBg,
        tonalElevation = 0.dp,
        shadowElevation = if (liquidGlassEnabled) 0.dp else 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(if (liquidGlassEnabled) Modifier else Modifier.background(containerBg))
                .padding(start = 10.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                key(currentSong.id) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1F242A))
                    ) {
                        SongThumbnailImage(
                            thumbnailUrl = currentSong.thumbnailUrl,
                            videoId = currentSong.id,
                            contentDescription = currentSong.title,
                            iconTint = resolvedTextColor,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                if (isPreparingPlayback) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(44.dp),
                        strokeWidth = 2.dp,
                        color = if (liquidGlassEnabled) Color.White else playButtonBg
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                val titleStyle = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp
                )
                val artistStyle = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    letterSpacing = 0.sp
                )

                AutoScrollingText(
                    text = if (isResolving) "Preparing playback…" else currentSong.title,
                    style = titleStyle,
                    color = resolvedTextColor
                )
                AutoScrollingText(
                    text = if (isResolving) "Loading audio…" else currentSong.artist,
                    style = artistStyle,
                    color = resolvedTextColor.copy(alpha = if (liquidGlassEnabled) 0.78f else 0.72f)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Previous Button (36.dp circle)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (liquidGlassEnabled) glassCircleBg else playButtonIcon)
                    .then(
                        if (liquidGlassEnabled) Modifier.border(1.dp, glassCircleBorder, CircleShape) else Modifier
                    )
                    .clickable(
                        interactionSource = previousInteraction,
                        indication = miniPlayerIndication,
                        enabled = controlsEnabled
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.playPrevious()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = if (liquidGlassEnabled) Color.White else playButtonBg,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Play / Pause Button (36.dp circle)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (liquidGlassEnabled) Color.White.copy(alpha = 0.22f) else playButtonBg)
                    .then(
                        if (liquidGlassEnabled) Modifier.border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape) else Modifier
                    )
                    .clickable(
                        interactionSource = playPauseInteraction,
                        indication = miniPlayerIndication,
                        enabled = controlsEnabled
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.togglePlayPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (liquidGlassEnabled) Color.White else playButtonIcon,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Next Button (36.dp circle)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (liquidGlassEnabled) glassCircleBg else playButtonIcon)
                    .then(
                        if (liquidGlassEnabled) Modifier.border(1.dp, glassCircleBorder, CircleShape) else Modifier
                    )
                    .clickable(
                        interactionSource = nextInteraction,
                        indication = miniPlayerIndication,
                        enabled = controlsEnabled
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.playNext(true)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = if (liquidGlassEnabled) Color.White else playButtonBg,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
