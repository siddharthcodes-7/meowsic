package com.surya.meowsic.presentation.search

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.surya.meowsic.data.search.BrowseCategory
import com.surya.meowsic.data.search.BrowseCategorySection
import com.surya.meowsic.data.search.MeowsicBrowseCategories
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.presentation.library.AddToPlaylistSheet
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.ui.glass.AutoScrollingText
import com.surya.meowsic.ui.glass.PlayingEqIcon
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.barsBottomPadding
import kotlinx.coroutines.launch

// TODO: replace with real data
private val TRENDING_SEARCH_PLACEHOLDERS = listOf(
    "Arijit Singh",
    "Anirudh Ravichander",
    "Sai Abhyankkar",
    "Tamil Hits",
    "Bollywood 2026",
    "Lo-Fi Chill",
    "Punjabi Party",
    "Workout Beats"
)

internal fun ensureWhiteContrast(color: Color, minRatio: Double = 4.5): Color {
    var argb = ColorUtils.setAlphaComponent(color.toArgb(), 255)
    var steps = 0
    while (ColorUtils.calculateContrast(AndroidColor.WHITE, argb) < minRatio && steps < 20) {
        argb = ColorUtils.blendARGB(argb, AndroidColor.BLACK, 0.08f)
        steps++
    }
    return Color(argb)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    idleListState: LazyListState = rememberLazyListState(),
    idleGridState: LazyGridState = rememberLazyGridState(),
    onSeeAllOpenChanged: (Boolean) -> Unit = {}
) {
    val query by viewModel.searchQuery.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val liveSongs by viewModel.liveSongSuggestions.collectAsState()
    val textSuggestions by viewModel.textSuggestions.collectAsState()
    val recentSearchQueries by viewModel.recentSearchQueries.collectAsState()
    val isSearchFocused by viewModel.isSearchFocused.collectAsState()
    val searchScope by viewModel.searchScope.collectAsState()
    val browseCategories by MeowsicBrowseCategories.categories.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlistsWithCount.collectAsState()

    val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    var songForPlaylistSheet by remember { mutableStateOf<Song?>(null) }
    var seeAllGroupName by rememberSaveable { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val groupedSections = remember(browseCategories) {
        MeowsicBrowseCategories.groupBrowseCategories(browseCategories)
    }
    val activeSeeAllSection = remember(seeAllGroupName, groupedSections) {
        seeAllGroupName?.let { name -> groupedSections.firstOrNull { it.group.name == name } }
    }

    val typingListState = rememberLazyListState()
    val resultsListState = rememberLazyListState()
    val showTypingOverlay = query.isNotBlank() && !isSearching && (textSuggestions.isNotEmpty() || liveSongs.isNotEmpty())
    val showFocusedEmptyState = query.isBlank() && isSearchFocused && activeSeeAllSection == null
    val listTopPadding = statusBarTop + 74.dp
    val listBottomPadding by animateDpAsState(
        targetValue = barsBottomPadding(currentSong != null),
        label = "searchListBottomPad"
    )
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val accentRed = Color(0xFFFA243C)
    val chipBg = if (isDark) Color.White.copy(alpha = 0.09f) else colorScheme.surfaceContainerHigh
    val chipBorder = if (isDark) Color.White.copy(alpha = 0.16f) else colorScheme.outlineVariant
    val chipText = if (isDark) Color.White else colorScheme.onSurface
    val isSeeAllOpen = activeSeeAllSection != null

    LaunchedEffect(isSeeAllOpen) {
        onSeeAllOpenChanged(isSeeAllOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onSeeAllOpenChanged(false) }
    }

    val isInActiveSearch = query.isNotEmpty() || isSearchFocused || results.isNotEmpty() || isSearching

    BackHandler(enabled = isInActiveSearch) {
        viewModel.clearSearch()
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    BackHandler(enabled = activeSeeAllSection != null) {
        seeAllGroupName = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        when {
            activeSeeAllSection != null -> {
                SearchSectionDrillDown(
                    section = activeSeeAllSection,
                    bottomPadding = listBottomPadding,
                    onBack = { seeAllGroupName = null },
                    onCategoryClick = { category ->
                        seeAllGroupName = null
                        focusManager.clearFocus()
                        viewModel.setSearchFocused(false)
                        viewModel.selectBrowseCategory(category)
                    }
                )
            }

            isSearching -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = listTopPadding)
                ) {
                    SearchScopeChipsRow(
                        selectedScope = searchScope,
                        onSelectScope = { viewModel.setSearchScope(it) }
                    )
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary)
                    }
                }
            }

            showFocusedEmptyState -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                ) {
                    if (recentSearchQueries.isNotEmpty()) {
                        item(key = "recent_queries_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent searches",
                                    color = colorScheme.onBackground,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Clear all",
                                    color = accentRed,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.clearRecentQueries() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        items(
                            items = recentSearchQueries.take(10),
                            key = { "recent_q_${it.lowercase()}" }
                        ) { recentQuery ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.setSearchFocused(false)
                                        viewModel.onSearchQueryChanged(recentQuery)
                                        viewModel.clearSuggestions()
                                        viewModel.searchYouTube(recentQuery)
                                    }
                                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = recentQuery,
                                    fontSize = 15.sp,
                                    color = colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.removeRecentQuery(recentQuery) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove recent search",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "trending_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = accentRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Trending",
                                    color = colorScheme.onBackground,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TRENDING_SEARCH_PLACEHOLDERS.forEach { term ->
                                    Surface(
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.setSearchFocused(false)
                                            viewModel.onSearchQueryChanged(term)
                                            viewModel.clearSuggestions()
                                            viewModel.searchYouTube(term)
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = chipBg,
                                        border = BorderStroke(0.5.dp, chipBorder)
                                    ) {
                                        Text(
                                            text = term,
                                            color = chipText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            query.isBlank() -> {
                // Idle State: Single 2-column LazyVerticalGrid with scrollable language chips + 6 grouped sections
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = idleGridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = listTopPadding,
                        bottom = listBottomPadding
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(
                        key = "language_quick_chips",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "language_chips"
                    ) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = MeowsicBrowseCategories.languageQuickChips,
                                key = { "lang_chip_${it.targetCategoryId}" }
                            ) { chip ->
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(chipBg)
                                        .border(0.5.dp, chipBorder, RoundedCornerShape(50))
                                        .clickable {
                                            focusManager.clearFocus()
                                            viewModel.setSearchFocused(false)
                                            val target = MeowsicBrowseCategories.resolveQuickChipCategory(
                                                chip = chip,
                                                categories = browseCategories
                                            )
                                            viewModel.selectBrowseCategory(target)
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chip.label,
                                        color = chipText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    groupedSections.forEachIndexed { sectionIdx, section ->
                        item(
                            key = "section_header_${section.group.name}",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "section_header"
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = if (sectionIdx == 0) 6.dp else 14.dp,
                                        bottom = 2.dp
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = section.group.title,
                                    color = colorScheme.onBackground,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (section.categories.size > 6) {
                                    Text(
                                        text = "See all",
                                        color = accentRed,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { seeAllGroupName = section.group.name }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = section.categories.take(6),
                            key = { category -> "cat_${section.group.name}_${category.id}" },
                            contentType = { "category_tile" }
                        ) { category ->
                            BrowseCategoryCard(
                                category = category,
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.setSearchFocused(false)
                                    viewModel.selectBrowseCategory(category)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            showTypingOverlay -> {
                // Typing State: Scope chips + "Search $query" + Autocomplete Suggestions + Live Songs
                LazyColumn(
                    state = typingListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                ) {
                    item(key = "typing_scope_chips") {
                        SearchScopeChipsRow(
                            selectedScope = searchScope,
                            onSelectScope = { viewModel.setSearchScope(it) }
                        )
                    }

                    item(key = "search_query_row", contentType = "search_query_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    viewModel.setSearchFocused(false)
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

                    if (searchScope == SearchScope.ALL) {
                        items(textSuggestions, key = { "text_sug_$it" }, contentType = { "text_suggestion" }) { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.setSearchFocused(false)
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
                                    onClick = { viewModel.onSearchQueryChanged(suggestion) },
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
                                viewModel.setSearchFocused(false)
                                viewModel.recordRecentQuery(query)
                                viewModel.playSong(song)
                            }
                        )
                    }
                }
            }

            results.isNotEmpty() -> {
                LazyColumn(
                    state = resultsListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                ) {
                    item(key = "results_scope_chips") {
                        SearchScopeChipsRow(
                            selectedScope = searchScope,
                            onSelectScope = { viewModel.setSearchScope(it) }
                        )
                    }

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
                                viewModel.setSearchFocused(false)
                                viewModel.recordRecentQuery(query)
                                viewModel.playSongWithRadio(song)
                            }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = listTopPadding, bottom = listBottomPadding)
                ) {
                    item(key = "empty_scope_chips") {
                        SearchScopeChipsRow(
                            selectedScope = searchScope,
                            onSelectScope = { viewModel.setSearchScope(it) }
                        )
                    }

                    item(key = "search_prompt_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    viewModel.setSearchFocused(false)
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

        // Search-local subtle top & bottom edge scrims so Pure Liquid Glass stays readable without global darkening
        if (activeSeeAllSection == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarTop + 88.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(listBottomPadding + 28.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.60f))
                    )
                )
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = listBottomPadding)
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
private fun SearchScopeChipsRow(
    selectedScope: SearchScope,
    onSelectScope: (SearchScope) -> Unit
) {
    val isDark = LocalMeowsicDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val unselectedBg = if (isDark) Color.White.copy(alpha = 0.09f) else colorScheme.surfaceContainerHigh
    val unselectedBorder = if (isDark) Color.White.copy(alpha = 0.16f) else colorScheme.outlineVariant
    val unselectedText = if (isDark) Color.White else colorScheme.onSurface
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(SearchScope.entries, key = { "scope_${it.name}" }) { scopeOption ->
            val selected = scopeOption == selectedScope
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (selected) Color(0xFFFA243C) else unselectedBg
                    )
                    .then(
                        if (!selected) {
                            Modifier.border(0.5.dp, unselectedBorder, RoundedCornerShape(50))
                        } else Modifier
                    )
                    .clickable { onSelectScope(scopeOption) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = scopeOption.label,
                    color = if (selected) Color.White else unselectedText,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SearchSectionDrillDown(
    section: BrowseCategorySection,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onCategoryClick: (BrowseCategory) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = section.group.title,
                color = colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = bottomPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = section.categories,
                key = { "drill_${section.group.name}_${it.id}" },
                contentType = { "category_tile" }
            ) { category ->
                BrowseCategoryCard(
                    category = category,
                    onClick = { onCategoryClick(category) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun Modifier.tileShimmer(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "tileArtShimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    drawWithContent {
        drawContent()
        val width = size.width
        val height = size.height
        val startX = width * shift
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + width * 0.8f, height)
            )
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
    val gradientColors = remember(category.title) { meowsicCategoryGradient(category.title) }
    var isArtLoaded by remember(category.thumbnailUrl) { mutableStateOf(false) }
    var isArtFailed by remember(category.thumbnailUrl) { mutableStateOf(false) }

    LaunchedEffect(category.id) {
        MeowsicBrowseCategories.ensureCategoryArtwork(category)
    }

    Box(
        modifier = modifier
            .height(100.dp)
            .clip(RoundedCornerShape(12.dp))
            .meowsicAngledGradientBackground(
                colors = gradientColors,
                degrees = 45f
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = category.title,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                hyphens = Hyphens.None,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.28f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f
                )
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 72.dp)
        )

        val showShimmer = category.thumbnailUrl.isBlank() || (!isArtLoaded && !isArtFailed)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 12.dp)
                .size(64.dp)
                .rotate(25f)
                .shadow(6.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.24f))
                .then(if (showShimmer) Modifier.tileShimmer() else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (category.thumbnailUrl.isNotBlank() && !isArtFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(category.thumbnailUrl)
                        .size(160)
                        .addHeader(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        )
                        .crossfade(200)
                        .build(),
                    contentDescription = category.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { isArtLoaded = true },
                    onError = { isArtFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isArtFailed) {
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

