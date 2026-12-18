package com.surya.meowsic

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.audio.MeowsicEqualizerEngine
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.update.MeowsicRemoteCheckResult
import com.surya.meowsic.data.update.MeowsicUpdateManager
import com.surya.meowsic.data.update.MeowsicUpdateNotifier
import com.surya.meowsic.podcast.PodcastScreen
import com.surya.meowsic.podcast.toPlayableSong
import com.surya.meowsic.presentation.components.LocalMeowsicTrackActionSheetHost
import com.surya.meowsic.presentation.components.MeowsicAnnouncementDialog
import com.surya.meowsic.presentation.components.MeowsicMorphingDockLayout
import com.surya.meowsic.presentation.components.MeowsicNavTabIcon
import com.surya.meowsic.presentation.components.MeowsicTrackActionSheetController
import com.surya.meowsic.presentation.components.MeowsicTrackActionSheetOverlay
import com.surya.meowsic.presentation.components.MeowsicUpdateDialog
import com.surya.meowsic.presentation.components.meowsicFoldedCircle
import com.surya.meowsic.presentation.components.meowsicUnfoldingTabs
import com.surya.meowsic.presentation.home.CircularArtistUi
import com.surya.meowsic.presentation.home.HomeScreen
import com.surya.meowsic.presentation.home.HomeViewModel
import com.surya.meowsic.presentation.home.MeowsicSettingsIcon
import com.surya.meowsic.presentation.library.LibraryScreen
import com.surya.meowsic.presentation.library.LibraryViewModel
import com.surya.meowsic.presentation.player.FullScreenPlayer
import com.surya.meowsic.presentation.player.MiniPlayer
import com.surya.meowsic.presentation.search.SearchScreen
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.ui.glass.DetachedSearch
import com.surya.meowsic.ui.glass.DetachedSearchGlassNavRow
import com.surya.meowsic.ui.glass.GlassBackdrop
import com.surya.meowsic.ui.glass.GlassNavBar
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.glass.MeowsicGlassPreferences
import com.surya.meowsic.ui.glass.NavItemUi
import com.surya.meowsic.ui.glass.TabSwitchTimingTracker
import com.surya.meowsic.ui.glass.TabThumbState
import com.surya.meowsic.ui.glass.areAnimationsDisabled
import com.surya.meowsic.ui.glass.liquidInteractivePress
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.LocalMeowsicGlassVariant
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.MeowsicTheme
import com.surya.meowsic.ui.theme.MeowsicThemeManager
import com.surya.meowsic.ui.theme.StatusBarScrim
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import com.surya.meowsic.ui.theme.liquidGlassSheet
import com.surya.meowsic.ui.theme.rim
import com.surya.meowsic.util.MeowsicDisplayRefreshHelper
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Stable
class MeowsicHomeChromeBridge {
    var showFloatingTopBar by mutableStateOf(true)
    var currentRoute by mutableStateOf<String?>(null)
    var onOpenProfile: () -> Unit by mutableStateOf({})
    var onOpenSettings: () -> Unit by mutableStateOf({})
}

