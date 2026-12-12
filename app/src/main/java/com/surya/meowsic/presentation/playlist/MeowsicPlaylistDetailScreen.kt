package com.surya.meowsic.presentation.playlist

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.components.MeowsicTrackActionSheet
import com.surya.meowsic.presentation.search.EnhancedSongListItem
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.PlayingEqIcon
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import com.surya.meowsic.ui.theme.MeowsicDesignTokens
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.dockOverlayBottomClearance
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.liquidGlassSheet
import com.surya.meowsic.ui.theme.rim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

/** Persistent favourite-playlist IDs stored locally in SharedPreferences. */
object MeowsicPlaylistFavouritePrefs {
    private const val PREFS_NAME = "meowsic_playlist_prefs"
    private const val KEY_FAVOURITE_IDS = "favourite_playlist_ids"

    fun isFavourited(context: Context, playlistKey: String): Boolean {
        if (playlistKey.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_FAVOURITE_IDS, emptySet()).orEmpty().contains(playlistKey)
    }

    fun toggleFavourite(context: Context, playlistKey: String): Boolean {
        if (playlistKey.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_FAVOURITE_IDS, emptySet()).orEmpty().toMutableSet()
        val nowFav = if (current.contains(playlistKey)) {
            current.remove(playlistKey)
            false
        } else {
            current.add(playlistKey)
            true
        }
        prefs.edit().putStringSet(KEY_FAVOURITE_IDS, current).apply()
        return nowFav
    }
}

internal fun meowsicFilterPlaylistTracks(tracks: List<Song>, query: String): List<Song> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return tracks
    return tracks.filter {
        it.title.contains(trimmed, ignoreCase = true) ||
            it.artist.contains(trimmed, ignoreCase = true)
    }
}

internal fun meowsicParseCollectionMeta(rawSubtitle: String, isAlbum: Boolean): Pair<String, String> {
    val parts = rawSubtitle.split("•").map { it.trim() }.filter { it.isNotBlank() }
    if (parts.isEmpty()) {
        return "" to if (isAlbum) "Album" else "Playlist"
    }
    val typeTokens = setOf("album", "single", "ep", "playlist", "chart")
    val first = parts.first()
    return if (first.lowercase(Locale.US) in typeTokens) {
        val rest = parts.drop(1)
        val yearToken = rest.lastOrNull()?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        val authorParts = if (yearToken != null && rest.size > 1) {
            rest.dropLast(1)
        } else if (yearToken != null) {
            emptyList()
        } else {
            rest
        }
        val author = authorParts.joinToString(" • ")
        val meta = if (yearToken != null) "$first • $yearToken" else first
        author to meta
    } else if (parts.size >= 2) {
        val author = parts.first()
        val meta = parts.drop(1).joinToString(" • ")
        author to meta
    } else {
        "" to parts.first()
    }
}

internal fun meowsicPlaylistYear(createdAtMillis: Long?): String {
    val ts = createdAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
    val year = SimpleDateFormat("yyyy", Locale.US).format(Date(ts))
    return "Playlist • $year"
}

/** Smooth 24-step cubic fade brush so the full-bleed hero melts into AMOLED #000000 with zero banding. */
private fun meowsicSmoothScrimBrush(targetColor: Color = Color.Black, steps: Int = 24): Brush {
    val stops = Array(steps + 1) { i ->
        val t = i.toFloat() / steps.toFloat()
        val alpha = t.pow(1.85f).coerceIn(0f, 1f)
        t to targetColor.copy(alpha = alpha)
    }
    return Brush.verticalGradient(colorStops = stops)
}

private fun meowsicResolveHeroCoverModel(coverUrl: String?): String? {
    val clean = coverUrl?.trim().orEmpty()
    if (clean.isBlank()) return null
    return if (clean.startsWith("http", ignoreCase = true)) {
        SearchViewModel.upgradeToHighResArtwork(clean)
    } else {
        clean
    }
}

/**
 * Immersive edge-to-edge Meowsic Playlist Detail Screen for both online playlists/albums
 * and local playlists / Favourites.
 */
