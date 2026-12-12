package com.surya.meowsic.presentation.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.rim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surya.meowsic.domain.Song

data class MeowsicPlaylistPickerItem(
    val id: String,
    val name: String,
    val songCount: Int,
    val containsSong: Boolean
)

/**
 * In-window Liquid Glass "Add to Playlist" overlay rendered as a sibling of `.layerBackdrop(backdrop)`.
 */
@Composable
fun MeowsicAddToPlaylistOverlay(
    song: Song?,
    playlists: List<MeowsicPlaylistPickerItem>,
    isLiquidGlassEnabled: Boolean,
    liquidGlassSheetModifier: @Composable (Modifier, Shape) -> Modifier,
    onDismiss: () -> Unit,
    onCreateNewPlaylistClick: () -> Unit,
    onPlaylistClick: (playlistId: String, alreadyContainsSong: Boolean) -> Unit,
    bottomClearance: Dp = 10.dp
) {
    val visible = song != null
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) {
        lastSong = song
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimming Scrim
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
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (visible) onDismiss() }
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val activeSong = song ?: lastSong ?: return@AnimatedVisibility
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            val sheetScheme = MaterialTheme.colorScheme
            val isDark = LocalMeowsicDarkTheme.current
            val extraDockPadding = (bottomClearance - 10.dp).coerceAtLeast(0.dp)
            val sheetModifier = if (isLiquidGlassEnabled) {
                liquidGlassSheetModifier(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                        .padding(bottom = extraDockPadding),
                    sheetShape
                )
                    .clip(sheetShape)
                    .navigationBarsPadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .padding(bottom = extraDockPadding)
                    .background(Glass.sheetFallbackFill(isDark), sheetShape)
                    .rim(sheetShape, isDark = isDark)
                    .clip(sheetShape)
                    .navigationBarsPadding()
            }

            Column(
                modifier = sheetModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(top = 10.dp, bottom = 16.dp)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(sheetScheme.onSurface.copy(alpha = 0.34f))
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Header Row: "Add to Playlist" + "+ New" Glass Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add to Playlist",
                            color = sheetScheme.onSurface,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = activeSong.title,
                            color = sheetScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    val newPillMod = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isLiquidGlassEnabled) Glass.capsuleFill(isDark) else sheetScheme.primaryContainer,
                            CircleShape
                        )
                        .then(
                            if (isLiquidGlassEnabled) Modifier.rim(CircleShape, isDark = isDark) else Modifier
                        )

                    Row(
                        modifier = newPillMod
                            .clickable { if (visible) onCreateNewPlaylistClick() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val pillTextColor = if (isLiquidGlassEnabled) {
                            sheetScheme.onSurface
                        } else {
                            sheetScheme.onPrimaryContainer
                        }
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = pillTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "New",
                            color = pillTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Playlist Rows
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (playlists.isEmpty()) {
                        item(key = "empty_playlists") {
                            Text(
                                text = "No playlists yet — tap + New to create one",
                                color = sheetScheme.onSurfaceVariant,
                                fontSize = 13.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 12.dp)
                            )
                        }
                    }

                    items(playlists, key = { it.id }) { pl ->
                        val rowShape = RoundedCornerShape(18.dp)
                        val rowMod = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(
                                if (pl.containsSong) sheetScheme.primaryContainer.copy(alpha = 0.55f)
                                else sheetScheme.surfaceContainer
                            )

                        Row(
                            modifier = rowMod
                                .clickable { if (visible) onPlaylistClick(pl.id, pl.containsSong) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = sheetScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    color = sheetScheme.onSurface,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.songCount} ${if (pl.songCount == 1) "song" else "songs"}",
                                    color = sheetScheme.onSurfaceVariant,
                                    fontSize = 12.5.sp
                                )
                            }
                            Icon(
                                imageVector = if (pl.containsSong) {
                                    MeowsicIcons.AddedToPlaylistCheckCircle
                                } else {
                                    MeowsicIcons.AddToPlaylistCircle
                                },
                                contentDescription = if (pl.containsSong) "Added" else "Add",
                                tint = if (pl.containsSong) sheetScheme.primary else sheetScheme.onSurfaceVariant,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
