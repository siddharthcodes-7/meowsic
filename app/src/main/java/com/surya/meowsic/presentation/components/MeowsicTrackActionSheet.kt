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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.MeowsicDesignTokens
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.rim

/** Snapshot rendered inside [MeowsicTrackActionSheetOverlay]. */
data class MeowsicTrackActionSheetRequest(
    val song: Song,
    val isFavourite: Boolean,
    val isDownloaded: Boolean,
    val isLiquidGlassEnabled: Boolean,
    val isInAnyPlaylist: Boolean? = null,
    val canRemoveFromPlaylist: Boolean = false,
    val canDeleteDownload: Boolean = false,
    val onDismiss: () -> Unit,
    val onToggleFavourite: (Song) -> Unit,
    val onDownloadClick: (Song) -> Unit,
    val onAddToPlaylistClick: (Song) -> Unit,
    val onPlayNextClick: (Song) -> Unit,
    val onAddToQueueClick: (Song) -> Unit,
    val onRemoveFromPlaylistClick: ((Song) -> Unit)? = null,
    val onDeleteDownloadClick: ((Song) -> Unit)? = null
)

/** Window-level coordinator so any screen can present an in-window Liquid Glass action sheet. */
@Stable
class MeowsicTrackActionSheetController {
    private var activeToken: Any? = null
    var activeRequest by mutableStateOf<MeowsicTrackActionSheetRequest?>(null)
        private set

    fun present(token: Any, request: MeowsicTrackActionSheetRequest) {
        activeToken = token
        activeRequest = request
    }

    fun dismiss(token: Any? = null) {
        if (token == null || activeToken === token) {
            activeToken = null
            activeRequest = null
        }
    }
}

val LocalMeowsicTrackActionSheetHost =
    staticCompositionLocalOf<MeowsicTrackActionSheetController?> { null }

/**
 * Compatibility entry point preserved for Home, Library, and Playlist detail screens.
 * When hosted under [LocalMeowsicTrackActionSheetHost], delegates into the main window's
 * [MeowsicTrackActionSheetOverlay] so the AGSL glass shader genuinely blurs & refracts the live UI.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MeowsicTrackActionSheet(
    song: Song,
    isFavourite: Boolean,
    isDownloaded: Boolean,
    isLiquidGlassEnabled: Boolean,
    albumName: String? = null,
    isInAnyPlaylist: Boolean? = null,
    canRemoveFromPlaylist: Boolean = false,
    canDeleteDownload: Boolean = false,
    onDismiss: () -> Unit,
    onToggleFavourite: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onArtistsClick: () -> Unit = {},
    onAlbumClick: (() -> Unit)? = null,
    onStartRadioClick: () -> Unit = {},
    onRemoveFromPlaylistClick: (() -> Unit)? = null,
    onDeleteDownloadClick: (() -> Unit)? = null,
) {
    val host = LocalMeowsicTrackActionSheetHost.current
    val request = MeowsicTrackActionSheetRequest(
        song = song,
        isFavourite = isFavourite,
        isDownloaded = isDownloaded,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        isInAnyPlaylist = isInAnyPlaylist,
        canRemoveFromPlaylist = canRemoveFromPlaylist,
        canDeleteDownload = canDeleteDownload,
        onDismiss = onDismiss,
        onToggleFavourite = { onToggleFavourite() },
        onDownloadClick = { onDownloadClick() },
        onAddToPlaylistClick = { onAddToPlaylistClick() },
        onPlayNextClick = { onPlayNextClick() },
        onAddToQueueClick = { onAddToQueueClick() },
        onRemoveFromPlaylistClick = onRemoveFromPlaylistClick?.let { cb -> { cb() } },
        onDeleteDownloadClick = onDeleteDownloadClick?.let { cb -> { cb() } }
    )

    if (host != null) {
        val token = remember { Any() }
        SideEffect { host.present(token, request) }
        DisposableEffect(token) {
            onDispose { host.dismiss(token) }
        }
    } else {
        val isDarkDialog = LocalMeowsicDarkTheme.current
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            MeowsicTrackActionSheetOverlay(
                song = song,
                isFavourite = isFavourite,
                isDownloaded = isDownloaded,
                isLiquidGlassEnabled = false,
                isInAnyPlaylist = isInAnyPlaylist,
                canRemoveFromPlaylist = canRemoveFromPlaylist,
                canDeleteDownload = canDeleteDownload,
                liquidGlassSheetModifier = { mod, shape ->
                    mod
                        .background(Glass.sheetFallbackFill(isDarkDialog), shape)
                        .rim(shape, isDark = isDarkDialog)
                },
                onDismiss = onDismiss,
                onToggleFavourite = { onToggleFavourite() },
                onDownloadClick = { onDownloadClick() },
                onAddToPlaylistClick = { onAddToPlaylistClick() },
                onPlayNextClick = { onPlayNextClick() },
                onAddToQueueClick = { onAddToQueueClick() },
                onRemoveFromPlaylistClick = onRemoveFromPlaylistClick?.let { cb -> { cb() } },
                onDeleteDownloadClick = onDeleteDownloadClick?.let { cb -> { cb() } }
            )
        }
    }
}

/**
 * In-window Track 3-Dot Action Sheet.
 * Render this as a SIBLING of `.layerBackdrop(backdrop)` so [liquidGlassSheetModifier]
 * genuinely blurs and refracts the live screen behind the floating sheet.
 */
