package com.surya.meowsic.presentation.library

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.auth.SyncedYouTubePlaylist
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.home.MeowsicHomeFeedClient
import com.surya.meowsic.data.local.model.PlaylistWithCount
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.together.MeowsicTogetherEngine
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicAddToPlaylistOverlay
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.components.MeowsicPlaylistPickerItem
import com.surya.meowsic.presentation.components.MeowsicTrackActionSheet
import com.surya.meowsic.presentation.playlist.MeowsicArtistTracksSheet
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistDetailScreen
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistFavouritePrefs
import com.surya.meowsic.presentation.playlist.MeowsicPlaylistOptionsSheet
import com.surya.meowsic.presentation.playlist.meowsicBuildPlaylistShareText
import com.surya.meowsic.presentation.playlist.meowsicFetchArtistTopSongs
import com.surya.meowsic.presentation.playlist.meowsicParseCollectionMeta
import com.surya.meowsic.presentation.playlist.meowsicPlaylistYear
import com.surya.meowsic.presentation.playlist.meowsicPrimaryArtistName
import com.surya.meowsic.MeowsicLibraryChromeBridge
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.together.MeowsicTogetherScreen
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import com.surya.meowsic.ui.theme.MeowsicDesignTokens
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.dockOverlayBottomClearance
import com.surya.meowsic.ui.theme.liquidGlassSheet
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Meowsic LibraryScreen implementation:
 * - presentation/screens/LibraryScreen.kt
 * - presentation/components/PlaylistContainer.kt
 * - presentation/components/PlaylistArtCollage.kt
 */