class MainActivity : ComponentActivity() {
    private var widgetDestination by mutableStateOf<String?>(null)
    private var openUpdateTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleUpdateIntent(intent)
        android.util.Log.d("Glass", "api=${Build.VERSION.SDK_INT} shaders=${Glass.supportsShaders}")
        MeowsicGlassPreferences.init(this)
        MeowsicAppearancePrefs.init(this)
        MeowsicThemeManager.init(this)
        MeowsicEqualizerEngine.init(this)
        MeowsicDisplayRefreshHelper.apply(this, MeowsicAppearancePrefs.highRefreshRate.value)
        enableEdgeToEdge()
        setContent {
            val themeConfig by MeowsicThemeManager.config.collectAsState()
            val resolvedColorScheme = MeowsicThemeManager.resolveColorScheme(themeConfig)
            val isDark = MeowsicThemeManager.isDarkTheme(themeConfig)
            val isMonochrome = MeowsicThemeManager.isMonochrome(themeConfig)
            MeowsicTheme(
                darkTheme = isDark,
                dynamicColor = themeConfig.dynamicColor,
                isMonochrome = isMonochrome,
                colorSchemeOverride = resolvedColorScheme
            ) {
                MeowsicApp(openUpdateTrigger = openUpdateTrigger, widgetDestination = widgetDestination,
                    consumeDestination = { widgetDestination = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateIntent(intent)
    }

    private fun handleUpdateIntent(intent: Intent?) {
        if (intent?.action == com.surya.meowsic.widget.MeowsicWidgetActions.ACTION_OPEN_APP) {
            widgetDestination = intent.getStringExtra("destination")
            intent.action = null
        }
        if (intent?.getBooleanExtra(MeowsicUpdateNotifier.EXTRA_OPEN_UPDATE, false) == true) {
            intent.removeExtra(MeowsicUpdateNotifier.EXTRA_OPEN_UPDATE)
            openUpdateTrigger++
        }
    }

    override fun onResume() {
        super.onResume()
        MeowsicDisplayRefreshHelper.apply(this, MeowsicAppearancePrefs.highRefreshRate.value)
    }
}

private val TabSlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private const val TAB_SLIDE_MS = 320

@Composable
fun MeowsicApp(
    searchViewModel: SearchViewModel = viewModel(),
    widgetDestination: String? = null,
    consumeDestination: () -> Unit = {},
    openUpdateTrigger: Int = 0
) {
    val context = LocalContext.current
    val libraryViewModel: LibraryViewModel = viewModel()
    val homeViewModel: HomeViewModel = viewModel()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val compactNavMode by MeowsicAppearancePrefs.compactNavMode.collectAsState()

    val currentSong by searchViewModel.currentSong.collectAsState()
    val isPlaying by searchViewModel.isPlaying.collectAsState()
    val isFullScreenOpen by searchViewModel.isFullScreenOpen.collectAsState()
    val errorMessage by searchViewModel.errorMessage.collectAsState()
    val liquidGlassEnabled by MeowsicGlassPreferences.enabled.collectAsState()
    val glassVariant by MeowsicGlassPreferences.glassVariant.collectAsState()
    val trackActionSheetController = remember { MeowsicTrackActionSheetController() }
    val homeChrome = remember { MeowsicHomeChromeBridge() }
    val accountState by YouTubeAccountManager.accountState.collectAsState()
    val searchQuery by searchViewModel.searchQuery.collectAsState()
    val isSearchFocused by searchViewModel.isSearchFocused.collectAsState()
    var isSearchSeeAllOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootBackgroundColor = MaterialTheme.colorScheme.background
    val homeListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val tabThumbState = remember { TabThumbState(initial = selectedTab) }
    val tabTimingTracker = remember { TabSwitchTimingTracker() }
    var remoteCheck by remember { mutableStateOf<MeowsicRemoteCheckResult?>(null) }

    LaunchedEffect(openUpdateTrigger) {
        val fromNotificationTap = openUpdateTrigger > 0
        val result = runCatching {
            MeowsicUpdateManager.checkRemote(context, isManualCheck = fromNotificationTap)
        }.getOrNull()
        if (result != null) {
            remoteCheck = result
            result.update?.let {
                MeowsicUpdateNotifier.markVersionNotified(context, it.versionCode, it.versionName)
            }
            result.announcement?.let {
                MeowsicUpdateNotifier.markAnnouncementNotified(context, it.id)
            }
        }
    }

    val handleTabClick: (Int) -> Unit = { index ->
        val targetIndex = index.coerceIn(0, 3)
        tabTimingTracker.onTapUp(targetIndex)
        if (areAnimationsDisabled(context)) {
            tabThumbState.snapTo(targetIndex, scope)
            selectedTab = targetIndex
        } else {
            tabTimingTracker.onAnimStart(targetIndex)
            tabThumbState.triggerSelect(targetIndex, scope)
            selectedTab = targetIndex
        }
    }

    var requestedLibrary by remember { mutableStateOf<String?>(null) }
    var libraryRequest by remember { mutableIntStateOf(0) }
    LaunchedEffect(widgetDestination) {
        val destination = widgetDestination ?: return@LaunchedEffect
        when {
            destination == "library" || destination == "favourites" || destination.startsWith("local:") -> {
                requestedLibrary = destination
                libraryRequest++
                searchViewModel.closeFullScreen()
                handleTabClick(3)
            }
            destination == "player" -> if (currentSong != null) searchViewModel.openFullScreen()
        }
        consumeDestination()
    }

    LaunchedEffect(selectedTab) {
        withFrameNanos {
            tabTimingTracker.onFirstFrameIfPending(selectedTab)
        }
    }
    val sharedBackdrop = rememberLayerBackdrop {
        drawRect(rootBackgroundColor)
        drawContent()
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val spokenText = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spokenText.isNotBlank()) {
                focusManager.clearFocus()
                searchViewModel.onSearchQueryChanged(spokenText)
                searchViewModel.clearSuggestions()
                searchViewModel.searchYouTube(spokenText)
            }
        }
    }

    var isBottomDockCollapsed by remember { mutableStateOf(false) }
    var fullScreenOpenGeneration by remember { mutableIntStateOf(0) }
    val hasLoadedSong by rememberUpdatedState(currentSong != null)

    LaunchedEffect(isFullScreenOpen) {
        if (isFullScreenOpen) {
            fullScreenOpenGeneration++
        }
    }

    // Always expand when switching tabs or if no song is loaded
    LaunchedEffect(selectedTab, currentSong == null) {
        isBottomDockCollapsed = false
    }

    val dockScrollConnection = remember {
        var accumulatedDy = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!hasLoadedSong) {
                    isBottomDockCollapsed = false
                    accumulatedDy = 0f
                    return Offset.Zero
                }
                val dy = available.y
                // Reset accumulator on direction reversal for crisp responsiveness
                if ((dy < 0f && accumulatedDy > 0f) || (dy > 0f && accumulatedDy < 0f)) {
                    accumulatedDy = 0f
                }
                accumulatedDy += dy
                if (accumulatedDy < -36f && !isBottomDockCollapsed) {
                    isBottomDockCollapsed = true
                    accumulatedDy = 0f
                } else if (accumulatedDy > 24f && isBottomDockCollapsed) {
                    isBottomDockCollapsed = false
                    accumulatedDy = 0f
                }
                return Offset.Zero
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(errorMessage) {
        val msg = errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            searchViewModel.clearError()
        }
    }

