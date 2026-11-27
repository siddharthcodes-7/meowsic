package com.surya.meowsic.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.ArtistChartItem
import com.surya.meowsic.data.stream.HomeShelf
import com.surya.meowsic.data.stream.HomeShelfCard
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.auth.YouTubeLoginDialog
import com.surya.meowsic.presentation.library.AddToPlaylistSheet
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.search.EnhancedSongListItem
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.search.SongThumbnailImage
import com.surya.meowsic.ui.components.ExpressivePullToRefreshIndicator
import com.surya.meowsic.ui.glass.LocalAmbientPalette
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.MeowsicBackdropState
import com.surya.meowsic.ui.glass.meowsicBackdropSource
import com.surya.meowsic.ui.glass.meowsicLiquidGlass
import com.surya.meowsic.ui.glass.rememberMeowsicBackdropState
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    searchViewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    homeViewModel: HomeViewModel = viewModel(),
    onNavigateToSearch: () -> Unit = {},
    onNavigateToLibrary: () -> Unit = {}
) {
    val isLoading by homeViewModel.isLoading.collectAsState()
    val isRefreshing by homeViewModel.isRefreshing.collectAsState()
    val pullRefreshState = rememberPullToRefreshState()
    val isChartLoading by homeViewModel.isChartLoading.collectAsState()
    val selectedMood by homeViewModel.selectedMood.collectAsState()
    val selectedCountry by homeViewModel.selectedCountry.collectAsState()

    val quickPicks by homeViewModel.quickPicks.collectAsState()
    val songMixes by homeViewModel.songMixes.collectAsState()
    val romanceMixes by homeViewModel.romanceMixes.collectAsState()
    val trendingNow by homeViewModel.trendingNow.collectAsState()
    val chartSongs by homeViewModel.chartSongs.collectAsState()
    val topArtists by homeViewModel.topArtists.collectAsState()
    val languageCharts by homeViewModel.languageCharts.collectAsState()
    val dynamicShelves by homeViewModel.dynamicShelves.collectAsState()

    val activeCategoryTitle by homeViewModel.activeCategoryTitle.collectAsState()
    val activeCategorySongs by homeViewModel.activeCategorySongs.collectAsState()
    val isCategoryLoading by homeViewModel.isCategoryLoading.collectAsState()

    val currentSong by searchViewModel.currentSong.collectAsState()
    val isPlaying by searchViewModel.isPlaying.collectAsState()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()

    var moodChipsExpanded by rememberSaveable { mutableStateOf(false) }
    var songForPlaylistSheet by remember { mutableStateOf<Song?>(null) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        YouTubeAccountManager.init(context)
    }
    val accountState by YouTubeAccountManager.accountState.collectAsState()
    var showAccountDialog by rememberSaveable { mutableStateOf(false) }

    if (showSettingsScreen) {
        MeowsicSettingScreen(
            searchViewModel = searchViewModel,
            onBack = { showSettingsScreen = false }
        )
        return
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val palette = LocalAmbientPalette.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val homeBackdrop = rememberMeowsicBackdropState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp

    LaunchedEffect(likedSongs.size) {
        if (quickPicks.isEmpty() && !isLoading) {
            homeViewModel.refreshHomeFeed(forceShowLoader = true, likedSongs = likedSongs)
        }
    }

    val topGlowColor by animateColorAsState(
        targetValue = palette.primaryContainer.copy(alpha = 0.55f),
        animationSpec = tween(550),
        label = "homeTopGlow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E11))
    ) {
        // Sibling 1: Ambient Top Scrim + Scrolling Feed (captured into homeBackdrop when Liquid Glass is ON)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (liquidGlassEnabled) {
                        Modifier
                            .background(Color(0xFF0B0E11))
                            .meowsicBackdropSource(homeBackdrop)
                    } else Modifier
                )
        ) {
            // Ambient Top Scrim Glow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                topGlowColor,
                                Color(0xFF0B0E11).copy(alpha = 0.4f),
                                Color.Transparent
                            )
                        )
                    )
            )

            PullToRefreshBox(
                state = pullRefreshState,
                isRefreshing = isRefreshing,
                onRefresh = {
                    homeViewModel.refreshHomeFeed(forceShowLoader = true, likedSongs = likedSongs)
                },
                indicator = {
                    ExpressivePullToRefreshIndicator(
                        state = pullRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = statusBarTop + if (liquidGlassEnabled) 72.dp else 48.dp)
                    )
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = statusBarTop + if (liquidGlassEnabled) 72.dp else 8.dp,
                        bottom = 188.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // 1. MEOWSIC HEADER ROW (inline in LazyColumn when Liquid Glass is OFF; floating sibling when ON)
                    if (!liquidGlassEnabled) {
                        item {
                            MeowsicTopFilterBar(
                                selectedMood = selectedMood,
                                moodExpanded = moodChipsExpanded,
                                moodOptions = homeViewModel.topBarMoods,
                                accountAvatarUrl = accountState.avatarUrl.takeIf { accountState.isLoggedIn },
                                onProfileClick = { showAccountDialog = true },
                                onSelectAll = {
                                    moodChipsExpanded = false
                                    homeViewModel.selectMoodFilter(null)
                                },
                                onToggleMoodExpand = { moodChipsExpanded = !moodChipsExpanded },
                                onSelectMood = { mood ->
                                    moodChipsExpanded = false
                                    homeViewModel.selectMoodFilter(mood)
                                },
                                onSettingsClick = { showSettingsScreen = true },
                                onSearchClick = onNavigateToSearch
                            )
                        }
                    }

                if (isLoading && quickPicks.isEmpty() && songMixes.isEmpty() && dynamicShelves.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color(0xFF8CD3FF))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Curating your personalized feed...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                } else {
                    if (dynamicShelves.isNotEmpty()) {
                        items(dynamicShelves, key = { "dyn_shelf_${it.title}_${it.items.firstOrNull()?.id}" }) { shelf ->
                            if (shelf.isQuickPicksStyle) {
                                val shelfSongs = remember(shelf.items) {
                                    shelf.items.filter { !it.isPlaylist && it.videoId.isNotBlank() }.map { card ->
                                        Song(
                                            id = card.videoId,
                                            title = card.title,
                                            artist = card.subtitle,
                                            duration = card.duration,
                                            thumbnailUrl = card.thumbnailUrl
                                        )
                                    }
                                }
                                if (shelfSongs.isNotEmpty()) {
                                    MeowsicQuickPicksSection(
                                        songs = shelfSongs,
                                        currentSongId = currentSong?.id,
                                        screenWidthDp = screenWidthDp,
                                        onPlayAll = {
                                            searchViewModel.playSong(shelfSongs.first(), shelfSongs)
                                        },
                                        onSongClick = { song ->
                                            searchViewModel.playSongWithRadio(song)
                                        },
                                        onMoreClick = { song ->
                                            songForPlaylistSheet = song
                                        }
                                    )
                                }
                            } else {
                                MeowsicDynamicShelfSection(
                                    shelf = shelf,
                                    onPlayAll = {
                                        val firstPlaylist = shelf.items.firstOrNull { it.isPlaylist }
                                        if (firstPlaylist != null) {
                                            homeViewModel.openDynamicPlaylist(firstPlaylist)
                                        } else {
                                            val songs = shelf.items.filter { it.videoId.isNotBlank() }.map { c ->
                                                Song(c.videoId, c.title, c.subtitle, c.duration, c.thumbnailUrl)
                                            }
                                            if (songs.isNotEmpty()) searchViewModel.playSong(songs.first(), songs)
                                        }
                                    },
                                    onCardClick = { card ->
                                        if (card.isPlaylist) {
                                            homeViewModel.openDynamicPlaylist(card)
                                        } else {
                                            val clicked = Song(card.videoId, card.title, card.subtitle, card.duration, card.thumbnailUrl)
                                            searchViewModel.playSongWithRadio(clicked)
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        // 2. QUICK PICKS (Meowsic 4-Row Horizontal Grid — "LET'S START WITH A RADIO / Quick picks")
                        if (quickPicks.isNotEmpty()) {
                            item {
                                MeowsicQuickPicksSection(
                                    songs = quickPicks,
                                    currentSongId = currentSong?.id,
                                    screenWidthDp = screenWidthDp,
                                    onPlayAll = {
                                        searchViewModel.playSong(quickPicks.first(), quickPicks)
                                    },
                                    onSongClick = { song ->
                                        searchViewModel.playSongWithRadio(song)
                                    },
                                    onMoreClick = { song ->
                                        songForPlaylistSheet = song
                                    }
                                )
                            }
                        }

                        // 3. SONG MIXES ("Song mixes" + "Play all" + 160dp Square Cards)
                        if (songMixes.isNotEmpty()) {
                            item {
                                MeowsicSquareSongSection(
                                    strapline = if (selectedMood != null) "CURATED FOR YOUR MOOD" else null,
                                    title = if (selectedMood != null) "$selectedMood mixes" else "Song mixes",
                                    songs = songMixes,
                                    onPlayAll = {
                                        searchViewModel.playSong(songMixes.first(), songMixes)
                                    },
                                    onSongClick = { song ->
                                        searchViewModel.playSong(song, songMixes)
                                    }
                                )
                            }
                        }

                        // 4. ROMANCE RIGHT NOW ("BACKGROUND SCORE TO YOUR LOVE STORY / Romance Right Now")
                        if (romanceMixes.isNotEmpty()) {
                            item {
                                MeowsicSquareSongSection(
                                    strapline = "BACKGROUND SCORE TO YOUR LOVE STORY",
                                    title = "Romance Right Now",
                                    songs = romanceMixes,
                                    onPlayAll = {
                                        searchViewModel.playSong(romanceMixes.first(), romanceMixes)
                                    },
                                    onSongClick = { song ->
                                        searchViewModel.playSong(song, romanceMixes)
                                    }
                                )
                            }
                        }

                        // 6. TRENDING & FRESH DISCOVERY
                        if (trendingNow.isNotEmpty()) {
                            item {
                                MeowsicSquareSongSection(
                                    strapline = "FRESH PICKS FOR YOU",
                                    title = "Trending & Viral Hits",
                                    songs = trendingNow,
                                    onPlayAll = {
                                        searchViewModel.playSong(trendingNow.first(), trendingNow)
                                    },
                                    onSongClick = { song ->
                                        searchViewModel.playSong(song, trendingNow)
                                    }
                                )
                            }
                        }
                    }

                    // 7. MOODS & MOMENTS + GENRES (3-Row Grid with Colored Left Stripe)
                    item {
                        MeowsicMoodsAndGenresSection(
                            moods = homeViewModel.moodsAndMoments,
                            genres = homeViewModel.genresList,
                            onItemClick = { item ->
                                homeViewModel.openMoodOrGenre(item)
                            }
                        )
                    }

                    // 8. CHART + COUNTRY SELECTOR + VIDEO CHARTS + LANGUAGES + TOP ARTISTS
                    item {
                        MeowsicChartSection(
                            countries = homeViewModel.supportedCountries,
                            selectedCountry = selectedCountry,
                            isChartLoading = isChartLoading,
                            chartSongs = chartSongs,
                            topArtists = topArtists,
                            languageCharts = languageCharts,
                            screenWidthDp = screenWidthDp,
                            onSelectCountry = { country ->
                                homeViewModel.selectChartCountry(country)
                            },
                            onPlayChartSong = { song ->
                                searchViewModel.playSong(song, chartSongs)
                            },
                            onArtistClick = { artist ->
                                val sample = artist.sampleSong
                                if (sample != null) {
                                    searchViewModel.playSong(sample, chartSongs.ifEmpty { listOf(sample) })
                                } else {
                                    homeViewModel.openMoodOrGenre(
                                        MoodOrGenreItem(artist.name, 0xFF8CD3FF, "${artist.name} Top Hit Songs")
                                    )
                                }
                            },
                            onLanguageChartClick = { homeViewModel.openLanguageChart(it) }
                        )
                    }
                }
            }
        }
        }

        // Sibling 2: Floating Top Filter Bar (strictly outside homeBackdrop when Liquid Glass is ON)
        if (liquidGlassEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 8.dp)
            ) {
                MeowsicTopFilterBar(
                    selectedMood = selectedMood,
                    moodExpanded = moodChipsExpanded,
                    moodOptions = homeViewModel.topBarMoods,
                    accountAvatarUrl = accountState.avatarUrl.takeIf { accountState.isLoggedIn },
                    glassBackdrop = homeBackdrop,
                    onProfileClick = { showAccountDialog = true },
                    onSelectAll = {
                        moodChipsExpanded = false
                        homeViewModel.selectMoodFilter(null)
                    },
                    onToggleMoodExpand = { moodChipsExpanded = !moodChipsExpanded },
                    onSelectMood = { mood ->
                        moodChipsExpanded = false
                        homeViewModel.selectMoodFilter(mood)
                    },
                    onSettingsClick = { showSettingsScreen = true },
                    onSearchClick = onNavigateToSearch
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 164.dp)
        )
    }

    // Category / Mood / Genre Drill-Down Bottom Sheet
    if (activeCategoryTitle != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }

        ModalBottomSheet(
            onDismissRequest = { homeViewModel.closeCategorySheet() },
            sheetState = sheetState,
            containerColor = Color(0xFF14181D),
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MOOD & GENRE MIX",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Text(
                            text = activeCategoryTitle ?: "",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    if (activeCategorySongs.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    val shuffled = activeCategorySongs.shuffled()
                                    searchViewModel.playSong(shuffled.first(), shuffled)
                                    homeViewModel.closeCategorySheet()
                                },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Shuffle")
                            }
                            Button(
                                onClick = {
                                    searchViewModel.playSong(activeCategorySongs.first(), activeCategorySongs)
                                    homeViewModel.closeCategorySheet()
                                },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play All")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isCategoryLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF8CD3FF))
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeCategorySongs, key = { "cat_${it.id}" }) { song ->
                            val isCurrent = currentSong?.id == song.id
                            EnhancedSongListItem(
                                song = song,
                                isCurrentSong = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLiked = likedIds.contains(song.id),
                                onToggleLike = { libraryViewModel.toggleLike(song) },
                                onMoreClick = { songForPlaylistSheet = song },
                                onClick = {
                                    searchViewModel.playSong(song, activeCategorySongs)
                                    homeViewModel.closeCategorySheet()
                                }
                            )
                        }
                    }
                }
            }
        }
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

    if (showAccountDialog) {
        YouTubeLoginDialog(
            accountInfo = accountState,
            onDismiss = { showAccountDialog = false },
            onLoginSuccess = {
                homeViewModel.refreshHomeFeed(forceShowLoader = true, likedSongs = likedSongs)
            }
        )
    }
}

