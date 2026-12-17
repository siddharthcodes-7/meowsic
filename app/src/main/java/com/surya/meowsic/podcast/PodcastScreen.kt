package com.surya.meowsic.podcast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.R
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.liquidInteractivePress
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.rim

@Composable
fun PodcastScreen(
    onPlayEpisode: (episode: PodcastEpisode, showQueue: List<PodcastEpisode>) -> Unit,
    modifier: Modifier = Modifier,
    podcastViewModel: PodcastViewModel = viewModel(),
) {
    val state by podcastViewModel.uiState.collectAsState()
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val podcastBackdrop = rememberLayerBackdrop()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topHeaderClearance = statusBarTop + 128.dp
    val bottomDockClearance = barsBottomPadding(miniPlayerVisible = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isPodcastSearchFocused by remember { mutableStateOf(false) }
    val isPodcastSearchInUse = state.isSearchActive || state.searchQuery.isNotEmpty() || isPodcastSearchFocused

    BackHandler(enabled = state.selectedShowDetail != null || isPodcastSearchInUse) {
        when {
            state.selectedShowDetail != null -> podcastViewModel.closeShowDetail()
            else -> {
                podcastViewModel.clearSearch()
                isPodcastSearchFocused = false
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        val activeDetail = state.selectedShowDetail
        if (activeDetail != null) {
            PodcastShowDetailView(
                detail = activeDetail,
                isLoading = state.isLoadingShowDetail,
                isShowFavourite = state.favouriteShows.any { it.browseId == activeDetail.show.browseId },
                favouriteEpisodeIds = state.favouriteEpisodes.map { it.videoId }.toSet(),
                bottomDockClearance = bottomDockClearance,
                onBack = { podcastViewModel.closeShowDetail() },
                onToggleFavouriteShow = { podcastViewModel.toggleFavouriteShow(it) },
                onToggleFavouriteEpisode = { podcastViewModel.toggleFavouriteEpisode(it) },
                onPlayEpisode = { episode -> onPlayEpisode(episode, activeDetail.episodes) },
            )
        } else {
            // Sibling 0: Scrolling feed recorded into podcastBackdrop for real-time top glass refraction
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.background)
                    .layerBackdrop(podcastBackdrop),
            ) {
                when {
                    state.isSearchActive -> {
                        PodcastSearchContent(
                            state = state,
                            topContentPadding = topHeaderClearance,
                            bottomDockClearance = bottomDockClearance,
                            onSelectRecent = { podcastViewModel.submitSearch(it) },
                            onRemoveRecent = { podcastViewModel.removeRecentSearch(it) },
                            onShowClick = { podcastViewModel.openShow(it) },
                            onToggleFavouriteShow = { podcastViewModel.toggleFavouriteShow(it) },
                            onEpisodeClick = { ep -> onPlayEpisode(ep, emptyList()) },
                            onToggleFavouriteEpisode = { podcastViewModel.toggleFavouriteEpisode(it) },
                        )
                    }
                    state.activeTab == PodcastTab.DISCOVER -> {
                        PodcastDiscoverContent(
                            state = state,
                            topContentPadding = topHeaderClearance,
                            bottomDockClearance = bottomDockClearance,
                            onRefresh = { podcastViewModel.refreshFeed() },
                            onRetry = { podcastViewModel.loadFeed() },
                            onShowClick = { podcastViewModel.openShow(it) },
                            onToggleFavouriteShow = { podcastViewModel.toggleFavouriteShow(it) },
                            onEpisodeClick = { ep -> onPlayEpisode(ep, emptyList()) },
                            onToggleFavouriteEpisode = { podcastViewModel.toggleFavouriteEpisode(it) },
                        )
                    }
                    else -> {
                        PodcastFavouritesContent(
                            shows = state.favouriteShows,
                            episodes = state.favouriteEpisodes,
                            topContentPadding = topHeaderClearance,
                            bottomDockClearance = bottomDockClearance,
                            onShowClick = { podcastViewModel.openShow(it) },
                            onToggleFavouriteShow = { podcastViewModel.toggleFavouriteShow(it) },
                            onEpisodeClick = { ep -> onPlayEpisode(ep, emptyList()) },
                            onToggleFavouriteEpisode = { podcastViewModel.toggleFavouriteEpisode(it) },
                        )
                    }
                }
            }

            // Sibling 1: Floating Header + Search Pill sampling scrolling cards cleanly via podcastBackdrop
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.00f to colorScheme.background.copy(alpha = 0.88f),
                            0.65f to colorScheme.background.copy(alpha = 0.56f),
                            1.00f to Color.Transparent,
                        ),
                    )
                    .statusBarsPadding()
                    .padding(bottom = 12.dp),
            ) {
                PodcastTopHeader(
                    backdrop = podcastBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    isDark = isDark,
                    activeTab = state.activeTab,
                    favouritesCount = state.favouriteShows.size + state.favouriteEpisodes.size,
                    onSelectTab = { podcastViewModel.selectTab(it) },
                )

                PodcastSearchBar(
                    backdrop = podcastBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    isDark = isDark,
                    query = state.searchQuery,
                    isActive = state.isSearchActive,
                    onFocusChanged = { isPodcastSearchFocused = it },
                    onQueryChange = { podcastViewModel.onSearchQueryChange(it) },
                    onSubmit = { podcastViewModel.submitSearch() },
                    onClear = {
                        podcastViewModel.clearSearch()
                        isPodcastSearchFocused = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PodcastTopHeader(
    backdrop: Backdrop,
    liquidGlassEnabled: Boolean,
    isDark: Boolean,
    activeTab: PodcastTab,
    favouritesCount: Int,
    onSelectTab: (PodcastTab) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pillModifier = if (liquidGlassEnabled) {
        Modifier.liquidGlassPill(
            backdrop = backdrop,
            enabled = true,
            isDark = isDark,
            shape = CircleShape,
            blurRadius = Glass.BlurRadius,
            scrim = Glass.scrimFor(isDark = isDark),
        )
    } else {
        Modifier
            .clip(CircleShape)
            .background(colorScheme.surfaceContainerHigh)
            .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.25f), CircleShape)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Podcasts",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
            ),
            color = colorScheme.onBackground,
        )

        Row(
            modifier = pillModifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PodcastModePill(
                label = "Discover",
                selected = activeTab == PodcastTab.DISCOVER,
                onClick = { onSelectTab(PodcastTab.DISCOVER) },
            )
            PodcastModePill(
                label = if (favouritesCount > 0) "Favourites ($favouritesCount)" else "Favourites",
                selected = activeTab == PodcastTab.FAVOURITES,
                onClick = { onSelectTab(PodcastTab.FAVOURITES) },
            )
        }
    }
}

