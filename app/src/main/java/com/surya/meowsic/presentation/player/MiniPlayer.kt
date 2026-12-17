package com.surya.meowsic.presentation.player

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.search.SongThumbnailImage
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.liquidInteractivePress
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.LocalMeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.rememberMeowsicGlassLuminance
import com.surya.meowsic.ui.theme.trailingFade

/**
 * Meowsic MiniPlayer: Compact Liquid Glass pill with rounded-square artwork, trailing fade marquee, and 48dp controls.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(
    viewModel: SearchViewModel,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onOpenFullScreen: () -> Unit = { viewModel.openFullScreen() }
) {
    val song by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isResolving by viewModel.isResolving.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()

    val currentSong = song ?: return
    val haptic = LocalHapticFeedback.current
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val glassVariant = LocalMeowsicGlassVariant.current
    val useFrostedLuminance =
        liquidGlassEnabled && glassVariant == MeowsicGlassVariant.FROSTED && Glass.supportsBlur
    val frostLayer = rememberGraphicsLayer()
    val frostLuminance = rememberMeowsicGlassLuminance(
        source = frostLayer,
        enabled = useFrostedLuminance
    )

    val isPreparingPlayback = isResolving || isBuffering
    val controlsEnabled = !isResolving

    val resolvedTextColor = if (isDark) MeowsicNavTokens.TextPrimary else MeowsicNavTokens.LightTextPrimary
    val resolvedArtistColor = if (isDark) MeowsicNavTokens.TextSecondary else MeowsicNavTokens.LightTextSecondary
    val pillShape = RoundedCornerShape(percent = 50)

    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    var verticalDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BarSize.MiniHeight)
            .liquidGlassPill(
                backdrop = backdrop,
                enabled = liquidGlassEnabled,
                isDark = isDark,
                blurRadius = Glass.MiniPlayerBlurRadius,
                scrim = Glass.miniPlayerScrim(isDark = isDark),
                lensHeight = Glass.LensHeight,
                lensAmount = Glass.LensAmount,
                frostedLayer = if (useFrostedLuminance) frostLayer else null,
                frostedLuminance = { frostLuminance.value },
            )
            .liquidInteractivePress(enabled = liquidGlassEnabled)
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
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = BarSize.MiniPadStart, end = BarSize.NavInset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Rounded-Square Album Art (40dp, 10dp radius)
            Box(
                modifier = Modifier
                    .size(BarSize.MiniArt)
                    .clip(RoundedCornerShape(BarSize.MiniArtRadius))
                    .background(Glass.flatFill(isDark)),
                contentAlignment = Alignment.Center
            ) {
                key(currentSong.id) {
                    SongThumbnailImage(
                        thumbnailUrl = currentSong.thumbnailUrl,
                        videoId = currentSong.id,
                        contentDescription = currentSong.title,
                        iconTint = resolvedTextColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isPreparingPlayback) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = resolvedTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(BarSize.MiniPadStart))

            // 2. Single-line trailing-fade marquee Title & Artist (no leading edge fade)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .trailingFade(),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isResolving) "Preparing playback…" else currentSong.title,
                    color = resolvedTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1500
                    )
                )
                Text(
                    text = if (isResolving) "Loading audio…" else currentSong.artist,
                    color = resolvedArtistColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. Borderless Play / Pause (24dp glyph inside 48dp tap target)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.togglePlayPause()
                },
                enabled = controlsEnabled,
                modifier = Modifier.size(BarSize.TapTarget)
            ) {
                Icon(
                    imageVector = if (isPlaying) MeowsicIcons.RoundedPause else MeowsicIcons.RoundedPlay,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = resolvedTextColor,
                    modifier = Modifier.size(BarSize.IconSize)
                )
            }

            // 4. Borderless Connected Double-Triangle Forward (24dp glyph inside 48dp tap target)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.playNext(true)
                },
                enabled = controlsEnabled,
                modifier = Modifier.size(BarSize.TapTarget)
            ) {
                Icon(
                    imageVector = MeowsicIcons.ConnectedForward,
                    contentDescription = "Next track",
                    tint = resolvedTextColor,
                    modifier = Modifier.size(BarSize.IconSize)
                )
            }
        }
    }
}