/**
 * Meowsic Top Header Bar: Avatar + "All" pill + "Mood" expandable chips + Search pill
 */
@Composable
private fun MeowsicTopFilterBar(
    selectedMood: String?,
    moodExpanded: Boolean,
    moodOptions: List<String>,
    accountAvatarUrl: String? = null,
    glassBackdrop: MeowsicBackdropState? = null,
    onProfileClick: () -> Unit = {},
    onSelectAll: () -> Unit,
    onToggleMoodExpand: () -> Unit,
    onSelectMood: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onSearchClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val useGlass = glassBackdrop != null && LocalMeowsicLiquidGlassEnabled.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Account Profile Avatar Circle — opens YouTube Login / Account dialog
        Surface(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (useGlass) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = glassBackdrop,
                            shape = CircleShape,
                            cornerRadius = 21.dp,
                            blurRadius = 8.dp,
                            refractionHeight = 12.dp,
                            refractionAmount = 12.dp,
                            tintColor = Color(0xFF10141A).copy(alpha = 0.42f)
                        )
                    } else Modifier
                ),
            shape = CircleShape,
            color = if (useGlass) Color.Transparent else Color(0xFF23292F),
            onClick = onProfileClick
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (!accountAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = accountAvatarUrl,
                        contentDescription = "Profile",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Profile",
                        tint = Color(0xFFD5DEE7),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Horizontally scrollable All + Mood chips
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val allSelected = selectedMood == null && !moodExpanded
            Surface(
                onClick = onSelectAll,
                shape = CircleShape,
                color = if (useGlass) Color.Transparent else if (allSelected) Color(0xFF8CD3FF) else Color(0xFF171C21),
                border = if (useGlass) null else BorderStroke(
                    width = 1.dp,
                    color = if (allSelected) Color(0xFF8CD3FF) else Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.then(
                    if (useGlass) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = glassBackdrop,
                            shape = CircleShape,
                            cornerRadius = 20.dp,
                            blurRadius = 8.dp,
                            refractionHeight = 12.dp,
                            refractionAmount = 12.dp,
                            tintColor = if (allSelected) {
                                Color(0xFF8CD3FF).copy(alpha = 0.72f)
                            } else {
                                Color(0xFF10141A).copy(alpha = 0.42f)
                            }
                        )
                    } else Modifier
                )
            ) {
                Text(
                    text = "All",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (allSelected) Color(0xFF071E2E) else Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }

            val moodActive = selectedMood != null || moodExpanded
            Surface(
                onClick = onToggleMoodExpand,
                shape = CircleShape,
                color = if (useGlass) Color.Transparent else if (moodActive) Color(0xFF8CD3FF) else Color(0xFF171C21),
                border = if (useGlass) null else BorderStroke(
                    width = 1.dp,
                    color = if (moodActive) Color(0xFF8CD3FF) else Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.then(
                    if (useGlass) {
                        Modifier.meowsicLiquidGlass(
                            backdropOverride = glassBackdrop,
                            shape = CircleShape,
                            cornerRadius = 20.dp,
                            blurRadius = 8.dp,
                            refractionHeight = 12.dp,
                            refractionAmount = 12.dp,
                            tintColor = if (moodActive) {
                                Color(0xFF8CD3FF).copy(alpha = 0.72f)
                            } else {
                                Color(0xFF10141A).copy(alpha = 0.42f)
                            }
                        )
                    } else Modifier
                )
            ) {
                Text(
                    text = selectedMood ?: "Mood",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (moodActive) Color(0xFF071E2E) else Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }

            AnimatedVisibility(visible = moodExpanded) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    moodOptions.forEach { mood ->
                        val isMoodActive = selectedMood == mood
                        Surface(
                            onClick = { onSelectMood(mood) },
                            shape = CircleShape,
                            color = if (useGlass) Color.Transparent else if (isMoodActive) Color(0xFF8CD3FF) else Color(0xFF1E252B),
                            border = if (useGlass) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.then(
                                if (useGlass) {
                                    Modifier.meowsicLiquidGlass(
                                        backdropOverride = glassBackdrop,
                                        shape = CircleShape,
                                        cornerRadius = 18.dp,
                                        blurRadius = 8.dp,
                                        refractionHeight = 10.dp,
                                        refractionAmount = 10.dp,
                                        tintColor = if (isMoodActive) {
                                            Color(0xFF8CD3FF).copy(alpha = 0.72f)
                                        } else {
                                            Color(0xFF10141A).copy(alpha = 0.42f)
                                        }
                                    )
                                } else Modifier
                            )
                        ) {
                            Text(
                                text = mood,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isMoodActive) Color(0xFF071E2E) else Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right Pill Container: Settings Gear + Search Icon side-by-side
        Surface(
            shape = CircleShape,
            color = if (useGlass) Color.Transparent else Color(0xFF171C21),
            border = if (useGlass) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.then(
                if (useGlass) {
                    Modifier.meowsicLiquidGlass(
                        backdropOverride = glassBackdrop,
                        shape = CircleShape,
                        cornerRadius = 22.dp,
                        blurRadius = 8.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 14.dp,
                        tintColor = Color(0xFF10141A).copy(alpha = 0.42f)
                    )
                } else Modifier
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = MeowsicSettingsIcon,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Meowsic "Quick picks" 4-Row Horizontal Grid Section
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MeowsicQuickPicksSection(
    songs: List<Song>,
    currentSongId: String?,
    screenWidthDp: Dp,
    onPlayAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onMoreClick: (Song) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LET'S START WITH A RADIO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.8.sp,
                        fontSize = 11.sp
                    ),
                    color = Color.White.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Quick picks",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    ),
                    color = Color.White
                )
            }
            TextButton(onClick = onPlayAll) {
                Text(
                    text = "Play all",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyHorizontalGrid(
            rows = GridCells.Fixed(4),
            modifier = Modifier
                .fillMaxWidth()
                .height(232.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(songs, key = { "qp_${it.id}" }) { song ->
                val isCurrent = currentSongId == song.id
                Row(
                    modifier = Modifier
                        .width(screenWidthDp - 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isCurrent) Color.White.copy(alpha = 0.10f) else Color.Transparent
                        )
                        .clickable { onSongClick(song) }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1F242A))
                    ) {
                        SongThumbnailImage(
                            thumbnailUrl = song.thumbnailUrl,
                            videoId = song.id,
                            contentDescription = song.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isCurrent) Color(0xFF8CD3FF) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { onMoreClick(song) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Meowsic Square Card Shelf ("Song mixes", "Romance Right Now", "Trending & Viral Hits")
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MeowsicSquareSongSection(
    strapline: String?,
    title: String,
    songs: List<Song>,
    onPlayAll: () -> Unit,
    onSongClick: (Song) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!strapline.isNullOrBlank()) {
                    Text(
                        text = strapline,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontSize = 11.sp
                        ),
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    ),
                    color = Color.White
                )
            }
            TextButton(onClick = onPlayAll) {
                Text(
                    text = "Play all",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(songs, key = { "${title}_${it.id}" }) { song ->
                Column(
                    modifier = Modifier
                        .width(164.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSongClick(song) }
                        .padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1D2228))
                    ) {
                        SongThumbnailImage(
                            thumbnailUrl = song.thumbnailUrl,
                            videoId = song.id,
                            contentDescription = song.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                }
            }
        }
    }
}

/**
 * Meowsic "Moods & moments" and "Genres" 3-Row Horizontal Grids with Colored Left Accent Stripe
 */
@Composable
private fun MeowsicMoodsAndGenresSection(
    moods: List<MoodOrGenreItem>,
    genres: List<MoodOrGenreItem>,
    onItemClick: (MoodOrGenreItem) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 15.dp)) {
        Text(
            text = "LET'S PICK A PLAYLIST FOR YOU",
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.8.sp,
                fontSize = 11.sp
            ),
            color = Color.White.copy(alpha = 0.68f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Moods & moments",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            ),
            color = Color.White,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyHorizontalGrid(
            rows = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(moods, key = { "mood_${it.title}" }) { item ->
                MeowsicMoodMomentAndGenreCard(
                    title = item.title,
                    stripeColor = item.stripeColor,
                    onClick = { onItemClick(item) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Genres",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            ),
            color = Color.White,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyHorizontalGrid(
            rows = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(genres, key = { "genre_${it.title}" }) { item ->
                MeowsicMoodMomentAndGenreCard(
                    title = item.title,
                    stripeColor = item.stripeColor,
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

@Composable
private fun MeowsicMoodMomentAndGenreCard(
    title: String,
    stripeColor: Long,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = Color(0xFF181D22)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .width(164.dp)
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .fillMaxHeight()
                    .background(Color(stripeColor))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                ),
                textAlign = TextAlign.Center,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
        }
    }
}

/**
 * Meowsic "WHAT IS BEST CHOICE TODAY — Chart" Section with Country Selector,
 * Video Charts / Top 100 Cards, Languages Weekly Top Charts, and Ranked "Top artists"
 */
@Composable
private fun MeowsicChartSection(
    countries: List<String>,
    selectedCountry: String,
    isChartLoading: Boolean,
    chartSongs: List<Song>,
    topArtists: List<ArtistChartItem>,
    languageCharts: List<LanguageChartItem>,
    screenWidthDp: Dp,
    onSelectCountry: (String) -> Unit,
    onPlayChartSong: (Song) -> Unit,
    onArtistClick: (ArtistChartItem) -> Unit,
    onLanguageChartClick: (LanguageChartItem) -> Unit
) {
    var countryMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(horizontal = 15.dp)) {
        Text(
            text = "WHAT IS BEST CHOICE TODAY",
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.8.sp,
                fontSize = 11.sp
            ),
            color = Color.White.copy(alpha = 0.68f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Chart",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            ),
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Country Selector Pill Dropdown
        Box {
            Surface(
                onClick = { countryMenuExpanded = true },
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF14191E),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier.width(172.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedCountry,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Select Country",
                        tint = Color.White
                    )
                }
            }

            DropdownMenu(
                expanded = countryMenuExpanded,
                onDismissRequest = { countryMenuExpanded = false }
            ) {
                countries.forEach { country ->
                    DropdownMenuItem(
                        text = { Text(country) },
                        onClick = {
                            countryMenuExpanded = false
                            onSelectCountry(country)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (isChartLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF8CD3FF))
            }
        } else {
            // Video charts / Top 100 Chart Cards
            if (chartSongs.isNotEmpty()) {
                Text(
                    text = "Video charts",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(chartSongs, key = { "chart_${it.id}" }) { song ->
                        Column(
                            modifier = Modifier
                                .width(164.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPlayChartSong(song) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(164.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF282246))
                            ) {
                                SongThumbnailImage(
                                    thumbnailUrl = song.thumbnailUrl,
                                    videoId = song.id,
                                    contentDescription = song.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "TOP 100 • $selectedCountry",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Chart • ${song.artist}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Meowsic "Languages" Weekly Top Charts Shelf
            if (languageCharts.isNotEmpty()) {
                Text(
                    text = "Languages",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(languageCharts, key = { "lang_chart_${it.playlistId}" }) { lang ->
                        MeowsicLanguageChartCard(
                            item = lang,
                            onClick = { onLanguageChartClick(lang) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Ranked "Top artists" 3-Row Horizontal Grid
            if (topArtists.isNotEmpty()) {
                Text(
                    text = "Top artists",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                LazyHorizontalGrid(
                    rows = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(topArtists, key = { "artist_${it.rank}_${it.name}" }) { artist ->
                        Row(
                            modifier = Modifier
                                .width(screenWidthDp - 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onArtistClick(artist) }
                                .padding(vertical = 6.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = artist.rank,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                ),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(32.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1F252B))
                            ) {
                                SongThumbnailImage(
                                    thumbnailUrl = artist.thumbnailUrl,
                                    videoId = artist.sampleSong?.id ?: "",
                                    contentDescription = artist.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = artist.subscribers,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeowsicLanguageChartCard(
    item: LanguageChartItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A1A1A))
        ) {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(context)
                    .data(item.thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.languageName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.languageName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MeowsicDynamicShelfSection(
    shelf: HomeShelf,
    onPlayAll: () -> Unit,
    onCardClick: (HomeShelfCard) -> Unit
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!shelf.strapline.isNullOrBlank()) {
                    Text(
                        text = shelf.strapline.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontSize = 11.sp
                        ),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = shelf.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onPlayAll) {
                Text(
                    text = "Play all",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(shelf.items, key = { "${shelf.title}_${it.id}" }) { card ->
                Column(
                    modifier = Modifier
                        .width(164.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onCardClick(card) }
                        .padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1D2228))
                    ) {
                        if (card.isPlaylist) {
                            AsyncImage(
                                model = coil.request.ImageRequest.Builder(context)
                                    .data(card.thumbnailUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = card.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            SongThumbnailImage(
                                thumbnailUrl = card.thumbnailUrl,
                                videoId = card.videoId,
                                contentDescription = card.title,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = card.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                }
            }
        }
    }
}
