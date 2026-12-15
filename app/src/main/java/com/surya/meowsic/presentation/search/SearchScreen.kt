package com.surya.meowsic.presentation.search

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import com.surya.meowsic.presentation.components.MeowsicIcons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.surya.meowsic.data.search.BrowseCategory
import com.surya.meowsic.data.search.MeowsicBrowseCategories
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.library.AddToPlaylistSheet
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.ui.glass.AutoScrollingText
import com.surya.meowsic.ui.glass.PlayingEqIcon
import com.surya.meowsic.ui.theme.barsBottomPadding
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    idleListState: LazyListState = rememberLazyListState()
) {
    val query by viewModel.searchQuery.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val liveSongs by viewModel.liveSongSuggestions.collectAsState()
    val textSuggestions by viewModel.textSuggestions.collectAsState()
    val recentSearchSongs by viewModel.recentSearchSongs.collectAsState()
    val browseCategories by MeowsicBrowseCategories.categories.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()

    val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    var songForPlaylistSheet by remember { mutableStateOf<Song?>(null) }

    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val categoryRows = remember(browseCategories) { browseCategories.chunked(2) }
    val typingListState = rememberLazyListState()
    val resultsListState = rememberLazyListState()
    val showTypingOverlay = query.isNotBlank() && !isSearching && (textSuggestions.isNotEmpty() || liveSongs.isNotEmpty())
    val listTopPadding = statusBarTop + 74.dp
    val listBottomPadding by animateDpAsState(
        targetValue = barsBottomPadding(currentSong != null),
        label = "searchListBottomPad"
    )
    val snackbarBottomPadding = listBottomPadding
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        // Scrolling Search Content (recorded into the single shared root backdrop in MainActivity)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
        ) {
            when {
                isSearching -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = listTopPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary)
                    }
                }

                query.isBlank() -> {
                    // Idle State: Recents + 2-Column Browse Categories Grid
                    LazyColumn(
                        state = idleListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                    ) {
                        if (recentSearchSongs.isNotEmpty()) {
                            item(key = "recents_header", contentType = "section_header") {
                                Text(
                                    text = "Recents",
                                    color = colorScheme.onBackground,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }

                            items(recentSearchSongs, key = { "recent_${it.id}" }, contentType = { "recent_song" }) { song ->
                                RecentSearchSongRow(
                                    song = song,
                                    isCurrentSong = currentSong?.id == song.id,
                                    onPlay = {
                                        focusManager.clearFocus()
                                        viewModel.playSong(song)
                                    },
                                    onRemove = {
                                        viewModel.removeRecentSong(song.id)
                                    }
                                )
                            }
                        }

                        item(key = "browse_categories_header") {
                            Text(
                                text = "Browse Categories",
                                color = colorScheme.onBackground,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = 10.dp
                                )
                            )
                        }

                        items(
                            items = categoryRows,
                            key = { pair -> pair.joinToString("_") { it.id } },
                            contentType = { "category_row" }
                        ) { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { category ->
                                    BrowseCategoryCard(
                                        category = category,
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.selectBrowseCategory(category)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                showTypingOverlay -> {
                    // Typing State: "Search $query" + 3-4 Autocomplete Suggestions + Live Playable Songs Underneath
                    LazyColumn(
                        state = typingListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                    ) {
                        item(key = "search_query_row", contentType = "search_query_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.clearSuggestions()
                                        viewModel.searchYouTube(query)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Search \"$query\"",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        items(textSuggestions, key = { "text_sug_$it" }, contentType = { "text_suggestion" }) { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.onSearchQueryChanged(suggestion)
                                        viewModel.clearSuggestions()
                                        viewModel.searchYouTube(suggestion)
                                    }
                                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = suggestion,
                                    fontSize = 15.sp,
                                    color = colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.onSearchQueryChanged(suggestion)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NorthWest,
                                        contentDescription = "Fill search suggestion",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        items(liveSongs, key = { "live_song_${it.id}" }, contentType = { "live_song" }) { song ->
                            val isCurrent = currentSong?.id == song.id
                            val isLiked = likedIds.contains(song.id)
                            DirectSongSuggestionRow(
                                song = song,
                                isCurrentSong = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLiked = isLiked,
                                onToggleLike = { libraryViewModel.toggleLike(song) },
                                onMoreClick = { songForPlaylistSheet = song },
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.playSong(song)
                                }
                            )
                        }
                    }
                }

                results.isNotEmpty() -> {
                    // Submitted Search / Selected Browse Category Playable Tracks
                    LazyColumn(
                        state = resultsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                    ) {
                        items(results, key = { "result_${it.id}" }, contentType = { "search_result" }) { song ->
                            val isCurrent = currentSong?.id == song.id
                            val isLiked = likedIds.contains(song.id)
                            DirectSongSuggestionRow(
                                song = song,
                                isCurrentSong = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLiked = isLiked,
                                onToggleLike = { libraryViewModel.toggleLike(song) },
                                onMoreClick = { songForPlaylistSheet = song },
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.playSongWithRadio(song)
                                }
                            )
                        }
                    }
                }

                else -> {
                    // Non-blank query with no results yet (or typing <2 chars / empty result)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                    ) {
                        item(key = "search_prompt_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.clearSuggestions()
                                        viewModel.searchYouTube(query)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Search \"$query\"",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = snackbarBottomPadding)
        )
    }

    songForPlaylistSheet?.let { selectedSong ->
        AddToPlaylistSheet(
            song = selectedSong,
            playlists = playlists,
            onAddToPlaylist = { playlistId ->
                libraryViewModel.addSongToPlaylist(playlistId, selectedSong) { added ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (added) "Added to playlist" else "Song already in playlist"
                        )
                    }
                }
                songForPlaylistSheet = null
            },
            onDismiss = { songForPlaylistSheet = null },
            onCreatePlaylist = { name ->
                scope.launch {
                    val newId = libraryViewModel.createPlaylist(name, null)
                    libraryViewModel.addSongToPlaylist(newId, selectedSong) {}
                    snackbarHostState.showSnackbar("Created '$name' & added song")
                }
                songForPlaylistSheet = null
            }
        )
    }
}

