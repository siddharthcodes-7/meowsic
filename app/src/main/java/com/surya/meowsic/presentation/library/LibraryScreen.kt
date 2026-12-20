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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.home.MeowsicHomeFeedClient
import com.surya.meowsic.data.local.model.PlaylistWithCount
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.together.MeowsicTogetherEngine
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicAddToPlaylistOverlay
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
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.together.MeowsicTogetherScreen
import com.surya.meowsic.service.PlaybackCallbacks
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.MeowsicDesignTokens
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.dockOverlayBottomClearance
import com.surya.meowsic.ui.theme.liquidGlassSheet
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    searchViewModel: SearchViewModel = viewModel(),
    listState: LazyListState = rememberLazyListState(),
    initialCollection: String? = null,
) {
    val libraryViewModel: LibraryViewModel = viewModel()
    val allLikes by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()
    val playlistIdsBySong by libraryViewModel.playlistIdsBySong.collectAsState()
    val togetherState by MeowsicTogetherEngine.state.collectAsState()
    val downloadedSongs by MeowsicDownloadManager.downloadedSongs.collectAsState()
    val accountState by YouTubeAccountManager.accountState.collectAsState()
    val ytPlaylists by YouTubeAccountManager.syncedPlaylists.collectAsState()
    val isSyncingYt by YouTubeAccountManager.isSyncingPlaylists.collectAsState()
    val currentSong by searchViewModel.currentSong.collectAsState()
    val isPlaying by searchViewModel.isPlaying.collectAsState()
    val playback by PlaybackCallbacks.snapshots.collectAsState()
    val playingKey = playback.playingCollection(currentSong?.id, isPlaying)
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

    var showLikedSongs by rememberSaveable { mutableStateOf(initialCollection == "favourites") }
    val libraryListState = listState
    var showDownloadedSongs by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistId by rememberSaveable {
        mutableStateOf(initialCollection?.substringAfter("local:", "")?.toLongOrNull())
    }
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

    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    var remoteEntry by remember { mutableStateOf<CollectionRecord?>(null) }
    val rootState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val offlineTracks = remember(downloadedSongs) { downloadedSongs.map { it.asSong() }.associateBy { it.id } }
    val sourceKey = when {
        showLikedSongs -> "favourites"
        selectedPlaylistId != null -> "local:$selectedPlaylistId"
        activeYtPlaylist != null -> remoteEntry?.key ?: accountState.scopeKey + activeYtPlaylist!!.browseId
        else -> null
    }
    var confirmDelete by remember { mutableStateOf<Long?>(null) }

    val likedIds = remember(allLikes) { allLikes.map { it.id }.toSet() }
    val likedSongs = remember(allLikes, offlineOnly, offlineTracks) {
        if (offlineOnly) allLikes.mapNotNull { offlineTracks[it.id] } else allLikes
    }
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
    LaunchedEffect(ytPlaylists, accountState.scopeKey) {
        if (accountState.isLoggedIn) ytPlaylists.forEach {
            libraryViewModel.rememberCollection(CollectionRecord(accountState.scopeKey + it.browseId,
                it.title, it.thumbnailUrl, it.creatorName), saved = true)
        }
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
        val entry = remoteEntry
        if (offlineOnly && entry != null) {
            ytPlaylistSongs = entry.ids.mapNotNull(offlineTracks::get)
            isYtCollectionLoading = false
            return@LaunchedEffect
        }
        val cached = ytTracksCache[selected.browseId]
        if (!cached.isNullOrEmpty()) {
            ytPlaylistSongs = cached
            isYtCollectionLoading = false
        } else {
            isYtCollectionLoading = true
            ytPlaylistSongs = emptyList()
        }
        val fetched = resolveYtPlaylistTracks(selected, forceRefresh = false).ifEmpty {
            if (entry?.kind == "artist") meowsicFetchArtistTopSongs(entry.title) else emptyList()
        }
        if (entry != null && fetched.isNotEmpty()) libraryViewModel.rememberCollection(entry, fetched)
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
        val isActiveInPlaylist = playback.source == sourceKey && activeSong != null &&
            activeSong.id in trackIds &&
            queueIds == trackIds
        if (isActiveInPlaylist) {
            searchViewModel.togglePlayPause()
        } else if (tracks.isNotEmpty()) {
            searchViewModel.playFromPlaylist(tracks, 0, sourceKey)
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
                val localSongs by detailViewModel.songs.collectAsState()
                val songs = remember(localSongs, offlineOnly, offlineTracks) {
                    if (offlineOnly) localSongs.mapNotNull { offlineTracks[it.id] } else localSongs
                }
                val favKey = "local_$localPlaylistId"
                var isPlaylistFav by remember(favKey) {
                    mutableStateOf(MeowsicPlaylistFavouritePrefs.isFavourited(context, favKey))
                }
                val isThisPlaying = playingKey != null && playingKey == sourceKey && songs.any { it.id == currentSong?.id }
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
                        if (songs.isNotEmpty()) searchViewModel.playFromPlaylist(songs.shuffled(), 0, sourceKey)
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(songs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(songs, index, sourceKey)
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
                            confirmDelete = localPlaylistId
                        }
                    )
                }
            }
            activeYtPlaylist != null -> {
                val ytPlaylist = activeYtPlaylist!!
                val savedRemote = remoteEntry?.kind in setOf("artist", "album", "playlist")
                val favKey = if (savedRemote) "home_${ytPlaylist.browseId}" else "yt_${ytPlaylist.browseId}"
                var isPlaylistFav by remember(favKey) {
                    mutableStateOf(savedRemote || MeowsicPlaylistFavouritePrefs.isFavourited(context, favKey))
                }
                val (ytAuthor, ytMeta) = remember(ytPlaylist.subtitle) {
                    meowsicParseCollectionMeta(ytPlaylist.subtitle, isAlbum = false)
                }
                val isThisPlaying = playingKey != null && playingKey == sourceKey && ytPlaylistSongs.any { it.id == currentSong?.id }
                val heroCover = ytPlaylist.thumbnailUrl.ifBlank { ytPlaylistSongs.firstOrNull()?.thumbnailUrl }

                MeowsicPlaylistDetailScreen(
                    title = ytPlaylist.title,
                    author = ytAuthor.ifBlank { remoteEntry?.creator.orEmpty() },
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
                        val nowFav = if (remoteEntry?.kind == "artist") !isPlaylistFav
                            else MeowsicPlaylistFavouritePrefs.toggleFavourite(context, favKey)
                        isPlaylistFav = nowFav
                        if (savedRemote) remoteEntry?.let { libraryViewModel.rememberCollection(it, ytPlaylistSongs, nowFav) }
                    },
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(ytPlaylistSongs) },
                    onShuffleClick = {
                        if (ytPlaylistSongs.isNotEmpty()) {
                            searchViewModel.playFromPlaylist(ytPlaylistSongs.shuffled(), 0, sourceKey)
                        }
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(ytPlaylistSongs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(ytPlaylistSongs, index, sourceKey)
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
                val isThisPlaying = playingKey != null && playingKey == sourceKey && likedSongs.any { it.id == currentSong?.id }
                val authorLabel = accountState.accountName.takeIf { accountState.isLoggedIn && it.isNotBlank() }
                    ?: "Your Library"

                MeowsicPlaylistDetailScreen(
                    title = "Favourite Songs",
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
                        scope.launch { snackbarHostState.showSnackbar("Favourite Songs is pinned in your Library") }
                    },
                    onPlaylistMoreClick = { showPlaylistMoreSheet = true },
                    onPlayAllClick = { playOrTogglePlaylist(likedSongs) },
                    onShuffleClick = {
                        if (likedSongs.isNotEmpty()) searchViewModel.playFromPlaylist(likedSongs.shuffled(), 0, sourceKey)
                    },
                    onDownloadAllClick = { downloadAllTracksWithFeedback(likedSongs) },
                    onTrackClick = { _, index ->
                        searchViewModel.playFromPlaylist(likedSongs, index, sourceKey)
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
                        title = "Favourite Songs",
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
            showDownloadedSongs -> ManageDownloadsScreen(
                searchViewModel, downloadedSongs, libraryBottomPadding, onBack = { showDownloadedSongs = false }
            )
            else -> rootState.SaveableStateProvider("library") {
                LibraryRoot(
                    libraryViewModel, accountState, isGridView, libraryListState, libraryBottomPadding,
                    togetherState.inRoom, isSyncingYt, playingKey, onDownloads = { showDownloadedSongs = true },
                    onCreate = { showCreateDialog = true }, onTogether = { showTogether = true }
                ) { item, action, offline ->
                    val local = item.local
                    val row = item.record
                    val remote = item.synced ?: SyncedYouTubePlaylist(row.id, row.title, row.creator, row.artwork)
                    when (action) {
                        LibraryAction.Open -> {
                            offlineOnly = offline
                            when {
                                item.favourite -> showLikedSongs = true
                                local != null -> selectedPlaylistId = local.playlist.id
                                else -> {
                                    remoteEntry = row
                                    ytPlaylistSongs = emptyList()
                                    activeYtPlaylist = remote
                                }
                            }
                        }
                        LibraryAction.Rename -> playlistToRename = local
                        LibraryAction.Cover -> {
                            editingCoverPlaylistId = local?.playlist?.id
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        LibraryAction.Reset -> local?.let { libraryViewModel.updatePlaylistCover(it.playlist.id, null) }
                        LibraryAction.Delete -> local?.let { libraryViewModel.deletePlaylist(it.playlist.id, context) }
                        LibraryAction.Remove -> {
                            val key = "home_${row.id}"
                            if (!item.artist && MeowsicPlaylistFavouritePrefs.isFavourited(context, key)) {
                                MeowsicPlaylistFavouritePrefs.toggleFavourite(context, key)
                            }
                            libraryViewModel.rememberCollection(row, saved = false)
                        }
                        LibraryAction.More -> optionsTargetYtPlaylist = item.synced
                        LibraryAction.Next, LibraryAction.Download -> scope.launch {
                            val onlyLocal = offline && action == LibraryAction.Next
                            val songs = when {
                                item.favourite -> allLikes
                                local != null -> libraryViewModel.localTracks(local.playlist.id)
                                onlyLocal -> row.ids.mapNotNull(offlineTracks::get)
                                else -> resolveYtPlaylistTracks(remote).ifEmpty {
                                    if (item.artist) meowsicFetchArtistTopSongs(row.title) else emptyList()
                                }.also { libraryViewModel.rememberCollection(row, it) }
                            }
                            val playable = if (onlyLocal) songs.mapNotNull { offlineTracks[it.id] } else songs
                            if (playable.isEmpty()) snackbarHostState.showSnackbar("No playable tracks")
                            else if (action == LibraryAction.Download) downloadAllTracksWithFeedback(playable)
                            else searchViewModel.enqueueCollectionNext(playable, row.key)
                        }
                    }
                }
            }
        }
        }

        confirmDelete?.let { id ->
            androidx.compose.material3.AlertDialog(onDismissRequest = { confirmDelete = null },
                title = { Text("Delete playlist?") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = {
                    libraryViewModel.deletePlaylist(id, context)
                    confirmDelete = null
                    showPlaylistMoreSheet = false
                    selectedPlaylistId = null
                }) { Text("Delete") } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } })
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
                    searchViewModel.playFromPlaylist(tracks, 0, accountState.scopeKey + target.browseId)
                }
            },
            onShuffle = { target ->
                triggerSyncedPlaylistAction(target) { tracks ->
                    searchViewModel.playFromPlaylist(tracks.shuffled(), 0, accountState.scopeKey + target.browseId)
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
fun PlaylistArtCollage(
    urls: List<String>,
    modifier: Modifier = Modifier
) {
    if (urls.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = Secondary)
        }
        return
    }

    // Split the available pixels between cells. Only the outer cover is clipped.
    Column(modifier) {
        urls.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                pair.forEach { url ->
                    AsyncImage(url, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}