@Composable
fun LibraryScreen(
    searchViewModel: SearchViewModel = viewModel(),
    libraryChrome: MeowsicLibraryChromeBridge? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val libraryViewModel: LibraryViewModel = viewModel()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val likedCount by libraryViewModel.likedCount.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()
    val playlistThumbnails by libraryViewModel.playlistThumbnails.collectAsState()
    val playlistIdsBySong by libraryViewModel.playlistIdsBySong.collectAsState()
    val togetherState by MeowsicTogetherEngine.state.collectAsState()
    val downloadedSongs by MeowsicDownloadManager.downloadedSongs.collectAsState()
    val downloadStates by MeowsicDownloadManager.downloadStates.collectAsState()
    val accountState by YouTubeAccountManager.accountState.collectAsState()
    val ytPlaylists by YouTubeAccountManager.syncedPlaylists.collectAsState()
    val isSyncingYt by YouTubeAccountManager.isSyncingPlaylists.collectAsState()
    val currentSong by searchViewModel.currentSong.collectAsState()
    val isPlaying by searchViewModel.isPlaying.collectAsState()
    val queue by searchViewModel.queue.collectAsState()
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val libraryIsDark = LocalMeowsicDarkTheme.current
    val librarySheetBackdrop = rememberLayerBackdrop()
    val miniPlayerVisible = currentSong != null
    val libraryBottomPadding by animateDpAsState(
        targetValue = barsBottomPadding(miniPlayerVisible),
        label = "libraryBottomPad"
    )
    val librarySnackbarPadding = libraryBottomPadding

    var showLikedSongs by rememberSaveable { mutableStateOf(false) }
    val libraryListState = listState
    var showDownloadedSongs by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeYtPlaylist by remember { mutableStateOf<SyncedYouTubePlaylist?>(null) }
    var ytPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isYtCollectionLoading by remember { mutableStateOf(false) }
    var ytTracksCache by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }
    var optionsTargetYtPlaylist by remember { mutableStateOf<SyncedYouTubePlaylist?>(null) }
    var loadingYtOptionsBrowseId by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showTogether by rememberSaveable { mutableStateOf(false) }
    val initialGridMode = remember {
        MeowsicAppearancePrefs.ensureInit(context)
        MeowsicAppearancePrefs.libraryPlaylistGridMode.value
    }
    val isGridView by MeowsicAppearancePrefs.libraryPlaylistGridMode.collectAsState(initial = initialGridMode)
    var playlistToRename by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var editingCoverPlaylistId by remember { mutableStateOf<Long?>(null) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var songForPlaylistSheet by remember { mutableStateOf<Song?>(null) }
    var showNewPlaylistDialogFromPicker by remember { mutableStateOf(false) }
    var showPlaylistMoreSheet by remember { mutableStateOf(false) }
    var artistSheetName by remember { mutableStateOf<String?>(null) }
    var artistSheetSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isArtistSheetLoading by remember { mutableStateOf(false) }
    var artistTrackActionSong by remember { mutableStateOf<Song?>(null) }

    SideEffect {
        libraryChrome?.showFloatingTopBar = selectedPlaylistId == null &&
            activeYtPlaylist == null &&
            !showLikedSongs &&
            !showDownloadedSongs &&
            artistSheetName == null
        libraryChrome?.isInTogetherRoom = togetherState.inRoom
        libraryChrome?.onOpenTogether = { showTogether = true }
        libraryChrome?.onOpenCreatePlaylist = { showCreateDialog = true }
    }

    val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.id }.toSet() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        } else {
            editingCoverPlaylistId = null
        }
    }

    val scope = rememberCoroutineScope()

    suspend fun resolveYtPlaylistTracks(
        playlist: SyncedYouTubePlaylist,
        forceRefresh: Boolean = false
    ): List<Song> {
        val fetched = MeowsicQueryClient.fetchQuery(
            key = MeowsicQueryKeys.playlistDetail(playlist.browseId),
            options = QueryOptions(
                staleTimeMs = 5 * 60_000L,
                gcTimeMs = 30 * 60_000L,
                retryCount = 2
            ),
            forceRefresh = forceRefresh
        ) {
            val tracks = MeowsicHomeFeedClient.fetchCollectionTracks(
                playlist.browseId,
                playlist.thumbnailUrl
            )
            if (tracks.isEmpty()) {
                throw IllegalStateException("Empty collection ${playlist.browseId}")
            }
            tracks
        }.getOrDefault(emptyList())
        if (fetched.isNotEmpty()) {
            ytTracksCache = ytTracksCache + (playlist.browseId to fetched)
        }
        return fetched
    }

    LaunchedEffect(Unit) {
        YouTubeAccountManager.init(context)
        MeowsicDownloadManager.init(context)
    }
    LaunchedEffect(accountState.isLoggedIn) {
        if (accountState.isLoggedIn) {
            YouTubeAccountManager.refreshUserPlaylists()
        } else {
            activeYtPlaylist = null
            ytPlaylistSongs = emptyList()
            optionsTargetYtPlaylist = null
            loadingYtOptionsBrowseId = null
            ytTracksCache = emptyMap()
            MeowsicQueryClient.removeQueries("playlist:")
        }
    }
    LaunchedEffect(activeYtPlaylist) {
        val selected = activeYtPlaylist ?: return@LaunchedEffect
        val cached = ytTracksCache[selected.browseId]
        if (!cached.isNullOrEmpty()) {
            ytPlaylistSongs = cached
            isYtCollectionLoading = false
        } else {
            isYtCollectionLoading = true
            ytPlaylistSongs = emptyList()
        }
        val fetched = resolveYtPlaylistTracks(selected, forceRefresh = false)
        if (fetched.isNotEmpty() || ytPlaylistSongs.isEmpty()) {
            ytPlaylistSongs = fetched
        }
        isYtCollectionLoading = false
    }
    LaunchedEffect(optionsTargetYtPlaylist) {
        val target = optionsTargetYtPlaylist ?: return@LaunchedEffect
        if (!ytTracksCache[target.browseId].isNullOrEmpty()) {
            loadingYtOptionsBrowseId = null
            return@LaunchedEffect
        }
        loadingYtOptionsBrowseId = target.browseId
        try {
            resolveYtPlaylistTracks(target)
        } finally {
            if (loadingYtOptionsBrowseId == target.browseId) {
                loadingYtOptionsBrowseId = null
            }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val triggerSyncedPlaylistAction: (SyncedYouTubePlaylist, (List<Song>) -> Unit) -> Unit =
        { playlist, onTracksReady ->
            optionsTargetYtPlaylist = null
            val cached = ytTracksCache[playlist.browseId]?.takeIf { it.isNotEmpty() }
            if (cached != null) {
                onTracksReady(cached)
            } else {
                scope.launch {
                    val tracks = resolveYtPlaylistTracks(playlist)
                    if (tracks.isEmpty()) {
                        snackbarHostState.showSnackbar("No playable tracks found in '${playlist.title}'")
                    } else {
                        onTracksReady(tracks)
                    }
                }
            }
        }

    val openArtistSheet: (Song) -> Unit = { song ->
        val artistName = meowsicPrimaryArtistName(song.artist)
        if (artistName.isNotBlank()) {
            artistSheetName = artistName
            artistSheetSongs = emptyList()
            isArtistSheetLoading = true
            scope.launch {
                artistSheetSongs = meowsicFetchArtistTopSongs(artistName)
                isArtistSheetLoading = false
            }
        }
    }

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

    val playOrTogglePlaylist: (List<Song>) -> Unit = { tracks ->
        val activeSong = currentSong
        val queueIds = queue.map { it.id }
        val trackIds = tracks.map { it.id }
        val isActiveInPlaylist = activeSong != null &&
            activeSong.id in trackIds &&
            queueIds == trackIds
        if (isActiveInPlaylist) {
            searchViewModel.togglePlayPause()
        } else if (tracks.isNotEmpty()) {
            searchViewModel.playFromPlaylist(tracks, 0)
        }
    }

    BackHandler(
        enabled = artistSheetName != null ||
            showDownloadedSongs ||
            showLikedSongs ||
            selectedPlaylistId != null ||
            activeYtPlaylist != null
    ) {
        when {
            artistSheetName != null -> artistSheetName = null
            selectedPlaylistId != null -> {
                showPlaylistMoreSheet = false
                selectedPlaylistId = null
            }
            activeYtPlaylist != null -> {
                showPlaylistMoreSheet = false
                activeYtPlaylist = null
            }
            showDownloadedSongs -> {
                showPlaylistMoreSheet = false
                showDownloadedSongs = false
            }
            showLikedSongs -> {
                showPlaylistMoreSheet = false
                showLikedSongs = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(librarySheetBackdrop)
        ) {
        when {
            selectedPlaylistId != null -> {
                val localPlaylistId = selectedPlaylistId!!
                val app = context.applicationContext as Application
                val detailViewModel: PlaylistDetailViewModel = viewModel(
                    key = "playlist_detail_$localPlaylistId",
                    factory = PlaylistDetailViewModel.factory(app, localPlaylistId)
                )
                val playlist by detailViewModel.playlist.collectAsState()
                val songs by detailViewModel.songs.collectAsState()
                val favKey = "local_$localPlaylistId"
                var isPlaylistFav by remember(favKey) {
                    mutableStateOf(MeowsicPlaylistFavouritePrefs.isFavourited(context, favKey))
                }
                val isThisPlaying = isPlaying && currentSong != null && songs.any { it.id == currentSong?.id }
                val heroCover = playlist?.coverImagePath?.takeIf { it.isNotBlank() }
                    ?: songs.firstOrNull()?.thumbnailUrl
                val playlistMeta = meowsicPlaylistYear(playlist?.createdAt)
                val authorLabel = accountState.accountName.takeIf { accountState.isLoggedIn && it.isNotBlank() }
                    ?: "Your Library"

                MeowsicPlaylistDetailScreen(
                    title = playlist?.name ?: "Playlist",
                    author = authorLabel,
                    subtitleMeta = playlistMeta,
                    description = null,
                    coverUrl = heroCover,
                    tracks = songs,
                    isPlaylistFavourited = isPlaylistFav,
                    isThisPlaylistPlaying = isThisPlaying,
                    isLiquidGlassEnabled = liquidGlassEnabled,
                    isLocalPlaylist = true,
                    favouriteSongIds = likedIds,
                    downloadedSongIds = downloadedIds,
                    currentSongId = currentSong?.id,
                    onBackClick = {
                        showPlaylistMoreSheet = false
                        selectedPlaylistId = null
                    },
                    onTogglePlaylistFavourite = {
                        val nowFav = MeowsicPlaylistFavouritePrefs.toggleFavourite(context, favKey)
                        isPlaylistFav = nowFav
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (nowFav) "Added playlist to Favourites" else "Removed playlist from Favourites"
                            )
                        }
                    },
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(songs) },
                    onShuffleClick = {
                        if (songs.isNotEmpty()) searchViewModel.playFromPlaylist(songs.shuffled(), 0)
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(songs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(songs, index)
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
                    onOpenArtist = openArtistSheet,
                    onStartRadio = { song ->
                        searchViewModel.playSongWithRadio(song)
                        scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
                    },
                    onRemoveFromLocalPlaylist = { song ->
                        detailViewModel.removeSong(song.id)
                        scope.launch { snackbarHostState.showSnackbar("Removed '${song.title}'") }
                    }
                )

                if (showPlaylistMoreSheet) {
                    val entity = playlist
                    MeowsicPlaylistOptionsSheet(
                        title = entity?.name ?: "Playlist",
                        subtitle = "${songs.size} ${if (songs.size == 1) "track" else "tracks"}",
                        coverUrl = heroCover,
                        isLiquidGlassEnabled = liquidGlassEnabled,
                        hasTracks = songs.isNotEmpty(),
                        hasCustomCover = !entity?.coverImagePath.isNullOrBlank(),
                        onDismiss = { showPlaylistMoreSheet = false },
                        onAddAllToQueue = {
                            searchViewModel.addAllToQueue(songs)
                            scope.launch { snackbarHostState.showSnackbar("Added ${songs.size} tracks to queue") }
                        },
                        onDownloadAll = { downloadAllTracksWithFeedback(songs) },
                        onRename = {
                            if (entity != null) {
                                playlistToRename = PlaylistWithCount(entity, songs.size)
                            }
                        },
                        onChangeCover = {
                            editingCoverPlaylistId = localPlaylistId
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveCustomCover = {
                            libraryViewModel.updatePlaylistCover(localPlaylistId, null)
                            scope.launch { snackbarHostState.showSnackbar("Restored default cover") }
                        },
                        onDeletePlaylist = {
                            val deletedName = entity?.name ?: "Playlist"
                            libraryViewModel.deletePlaylist(localPlaylistId, context)
                            selectedPlaylistId = null
                            scope.launch { snackbarHostState.showSnackbar("Deleted '$deletedName'") }
                        }
                    )
                }
            }
            activeYtPlaylist != null -> {
                val ytPlaylist = activeYtPlaylist!!
                val favKey = "yt_${ytPlaylist.browseId}"
                var isPlaylistFav by remember(favKey) {
                    mutableStateOf(MeowsicPlaylistFavouritePrefs.isFavourited(context, favKey))
                }
                val (ytAuthor, ytMeta) = remember(ytPlaylist.subtitle) {
                    meowsicParseCollectionMeta(ytPlaylist.subtitle, isAlbum = false)
                }
                val isThisPlaying = isPlaying && currentSong != null &&
                    ytPlaylistSongs.any { it.id == currentSong?.id }
                val heroCover = ytPlaylist.thumbnailUrl.ifBlank { ytPlaylistSongs.firstOrNull()?.thumbnailUrl }

                MeowsicPlaylistDetailScreen(
                    title = ytPlaylist.title,
                    author = ytAuthor.ifBlank { "YouTube Music" },
                    subtitleMeta = ytMeta,
                    description = null,
                    coverUrl = heroCover,
                    tracks = ytPlaylistSongs,
                    isPlaylistFavourited = isPlaylistFav,
                    isThisPlaylistPlaying = isThisPlaying,
                    isLiquidGlassEnabled = liquidGlassEnabled,
                    isLocalPlaylist = false,
                    favouriteSongIds = likedIds,
                    downloadedSongIds = downloadedIds,
                    isLoading = isYtCollectionLoading,
                    currentSongId = currentSong?.id,
                    onBackClick = {
                        showPlaylistMoreSheet = false
                        activeYtPlaylist = null
                    },
                    onTogglePlaylistFavourite = {
                        val nowFav = MeowsicPlaylistFavouritePrefs.toggleFavourite(context, favKey)
                        isPlaylistFav = nowFav
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (nowFav) "Added playlist to Favourites" else "Removed playlist from Favourites"
                            )
                        }
                    },
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(ytPlaylistSongs) },
                    onShuffleClick = {
                        if (ytPlaylistSongs.isNotEmpty()) {
                            searchViewModel.playFromPlaylist(ytPlaylistSongs.shuffled(), 0)
                        }
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(ytPlaylistSongs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(ytPlaylistSongs, index)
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
                    onOpenArtist = openArtistSheet,
                    onStartRadio = { song ->
                        searchViewModel.playSongWithRadio(song)
                        scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
                    }
                )

                if (showPlaylistMoreSheet) {
                    MeowsicPlaylistOptionsSheet(
                        title = ytPlaylist.title,
                        subtitle = ytMeta,
                        coverUrl = heroCover,
                        isLiquidGlassEnabled = liquidGlassEnabled,
                        hasTracks = ytPlaylistSongs.isNotEmpty(),
                        shareBrowseId = ytPlaylist.browseId,
                        onDismiss = { showPlaylistMoreSheet = false },
                        onAddAllToQueue = {
                            searchViewModel.addAllToQueue(ytPlaylistSongs)
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${ytPlaylistSongs.size} tracks to queue")
                            }
                        },
                        onDownloadAll = { downloadAllTracksWithFeedback(ytPlaylistSongs) }
                    )
                }
            }
            showLikedSongs -> {
                val isThisPlaying = isPlaying && currentSong != null &&
                    likedSongs.any { it.id == currentSong?.id }
                val authorLabel = accountState.accountName.takeIf { accountState.isLoggedIn && it.isNotBlank() }
                    ?: "Your Library"

                MeowsicPlaylistDetailScreen(
                    title = "Favourites",
                    author = authorLabel,
                    subtitleMeta = "Playlist • ${likedSongs.size} ${if (likedSongs.size == 1) "track" else "tracks"}",
                    description = "Your favourited tracks across Meowsic",
                    coverUrl = likedSongs.firstOrNull()?.thumbnailUrl,
                    tracks = likedSongs,
                    isPlaylistFavourited = true,
                    isThisPlaylistPlaying = isThisPlaying,
                    isLiquidGlassEnabled = liquidGlassEnabled,
                    isLocalPlaylist = false,
                    favouriteSongIds = likedIds,
                    downloadedSongIds = downloadedIds,
                    currentSongId = currentSong?.id,
                    onBackClick = {
                        showPlaylistMoreSheet = false
                        showLikedSongs = false
                    },
                    onTogglePlaylistFavourite = {
                        scope.launch { snackbarHostState.showSnackbar("Favourites is pinned in your Library") }
                    },
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(likedSongs) },
                    onShuffleClick = {
                        if (likedSongs.isNotEmpty()) searchViewModel.playFromPlaylist(likedSongs.shuffled(), 0)
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(likedSongs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(likedSongs, index)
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
                    onOpenArtist = openArtistSheet,
                    onStartRadio = { song ->
                        searchViewModel.playSongWithRadio(song)
                        scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
                    }
                )

                if (showPlaylistMoreSheet) {
                    MeowsicPlaylistOptionsSheet(
                        title = "Favourites",
                        subtitle = "${likedSongs.size} ${if (likedSongs.size == 1) "track" else "tracks"}",
                        coverUrl = likedSongs.firstOrNull()?.thumbnailUrl,
                        isLiquidGlassEnabled = liquidGlassEnabled,
                        hasTracks = likedSongs.isNotEmpty(),
                        onDismiss = { showPlaylistMoreSheet = false },
                        onAddAllToQueue = {
                            searchViewModel.addAllToQueue(likedSongs)
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${likedSongs.size} tracks to queue")
                            }
                        },
                        onDownloadAll = { downloadAllTracksWithFeedback(likedSongs) }
                    )
                }
            }
            showDownloadedSongs -> {
                val offlineSongs = remember(downloadedSongs) {
                    downloadedSongs.map { item ->
                        val thumb = if (item.localThumbPath.isNotBlank()) {
                            val file = File(item.localThumbPath)
                            if (file.exists() && file.length() > 0L) {
                                Uri.fromFile(file).toString()
                            } else {
                                item.remoteThumbUrl
                            }
                        } else {
                            item.remoteThumbUrl
                        }
                        Song(
                            id = item.id,
                            title = item.title,
                            artist = item.artist,
                            thumbnailUrl = thumb
                        )
                    }
                }
                val totalDownloadedSizeFormatted = remember(downloadedSongs) {
                    MeowsicDownloadManager.formatFileSize(downloadedSongs.sumOf { it.fileSizeBytes })
                }
                val isThisPlaying = isPlaying && currentSong != null &&
                    offlineSongs.any { it.id == currentSong?.id }

                MeowsicPlaylistDetailScreen(
                    title = "Downloads",
                    author = "Offline Library",
                    subtitleMeta = "${downloadedSongs.size} ${if (downloadedSongs.size == 1) "track" else "tracks"} • $totalDownloadedSizeFormatted",
                    description = null,
                    coverUrl = offlineSongs.firstOrNull()?.thumbnailUrl,
                    tracks = offlineSongs,
                    isPlaylistFavourited = false,
                    isThisPlaylistPlaying = isThisPlaying,
                    isLiquidGlassEnabled = liquidGlassEnabled,
                    isLocalPlaylist = false,
                    favouriteSongIds = likedIds,
                    downloadedSongIds = downloadedIds,
                    currentSongId = currentSong?.id,
                    isDownloadsMode = true,
                    onDeleteAllDownloadsClick = {
                        val snapshot = downloadedSongs.toList()
                        snapshot.forEach { searchViewModel.deleteDownload(it.id) }
                        scope.launch {
                            snackbarHostState.showSnackbar("Deleted all downloaded songs")
                        }
                    },
                    onDeleteDownloadedSongClick = { song ->
                        searchViewModel.deleteDownload(song.id)
                        scope.launch {
                            snackbarHostState.showSnackbar("Removed '${song.title}' from Downloads")
                        }
                    },
                    onBackClick = {
                        showPlaylistMoreSheet = false
                        showDownloadedSongs = false
                    },
                    onTogglePlaylistFavourite = {},
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(offlineSongs) },
                    onShuffleClick = {
                        if (offlineSongs.isNotEmpty()) {
                            searchViewModel.playFromPlaylist(offlineSongs.shuffled(), 0)
                        }
                    },
                    onDownloadAllClick = {},
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(offlineSongs, index)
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
                    onOpenArtist = openArtistSheet,
                    onStartRadio = { song ->
                        searchViewModel.playSongWithRadio(song)
                        scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
                    }
                )

                if (showPlaylistMoreSheet) {
                    MeowsicPlaylistOptionsSheet(
                        title = "Downloads",
                        subtitle = "${downloadedSongs.size} ${if (downloadedSongs.size == 1) "track" else "tracks"} • $totalDownloadedSizeFormatted",
                        coverUrl = offlineSongs.firstOrNull()?.thumbnailUrl,
                        isLiquidGlassEnabled = liquidGlassEnabled,
                        hasTracks = offlineSongs.isNotEmpty(),
                        isDownloadsMode = true,
                        onDismiss = { showPlaylistMoreSheet = false },
                        onAddAllToQueue = {
                            searchViewModel.addAllToQueue(offlineSongs)
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${offlineSongs.size} tracks to queue")
                            }
                        }
                    )
                }
            }
            else -> {
                val isDark = LocalMeowsicDarkTheme.current
                val activeDownloadsCount = remember(downloadStates) {
                    downloadStates.values.count { it is DownloadStatus.Downloading }
                }
                val downloadsSubtitle = if (activeDownloadsCount > 0) {
                    "${downloadedSongs.size} offline • $activeDownloadsCount ↓"
                } else {
                    "${downloadedSongs.size} offline"
                }
                val playlistRows = remember(playlists, ytPlaylists) {
                    buildList<LibraryPlaylistEntry> {
                        playlists.forEach { add(LibraryPlaylistEntry.Local(it)) }
                        ytPlaylists.distinctBy { it.browseId }.forEach { add(LibraryPlaylistEntry.Synced(it)) }
                    }
                }
                val combinedGridRows = remember(playlistRows) { playlistRows.chunked(2) }
                val totalPlaylistCount = playlistRows.size

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MeowsicDesignTokens.BackgroundBody)
                ) {
                // LazyColumn recorded cleanly into MainActivity's single root backdrop
                LazyColumn(
                    state = libraryListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MeowsicDesignTokens.BackgroundBody),
                    contentPadding = PaddingValues(top = statusBarTop + 72.dp, bottom = libraryBottomPadding)
                ) {
                    // Side-by-side Bento Quick Tiles
                    item(key = "bento_tiles") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = MeowsicDesignTokens.Space5,
                                    vertical = MeowsicDesignTokens.Space2
                                ),
                            horizontalArrangement = Arrangement.spacedBy(MeowsicDesignTokens.Space3)
                        ) {
                            val isMonochrome = LocalMeowsicMonochromeTheme.current
                            val bentoIconTint = if (isMonochrome) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MeowsicNavTokens.AppleRed
                            }
                            val bentoIconBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            LibraryBentoTile(
                                title = "Favourites",
                                subtitle = "$likedCount tracks",
                                icon = MeowsicIcons.StarFilled,
                                iconBg = bentoIconBg,
                                iconTint = bentoIconTint,
                                onClick = { showLikedSongs = true },
                                modifier = Modifier.weight(1f)
                            )
                            LibraryBentoTile(
                                title = "Downloads",
                                subtitle = downloadsSubtitle,
                                icon = MeowsicIcons.CleanDownload,
                                iconBg = bentoIconBg,
                                iconTint = bentoIconTint,
                                onClick = { showDownloadedSongs = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Section Header + 1-Tap List / Grid Switcher
                    item(key = "playlists_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = MeowsicDesignTokens.Space5,
                                    end = 12.dp,
                                    top = MeowsicDesignTokens.Space5,
                                    bottom = MeowsicDesignTokens.Space2
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your Playlists",
                                color = MeowsicDesignTokens.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(MeowsicDesignTokens.Space2))
                            Text(
                                text = "$totalPlaylistCount",
                                color = MeowsicDesignTokens.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    MeowsicAppearancePrefs.setLibraryPlaylistGridMode(context, !isGridView)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                    tint = MeowsicDesignTokens.TextSecondary
                                )
                            }
                        }
                    }

                    when {
                        playlistRows.isEmpty() && accountState.isLoggedIn && isSyncingYt -> {
                            item(key = "syncing_playlists") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = MeowsicDesignTokens.Space5,
                                            vertical = MeowsicDesignTokens.Space2
                                        ),
                                    shape = RoundedCornerShape(20.dp),
                                    color = Glass.flatFill(isDark)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = MeowsicDesignTokens.Space5,
                                                vertical = MeowsicDesignTokens.Space5
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MeowsicDesignTokens.Space3)
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MeowsicDesignTokens.TextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Syncing your playlists...",
                                            color = MeowsicDesignTokens.TextSecondary,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                        playlistRows.isEmpty() -> {
                            item(key = "empty_playlists") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = MeowsicDesignTokens.Space5,
                                            vertical = MeowsicDesignTokens.Space2
                                        ),
                                    shape = RoundedCornerShape(20.dp),
                                    color = Glass.flatFill(isDark)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(MeowsicDesignTokens.Space6),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(MeowsicDesignTokens.NeutralFill),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                contentDescription = null,
                                                tint = MeowsicDesignTokens.TextPrimary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(MeowsicDesignTokens.Space3))
                                        Text(
                                            text = "No playlists yet",
                                            color = MeowsicDesignTokens.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(MeowsicDesignTokens.Space1))
                                        Text(
                                            text = "Tap '+' above to build your first collection.",
                                            color = MeowsicDesignTokens.TextSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                        !isGridView -> {
                            // Mode A: Borderless Editorial Playlist Rows (local followed seamlessly by synced)
                            items(playlistRows, key = { it.key }, contentType = { "library_playlist_row" }) { entry ->
                                when (entry) {
                                    is LibraryPlaylistEntry.Local -> {
                                        val item = entry.item
                                        val thumbs = playlistThumbnails[item.playlist.id].orEmpty()
                                        MeowsicPlaylistEditorialRow(
                                            item = item,
                                            thumbnails = thumbs,
                                            onClick = {
                                                optionsTargetYtPlaylist = null
                                                selectedPlaylistId = item.playlist.id
                                            },
                                            onRename = { playlistToRename = item },
                                            onChangeCover = {
                                                editingCoverPlaylistId = item.playlist.id
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            onRemoveCover = if (!item.playlist.coverImagePath.isNullOrBlank()) {
                                                {
                                                    libraryViewModel.updatePlaylistCover(item.playlist.id, null)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Restored collage cover")
                                                    }
                                                }
                                            } else null,
                                            onDelete = {
                                                libraryViewModel.deletePlaylist(item.playlist.id, context)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Deleted '${item.playlist.name}'")
                                                }
                                            }
                                        )
                                    }
                                    is LibraryPlaylistEntry.Synced -> {
                                        val ytPlaylist = entry.playlist
                                        val cachedCount = ytTracksCache[ytPlaylist.browseId]?.takeIf { it.isNotEmpty() }?.size
                                        val subtitle = formatSyncedPlaylistSubtitle(ytPlaylist.subtitle, cachedCount)
                                        SyncedPlaylistEditorialRow(
                                            playlist = ytPlaylist,
                                            subtitle = subtitle,
                                            onClick = {
                                                optionsTargetYtPlaylist = null
                                                activeYtPlaylist = ytPlaylist
                                            },
                                            onMoreClick = { optionsTargetYtPlaylist = ytPlaylist }
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            // Mode B: 2-Column Square Cover Grid (unified local + synced)
                            items(
                                items = combinedGridRows,
                                key = { row -> "grid_row_${row.first().key}" },
                                contentType = { "library_playlist_grid_row" }
                            ) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = MeowsicDesignTokens.Space5,
                                            vertical = MeowsicDesignTokens.Space2
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(MeowsicDesignTokens.Space3)
                                ) {
                                    rowItems.forEach { entry ->
                                        when (entry) {
                                            is LibraryPlaylistEntry.Local -> {
                                                val item = entry.item
                                                val thumbs = playlistThumbnails[item.playlist.id].orEmpty()
                                                MeowsicPlaylistGridTile(
                                                    item = item,
                                                    thumbnails = thumbs,
                                                    onClick = {
                                                        optionsTargetYtPlaylist = null
                                                        selectedPlaylistId = item.playlist.id
                                                    },
                                                    onRename = { playlistToRename = item },
                                                    onChangeCover = {
                                                        editingCoverPlaylistId = item.playlist.id
                                                        photoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    },
                                                    onRemoveCover = if (!item.playlist.coverImagePath.isNullOrBlank()) {
                                                        {
                                                            libraryViewModel.updatePlaylistCover(item.playlist.id, null)
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("Restored collage cover")
                                                            }
                                                        }
                                                    } else null,
                                                    onDelete = {
                                                        libraryViewModel.deletePlaylist(item.playlist.id, context)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Deleted '${item.playlist.name}'")
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            is LibraryPlaylistEntry.Synced -> {
                                                val ytPlaylist = entry.playlist
                                                val cachedCount = ytTracksCache[ytPlaylist.browseId]?.takeIf { it.isNotEmpty() }?.size
                                                val subtitle = formatSyncedPlaylistSubtitle(ytPlaylist.subtitle, cachedCount)
                                                SyncedPlaylistGridTile(
                                                    playlist = ytPlaylist,
                                                    subtitle = subtitle,
                                                    onClick = {
                                                        optionsTargetYtPlaylist = null
                                                        activeYtPlaylist = ytPlaylist
                                                    },
                                                    onMoreClick = { optionsTargetYtPlaylist = ytPlaylist },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
                    backdrop = librarySheetBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = libraryIsDark,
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

        val visibleOptionsPlaylist = optionsTargetYtPlaylist?.takeIf {
            selectedPlaylistId == null &&
                activeYtPlaylist == null &&
                !showLikedSongs &&
                !showDownloadedSongs
        }
        val optionsCachedCount = visibleOptionsPlaylist?.let { target ->
            ytTracksCache[target.browseId]?.takeIf { it.isNotEmpty() }?.size
        }
        val optionsSubtitle = visibleOptionsPlaylist?.let { target ->
            formatSyncedPlaylistSubtitle(target.subtitle, optionsCachedCount)
        }.orEmpty()

        SyncedPlaylistOptionsOverlay(
            playlist = visibleOptionsPlaylist,
            subtitle = optionsSubtitle,
            isLoadingTracks = visibleOptionsPlaylist != null &&
                loadingYtOptionsBrowseId == visibleOptionsPlaylist.browseId,
            backdrop = librarySheetBackdrop,
            isLiquidGlassEnabled = liquidGlassEnabled,
            bottomClearance = dockOverlayBottomClearance(miniPlayerVisible),
            onDismiss = { optionsTargetYtPlaylist = null },
            onPlayAll = { target ->
                triggerSyncedPlaylistAction(target) { tracks ->
                    searchViewModel.playFromPlaylist(tracks, 0)
                }
            },
            onShuffle = { target ->
                triggerSyncedPlaylistAction(target) { tracks ->
                    searchViewModel.playFromPlaylist(tracks.shuffled(), 0)
                }
            },
            onAddAllToQueue = { target ->
                triggerSyncedPlaylistAction(target) { tracks ->
                    searchViewModel.addAllToQueue(tracks)
                    scope.launch {
                        snackbarHostState.showSnackbar("Added ${tracks.size} tracks to queue")
                    }
                }
            },
            onDownloadAll = { target ->
                triggerSyncedPlaylistAction(target) { tracks ->
                    downloadAllTracksWithFeedback(tracks)
                }
            },
            onShare = { target ->
                optionsTargetYtPlaylist = null
                val shareText = meowsicBuildPlaylistShareText(target.title, target.browseId)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, target.title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(intent, "Share playlist"))
                }
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = librarySnackbarPadding)
        )
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, coverPath ->
                scope.launch {
                    libraryViewModel.createPlaylist(name, coverPath)
                    snackbarHostState.showSnackbar("Created '$name'")
                }
                showCreateDialog = false
            }
        )
    }

    if (showTogether) {
        MeowsicTogetherScreen(
            onDismiss = { showTogether = false }
        )
    }

    playlistToRename?.let { target ->
        PlaylistNameDialog(
            title = "Rename Playlist",
            initialValue = target.playlist.name,
            onDismiss = { playlistToRename = null },
            onConfirm = { newName ->
                libraryViewModel.renamePlaylist(target.playlist.id, newName)
                playlistToRename = null
            }
        )
    }

    if (pendingCropUri != null && editingCoverPlaylistId != null) {
        MeowsicCoverCropDialog(
            sourceUri = pendingCropUri!!,
            playlistId = editingCoverPlaylistId.toString(),
            onDismiss = {
                pendingCropUri = null
                editingCoverPlaylistId = null
            },
            onCropped = { savedPath ->
                val id = editingCoverPlaylistId
                if (id != null) {
                    libraryViewModel.updatePlaylistCover(id, savedPath)
                    scope.launch {
                        snackbarHostState.showSnackbar("Playlist cover updated")
                    }
                }
                pendingCropUri = null
                editingCoverPlaylistId = null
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

    artistSheetName?.let { artistName ->
        MeowsicArtistTracksSheet(
            artistName = artistName,
            songs = artistSheetSongs,
            isLoading = isArtistSheetLoading,
            currentSongId = currentSong?.id,
            isPlaying = isPlaying,
            likedIds = likedIds,
            onToggleLike = { song -> libraryViewModel.toggleLike(song) },
            onPlayAll = { songs ->
                searchViewModel.playFromPlaylist(songs, 0)
                artistSheetName = null
            },
            onShuffle = { songs ->
                searchViewModel.playFromPlaylist(songs.shuffled(), 0)
                artistSheetName = null
            },
            onSongClick = { songs, index ->
                searchViewModel.playFromPlaylist(songs, index)
                artistSheetName = null
            },
            onMoreClick = { song -> artistTrackActionSong = song },
            onDismiss = { artistSheetName = null }
        )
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
                artistSheetName = null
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
            onArtistsClick = { openArtistSheet(song) },
            onStartRadioClick = {
                searchViewModel.playSongWithRadio(song)
                scope.launch { snackbarHostState.showSnackbar("Starting radio from '${song.title}'") }
            }
        )
    }
}

private sealed interface LibraryPlaylistEntry {
    val key: String

    data class Local(val item: PlaylistWithCount) : LibraryPlaylistEntry {
        override val key: String get() = "local_${item.playlist.id}"
    }

    data class Synced(val playlist: SyncedYouTubePlaylist) : LibraryPlaylistEntry {
        override val key: String get() = "yt_${playlist.browseId}"
    }
}

private val SYNCED_TRACK_COUNT_REGEX = Regex("(\\d+)\\s+(?:tracks?|songs?)", RegexOption.IGNORE_CASE)

private fun formatSyncedPlaylistSubtitle(
    rawSubtitle: String,
    cachedTrackCount: Int? = null
): String {
    if (cachedTrackCount != null) {
        return "$cachedTrackCount ${if (cachedTrackCount == 1) "track" else "tracks"}"
    }
    val match = SYNCED_TRACK_COUNT_REGEX.find(rawSubtitle)
    val count = match?.groupValues?.getOrNull(1)?.toIntOrNull()
    if (count != null) {
        return "$count ${if (count == 1) "track" else "tracks"}"
    }
    val cleanedParts = rawSubtitle.split("•")
        .map { it.trim() }
        .filter {
            it.isNotBlank() &&
                !it.equals("Playlist", ignoreCase = true) &&
                !it.equals("YouTube Music", ignoreCase = true)
        }
    return if (cleanedParts.isNotEmpty()) {
        cleanedParts.joinToString(" • ")
    } else {
        "Playlist"
    }
}

@Composable
private fun SyncedPlaylistEditorialRow(
    playlist: SyncedYouTubePlaylist,
    subtitle: String,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val coverUrl = remember(playlist.thumbnailUrl) {
        SearchViewModel.upgradeToHighResArtwork(playlist.thumbnailUrl).ifBlank { null }
    }
    LibraryPlaylistRowContent(
        title = playlist.title,
        subtitle = subtitle,
        coverPath = coverUrl,
        thumbnails = emptyList(),
        onClick = onClick,
        trailingAction = {
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Playlist Options",
                    tint = MeowsicDesignTokens.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    )
}

@Composable
private fun SyncedPlaylistGridTile(
    playlist: SyncedYouTubePlaylist,
    subtitle: String,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverUrl = remember(playlist.thumbnailUrl) {
        SearchViewModel.upgradeToHighResArtwork(playlist.thumbnailUrl).ifBlank { null }
    }
    LibraryPlaylistGridTileContent(
        title = playlist.title,
        subtitle = subtitle,
        coverPath = coverUrl,
        thumbnails = emptyList(),
        onClick = onClick,
        modifier = modifier,
        topEndOverlay = {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(MeowsicDesignTokens.Space2)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MeowsicDesignTokens.BackgroundBody.copy(alpha = 0.72f))
            ) {
                IconButton(onClick = onMoreClick, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Playlist Options",
                        tint = MeowsicDesignTokens.TextPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    )
}

@Composable
private fun SyncedPlaylistOptionsOverlay(
    playlist: SyncedYouTubePlaylist?,
    subtitle: String,
    isLoadingTracks: Boolean,
    backdrop: Backdrop,
    isLiquidGlassEnabled: Boolean,
    bottomClearance: Dp,
    onDismiss: () -> Unit,
    onPlayAll: (SyncedYouTubePlaylist) -> Unit,
    onShuffle: (SyncedYouTubePlaylist) -> Unit,
    onAddAllToQueue: (SyncedYouTubePlaylist) -> Unit,
    onDownloadAll: (SyncedYouTubePlaylist) -> Unit,
    onShare: (SyncedYouTubePlaylist) -> Unit
) {
    val visible = playlist != null
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    var cachedPlaylist by remember { mutableStateOf<SyncedYouTubePlaylist?>(null) }
    var cachedSubtitle by remember { mutableStateOf("") }
    if (playlist != null) {
        cachedPlaylist = playlist
        cachedSubtitle = subtitle
    }

    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp

    Box(modifier = Modifier.fillMaxSize()) {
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
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val active = cachedPlaylist ?: return@AnimatedVisibility
            val activeSubtitle = cachedSubtitle
            val resolvedCover = remember(active.thumbnailUrl) {
                SearchViewModel.upgradeToHighResArtwork(active.thumbnailUrl).ifBlank { null }
            }
            val glassShape = RoundedCornerShape(32.dp)
            val flatShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            val isDark = LocalMeowsicDarkTheme.current
            val colorScheme = MaterialTheme.colorScheme
            val extraDockPadding = (bottomClearance - 10.dp).coerceAtLeast(0.dp)
            val outerModifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .padding(bottom = extraDockPadding)
                .liquidGlassSheet(
                    backdrop = backdrop,
                    enabled = isLiquidGlassEnabled,
                    isDark = isDark,
                    cornerRadius = 28.dp
                )
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .navigationBarsPadding()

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
                        .background(colorScheme.onSurface.copy(alpha = 0.28f))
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
                            .background(colorScheme.surfaceVariant),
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
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = active.title,
                            color = colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeSubtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeSubtitle,
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isLoadingTracks) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    CircularProgressIndicator(
                                        strokeWidth = 1.6.dp,
                                        color = colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.6.dp,
                    color = MeowsicDesignTokens.Divider
                )
                Spacer(modifier = Modifier.height(6.dp))

                SyncedPlaylistOptionRow(
                    icon = Icons.Rounded.PlayArrow,
                    label = "Play",
                    enabled = visible,
                    onClick = { if (visible) onPlayAll(active) }
                )
                SyncedPlaylistOptionRow(
                    icon = Icons.Rounded.Shuffle,
                    label = "Shuffle",
                    enabled = visible,
                    onClick = { if (visible) onShuffle(active) }
                )
                SyncedPlaylistOptionRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Add all to queue",
                    enabled = visible,
                    onClick = { if (visible) onAddAllToQueue(active) }
                )
                SyncedPlaylistOptionRow(
                    icon = Icons.Outlined.DownloadForOffline,
                    label = "Download all",
                    enabled = visible,
                    onClick = { if (visible) onDownloadAll(active) }
                )
                if (active.browseId.isNotBlank()) {
                    SyncedPlaylistOptionRow(
                        icon = Icons.Rounded.Share,
                        label = "Share playlist",
                        enabled = visible,
                        onClick = { if (visible) onShare(active) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedPlaylistOptionRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.36f
    val rowContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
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
            tint = rowContentColor,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(22.dp))
        Text(
            text = label,
            color = rowContentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Modifier.meowsicPressScale(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
private fun LibraryBentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current

    val containerModifier = modifier
        .height(108.dp)
        .meowsicPressScale(interactionSource)
        .clip(shape)
        .background(Glass.flatFill(isDark), shape)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )

    Column(
        modifier = containerModifier.padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: compact tonal icon badge on left + subtle arrow on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }

        // Bottom block: Full unobstructed title ("Favourites" / "Downloads") + muted track count
        Column {
            Text(
                text = title,
                color = colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlaylistCoverArtwork(
    coverPath: String?,
    title: String,
    thumbnails: List<String>,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalMeowsicDarkTheme.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(Glass.flatFill(isDark), shape),
        contentAlignment = Alignment.Center
    ) {
        if (!coverPath.isNullOrBlank()) {
            AsyncImage(
                model = coverPath,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            PlaylistArtCollage(
                urls = thumbnails,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(MeowsicDesignTokens.Space1)
            )
        }
    }
}

@Composable
private fun PlaylistOptionsMenu(
    hasCustomCover: Boolean,
    onRename: () -> Unit,
    onChangeCover: () -> Unit,
    onRemoveCover: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    iconTint: Color = MeowsicDesignTokens.TextSecondary,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { menuExpanded = true }, modifier = buttonModifier) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Playlist Options",
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Change Cover") },
                leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onChangeCover()
                }
            )
            if (hasCustomCover && onRemoveCover != null) {
                DropdownMenuItem(
                    text = { Text("Remove Custom Cover") },
                    leadingIcon = { Icon(Icons.Rounded.HideImage, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRemoveCover()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Delete") },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun LibraryPlaylistRowContent(
    title: String,
    subtitle: String,
    coverPath: String?,
    thumbnails: List<String>,
    onClick: () -> Unit,
    trailingAction: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDark = LocalMeowsicDarkTheme.current

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = Glass.flatFill(isDark),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = MeowsicDesignTokens.Space4,
                vertical = MeowsicDesignTokens.Space1
            )
            .meowsicPressScale(interactionSource)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MeowsicDesignTokens.Space2,
                    vertical = MeowsicDesignTokens.Space2
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistCoverArtwork(
                coverPath = coverPath,
                title = title,
                thumbnails = thumbnails,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.size(56.dp)
            )

            Spacer(modifier = Modifier.width(MeowsicDesignTokens.Space3))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MeowsicDesignTokens.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MeowsicDesignTokens.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            trailingAction()
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MeowsicDesignTokens.TextSecondary.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LibraryPlaylistGridTileContent(
    title: String,
    subtitle: String,
    coverPath: String?,
    thumbnails: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topEndOverlay: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDark = LocalMeowsicDarkTheme.current

    Column(
        modifier = modifier.meowsicPressScale(interactionSource)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Surface(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = RoundedCornerShape(20.dp),
                color = Glass.flatFill(isDark),
                modifier = Modifier.fillMaxSize()
            ) {
                PlaylistCoverArtwork(
                    coverPath = coverPath,
                    title = title,
                    thumbnails = thumbnails,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxSize()
                )
            }

            topEndOverlay()
        }

        Spacer(modifier = Modifier.height(MeowsicDesignTokens.Space2))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = MeowsicDesignTokens.Space1)
        ) {
            Text(
                text = title,
                color = MeowsicDesignTokens.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = MeowsicDesignTokens.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MeowsicPlaylistEditorialRow(
    item: PlaylistWithCount,
    thumbnails: List<String>,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onChangeCover: () -> Unit,
    onRemoveCover: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    LibraryPlaylistRowContent(
        title = item.playlist.name,
        subtitle = "${item.songCount} ${if (item.songCount == 1) "track" else "tracks"}",
        coverPath = item.playlist.coverImagePath,
        thumbnails = thumbnails,
        onClick = onClick,
        trailingAction = {
            PlaylistOptionsMenu(
                hasCustomCover = !item.playlist.coverImagePath.isNullOrBlank(),
                onRename = onRename,
                onChangeCover = onChangeCover,
                onRemoveCover = onRemoveCover,
                onDelete = onDelete
            )
        }
    )
}

@Composable
private fun MeowsicPlaylistGridTile(
    item: PlaylistWithCount,
    thumbnails: List<String>,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onChangeCover: () -> Unit,
    onRemoveCover: (() -> Unit)? = null,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    LibraryPlaylistGridTileContent(
        title = item.playlist.name,
        subtitle = "${item.songCount} ${if (item.songCount == 1) "track" else "tracks"}",
        coverPath = item.playlist.coverImagePath,
        thumbnails = thumbnails,
        onClick = onClick,
        modifier = modifier,
        topEndOverlay = {
            PlaylistOptionsMenu(
                hasCustomCover = !item.playlist.coverImagePath.isNullOrBlank(),
                onRename = onRename,
                onChangeCover = onChangeCover,
                onRemoveCover = onRemoveCover,
                onDelete = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(MeowsicDesignTokens.Space2)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MeowsicDesignTokens.BackgroundBody.copy(alpha = 0.72f)),
                buttonModifier = Modifier.fillMaxSize(),
                iconTint = MeowsicDesignTokens.TextPrimary,
                iconSize = 17.dp
            )
        }
    )
}

/**
 * Meowsic PlaylistArtCollage: presentation/components/PlaylistArtCollage.kt
 */
@Composable
fun PlaylistArtCollage(
    urls: List<String>,
    modifier: Modifier = Modifier
) {
    val distinctUrls = remember(urls) { urls.filter { it.isNotBlank() }.distinct().take(4) }

    if (distinctUrls.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val spacing = 3.dp
        when (distinctUrls.size) {
            1 -> {
                AsyncImage(
                    model = distinctUrls[0],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            2 -> {
                val circleSize = min(maxWidth.value, (maxHeight.value - spacing.value) / 2f).dp
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    distinctUrls.forEach { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(circleSize)
                                .clip(CircleShape)
                        )
                    }
                }
            }
            3 -> {
                Layout(
                    content = {
                        distinctUrls.forEach { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.clip(CircleShape)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) { measurables, constraints ->
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val s = spacing.toPx()
                    val sqrt3 = sqrt(3f)

                    val dFromW = (w - s) / 2f
                    val dFromH = (2f * h - sqrt3 * s) / (2f + sqrt3)
                    val d = min(dFromW, dFromH).coerceAtLeast(0f)
                    val r = d / 2f
                    val side = d + s

                    val bboxW = 2f * r + side
                    val bboxH = 2f * r + (sqrt3 / 2f) * side
                    val leftOffset = (w - bboxW) / 2f
                    val topOffset = (h - bboxH) / 2f

                    val diameterInt = d.roundToInt()
                    val childConstraints = Constraints.fixed(diameterInt, diameterInt)
                    val placeables = measurables.map { it.measure(childConstraints) }

                    val c0x = leftOffset + r + side / 2f
                    val c0y = topOffset + r
                    val c1x = leftOffset + r
                    val c1y = topOffset + r + (sqrt3 / 2f) * side
                    val c2x = leftOffset + r + side
                    val c2y = c1y

                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.getOrNull(0)?.place((c0x - r).roundToInt(), (c0y - r).roundToInt())
                        placeables.getOrNull(1)?.place((c1x - r).roundToInt(), (c1y - r).roundToInt())
                        placeables.getOrNull(2)?.place((c2x - r).roundToInt(), (c2y - r).roundToInt())
                    }
                }
            }
            else -> {
                val cellSize = ((min(maxWidth.value, maxHeight.value) - spacing.value) / 2f).dp
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        AsyncImage(
                            model = distinctUrls[0],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(cellSize)
                                .clip(CircleShape)
                        )
                        AsyncImage(
                            model = distinctUrls[1],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(cellSize)
                                .clip(CircleShape)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        AsyncImage(
                            model = distinctUrls[2],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(cellSize)
                                .clip(CircleShape)
                        )
                        AsyncImage(
                            model = distinctUrls[3],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(cellSize)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }
    }
}