@Composable
private fun RecentSearchSongRow(
    song: Song,
    isCurrentSong: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            SongThumbnailImage(
                thumbnailUrl = song.thumbnailUrl,
                videoId = song.id,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = song.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Song • ${song.artist}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove from recents",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BrowseCategoryCard(
    category: BrowseCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(category.id) {
        MeowsicBrowseCategories.ensureCategoryArtwork(category)
    }

    Box(
        modifier = modifier
            .height(100.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(category.startColorHex),
                        Color(category.endColorHex)
                    )
                )
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = category.title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp, end = 66.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .graphicsLayer {
                    rotationZ = -18f
                    translationX = 14f
                    translationY = 16f
                }
                .size(68.dp)
                .shadow(6.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center
        ) {
            if (category.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = coil.request.ImageRequest.Builder(context)
                        .data(category.thumbnailUrl)
                        .addHeader(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        )
                        .crossfade(true)
                        .build(),
                    contentDescription = category.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun DirectSongSuggestionRow(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onMoreClick: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            SongThumbnailImage(
                thumbnailUrl = song.thumbnailUrl,
                videoId = song.id,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = song.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Song • ${song.artist}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isCurrentSong) {
            PlayingEqIcon(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(width = 16.dp, height = 14.dp),
                color = MaterialTheme.colorScheme.primary,
                isPlaying = isPlaying
            )
        }

        IconButton(
            onClick = onToggleLike,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = if (isLiked) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
                contentDescription = if (isLiked) "Remove from Favourites" else "Add to Favourites",
                tint = if (isLiked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun EnhancedSongListItem(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean = false,
    showLikeButton: Boolean = true,
    onToggleLike: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = updateTransition(targetState = isCurrentSong, label = "SongItemTransition")

    val containerColor by transition.animateColor(
        transitionSpec = { tween(300) },
        label = "SongContainerColor"
    ) { current ->
        if (current) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow
    }

    val contentColor by transition.animateColor(
        transitionSpec = { tween(300) },
        label = "SongContentColor"
    ) { current ->
        if (current) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface
    }

    val cornerRadius by transition.animateDp(
        transitionSpec = { tween(300) },
        label = "SongCornerRadius"
    ) { current ->
        if (current) 50.dp else 22.dp
    }

    val albumCornerRadius by transition.animateDp(
        transitionSpec = { tween(300) },
        label = "AlbumCornerRadius"
    ) { current ->
        if (current) 50.dp else 12.dp
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(albumCornerRadius))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                SongThumbnailImage(
                    thumbnailUrl = song.thumbnailUrl,
                    videoId = song.id,
                    contentDescription = song.title,
                    iconTint = contentColor,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (isCurrentSong) {
                    AutoScrollingText(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = contentColor
                    )
                } else {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (song.duration.isNotBlank()) "${song.artist} • ${song.duration}" else song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isCurrentSong) {
                Spacer(modifier = Modifier.width(8.dp))
                PlayingEqIcon(
                    modifier = Modifier.size(width = 18.dp, height = 16.dp),
                    color = contentColor,
                    isPlaying = isPlaying
                )
            }

            if (showLikeButton && onToggleLike != null) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (isLiked) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
                        contentDescription = if (isLiked) "Remove from Favourites" else "Add to Favourites",
                        tint = if (isLiked) contentColor else contentColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (onMoreClick != null) {
                FilledIconButton(
                    onClick = onMoreClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = contentColor.copy(alpha = 0.1f),
                        contentColor = contentColor
                    ),
                    modifier = Modifier
                        .size(width = 36.dp, height = 36.dp)
                        .padding(start = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SongThumbnailImage(
    thumbnailUrl: String,
    videoId: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val primaryUrl = remember(thumbnailUrl, videoId) {
        SearchViewModel.upgradeToHighResArtwork(thumbnailUrl, videoId)
    }
    val fallbackUrl = remember(videoId) {
        SearchViewModel.fallbackArtworkUrl(videoId)
    }

    var currentUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }
    var loadFailed by remember(primaryUrl) { mutableStateOf(false) }

    if (currentUrl.isNotBlank() && !loadFailed) {
        AsyncImage(
            model = coil.request.ImageRequest.Builder(context)
                .data(currentUrl)
                .addHeader(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onError = {
                if (currentUrl != fallbackUrl && fallbackUrl.isNotBlank()) {
                    currentUrl = fallbackUrl
                } else {
                    loadFailed = true
                }
            },
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = iconTint
            )
        }
    }
}

