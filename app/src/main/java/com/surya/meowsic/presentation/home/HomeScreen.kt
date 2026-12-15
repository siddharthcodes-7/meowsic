package com.surya.meowsic.presentation.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.auth.YouTubeLoginDialog
import com.surya.meowsic.presentation.components.MeowsicAddToPlaylistOverlay
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.components.MeowsicPlaylistPickerItem
import com.surya.meowsic.presentation.components.MeowsicTrackActionSheet
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.library.PlaylistNameDialog
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistDetailScreen
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistFavouritePrefs
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistOptionsSheet
import com.surya.meowsic.presentation.playlist.meowsicParseCollectionMeta
import com.surya.meowsic.presentation.playlist.meowsicPrimaryArtistName
import com.surya.meowsic.MeowsicHomeChromeBridge
import com.surya.meowsic.presentation.search.EnhancedSongListItem
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.components.ExpressivePullToRefreshIndicator
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.dockOverlayBottomClearance
import com.surya.meowsic.ui.theme.liquidGlassSheet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    searchViewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    homeViewModel: HomeViewModel = viewModel(),
    homeChrome: MeowsicHomeChromeBridge? = null,
    listState: LazyListState = rememberLazyListState(),
    onNavigateToSearch: () -> Unit = {},
    onNavigateToLibrary: () -> Unit = {}
) {
    val homeFeedPage by homeViewModel.homeFeedPage.collectAsState()
    val personalizedSections by homeViewModel.personalizedSections.collectAsState()
    val isLoading by homeViewModel.isLoading.collectAsState()
    val isRefreshing by homeViewModel.isRefreshing.collectAsState()
    val isLoadingMore by homeViewModel.isLoadingMoreState.collectAsState()
    val pullRefreshState = rememberPullToRefreshState()

    LaunchedEffect(listState, personalizedSections.size) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 2
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) homeViewModel.loadMoreHomeShelves()
        }
    }

    val activeCollection by homeViewModel.activeCollection.collectAsState()
    val activeCollectionIsArtist by homeViewModel.activeCollectionIsArtist.collectAsState()
    val activeCollectionSongs by homeViewModel.activeCollectionSongs.collectAsState()
    val isCollectionLoading by homeViewModel.isCollectionLoading.collectAsState()

    val currentSong by searchViewModel.currentSong.collectAsState()
    val isPlaying by searchViewModel.isPlaying.collectAsState()
    val queue by searchViewModel.queue.collectAsState()
    val downloadedSongs by searchViewModel.downloadedSongs.collectAsState()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()
    val playlistIdsBySong by libraryViewModel.playlistIdsBySong.collectAsState()

    val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.id }.toSet() }

    var trackOptionsSong by remember { mutableStateOf<Song?>(null) }
    var artistTrackActionSong by remember { mutableStateOf<Song?>(null) }
    var songForPlaylistSheet by remember { mutableStateOf<Song?>(null) }
    var showNewPlaylistDialogFromPicker by remember { mutableStateOf(false) }
    var showCollectionMoreSheet by remember { mutableStateOf(false) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    val miniPlayerVisible = currentSong != null
    val dockBottomPadding by animateDpAsState(
        targetValue = barsBottomPadding(miniPlayerVisible),
        label = "homeDockBottomPad"
    )

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        YouTubeAccountManager.init(context)
        homeViewModel.ensureHomeFeedFresh()
    }
    val accountState by YouTubeAccountManager.accountState.collectAsState()
    var showAccountDialog by rememberSaveable { mutableStateOf(false) }

    SideEffect {
        homeChrome?.showFloatingTopBar = !showSettingsScreen && activeCollection == null
        homeChrome?.onOpenProfile = { showAccountDialog = true }
        homeChrome?.onOpenSettings = { showSettingsScreen = true }
    }

    if (showSettingsScreen) {
        MeowsicSettingScreen(
            searchViewModel = searchViewModel,
            onBack = { showSettingsScreen = false }
        )
        return
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val isDark = LocalMeowsicDarkTheme.current
    val homeSheetBackdrop = rememberLayerBackdrop()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarClearance = statusBarTop + 68.dp

    val downloadTrackWithFeedback: (Song) -> Unit = { song ->
        if (song.id in downloadedIds) {
            scope.launch { snackbarHostState.showSnackbar("'${song.title}' is already downloaded") }
        } else {
            searchViewModel.downloadSong(song)
            scope.launch { snackbarHostState.showSnackbar("Downloading '${song.title}'...") }
        }
    }

    val downloadAllTracksWithFeedback: (List<Song>) -> Unit = { tracks ->
        val missing = tracks.filterNot { it.id in downloadedIds }
        if (missing.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("All tracks already downloaded") }
        } else {
            missing.forEach { searchViewModel.downloadSong(it) }
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Downloading ${missing.size} ${if (missing.size == 1) "track" else "tracks"}..."
                )
            }
        }
    }

    BackHandler(enabled = activeCollection != null && !activeCollectionIsArtist) {
        showCollectionMoreSheet = false
        homeViewModel.closeCollectionSheet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MeowsicFeedTokens.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(homeSheetBackdrop)
        ) {
        // Scrolling feed recorded cleanly by the single root backdrop in MainActivity
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MeowsicFeedTokens.Background)
        ) {
            PullToRefreshBox(
                state = pullRefreshState,
                isRefreshing = isRefreshing,
                onRefresh = {
                    homeViewModel.refreshHomeFeed(forceShowLoader = true)
                },
                indicator = {
                    ExpressivePullToRefreshIndicator(
                        state = pullRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = statusBarTop + 56.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        indicatorColor = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = topBarClearance,
                        bottom = dockBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    if (isLoading && homeFeedPage == null && personalizedSections.isEmpty()) {
                        item(key = "home_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(360.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Curating your personalized feed...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (personalizedSections.isNotEmpty()) {
                        items(
                            items = personalizedSections,
                            key = { it.key },
                            contentType = { section ->
                                when (section) {
                                    is MeowsicHomeSection.QuickStartPager -> "quick_start_pager"
                                    is MeowsicHomeSection.TrendingTracks -> "trending"
                                    is MeowsicHomeSection.CompactRecents -> "compact_recents"
                                    is MeowsicHomeSection.MoreLikeArtist -> "more_like_artist"
                                    is MeowsicHomeSection.StandardCarousel -> "carousel"
                                    is MeowsicHomeSection.CircularArtists -> "circular_artists"
                                }
                            }
                        ) { section ->
                            MeowsicHomeSectionRenderer(
                                section = section,
                                onShowAllRecents = onNavigateToLibrary,
                                onTrackClick = { track ->
                                    searchViewModel.playSongWithRadio(track.toSong())
                                },
                                onTrackMoreClick = { track ->
                                    trackOptionsSong = track.toSong()
                                },
                                onCardClick = { card ->
                                    if (card.isTrack) {
                                        searchViewModel.playSongWithRadio(
                                            Song(
                                                id = card.id,
                                                title = card.title,
                                                artist = card.subtitle,
                                                thumbnailUrl = card.thumbnailUrl
                                            )
                                        )
                                    } else {
                                        homeViewModel.openCollection(
                                            HomeFeedItem.Collection(
                                                id = card.id,
                                                title = card.title,
                                                subtitle = card.subtitle,
                                                thumbnailUrl = card.thumbnailUrl,
                                                isAlbum = card.isAlbum
                                            )
                                        )
                                    }
                                },
                                onRecentClick = { recent ->
                                    val song = recent.song ?: Song(
                                        id = recent.id,
                                        title = recent.title,
                                        artist = recent.subtitle,
                                        thumbnailUrl = recent.thumbnailUrl
                                    )
                                    searchViewModel.playSongWithRadio(song)
                                },
                                onArtistClick = { artist ->
                                    homeViewModel.openArtist(artist)
                                }
                            )
                        }

                        if (isLoadingMore) {
                            item(key = "home_load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "home_error") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(320.dp)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Could not load your home feed",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { homeViewModel.refreshHomeFeed(forceShowLoader = true) },
                                        shape = CircleShape
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val playlistCollection = activeCollection?.takeIf { !activeCollectionIsArtist }
        if (playlistCollection != null) {
            val favKey = "home_${playlistCollection.id}"
            var isCollectionFavourited by remember(favKey) {
                mutableStateOf(MeowsicPlaylistFavouritePrefs.isFavourited(context, favKey))
            }
            val (parsedAuthor, parsedMeta) = remember(playlistCollection.subtitle, playlistCollection.isAlbum) {
                meowsicParseCollectionMeta(playlistCollection.subtitle, playlistCollection.isAlbum)
            }
            val isThisPlaylistPlaying = isPlaying && currentSong != null &&
                activeCollectionSongs.any { it.id == currentSong?.id }
            val heroCover = playlistCollection.thumbnailUrl.ifBlank {
                activeCollectionSongs.firstOrNull()?.thumbnailUrl
            }

            MeowsicPlaylistDetailScreen(
                title = playlistCollection.title,
                author = parsedAuthor,
                subtitleMeta = parsedMeta,
                description = null,
                coverUrl = heroCover,
                tracks = activeCollectionSongs,
                isPlaylistFavourited = isCollectionFavourited,
                isThisPlaylistPlaying = isThisPlaylistPlaying,
                isLiquidGlassEnabled = liquidGlassEnabled,
                isLocalPlaylist = false,
                favouriteSongIds = likedIds,
                downloadedSongIds = downloadedIds,
                isLoading = isCollectionLoading,
                currentSongId = currentSong?.id,
                albumNameProvider = {
                    if (playlistCollection.isAlbum) playlistCollection.title else null
                },
                onAlbumClick = if (playlistCollection.isAlbum) {
                    { /* Already viewing this album */ }
                } else null,
                onBackClick = {
                    showCollectionMoreSheet = false
                    homeViewModel.closeCollectionSheet()
                },
                onTogglePlaylistFavourite = {
                    val nowFav = MeowsicPlaylistFavouritePrefs.toggleFavourite(context, favKey)
                    isCollectionFavourited = nowFav
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (nowFav) "Added playlist to Favourites" else "Removed playlist from Favourites"
                        )
                    }
                },
                onPlaylistMoreClick = { showCollectionMoreSheet = true },
                onPlayAllClick = {
                    val activeSong = currentSong
                    val queueIds = queue.map { it.id }
                    val trackIds = activeCollectionSongs.map { it.id }
                    if (activeSong != null && activeSong.id in trackIds && queueIds == trackIds) {
                        searchViewModel.togglePlayPause()
                    } else if (activeCollectionSongs.isNotEmpty()) {
                        searchViewModel.playFromPlaylist(activeCollectionSongs, 0)
                    }
                },
                onShuffleClick = {
                    if (activeCollectionSongs.isNotEmpty()) {
                        searchViewModel.playFromPlaylist(activeCollectionSongs.shuffled(), 0)
                    }
                },
                onDownloadAllClick = { downloadAllTracksWithFeedback(activeCollectionSongs) },
                onTrackClick = { _, index ->
                    searchViewModel.playFromPlaylist(activeCollectionSongs, index)
                },
                onToggleSongFavourite = { song ->
                    val wasFav = song.id in likedIds
                    libraryViewModel.toggleLike(song)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (wasFav) "Removed from Favourites" else "Added to Favourites"
                        )
                    }
                },
                onDownloadSong = downloadTrackWithFeedback,
                onAddToPlaylist = { song -> songForPlaylistSheet = song },
                onPlayNext = { song ->
                    searchViewModel.enqueueNext(song)
                    scope.launch { snackbarHostState.showSnackbar("Playing '${song.title}' next") }
                },
                onAddToQueue = { song ->
                    searchViewModel.addToQueue(song)
                    scope.launch { snackbarHostState.showSnackbar("Added '${song.title}' to queue") }
                },
                onOpenArtist = { song ->
                    showCollectionMoreSheet = false
                    homeViewModel.openArtist(
                        CircularArtistUi(
                            id = "",
                            name = meowsicPrimaryArtistName(song.artist),
                            avatarUrl = song.thumbnailUrl
                        )
                    )
                },
                onStartRadio = { song ->
                    searchViewModel.playSongWithRadio(song)
                    scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
                }
            )

            if (showCollectionMoreSheet) {
                MeowsicPlaylistOptionsSheet(
                    title = playlistCollection.title,
                    subtitle = parsedMeta,
                    coverUrl = heroCover,
                    isLiquidGlassEnabled = liquidGlassEnabled,
                    hasTracks = activeCollectionSongs.isNotEmpty(),
                    shareBrowseId = playlistCollection.id,
                    onDismiss = { showCollectionMoreSheet = false },
                    onAddAllToQueue = {
                        searchViewModel.addAllToQueue(activeCollectionSongs)
                        scope.launch {
                            snackbarHostState.showSnackbar("Added ${activeCollectionSongs.size} tracks to queue")
                        }
                    },
                    onDownloadAll = { downloadAllTracksWithFeedback(activeCollectionSongs) }
                )
            }
        }
        }

        val activeSheetSong = songForPlaylistSheet
        val activeSongPlaylistIds = remember(playlistIdsBySong, activeSheetSong?.id) {
            activeSheetSong?.id?.let { playlistIdsBySong[it] }.orEmpty()
        }
        val pickerPlaylists = remember(playlists, activeSongPlaylistIds) {
            playlists.map { item ->
                val idStr = item.playlist.id.toString()
                MeowsicPlaylistPickerItem(
                    id = idStr,
                    name = item.playlist.name,
                    songCount = item.songCount,
                    containsSong = idStr in activeSongPlaylistIds
                )
            }
        }
        MeowsicAddToPlaylistOverlay(
            song = activeSheetSong,
            playlists = pickerPlaylists,
            isLiquidGlassEnabled = liquidGlassEnabled,
            liquidGlassSheetModifier = { mod, _ ->
                mod.liquidGlassSheet(
                    backdrop = homeSheetBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    cornerRadius = 28.dp
                )
            },
            onDismiss = { songForPlaylistSheet = null },
            onCreateNewPlaylistClick = { showNewPlaylistDialogFromPicker = true },
            onPlaylistClick = { playlistIdStr, alreadyContainsSong ->
                val targetSong = songForPlaylistSheet ?: return@MeowsicAddToPlaylistOverlay
                val playlistId = playlistIdStr.toLongOrNull() ?: return@MeowsicAddToPlaylistOverlay
                if (alreadyContainsSong) {
                    libraryViewModel.removeSongFromPlaylist(playlistId, targetSong.id)
                    scope.launch {
                        snackbarHostState.showSnackbar("Removed from playlist")
                    }
                } else {
                    libraryViewModel.addSongToPlaylist(playlistId, targetSong) { added ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (added) "Added to playlist" else "Song already in playlist"
                            )
                        }
                    }
                    songForPlaylistSheet = null
                }
            },
            bottomClearance = dockOverlayBottomClearance(miniPlayerVisible)
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = dockBottomPadding)
        )
    }

    // Track ⋮ Options Bottom Sheet (Like, Add to playlist, Not interested)
    trackOptionsSong?.let { song ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isLiked = remember(likedSongs, song.id) { likedSongs.any { it.id == song.id } }

        ModalBottomSheet(
            onDismissRequest = { trackOptionsSong = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MeowsicSmartCover(
                        url = song.thumbnailUrl,
                        contentDescription = song.title,
                        size = 48.dp,
                        shape = RoundedCornerShape(6.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(8.dp))

                TrackOptionRow(
                    icon = if (isLiked) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    label = if (isLiked) "Remove from Favourites" else "Add to Favourites",
                    onClick = {
                        libraryViewModel.toggleLike(song)
                        trackOptionsSong = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (isLiked) "Removed from Favourites" else "Added to Favourites"
                            )
                        }
                    }
                )

                TrackOptionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    label = "Add to playlist",
                    onClick = {
                        trackOptionsSong = null
                        songForPlaylistSheet = song
                    }
                )

                TrackOptionRow(
                    icon = Icons.Rounded.Block,
                    iconTint = Color(0xFFFF8A80),
                    label = "Not interested",
                    onClick = {
                        homeViewModel.markNotInterested(song.id, song.artist)
                        trackOptionsSong = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Got it — we'll show fewer tracks like this")
                        }
                    }
                )
            }
        }
    }

    // Artist Tracklist Bottom Sheet
    activeCollection?.takeIf { activeCollectionIsArtist }?.let { collection ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { homeViewModel.closeCollectionSheet() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                    if (collection.thumbnailUrl.isNotBlank()) {
                        MeowsicSmartCover(
                            url = collection.thumbnailUrl,
                            contentDescription = collection.title,
                            size = 56.dp,
                            shape = if (activeCollectionIsArtist) CircleShape else RoundedCornerShape(10.dp),
                            forceCrop = activeCollectionIsArtist
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                activeCollectionIsArtist -> "ARTIST"
                                collection.isAlbum -> "ALBUM"
                                else -> "PLAYLIST"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = collection.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (collection.subtitle.isNotBlank()) {
                            Text(
                                text = collection.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (activeCollectionSongs.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    val shuffled = activeCollectionSongs.shuffled()
                                    searchViewModel.playFromPlaylist(shuffled, 0)
                                    homeViewModel.closeCollectionSheet()
                                },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Shuffle")
                            }
                            Button(
                                onClick = {
                                    searchViewModel.playFromPlaylist(activeCollectionSongs, 0)
                                    homeViewModel.closeCollectionSheet()
                                },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isCollectionLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (activeCollectionSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No playable tracks found in this collection",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(activeCollectionSongs, key = { idx, s -> "col_${idx}_${s.id}" }) { index, song ->
                            val isCurrent = currentSong?.id == song.id
                            EnhancedSongListItem(
                                song = song,
                                isCurrentSong = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLiked = likedIds.contains(song.id),
                                onToggleLike = { libraryViewModel.toggleLike(song) },
                                onMoreClick = { artistTrackActionSong = song },
                                onClick = {
                                    searchViewModel.playFromPlaylist(activeCollectionSongs, index)
                                    homeViewModel.closeCollectionSheet()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    artistTrackActionSong?.let { song ->
        MeowsicTrackActionSheet(
            song = song,
            isFavourite = song.id in likedIds,
            isDownloaded = song.id in downloadedIds,
            isLiquidGlassEnabled = liquidGlassEnabled,
            onDismiss = { artistTrackActionSong = null },
            onToggleFavourite = {
                val wasFav = song.id in likedIds
                libraryViewModel.toggleLike(song)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (wasFav) "Removed from Favourites" else "Added to Favourites"
                    )
                }
            },
            onDownloadClick = { downloadTrackWithFeedback(song) },
            onAddToPlaylistClick = {
                if (activeCollectionIsArtist) homeViewModel.closeCollectionSheet()
                songForPlaylistSheet = song
            },
            onPlayNextClick = {
                searchViewModel.enqueueNext(song)
                scope.launch { snackbarHostState.showSnackbar("Playing '${song.title}' next") }
            },
            onAddToQueueClick = {
                searchViewModel.addToQueue(song)
                scope.launch { snackbarHostState.showSnackbar("Added '${song.title}' to queue") }
            },
            onArtistsClick = {
                homeViewModel.openArtist(
                    CircularArtistUi(
                        id = "",
                        name = meowsicPrimaryArtistName(song.artist),
                        avatarUrl = song.thumbnailUrl
                    )
                )
            },
            onStartRadioClick = {
                searchViewModel.playSongWithRadio(song)
                scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
            }
        )
    }

    if (showNewPlaylistDialogFromPicker && songForPlaylistSheet != null) {
        val selectedSong = songForPlaylistSheet!!
        PlaylistNameDialog(
            title = "New Playlist",
            initialValue = "",
            onDismiss = { showNewPlaylistDialogFromPicker = false },
            onConfirm = { name ->
                showNewPlaylistDialogFromPicker = false
                songForPlaylistSheet = null
                scope.launch {
                    val newId = libraryViewModel.createPlaylist(name, null)
                    libraryViewModel.addSongToPlaylist(newId, selectedSong) {}
                    snackbarHostState.showSnackbar("Created '$name' & added song")
                }
            }
        )
    }

    if (showAccountDialog) {
        YouTubeLoginDialog(
            accountInfo = accountState,
            onDismiss = { showAccountDialog = false },
            onLoginSuccess = {
                homeViewModel.refreshHomeFeed(forceShowLoader = true)
            }
        )
    }
}

@Composable
private fun TrackOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