    GlassBackdrop(
        thumbnailUrl = currentSong?.thumbnailUrl,
        isPlaying = isPlaying
    ) {
        val isDark = LocalMeowsicDarkTheme.current

        CompositionLocalProvider(
            LocalMeowsicLiquidGlassEnabled provides liquidGlassEnabled,
            LocalMeowsicGlassVariant provides glassVariant,
            LocalMeowsicTrackActionSheetHost provides trackActionSheetController
        ) {
            // Sibling 1: Main Tab Screens (only screen content recorded into the single shared backdrop)
            // Lowest-priority back handler: idle Search, idle Podcast, or root Library switches to Home
            BackHandler(enabled = selectedTab != 0 && !isFullScreenOpen) {
                handleTabClick(0)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(dockScrollConnection)
                    .background(rootBackgroundColor)
                    .layerBackdrop(sharedBackdrop)
            ) {
                val tabStateHolder = rememberSaveableStateHolder()
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val goingRight = targetState > initialState
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) {
                            if (goingRight) it / 4 else -it / 4
                        }).togetherWith(
                            fadeOut(tween(180)) + slideOutHorizontally(tween(240)) {
                                if (goingRight) -it / 4 else it / 4
                            }
                        )
                    },
                    label = "mainTabSlideTransition"
                ) { tabIndex ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(rootBackgroundColor)
                    ) {
                        tabStateHolder.SaveableStateProvider(key = tabIndex) {
                            when (tabIndex) {
                                0 -> HomeScreen(
                                    searchViewModel = searchViewModel,
                                    libraryViewModel = libraryViewModel,
                                    homeChrome = homeChrome,
                                    listState = homeListState,
                                    onNavigateToSearch = { handleTabClick(1) },
                                    onNavigateToLibrary = { handleTabClick(3) }
                                )
                                1 -> SearchScreen(
                                    viewModel = searchViewModel,
                                    libraryViewModel = libraryViewModel,
                                    idleListState = searchListState,
                                    onSeeAllOpenChanged = { isSearchSeeAllOpen = it }
                                )
                                2 -> PodcastScreen(
                                    onPlayEpisode = { episode, showQueue ->
                                        val episodeSong = episode.toPlayableSong()
                                        val queueSongs = if (showQueue.isNotEmpty()) {
                                            showQueue.map { it.toPlayableSong() }
                                        } else {
                                            listOf(episodeSong)
                                        }
                                        val startIdx = queueSongs.indexOfFirst { it.id == episodeSong.id }.coerceAtLeast(0)
                                        searchViewModel.playSong(
                                            song = episodeSong,
                                            playlist = queueSongs,
                                            startIndex = startIdx,
                                            preservePlaylistContext = false,
                                            recordToMusicHistory = false
                                        )
                                    }
                                )
                                3 -> key(libraryRequest) {
                                    LibraryScreen(
                                        searchViewModel = searchViewModel,
                                        listState = libraryListState,
                                        initialCollection = requestedLibrary
                                    )
                                    LaunchedEffect(libraryRequest) { requestedLibrary = null }
                                }
                            }
                        }
                    }
                }
            }

            // Sibling 2: Status Bar Scrim + Floating Top Glass Chrome (samples sharedBackdrop cleanly)
            if (!isFullScreenOpen) {
                StatusBarScrim(modifier = Modifier.align(Alignment.TopCenter))

                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
                            .togetherWith(
                                fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing))
                            )
                    },
                    label = "topGlassChromeTransition"
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> if (homeChrome.showFloatingTopBar) {
                            MeowsicHomeTopGlassBar(
                                backdrop = sharedBackdrop,
                                accountAvatarUrl = accountState.avatarUrl.takeIf { accountState.isLoggedIn },
                                onProfileClick = homeChrome.onOpenProfile,
                                onSettingsClick = homeChrome.onOpenSettings,
                                onSearchClick = { handleTabClick(1) }
                            )
                        }
                        1 -> if (!isSearchSeeAllOpen) {
                            MeowsicSearchTopGlassBar(
                                backdrop = sharedBackdrop,
                                query = searchQuery,
                                isFocused = isSearchFocused,
                                onFocusChanged = { focused -> searchViewModel.setSearchFocused(focused) },
                                onCancelClick = {
                                    focusManager.clearFocus()
                                    searchViewModel.setSearchFocused(false)
                                    searchViewModel.onSearchQueryChanged("")
                                },
                                onQueryChange = { searchViewModel.onSearchQueryChanged(it) },
                                onSearch = {
                                    focusManager.clearFocus()
                                    searchViewModel.setSearchFocused(false)
                                    searchViewModel.clearSuggestions()
                                    searchViewModel.searchYouTube(searchQuery)
                                },
                                onVoiceClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Music, Artists, Albums...")
                                    }
                                    runCatching {
                                        voiceSearchLauncher.launch(intent)
                                    }.onFailure {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Voice search is unavailable on this device")
                                        }
                                    }
                                },
                                onClear = { searchViewModel.onSearchQueryChanged("") }
                            )
                        }
                    }
                }
            }

            // Sibling 3: Continuous Squeeze-and-Align Morphing MiniPlayer + Elastic 3-Tab Bottom Nav Bar
            val showCollapsedSingleRow = isBottomDockCollapsed && currentSong != null

            AnimatedVisibility(
                visible = !isFullScreenOpen && homeChrome.currentRoute != "spotify_login",
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(200)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(200)
                ) + fadeOut(tween(150))
            ) {
                MeowsicMorphingDockLayout(
                    isExpanded = !isBottomDockCollapsed,
                    showMiniPlayer = currentSong != null,
                    isCompactMode = compactNavMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = BarSize.SideMargin)
                        .padding(bottom = BarSize.BottomExtra),
                    navBarContent = { fullBarWidth, expandedBarHeight, foldedSize ->
                        MeowsicThreeTabGlassBar(
                            selectedIndex = selectedTab,
                            fullBarWidth = fullBarWidth,
                            expandedBarHeight = expandedBarHeight,
                            foldedSize = foldedSize,
                            isCompactMode = compactNavMode,
                            isExpanded = !isBottomDockCollapsed || currentSong == null,
                            backdrop = sharedBackdrop,
                            thumbState = tabThumbState,
                            onTouchDown = { tabTimingTracker.onTouchDown(it) },
                            onExpandClick = { isBottomDockCollapsed = false },
                            onSelectTab = handleTabClick
                        )
                    },
                    miniPlayerContent = {
                        MiniPlayer(
                            viewModel = searchViewModel,
                            backdrop = sharedBackdrop,
                            modifier = Modifier.fillMaxSize(),
                            onOpenFullScreen = { searchViewModel.openFullScreen() }
                        )
                    }
                )
            }

            // Sibling 4: In-Window Track 3-Dot Action Sheet Overlay
            val activeTrackSheet = trackActionSheetController.activeRequest
            MeowsicTrackActionSheetOverlay(
                song = activeTrackSheet?.song,
                isFavourite = activeTrackSheet?.isFavourite == true,
                isDownloaded = activeTrackSheet?.isDownloaded == true,
                isLiquidGlassEnabled = liquidGlassEnabled,
                canRemoveFromPlaylist = activeTrackSheet?.canRemoveFromPlaylist == true,
                liquidGlassSheetModifier = { mod, _ ->
                    mod.liquidGlassSheet(
                        backdrop = sharedBackdrop,
                        enabled = liquidGlassEnabled,
                        isDark = isDark,
                        cornerRadius = 32.dp
                    )
                },
                onDismiss = {
                    val dismissing = trackActionSheetController.activeRequest
                    trackActionSheetController.dismiss()
                    dismissing?.onDismiss?.invoke()
                },
                onToggleFavourite = { s -> activeTrackSheet?.onToggleFavourite?.invoke(s) },
                onDownloadClick = { s -> activeTrackSheet?.onDownloadClick?.invoke(s) },
                onAddToPlaylistClick = { s -> activeTrackSheet?.onAddToPlaylistClick?.invoke(s) },
                onPlayNextClick = { s -> activeTrackSheet?.onPlayNextClick?.invoke(s) },
                onAddToQueueClick = { s -> activeTrackSheet?.onAddToQueueClick?.invoke(s) },
                onRemoveFromPlaylistClick = activeTrackSheet?.onRemoveFromPlaylistClick
            )

            // Sibling 3: Meowsic Unified FullScreenPlayer Sheet Overlay
            // Registered after tabs (so it beats Search/Podcast/Library) and respects TrackActionSheet above
            BackHandler(enabled = isFullScreenOpen && activeTrackSheet == null) {
                searchViewModel.closeFullScreen()
            }
            AnimatedVisibility(
                visible = isFullScreenOpen && currentSong != null,
                modifier = Modifier.fillMaxSize(),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(220)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(200))
            ) {
                key(fullScreenOpenGeneration) {
                    FullScreenPlayer(
                        viewModel = searchViewModel,
                        onDismiss = { searchViewModel.closeFullScreen() },
                        onOpenArtist = { name, channelId, thumbUrl ->
                            searchViewModel.closeFullScreen()
                            if (!channelId.isNullOrBlank() && channelId.startsWith("UC")) {
                                handleTabClick(0)
                                homeViewModel.openArtist(
                                    CircularArtistUi(
                                        id = channelId,
                                        name = name,
                                        avatarUrl = thumbUrl.orEmpty()
                                    )
                                )
                            } else {
                                handleTabClick(1)
                                searchViewModel.onSearchQueryChanged(name)
                                searchViewModel.clearSuggestions()
                                searchViewModel.searchYouTube(name)
                            }
                        }
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = if (currentSong != null && !showCollapsedSingleRow) 168.dp else 96.dp,
                        start = 16.dp,
                        end = 16.dp
                    )
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }

            when {
                remoteCheck?.update != null -> {
                    MeowsicUpdateDialog(
                        updateInfo = remoteCheck!!.update!!,
                        onDismiss = { remoteCheck = remoteCheck?.copy(update = null) }
                    )
                }
                remoteCheck?.announcement != null -> {
                    MeowsicAnnouncementDialog(
                        announcement = remoteCheck!!.announcement!!,
                        onDismiss = { remoteCheck = remoteCheck?.copy(announcement = null) }
                    )
                }
            }
        }
    }
}

