package com.surya.meowsic.presentation.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.rim

/**
 * In-window Playing Queue sheet preserving Meowsic's exact layout while applying
 * real AGSL Liquid Glass refraction + crisp 45-degree specular glass borders when enabled.
 */
@Composable
fun MeowsicPlayingQueueOverlay(
    visible: Boolean,
    queue: List<Song>,
    currentSongId: String?,
    isLiquidGlassEnabled: Boolean,
    liquidGlassSheetModifier: @Composable (Modifier, Shape) -> Modifier,
    onDismiss: () -> Unit,
    onSongClick: (Song, Int) -> Unit,
    formatDuration: (Song) -> String = { "" },
    currentIndex: Int = -1
) {
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.74f).dp
    val listState = rememberLazyListState()
    val activeIndex = remember(queue, currentIndex, currentSongId) {
        if (currentIndex in queue.indices) currentIndex
        else queue.indexOfFirst { it.id == currentSongId }
    }

    LaunchedEffect(visible, activeIndex) {
        if (visible && activeIndex >= 0 && activeIndex < queue.size) {
            listState.scrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimming backdrop scrim
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isLiquidGlassEnabled) 0.44f else 0.58f))
                    .clickable(
                        enabled = visible,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            val containerModifier = if (isLiquidGlassEnabled) {
                liquidGlassSheetModifier(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight),
                    sheetShape
                )
                    .clip(sheetShape)
                    .navigationBarsPadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .background(Glass.DarkSheetFallbackFill, sheetShape)
                    .rim(sheetShape, isDark = true)
                    .clip(sheetShape)
                    .navigationBarsPadding()
            }

            Column(
                modifier = containerModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(top = 10.dp, bottom = 12.dp)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f))
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Header Row: "Playing Queue" + Glass Track Count Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Playing Queue",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val badgeModifier = Modifier
                        .clip(CircleShape)
                        .background(Glass.CapsuleFill, CircleShape)
                        .rim(CircleShape, isDark = true)
                        .padding(horizontal = 12.dp, vertical = 5.dp)

                    Box(modifier = badgeModifier) {
                        Text(
                            text = "${queue.size} ${if (queue.size == 1) "track" else "tracks"}",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Queue Track List
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { idx, song -> "${song.id}_$idx" }
                    ) { index, song ->
                        val isCurrent = if (activeIndex >= 0) index == activeIndex else song.id == currentSongId
                        val resolvedThumb = SearchViewModel.upgradeToHighResArtwork(song.thumbnailUrl, song.id)
                            .ifBlank { song.thumbnailUrl }

                        if (isCurrent) {
                            // Active Playing Capsule (Neutral CapsuleFill + directional rim — no glass on glass)
                            val activePillMod = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Glass.CapsuleFill, CircleShape)
                                .rim(CircleShape, isDark = true)

                            Row(
                                modifier = activePillMod
                                    .clickable(enabled = visible) { onSongClick(song, index) }
                                    .padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = resolvedThumb,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E222A))
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = song.artist,
                                        color = Color.White.copy(alpha = 0.80f),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Now playing",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            // Standard Upcoming Track Row
                            val duration = formatDuration(song)
                            val subtitle = if (duration.isNotBlank()) "${song.artist} • $duration" else song.artist

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = visible) { onSongClick(song, index) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = resolvedThumb,
                                        contentDescription = song.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF1E222A))
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = subtitle,
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isLiquidGlassEnabled) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 68.dp, end = 12.dp),
                                        thickness = 0.5.dp,
                                        color = Color.White.copy(alpha = 0.08f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