@Composable
fun MeowsicPlaylistDetailScreen(
    title: String,
    author: String,
    subtitleMeta: String, // e.g. "Playlist • 2026"
    description: String?,
    coverUrl: String?,
    tracks: List<Song>,
    isPlaylistFavourited: Boolean,
    isThisPlaylistPlaying: Boolean,
    isLiquidGlassEnabled: Boolean,
    isLocalPlaylist: Boolean,
    favouriteSongIds: Set<String>,
    downloadedSongIds: Set<String>,
    onBackClick: () -> Unit,
    onTogglePlaylistFavourite: () -> Unit,
    onPlaylistMoreClick: () -> Unit,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onDownloadAllClick: () -> Unit,
    onTrackClick: (Song, Int) -> Unit,
    onToggleSongFavourite: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onStartRadio: (Song) -> Unit,
    onRemoveFromLocalPlaylist: ((Song) -> Unit)? = null,
    isLoading: Boolean = false,
    currentSongId: String? = null,
    albumNameProvider: (Song) -> String? = { null },
    onAlbumClick: ((Song) -> Unit)? = null,
    glassPillModifier: (@Composable (Modifier, RoundedCornerShape) -> Modifier)? = null,
    backdropSourceModifier: (@Composable (Modifier) -> Modifier)? = null,
    isDownloadsMode: Boolean = false,
    onDeleteAllDownloadsClick: (() -> Unit)? = null,
    onDeleteDownloadedSongClick: ((Song) -> Unit)? = null
) {
    val detailBackdrop = rememberLayerBackdrop()
    val heroButtonBackdrop = rememberLayerBackdrop()
    val screenHostToken = remember { Any() }
    val lazyState = rememberLazyListState()

    DisposableEffect(screenHostToken) {
        MeowsicPlaylistOptionsHostState.attach(screenHostToken)
        onDispose { MeowsicPlaylistOptionsHostState.detach(screenHostToken) }
    }
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val heroHeight = (screenHeightDp * 0.48f).dp.coerceIn(340.dp, 440.dp)
    val stickyThresholdPx = with(density) { (heroHeight - 108.dp).coerceAtLeast(180.dp).toPx().toInt() }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTrackForMenu by remember { mutableStateOf<Song?>(null) }
    var showDeleteAllDownloadsConfirm by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    val showStickyTopBar by remember(stickyThresholdPx) {
        derivedStateOf {
            showSearchBar ||
                lazyState.firstVisibleItemIndex > 0 ||
                lazyState.firstVisibleItemScrollOffset > stickyThresholdPx
        }
    }

    val displayedTracks by remember(tracks, searchQuery, showSearchBar) {
        derivedStateOf {
            if (!showSearchBar) tracks else meowsicFilterPlaylistTracks(tracks, searchQuery)
        }
    }

    val areAllDownloaded by remember(tracks, downloadedSongIds) {
        derivedStateOf {
            tracks.isNotEmpty() && tracks.all { it.id in downloadedSongIds }
        }
    }

    val resolvedCoverModel = remember(coverUrl) { meowsicResolveHeroCoverModel(coverUrl) }

    BackHandler(enabled = showSearchBar) {
        showSearchBar = false
        searchQuery = ""
    }

    LaunchedEffect(showSearchBar) {
        if (showSearchBar) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    val effectiveBackdropSource: @Composable (Modifier) -> Modifier = backdropSourceModifier ?: { mod -> mod }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val isMonochrome = LocalMeowsicMonochromeTheme.current

    CompositionLocalProvider(LocalMeowsicLiquidGlassEnabled provides isLiquidGlassEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
        ) {
            // Sibling 0: Scrollable LazyColumn + sticky top bar captured into single detailBackdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.background)
                    .layerBackdrop(detailBackdrop)
            ) {
                LazyColumn(
                    state = lazyState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = barsBottomPadding(currentSongId != null))
                ) {
                if (!showSearchBar) {
                    item(key = "playlist_hero_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // 1. Edge-to-Edge Hero Artwork (backdrop source ONLY — NO glass buttons inside!)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(heroHeight)
                            ) {
                                Box(
                                    modifier = effectiveBackdropSource(Modifier.fillMaxSize())
                                ) {
                                    if (!resolvedCoverModel.isNullOrBlank()) {
                                        AsyncImage(
                                            model = resolvedCoverModel,
                                            contentDescription = title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(colorScheme.surfaceContainer)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            colorScheme.surfaceContainerHighest,
                                                            colorScheme.surfaceContainerHigh,
                                                            colorScheme.background
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MusicNote,
                                                contentDescription = title,
                                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier
                                                    .padding(bottom = 52.dp)
                                                    .size(72.dp)
                                            )
                                        }
                                    }

                                    // Smooth 24-step vertical scrim melting seamlessly into active theme background
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(heroHeight * 0.78f)
                                            .align(Alignment.BottomCenter)
                                            .background(meowsicSmoothScrimBrush(colorScheme.background))
                                    )

                                    // Centered Title + Author + Metadata
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = title,
                                            color = colorScheme.onBackground,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 31.sp
                                        )
                                        if (author.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = author,
                                                color = colorScheme.onBackground,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (subtitleMeta.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = subtitleMeta,
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 13.sp,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Centered Action Cluster: [ Shuffle Circle ] [ AppleRed Play Pill ] [ Download Circle ]
                            val primaryPlayBg = if (isMonochrome) {
                                colorScheme.onBackground
                            } else {
                                MeowsicNavTokens.AppleRed
                            }
                            val primaryPlayContent = if (isMonochrome) {
                                colorScheme.background
                            } else {
                                Color.White
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Local sibling backdrop strictly for hero Shuffle & Download circles
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(colorScheme.background)
                                        .layerBackdrop(heroButtonBackdrop)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .liquidGlassIconButton(
                                                backdrop = heroButtonBackdrop,
                                                enabled = isLiquidGlassEnabled,
                                                isDark = isDark,
                                            )
                                            .clip(CircleShape)
                                            .clickable(enabled = tracks.isNotEmpty(), onClick = onShuffleClick),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = "Shuffle",
                                            tint = colorScheme.onSurface.copy(alpha = if (tracks.isNotEmpty()) 1f else 0.4f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .widthIn(min = 122.dp)
                                            .clip(CircleShape)
                                            .background(primaryPlayBg.copy(alpha = if (tracks.isNotEmpty()) 1f else 0.45f))
                                            .clickable(enabled = tracks.isNotEmpty(), onClick = onPlayAllClick)
                                            .padding(horizontal = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isThisPlaylistPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = primaryPlayContent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isThisPlaylistPlaying) "Pause" else "Play",
                                                color = primaryPlayContent,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (!isDownloadsMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .liquidGlassIconButton(
                                                    backdrop = heroButtonBackdrop,
                                                    enabled = isLiquidGlassEnabled,
                                                    isDark = isDark,
                                                )
                                                .clip(CircleShape)
                                                .clickable(enabled = tracks.isNotEmpty(), onClick = onDownloadAllClick),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (areAllDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                                contentDescription = if (areAllDownloaded) "All tracks downloaded" else "Download all",
                                                tint = if (areAllDownloaded) {
                                                    MeowsicDesignTokens.DownloadIconTint
                                                } else {
                                                    colorScheme.onSurface.copy(alpha = if (tracks.isNotEmpty()) 1f else 0.4f)
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Description + Track Count
                            if (!description.isNullOrBlank()) {
                                Text(
                                    text = description,
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                            }

                            Text(
                                text = "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}",
                                color = colorScheme.onBackground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                } else {
                    // Top spacer when inline search bar is open
                    item(key = "search_top_spacer") {
                        Spacer(
                            modifier = Modifier
                                .statusBarsPadding()
                                .height(64.dp)
                        )
                    }
                }

                // 4. Loading / Empty / Clean Borderless Track List
                when {
                    isLoading && tracks.isEmpty() -> {
                        item(key = "playlist_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = colorScheme.primary)
                            }
                        }
                    }
                    displayedTracks.isEmpty() -> {
                        item(key = "playlist_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isDownloadsMode) 220.dp else 180.dp)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDownloadsMode && !(showSearchBar && searchQuery.isNotBlank())) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = MeowsicIcons.CleanDownload,
                                            contentDescription = null,
                                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "No downloaded songs yet",
                                            color = colorScheme.onBackground,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Tap Download on any song to save it offline",
                                            color = colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (showSearchBar && searchQuery.isNotBlank()) {
                                            "No tracks match \"$searchQuery\""
                                        } else {
                                            "No tracks in this playlist yet"
                                        },
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        itemsIndexed(
                            items = displayedTracks,
                            key = { idx, song -> "${song.id}_$idx" }
                        ) { index, song ->
                            val originalIndex = remember(tracks, song, index) {
                                if (!showSearchBar || searchQuery.isBlank()) index
                                else tracks.indexOfFirst { it.id == song.id }.let { if (it >= 0) it else index }
                            }
                            val isCurrent = currentSongId != null && currentSongId == song.id
                            val isSongDownloaded = song.id in downloadedSongIds
                            val thumbModel = remember(song.thumbnailUrl, song.id) {
                                SearchViewModel.upgradeToHighResArtwork(song.thumbnailUrl, song.id)
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onTrackClick(song, originalIndex) }
                                        .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (thumbModel.isNotBlank()) {
                                            AsyncImage(
                                                model = thumbModel,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.MusicNote,
                                                contentDescription = song.title,
                                                tint = colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        val activeTrackColor = if (isMonochrome) {
                                            colorScheme.onBackground
                                        } else {
                                            MeowsicNavTokens.AppleRed
                                        }
                                        Text(
                                            text = song.title,
                                            color = if (isCurrent) activeTrackColor else colorScheme.onBackground,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.basicMarquee(iterations = 2)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isSongDownloaded) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Downloaded",
                                                    tint = MeowsicDesignTokens.DownloadIconTint,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = song.artist,
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isCurrent) {
                                        PlayingEqIcon(
                                            modifier = Modifier
                                                .padding(horizontal = 6.dp)
                                                .size(width = 16.dp, height = 14.dp),
                                            color = if (isMonochrome) colorScheme.onBackground else MeowsicNavTokens.AppleRed,
                                            isPlaying = isThisPlaylistPlaying
                                        )
                                    }
                                    IconButton(onClick = { selectedTrackForMenu = song }) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Track options",
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 82.dp, end = 18.dp),
                                    thickness = 0.5.dp,
                                    color = MeowsicDesignTokens.Divider
                                )
                            }
                        }
                    }
                }
            }

                // 6. Collapsing Sticky Top Bar (Inside playlistScreenBackdrop so full-screen glass sheet blurs it too!)
                AnimatedVisibility(
                    visible = showStickyTopBar,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colorScheme.background.copy(alpha = 0.94f))
                            .statusBarsPadding()
                            .height(58.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (showSearchBar) {
                                showSearchBar = false
                                searchQuery = ""
                            } else {
                                onBackClick()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Back",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        if (showSearchBar) {
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = if (isDownloadsMode) "Search in downloads..." else "Search in playlist...",
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 15.sp
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = colorScheme.onBackground,
                                    unfocusedTextColor = colorScheme.onBackground,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    cursorColor = colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocusRequester)
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colorScheme.onBackground)
                                }
                            }
                        } else {
                            Text(
                                text = title,
                                color = colorScheme.onBackground,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { showSearchBar = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = colorScheme.onBackground,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            } // Closes playlistScreenBackdrop capture Box (LazyColumn + Sticky Top Bar)

            // 5. Floating SIBLING Liquid Glass Top Bar (Back Circle + [Star | Search | More] Pill)
            // Kept strictly outside backdrop sources in the outer Box!
            AnimatedVisibility(
                visible = !showStickyTopBar,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backButtonMod = glassPillModifier?.invoke(Modifier.size(44.dp), CircleShape)
                        ?: Modifier
                            .size(44.dp)
                            .liquidGlassIconButton(
                                backdrop = detailBackdrop,
                                enabled = isLiquidGlassEnabled,
                                isDark = isDark,
                            )
                    Box(
                        modifier = backButtonMod
                            .clip(CircleShape)
                            .clickable(onClick = onBackClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    val topPillMod = glassPillModifier?.invoke(
                        Modifier.height(44.dp),
                        RoundedCornerShape(percent = 50)
                    ) ?: Modifier
                        .height(44.dp)
                        .liquidGlassPill(
                            backdrop = detailBackdrop,
                            enabled = isLiquidGlassEnabled,
                            isDark = isDark,
                            lensHeight = Glass.TopButtonLensHeight,
                            lensAmount = Glass.TopButtonLensAmount,
                        )
                    Row(
                        modifier = topPillMod.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isDownloadsMode) {
                            IconButton(onClick = onTogglePlaylistFavourite) {
                                Icon(
                                    imageVector = if (isPlaylistFavourited) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
                                    contentDescription = if (isPlaylistFavourited) "Remove playlist from Favourites" else "Favourite playlist",
                                    tint = if (isPlaylistFavourited && !isMonochrome) {
                                        MeowsicNavTokens.AppleRed
                                    } else {
                                        colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        IconButton(onClick = { showSearchBar = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = if (isDownloadsMode) "Search in downloads" else "Search in playlist",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onPlaylistMoreClick) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = if (isDownloadsMode) "Downloads options" else "Playlist options",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 6b. In-window Liquid Glass Playlist Options Overlay (sibling of playlistScreenBackdrop)
            val hostedOptionsRequest = if (MeowsicPlaylistOptionsHostState.hostToken === screenHostToken) {
                MeowsicPlaylistOptionsHostState.activeRequest
            } else null
            val effectiveOptionsRequest = hostedOptionsRequest?.let { req ->
                if (isDownloadsMode) {
                    req.copy(
                        isDownloadsMode = true,
                        onDeleteAllDownloads = req.onDeleteAllDownloads
                            ?: onDeleteAllDownloadsClick?.let { { showDeleteAllDownloadsConfirm = true } }
                    )
                } else {
                    req
                }
            }

            MeowsicPlaylistOptionsOverlay(
                request = effectiveOptionsRequest,
                bottomClearance = dockOverlayBottomClearance(currentSongId != null),
                liquidGlassSheetModifier = { mod, _ ->
                    mod.liquidGlassSheet(
                        backdrop = detailBackdrop,
                        enabled = isLiquidGlassEnabled,
                        isDark = isDark,
                        cornerRadius = 28.dp
                    )
                },
                onDismissOverlay = {
                    val dismissing = MeowsicPlaylistOptionsHostState.activeRequest
                    MeowsicPlaylistOptionsHostState.dismiss()
                    dismissing?.onDismiss?.invoke()
                }
            )
        }
    }

    // 7. Track 3-Dot Action Sheet
    val menuSong = selectedTrackForMenu
    if (menuSong != null) {
        MeowsicTrackActionSheet(
            song = menuSong,
            isFavourite = menuSong.id in favouriteSongIds,
            isDownloaded = menuSong.id in downloadedSongIds,
            isLiquidGlassEnabled = isLiquidGlassEnabled,
            albumName = albumNameProvider(menuSong),
            canRemoveFromPlaylist = isLocalPlaylist,
            canDeleteDownload = isDownloadsMode,
            onDismiss = { selectedTrackForMenu = null },
            onToggleFavourite = { onToggleSongFavourite(menuSong) },
            onDownloadClick = { onDownloadSong(menuSong) },
            onAddToPlaylistClick = { onAddToPlaylist(menuSong) },
            onPlayNextClick = { onPlayNext(menuSong) },
            onAddToQueueClick = { onAddToQueue(menuSong) },
            onArtistsClick = { onOpenArtist(menuSong) },
            onAlbumClick = onAlbumClick?.let { cb -> { cb(menuSong) } },
            onStartRadioClick = { onStartRadio(menuSong) },
            onRemoveFromPlaylistClick = onRemoveFromLocalPlaylist?.let { cb -> { cb(menuSong) } },
            onDeleteDownloadClick = onDeleteDownloadedSongClick?.let { cb -> { cb(menuSong) } }
        )
    }

    if (showDeleteAllDownloadsConfirm && onDeleteAllDownloadsClick != null) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDownloadsConfirm = false },
            containerColor = colorScheme.surfaceContainerHigh,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Delete all downloaded songs?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("Remove all offline audio files from your device?")
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDownloadsConfirm = false }) {
                    Text("Cancel", color = colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDownloadsConfirm = false
                        onDeleteAllDownloadsClick()
                    }
                ) {
                    Text(
                        text = "Delete All",
                        color = Color(0xFFFF6B6B),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

internal fun meowsicPrimaryArtistName(rawArtist: String): String {
    val firstSegment = rawArtist.substringBefore("•").trim()
    val primary = firstSegment.split(",", "&", "feat.", "ft.", " x ")
        .firstOrNull()
        ?.trim()
        .orEmpty()
    return primary.ifBlank { firstSegment.ifBlank { rawArtist.trim() } }
}

internal fun meowsicBuildPlaylistShareText(title: String, browseId: String?): String {
    val cleanId = browseId?.trim().orEmpty()
    if (cleanId.isBlank()) return title
    val url = when {
        cleanId.startsWith("VL") ->
            "https://music.youtube.com/playlist?list=${URLEncoder.encode(cleanId.removePrefix("VL"), "UTF-8")}"
        cleanId.startsWith("PL") || cleanId.startsWith("RD") || cleanId.startsWith("OLAK") ->
            "https://music.youtube.com/playlist?list=${URLEncoder.encode(cleanId, "UTF-8")}"
        else -> "https://music.youtube.com/browse/${URLEncoder.encode(cleanId, "UTF-8")}"
    }
    return "$title\n$url"
}

private val ARTIST_QUERY_OPTIONS = QueryOptions(
    staleTimeMs = 5 * 60_000L,
    gcTimeMs = 30 * 60_000L,
    retryCount = 2
)

suspend fun meowsicFetchArtistTopSongs(artistName: String): List<Song> {
    val query = meowsicPrimaryArtistName(artistName)
    if (query.isBlank()) return emptyList()
    return MeowsicQueryClient.fetchQuery(
        key = MeowsicQueryKeys.artistDetail(query.lowercase()),
        options = ARTIST_QUERY_OPTIONS
    ) {
        withContext(Dispatchers.IO) {
            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                null
            )
            extractor.fetchPage()
            val tracks = extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item ->
                    val url = item.url ?: return@mapNotNull null
                    val videoId = Uri.parse(url).getQueryParameter("v") ?: return@mapNotNull null
                    val songTitle = item.name?.trim().orEmpty()
                    val songArtist = item.uploaderName?.trim().orEmpty().ifBlank { query }
                    if (!MeowsicFeedQualityFilter.isGenuineItem(videoId, songTitle, songArtist)) return@mapNotNull null
                    val rawThumb = item.thumbnails.lastOrNull()?.url ?: item.thumbnails.firstOrNull()?.url
                    val thumb = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(
                        SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
                    )
                    val dur = if (item.duration > 0L) {
                        String.format(Locale.US, "%d:%02d", item.duration / 60, item.duration % 60)
                    } else ""
                    Song(id = videoId, title = songTitle, artist = songArtist, thumbnailUrl = thumb, duration = dur)
                }
                .distinctBy { it.id }
                .take(20)
            if (tracks.isEmpty()) {
                throw IllegalStateException("No playable tracks found for $query")
            }
            tracks
        }
    }.getOrDefault(emptyList())
}

/** Snapshot for rendering the Playlist 3-dot Options Sheet inside [MeowsicPlaylistOptionsOverlay]. */
internal data class MeowsicPlaylistOptionsRequest(
    val title: String,
    val subtitle: String,
    val coverUrl: String?,
    val isLiquidGlassEnabled: Boolean,
    val hasTracks: Boolean,
    val shareBrowseId: String? = null,
    val hasCustomCover: Boolean = false,
    val isDownloadsMode: Boolean = false,
    val onDismiss: () -> Unit,
    val onAddAllToQueue: (() -> Unit)? = null,
    val onDownloadAll: (() -> Unit)? = null,
    val onRename: (() -> Unit)? = null,
    val onChangeCover: (() -> Unit)? = null,
    val onRemoveCustomCover: (() -> Unit)? = null,
    val onDeletePlaylist: (() -> Unit)? = null,
    val onDeleteAllDownloads: (() -> Unit)? = null
)

/** Host bridge connecting Home/Library playlist option callers to [MeowsicPlaylistDetailScreen]'s sibling overlay. */
internal object MeowsicPlaylistOptionsHostState {
    var hostToken by mutableStateOf<Any?>(null)
    private var activeSheetToken by mutableStateOf<Any?>(null)
    var activeRequest by mutableStateOf<MeowsicPlaylistOptionsRequest?>(null)

    fun attach(token: Any) {
        hostToken = token
    }

    fun detach(token: Any) {
        if (hostToken === token) {
            hostToken = null
            activeSheetToken = null
            activeRequest = null
        }
    }

    fun present(token: Any, request: MeowsicPlaylistOptionsRequest) {
        activeSheetToken = token
        activeRequest = request
    }

    fun dismiss(token: Any? = null) {
        if (token == null || activeSheetToken === token) {
            activeSheetToken = null
            activeRequest = null
        }
    }
}

@Composable
fun MeowsicPlaylistOptionsSheet(
    title: String,
    subtitle: String,
    coverUrl: String?,
    isLiquidGlassEnabled: Boolean,
    hasTracks: Boolean,
    shareBrowseId: String? = null,
    hasCustomCover: Boolean = false,
    isDownloadsMode: Boolean = false,
    onDismiss: () -> Unit,
    onAddAllToQueue: (() -> Unit)? = null,
    onDownloadAll: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onChangeCover: (() -> Unit)? = null,
    onRemoveCustomCover: (() -> Unit)? = null,
    onDeletePlaylist: (() -> Unit)? = null,
    onDeleteAllDownloads: (() -> Unit)? = null
) {
    val request = MeowsicPlaylistOptionsRequest(
        title = title,
        subtitle = subtitle,
        coverUrl = coverUrl,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        hasTracks = hasTracks,
        shareBrowseId = shareBrowseId,
        hasCustomCover = hasCustomCover,
        isDownloadsMode = isDownloadsMode,
        onDismiss = onDismiss,
        onAddAllToQueue = onAddAllToQueue,
        onDownloadAll = onDownloadAll,
        onRename = onRename,
        onChangeCover = onChangeCover,
        onRemoveCustomCover = onRemoveCustomCover,
        onDeletePlaylist = onDeletePlaylist,
        onDeleteAllDownloads = onDeleteAllDownloads
    )

    if (MeowsicPlaylistOptionsHostState.hostToken != null) {
        val sheetToken = remember { Any() }
        SideEffect { MeowsicPlaylistOptionsHostState.present(sheetToken, request) }
        DisposableEffect(sheetToken) {
            onDispose { MeowsicPlaylistOptionsHostState.dismiss(sheetToken) }
        }
    } else {
        val isDarkDialog = LocalMeowsicDarkTheme.current
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            MeowsicPlaylistOptionsOverlay(
                request = request.copy(isLiquidGlassEnabled = false),
                bottomClearance = 10.dp,
                liquidGlassSheetModifier = { mod, shape ->
                    mod
                        .background(Glass.sheetFallbackFill(isDarkDialog), shape)
                        .rim(shape, isDark = isDarkDialog)
                },
                onDismissOverlay = onDismiss
            )
        }
    }
}

/**
 * In-window Playlist 3-Dot Options Overlay rendered as a SIBLING of `.layerBackdrop(detailBackdrop)`
 * so `liquidGlassSheet` genuinely blurs and refracts the live playlist artwork & track list behind it.
 */
@Composable
internal fun MeowsicPlaylistOptionsOverlay(
    request: MeowsicPlaylistOptionsRequest?,
    bottomClearance: Dp = 82.dp,
    liquidGlassSheetModifier: @Composable (Modifier, Shape) -> Modifier,
    onDismissOverlay: () -> Unit
) {
    val visible = request != null
    if (visible) {
        BackHandler(onBack = onDismissOverlay)
    }

    var cachedSnapshot by remember { mutableStateOf<MeowsicPlaylistOptionsRequest?>(null) }
    if (request != null) {
        cachedSnapshot = request
    }

    val context = LocalContext.current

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
                        enabled = visible,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissOverlay
                    )
            )
        }

        // Floating Glass / Flat Dark Card
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val active = cachedSnapshot ?: return@AnimatedVisibility
            val resolvedCover = remember(active.coverUrl) { meowsicResolveHeroCoverModel(active.coverUrl) }
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            val sheetColorScheme = MaterialTheme.colorScheme
            val isDarkOverlay = LocalMeowsicDarkTheme.current
            val extraDockPadding = (bottomClearance - 10.dp).coerceAtLeast(0.dp)
            val outerModifier = if (active.isLiquidGlassEnabled) {
                liquidGlassSheetModifier(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = extraDockPadding),
                    sheetShape
                )
                    .clip(sheetShape)
                    .navigationBarsPadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = extraDockPadding)
                    .background(Glass.sheetFallbackFill(isDarkOverlay), sheetShape)
                    .rim(sheetShape, isDark = isDarkOverlay)
                    .clip(sheetShape)
                    .navigationBarsPadding()
            }

            Column(
                modifier = outerModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(top = 10.dp, bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(sheetColorScheme.onSurface.copy(alpha = 0.28f))
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(sheetColorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!resolvedCover.isNullOrBlank()) {
                            AsyncImage(
                                model = resolvedCover,
                                contentDescription = active.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = active.title,
                                tint = sheetColorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = active.title,
                            color = sheetColorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (active.subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = active.subtitle,
                                color = sheetColorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.6.dp,
                    color = Color.White.copy(alpha = 0.14f)
                )
                Spacer(modifier = Modifier.height(6.dp))

                active.onAddAllToQueue?.let { addAll ->
                    PlaylistOptionSheetRow(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        label = "Add all to queue",
                        enabled = active.hasTracks && visible,
                        onClick = {
                            if (!visible) return@PlaylistOptionSheetRow
                            addAll()
                            onDismissOverlay()
                        }
                    )
                }
                if (active.isDownloadsMode) {
                    active.onDeleteAllDownloads?.let { deleteAll ->
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Delete all songs",
                            enabled = active.hasTracks && visible,
                            tint = Color(0xFFFF6B6B),
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                deleteAll()
                            }
                        )
                    }
                } else {
                    active.onDownloadAll?.let { downloadAll ->
                        PlaylistOptionSheetRow(
                            icon = Icons.Outlined.DownloadForOffline,
                            label = "Download all",
                            enabled = active.hasTracks && visible,
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                downloadAll()
                                onDismissOverlay()
                            }
                        )
                    }
                    active.onRename?.let { rename ->
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.Edit,
                            label = "Rename playlist",
                            enabled = visible,
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                rename()
                            }
                        )
                    }
                    active.onChangeCover?.let { changeCover ->
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.AddPhotoAlternate,
                            label = "Change cover",
                            enabled = visible,
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                changeCover()
                            }
                        )
                    }
                    val removeCustomCover = active.onRemoveCustomCover
                    if (active.hasCustomCover && removeCustomCover != null) {
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.HideImage,
                            label = "Remove custom cover",
                            enabled = visible,
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                removeCustomCover()
                            }
                        )
                    }
                    val shareId = active.shareBrowseId
                    if (!shareId.isNullOrBlank()) {
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.Share,
                            label = "Share playlist",
                            enabled = visible,
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                val text = meowsicBuildPlaylistShareText(active.title, shareId)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, active.title)
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Share playlist"))
                                }
                            }
                        )
                    }
                    active.onDeletePlaylist?.let { deletePlaylist ->
                        PlaylistOptionSheetRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Delete playlist",
                            enabled = visible,
                            tint = Color(0xFFFF6B6B),
                            onClick = {
                                if (!visible) return@PlaylistOptionSheetRow
                                onDismissOverlay()
                                deletePlaylist()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistOptionSheetRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.36f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = alpha),
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(22.dp))
        Text(
            text = label,
            color = tint.copy(alpha = alpha),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeowsicArtistTracksSheet(
    artistName: String,
    songs: List<Song>,
    isLoading: Boolean,
    currentSongId: String?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    onToggleLike: (Song) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onMoreClick: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(sheetScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = songs.firstOrNull()?.thumbnailUrl.orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = artistName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PeopleAlt,
                            contentDescription = artistName,
                            tint = sheetScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ARTIST",
                        style = MaterialTheme.typography.labelSmall,
                        color = sheetScheme.onSurfaceVariant
                    )
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = sheetScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (songs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onShuffle(songs) }, shape = CircleShape) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Shuffle")
                        }
                        Button(onClick = { onPlayAll(songs) }, shape = CircleShape) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = sheetScheme.primary)
                    }
                }
                songs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No playable tracks found for $artistName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = sheetScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(songs, key = { idx, s -> "artist_${idx}_${s.id}" }) { index, song ->
                            val isCurrent = currentSongId == song.id
                            EnhancedSongListItem(
                                song = song,
                                isCurrentSong = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLiked = likedIds.contains(song.id),
                                onToggleLike = { onToggleLike(song) },
                                onMoreClick = { onMoreClick(song) },
                                onClick = { onSongClick(songs, index) }
                            )
                        }
                    }
                }
            }
        }
    }
}