@Composable
fun MeowsicTrackActionSheetOverlay(
    song: Song?,
    isFavourite: Boolean,
    isDownloaded: Boolean,
    isLiquidGlassEnabled: Boolean,
    isInAnyPlaylist: Boolean? = null,
    canRemoveFromPlaylist: Boolean = false,
    canDeleteDownload: Boolean = false,
    liquidGlassSheetModifier: @Composable (Modifier, Shape) -> Modifier,
    onDismiss: () -> Unit,
    onToggleFavourite: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onPlayNextClick: (Song) -> Unit,
    onAddToQueueClick: (Song) -> Unit,
    onRemoveFromPlaylistClick: ((Song) -> Unit)? = null,
    onDeleteDownloadClick: ((Song) -> Unit)? = null,
) {
    val visible = song != null
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val libraryViewModel: LibraryViewModel = viewModel()
    val songIdsInAnyPlaylist by libraryViewModel.songIdsInAnyPlaylist.collectAsState()
    val hostRequest = LocalMeowsicTrackActionSheetHost.current?.activeRequest
    val resolvedCanDeleteDownload = canDeleteDownload ||
        (song != null && hostRequest != null && hostRequest.song == song && hostRequest.canDeleteDownload)
    val resolvedOnDeleteDownload = onDeleteDownloadClick
        ?: hostRequest?.takeIf { song != null && it.song == song }?.onDeleteDownloadClick

    var cachedSnapshot by remember { mutableStateOf<MeowsicTrackActionSheetRequest?>(null) }
    if (song != null) {
        cachedSnapshot = MeowsicTrackActionSheetRequest(
            song = song,
            isFavourite = isFavourite,
            isDownloaded = isDownloaded,
            isLiquidGlassEnabled = isLiquidGlassEnabled,
            isInAnyPlaylist = isInAnyPlaylist,
            canRemoveFromPlaylist = canRemoveFromPlaylist,
            canDeleteDownload = resolvedCanDeleteDownload,
            onDismiss = onDismiss,
            onToggleFavourite = onToggleFavourite,
            onDownloadClick = onDownloadClick,
            onAddToPlaylistClick = onAddToPlaylistClick,
            onPlayNextClick = onPlayNextClick,
            onAddToQueueClick = onAddToQueueClick,
            onRemoveFromPlaylistClick = onRemoveFromPlaylistClick,
            onDeleteDownloadClick = resolvedOnDeleteDownload
        )
    }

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
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Sliding Floating Glass / Dark Sheet
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val active = cachedSnapshot ?: return@AnimatedVisibility
            val activeSong = active.song
            val resolvedThumb = SearchViewModel.upgradeToHighResArtwork(activeSong.thumbnailUrl, activeSong.id)
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            val sheetScheme = MaterialTheme.colorScheme
            val isDark = LocalMeowsicDarkTheme.current
            val cardModifier = if (active.isLiquidGlassEnabled) {
                liquidGlassSheetModifier(
                    Modifier.fillMaxWidth(),
                    sheetShape
                )
                    .clip(sheetShape)
                    .navigationBarsPadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .background(Glass.sheetFallbackFill(isDark), sheetShape)
                    .rim(sheetShape, isDark = isDark)
                    .clip(sheetShape)
                    .navigationBarsPadding()
            }

            Column(
                modifier = cardModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Absorb taps inside card
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(top = 10.dp, bottom = 14.dp)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(sheetScheme.onSurface.copy(alpha = 0.30f))
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Song Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(sheetScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (resolvedThumb.isNotBlank()) {
                            AsyncImage(
                                model = resolvedThumb,
                                contentDescription = activeSong.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = activeSong.title,
                                tint = sheetScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeSong.title,
                            color = sheetScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = activeSong.artist,
                            color = sheetScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.6.dp,
                    color = MeowsicDesignTokens.Divider
                )
                Spacer(modifier = Modifier.height(6.dp))

                // 1. Add to Favourites (Star)
                MeowsicGlassSheetRow(
                    icon = if (active.isFavourite) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
                    label = if (active.isFavourite) "Favourited" else "Add to Favourites",
                    onClick = {
                        if (!visible) return@MeowsicGlassSheetRow
                        active.onToggleFavourite(activeSong)
                        active.onDismiss()
                    }
                )

                // 2. Download (hidden inside Downloads screen where song is already offline)
                if (!active.canDeleteDownload) {
                    MeowsicGlassSheetRow(
                        icon = if (active.isDownloaded) Icons.Rounded.CheckCircle else Icons.Outlined.DownloadForOffline,
                        label = if (active.isDownloaded) "Downloaded" else "Download",
                        onClick = {
                            if (!visible) return@MeowsicGlassSheetRow
                            active.onDownloadClick(activeSong)
                            active.onDismiss()
                        }
                    )
                }

                // 3. Add to a playlist (Circular '+' -> White Check-Circle when already in any playlist)
                val inAnyPlaylist = active.isInAnyPlaylist ?: (activeSong.id in songIdsInAnyPlaylist)
                MeowsicGlassSheetRow(
                    icon = if (inAnyPlaylist) MeowsicIcons.AddedToPlaylistCheckCircle else MeowsicIcons.AddToPlaylistCircle,
                    label = if (inAnyPlaylist) "Added to playlist" else "Add to a playlist",
                    onClick = {
                        if (!visible) return@MeowsicGlassSheetRow
                        active.onAddToPlaylistClick(activeSong)
                        active.onDismiss()
                    }
                )

                // 4. Play next
                MeowsicGlassSheetRow(
                    icon = Icons.Rounded.PlayCircle,
                    label = "Play next",
                    onClick = {
                        if (!visible) return@MeowsicGlassSheetRow
                        active.onPlayNextClick(activeSong)
                        active.onDismiss()
                    }
                )

                // 5. Add to queue
                MeowsicGlassSheetRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Add to queue",
                    onClick = {
                        if (!visible) return@MeowsicGlassSheetRow
                        active.onAddToQueueClick(activeSong)
                        active.onDismiss()
                    }
                )

                // Optional: Remove from local playlist
                val removeCallback = active.onRemoveFromPlaylistClick
                if (active.canRemoveFromPlaylist && removeCallback != null) {
                    MeowsicGlassSheetRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Remove from playlist",
                        tint = Color(0xFFFF6B6B),
                        onClick = {
                            if (!visible) return@MeowsicGlassSheetRow
                            removeCallback(activeSong)
                            active.onDismiss()
                        }
                    )
                }

                // Optional: Delete downloaded offline song (Downloads mode)
                val deleteDownloadCallback = active.onDeleteDownloadClick
                if (active.canDeleteDownload && deleteDownloadCallback != null) {
                    MeowsicGlassSheetRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete song",
                        tint = Color(0xFFFF6B6B),
                        onClick = {
                            if (!visible) return@MeowsicGlassSheetRow
                            deleteDownloadCallback(activeSong)
                            active.onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MeowsicGlassSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(22.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Formats a share message for [song] with its YouTube Music track link. */
fun meowsicBuildTrackShareText(song: Song): String {
    val cleanId = song.id.trim()
    val trackUrl = "https://music.youtube.com/watch?v=$cleanId"
    return if (song.artist.isNotBlank()) {
        "${song.title} — ${song.artist}\n$trackUrl"
    } else {
        "${song.title}\n$trackUrl"
    }
}