@Composable
private fun PodcastModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun PodcastSearchBar(
    backdrop: Backdrop,
    liquidGlassEnabled: Boolean,
    isDark: Boolean,
    query: String,
    isActive: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val colorScheme = MaterialTheme.colorScheme
    val searchContainerModifier = if (liquidGlassEnabled) {
        Modifier.liquidGlassPill(
            backdrop = backdrop,
            enabled = true,
            isDark = isDark,
            shape = RoundedCornerShape(28.dp),
            blurRadius = Glass.SearchBarBlurRadius,
            scrim = Glass.searchBarScrim(isDark = isDark),
        )
    } else {
        Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(colorScheme.surfaceContainerHigh)
            .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.25f), RoundedCornerShape(28.dp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(50.dp)
            .then(searchContainerModifier)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search podcasts",
            tint = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search podcasts & episodes",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = colorScheme.onSurface,
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        onSubmit()
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusChanged(it.isFocused) },
            )
        }
        if (query.isNotEmpty() || isActive) {
            IconButton(
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onClear()
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PodcastDiscoverContent(
    state: PodcastUiState,
    topContentPadding: Dp,
    bottomDockClearance: Dp,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onShowClick: (PodcastShow) -> Unit,
    onToggleFavouriteShow: (PodcastShow) -> Unit,
    onEpisodeClick: (PodcastEpisode) -> Unit,
    onToggleFavouriteEpisode: (PodcastEpisode) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val favShowIds = state.favouriteShows.map { it.browseId }.toSet()
    val favEpIds = state.favouriteEpisodes.map { it.videoId }.toSet()
    val pullState = rememberPullToRefreshState()

    when {
        state.isLoadingFeed -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topContentPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colorScheme.primary, strokeWidth = 2.5.dp)
            }
        }
        state.feedError != null && state.shelves.isEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topContentPadding, start = 32.dp, end = 32.dp, bottom = bottomDockClearance),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_meowsic_podcast),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = state.feedError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colorScheme.primary)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onPrimary,
                    )
                }
            }
        }
        else -> {
            PullToRefreshBox(
                isRefreshing = state.isRefreshingFeed,
                onRefresh = onRefresh,
                state = pullState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = state.isRefreshingFeed,
                        containerColor = colorScheme.surfaceContainerHigh,
                        color = colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topContentPadding),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = topContentPadding, bottom = bottomDockClearance),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    items(state.shelves, key = { "${it.type}_${it.title}" }) { shelf ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = shelf.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                ),
                                color = colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            if (shelf.type == PodcastShelfType.SHOWS) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(shelf.shows, key = { it.browseId }) { show ->
                                        PodcastShowCard(
                                            show = show,
                                            isFavourite = show.browseId in favShowIds,
                                            onClick = { onShowClick(show) },
                                            onToggleFavourite = { onToggleFavouriteShow(show) },
                                        )
                                    }
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(shelf.episodes, key = { it.videoId }) { episode ->
                                        PodcastEpisodeWideCard(
                                            episode = episode,
                                            isFavourite = episode.videoId in favEpIds,
                                            onClick = { onEpisodeClick(episode) },
                                            onToggleFavourite = { onToggleFavouriteEpisode(episode) },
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
}

@Composable
private fun PodcastShowCard(
    show: PodcastShow,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else colorScheme.outlineVariant.copy(alpha = 0.25f)

    Column(
        modifier = Modifier
            .width(162.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(162.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colorScheme.surfaceContainer)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
        ) {
            AsyncImage(
                model = show.thumbnailUrl,
                contentDescription = show.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            FavouriteCornerButton(
                isFavourite = isFavourite,
                onClick = onToggleFavourite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = show.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (show.author.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = show.author,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PodcastEpisodeWideCard(
    episode: PodcastEpisode,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else colorScheme.outlineVariant.copy(alpha = 0.25f)

    Column(
        modifier = Modifier
            .width(296.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(colorScheme.surfaceContainer)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
        ) {
            AsyncImage(
                model = episode.thumbnailUrl,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            FavouriteCornerButton(
                isFavourite = isFavourite,
                onClick = onToggleFavourite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )

            if (episode.durationText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = episode.durationText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = episode.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (episode.subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = episode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FavouriteCornerButton(
    isFavourite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.56f))
            .rim(shape = CircleShape, isDark = true)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MeowsicFavouriteStarIcon(
            isFavourite = isFavourite,
            size = 18.dp,
            tint = if (isFavourite) colorScheme.primary else Color.White.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun PodcastSearchContent(
    state: PodcastUiState,
    topContentPadding: Dp,
    bottomDockClearance: Dp,
    onSelectRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onShowClick: (PodcastShow) -> Unit,
    onToggleFavouriteShow: (PodcastShow) -> Unit,
    onEpisodeClick: (PodcastEpisode) -> Unit,
    onToggleFavouriteEpisode: (PodcastEpisode) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val favShowIds = state.favouriteShows.map { it.browseId }.toSet()
    val favEpIds = state.favouriteEpisodes.map { it.videoId }.toSet()

    if (state.searchQuery.isBlank()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topContentPadding,
                end = 16.dp,
                bottom = bottomDockClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.recentSearches.isEmpty()) {
                item {
                    Text(
                        text = "Search shows, hosts, or episodes (isolated from Music Search).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                item {
                    Text(
                        text = "Recent podcast searches",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(state.recentSearches, key = { it }) { term ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectRecent(term) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = term,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onRemoveRecent(term) }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (state.isSearching) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = colorScheme.primary, strokeWidth = 2.5.dp)
        }
        return
    }

    val shows = state.searchResult.shows
    val episodes = state.searchResult.episodes

    if (shows.isEmpty() && episodes.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding, bottom = bottomDockClearance),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No podcasts or episodes found.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomDockClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (shows.isNotEmpty()) {
            item {
                Text(
                    text = "Shows",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shows, key = { it.browseId }) { show ->
                        PodcastShowCard(
                            show = show,
                            isFavourite = show.browseId in favShowIds,
                            onClick = { onShowClick(show) },
                            onToggleFavourite = { onToggleFavouriteShow(show) },
                        )
                    }
                }
            }
        }

        if (episodes.isNotEmpty()) {
            item {
                Text(
                    text = "Episodes",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            items(episodes, key = { it.videoId }) { ep ->
                PodcastEpisodeListRow(
                    episode = ep,
                    isFavourite = ep.videoId in favEpIds,
                    onClick = { onEpisodeClick(ep) },
                    onToggleFavourite = { onToggleFavouriteEpisode(ep) },
                )
            }
        }
    }
}

@Composable
private fun PodcastFavouritesContent(
    shows: List<PodcastShow>,
    episodes: List<PodcastEpisode>,
    topContentPadding: Dp,
    bottomDockClearance: Dp,
    onShowClick: (PodcastShow) -> Unit,
    onToggleFavouriteShow: (PodcastShow) -> Unit,
    onEpisodeClick: (PodcastEpisode) -> Unit,
    onToggleFavouriteEpisode: (PodcastEpisode) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (shows.isEmpty() && episodes.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding, start = 36.dp, end = 36.dp, bottom = bottomDockClearance),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_meowsic_podcast),
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "No favourite podcasts yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap the star on any show or episode to save it here—separate from your Music Library.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomDockClearance),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (shows.isNotEmpty()) {
            item {
                Text(
                    text = "Favourite Shows",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shows, key = { it.browseId }) { show ->
                        PodcastShowCard(
                            show = show,
                            isFavourite = true,
                            onClick = { onShowClick(show) },
                            onToggleFavourite = { onToggleFavouriteShow(show) },
                        )
                    }
                }
            }
        }

        if (episodes.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Episodes",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(episodes, key = { it.videoId }) { ep ->
                PodcastEpisodeListRow(
                    episode = ep,
                    isFavourite = true,
                    onClick = { onEpisodeClick(ep) },
                    onToggleFavourite = { onToggleFavouriteEpisode(ep) },
                )
            }
        }
    }
}

@Composable
private fun PodcastEpisodeListRow(
    episode: PodcastEpisode,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val thumbBorder = if (isDark) Color.White.copy(alpha = 0.08f) else colorScheme.outlineVariant.copy(alpha = 0.25f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(108.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(colorScheme.surfaceContainer)
                .border(1.dp, thumbBorder, RoundedCornerShape(12.dp)),
        ) {
            AsyncImage(
                model = episode.thumbnailUrl,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (episode.durationText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = episode.durationText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = episode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(onClick = onToggleFavourite) {
            MeowsicFavouriteStarIcon(
                isFavourite = isFavourite,
                size = 21.dp,
                tint = if (isFavourite) colorScheme.primary else colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PodcastShowDetailView(
    detail: PodcastShowDetail,
    isLoading: Boolean,
    isShowFavourite: Boolean,
    favouriteEpisodeIds: Set<String>,
    bottomDockClearance: Dp,
    onBack: () -> Unit,
    onToggleFavouriteShow: (PodcastShow) -> Unit,
    onToggleFavouriteEpisode: (PodcastEpisode) -> Unit,
    onPlayEpisode: (PodcastEpisode) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val detailBackdrop = rememberLayerBackdrop()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val borderTint = if (isDark) Color.White.copy(alpha = 0.08f) else colorScheme.outlineVariant.copy(alpha = 0.25f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        // Sibling 0: Scrolling show hero + episodes recorded into detailBackdrop
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .background(
                    Brush.verticalGradient(
                        0.00f to colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f),
                        0.38f to colorScheme.background,
                        1.00f to colorScheme.background,
                    ),
                )
                .layerBackdrop(detailBackdrop),
            contentPadding = PaddingValues(
                top = statusBarTop + 60.dp,
                bottom = bottomDockClearance,
            ),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = detail.show.thumbnailUrl,
                        contentDescription = detail.show.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(184.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colorScheme.surfaceContainer)
                            .border(1.dp, borderTint, RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = detail.show.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail.show.author.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.show.author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    val savePillBg = when {
                        isShowFavourite -> colorScheme.primary
                        liquidGlassEnabled -> Glass.capsuleFill(isDark)
                        else -> colorScheme.surfaceContainerHigh
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(savePillBg, CircleShape)
                            .then(
                                if (liquidGlassEnabled || !isShowFavourite) {
                                    Modifier.rim(shape = CircleShape, isDark = isDark)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onToggleFavouriteShow(detail.show) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MeowsicFavouriteStarIcon(
                            isFavourite = isShowFavourite,
                            size = 18.dp,
                            tint = if (isShowFavourite) colorScheme.onPrimary else colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isShowFavourite) "Saved in Podcasts" else "Add to Podcast Favourites",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isShowFavourite) colorScheme.onPrimary else colorScheme.onSurface,
                        )
                    }

                    if (detail.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = detail.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Episodes",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary, strokeWidth = 2.5.dp)
                    }
                }
            } else if (detail.episodes.isEmpty()) {
                item {
                    Text(
                        text = "No episodes available for this show right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                items(detail.episodes, key = { it.videoId }) { ep ->
                    PodcastEpisodeListRow(
                        episode = ep,
                        isFavourite = ep.videoId in favouriteEpisodeIds,
                        onClick = { onPlayEpisode(ep) },
                        onToggleFavourite = { onToggleFavouriteEpisode(ep) },
                    )
                }
            }
        }

        // Sibling 1: Floating Liquid Glass Back Button sampling scrolling detail content
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp)
                .size(44.dp)
                .liquidGlassIconButton(
                    backdrop = detailBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    lensHeight = Glass.TopButtonLensHeight,
                    lensAmount = Glass.TopButtonLensAmount,
                )
                .liquidInteractivePress(enabled = liquidGlassEnabled)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