@Composable
fun MeowsicThreeTabGlassBar(
    selectedIndex: Int,
    fullBarWidth: Dp,
    expandedBarHeight: Dp = BarSize.NavHeight,
    foldedSize: Dp = BarSize.MiniHeight,
    isCompactMode: Boolean = false,
    isExpanded: Boolean,
    backdrop: Backdrop,
    thumbState: TabThumbState,
    onTouchDown: (Int) -> Unit,
    onExpandClick: () -> Unit,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMeowsicDarkTheme.current
    val isMonochrome = LocalMeowsicMonochromeTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val haptic = LocalHapticFeedback.current

    val barShape = RoundedCornerShape(percent = 50)
    val activeAccent = if (isMonochrome) MaterialTheme.colorScheme.onSurface else MeowsicNavTokens.AppleRed

    val podcastIcon = ImageVector.vectorResource(R.drawable.ic_meowsic_podcast)
    val libraryIcon = ImageVector.vectorResource(R.drawable.ic_meowsic_library)
    val items = remember(podcastIcon, libraryIcon) {
        listOf(
            NavItemUi("Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavItemUi("Search", Icons.Rounded.Search, Icons.Rounded.Search),
            NavItemUi("Podcast", podcastIcon, podcastIcon),
            NavItemUi("Library", libraryIcon, libraryIcon),
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Expanded Draggable-Lens Liquid Glass Nav Bar (unclipped at rest so 1.4x thumb overlaps smoothly;
        //    only clips & fades while morphing into the folded circle)
        Box(
            modifier = Modifier
                .matchParentSize()
                .meowsicUnfoldingTabs(fullBarWidth, barShape, foldedSize)
        ) {
            Box(
                modifier = Modifier
                    .wrapContentSize(Alignment.CenterStart, unbounded = true)
                    .size(fullBarWidth, expandedBarHeight)
            ) {
                if (DetachedSearch) {
                    DetachedSearchGlassNavRow(
                        backdrop = backdrop,
                        items = items,
                        selectedTab = selectedIndex,
                        onSelectTab = onSelectTab,
                        height = expandedBarHeight,
                        showLabels = !isCompactMode,
                        modifier = Modifier.fillMaxWidth(),
                        thumbState = thumbState,
                        onTouchDown = onTouchDown,
                    )
                } else {
                    GlassNavBar(
                        backdrop = backdrop,
                        items = items,
                        selectedIndex = selectedIndex,
                        onSelect = onSelectTab,
                        height = expandedBarHeight,
                        showLabels = !isCompactMode,
                        modifier = Modifier.fillMaxWidth(),
                        thumbState = thumbState,
                        onTouchDown = onTouchDown,
                    )
                }
            }
        }

        // 2. Folded Active-Tab Circle (only placed when collapsed/collapsing -> 0 stacked glass layers when expanded)
        val activeTabItem = items[selectedIndex.coerceIn(0, items.lastIndex)]
        val circleInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .matchParentSize()
                .meowsicFoldedCircle(fullBarWidth, foldedSize)
                .liquidGlassIconButton(
                    backdrop = backdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    lensHeight = 10.dp,
                    lensAmount = 20.dp,
                )
                .liquidInteractivePress(enabled = liquidGlassEnabled && !isExpanded)
                .then(
                    if (!isExpanded) {
                        Modifier.clickable(
                            interactionSource = circleInteraction,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpandClick()
                            }
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            MeowsicNavTabIcon(
                imageVector = activeTabItem.icon,
                contentDescription = "Expand navigation",
                tint = activeAccent,
                iconSize = BarSize.IconSize
            )
        }
    }
}

@Composable
private fun MeowsicHomeTopGlassBar(
    backdrop: Backdrop,
    accountAvatarUrl: String?,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearchClick: () -> Unit,
) {
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val iconTint = if (isDark) MeowsicNavTokens.TextPrimary else MeowsicNavTokens.LightTextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
            .height(50.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .liquidGlassIconButton(
                    backdrop = backdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    lensHeight = Glass.TopButtonLensHeight,
                    lensAmount = Glass.TopButtonLensAmount,
                )
                .liquidInteractivePress(enabled = liquidGlassEnabled)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            if (!accountAvatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = accountAvatarUrl,
                    contentDescription = "Account Profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Account Profile",
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .height(44.dp)
                .liquidGlassPill(
                    backdrop = backdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    lensHeight = Glass.TopButtonLensHeight,
                    lensAmount = Glass.TopButtonLensAmount,
                )
                .liquidInteractivePress(enabled = liquidGlassEnabled)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = MeowsicSettingsIcon,
                    contentDescription = "Settings",
                    tint = iconTint,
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
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MeowsicSearchTopGlassBar(
    backdrop: Backdrop,
    query: String,
    isFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onCancelClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onVoiceClick: () -> Unit,
    onClear: () -> Unit,
) {
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val primaryInk = if (isDark) MeowsicNavTokens.TextPrimary else MeowsicNavTokens.LightTextPrimary
    val secondaryInk = if (isDark) MeowsicNavTokens.TextSecondary else MeowsicNavTokens.LightTextSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .liquidGlassPill(
                    backdrop = backdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                    blurRadius = Glass.SearchBarBlurRadius,
                    scrim = Glass.searchBarScrim(isDark = isDark),
                )
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = secondaryInk,
                modifier = Modifier.size(22.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search Music, Artists, Albums...",
                        color = secondaryInk,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = primaryInk,
                        fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                )
            }

            if (query.isNotBlank()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = primaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (isFocused && query.isBlank()) {
            Text(
                text = "Cancel",
                color = Color(0xFFFF3B57),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCancelClick)
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            )
        } else if (query.isBlank()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .liquidGlassIconButton(
                        backdrop = backdrop,
                        enabled = liquidGlassEnabled,
                        isDark = isDark,
                    )
                    .liquidInteractivePress(enabled = liquidGlassEnabled)
                    .clip(CircleShape)
                    .clickable(onClick = onVoiceClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice search",
                    tint = primaryInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
