package com.surya.meowsic.presentation.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.surya.meowsic.BuildConfig
import com.surya.meowsic.MeowsicHomeChromeBridge
import com.surya.meowsic.data.audio.MeowsicEqPresets
import com.surya.meowsic.data.audio.MeowsicEqualizerEngine
import com.surya.meowsic.data.canvas.SpotifyAuthStore
import com.surya.meowsic.data.import.SpotifyImportProgress
import com.surya.meowsic.data.import.SpotifyPlaylistImporter
import com.surya.meowsic.data.import.YouTubeImportProgress
import com.surya.meowsic.data.import.YouTubePlaylistImporter
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.preferences.MeowsicDownloadQuality
import com.surya.meowsic.data.update.MeowsicRemoteCheckResult
import com.surya.meowsic.data.update.MeowsicUpdateManager
import com.surya.meowsic.presentation.components.MeowsicAnnouncementDialog
import com.surya.meowsic.presentation.components.MeowsicUpdateDialog
import com.surya.meowsic.presentation.player.MeowsicSimpleUiPreferences
import com.surya.meowsic.presentation.player.MeowsicSimpleUiVariant
import com.surya.meowsic.presentation.player.MeowsicSliderPreferences
import com.surya.meowsic.presentation.player.MeowsicSliderStyle
import com.surya.meowsic.presentation.player.MeowsicSliderStyleDialog
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.presentation.search.SleepTimerUiState
import com.surya.meowsic.presentation.settings.MeowsicEqualizerScreen
import com.surya.meowsic.presentation.settings.MeowsicThemeAndColoursScreen
import com.surya.meowsic.ui.glass.GlassDebugScreen
import com.surya.meowsic.ui.glass.MeowsicGlassPreferences
import com.surya.meowsic.ui.screens.MeowsicSpotifyLoginScreen
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.MeowsicThemeManager
import com.surya.meowsic.ui.theme.barsBottomPadding
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.util.MeowsicDisplayRefreshHelper
import kotlinx.coroutines.launch

/**
 * Meowsic Settings Gear Icon Vector
 */
val MeowsicSettingsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MeowsicSettings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.White),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero
        ) {
            moveTo(10.83f, 22f)
            quadTo(10.15f, 22f, 9.66f, 21.55f)
            reflectiveQuadTo(9.08f, 20.45f)
            lineTo(8.85f, 18.8f)
            quadTo(8.53f, 18.68f, 8.24f, 18.5f)
            reflectiveQuadTo(7.68f, 18.13f)
            lineTo(6.13f, 18.77f)
            quadTo(5.5f, 19.05f, 4.88f, 18.83f)
            reflectiveQuadTo(3.9f, 18.02f)
            lineTo(2.73f, 15.98f)
            quadTo(2.38f, 15.4f, 2.53f, 14.75f)
            reflectiveQuadTo(3.2f, 13.68f)
            lineToRelative(1.33f, -1f)
            quadTo(4.5f, 12.5f, 4.5f, 12.34f)
            quadToRelative(0f, -0.16f, 0f, -0.34f)
            reflectiveQuadToRelative(0f, -0.34f)
            reflectiveQuadTo(4.53f, 11.33f)
            lineToRelative(-1.33f, -1f)
            quadTo(2.68f, 9.9f, 2.53f, 9.25f)
            reflectiveQuadTo(2.73f, 8.02f)
            lineTo(3.9f, 5.97f)
            quadTo(4.25f, 5.4f, 4.88f, 5.18f)
            reflectiveQuadTo(6.13f, 5.22f)
            lineTo(7.68f, 5.88f)
            quadTo(7.95f, 5.68f, 8.25f, 5.5f)
            reflectiveQuadTo(8.85f, 5.2f)
            lineTo(9.08f, 3.55f)
            quadTo(9.18f, 2.9f, 9.66f, 2.45f)
            reflectiveQuadTo(10.83f, 2f)
            horizontalLineToRelative(2.35f)
            quadToRelative(0.68f, 0f, 1.16f, 0.45f)
            reflectiveQuadToRelative(0.59f, 1.1f)
            lineTo(15.15f, 5.2f)
            quadToRelative(0.33f, 0.13f, 0.61f, 0.3f)
            reflectiveQuadToRelative(0.56f, 0.38f)
            lineTo(17.88f, 5.22f)
            quadTo(18.5f, 4.95f, 19.13f, 5.18f)
            reflectiveQuadToRelative(0.98f, 0.8f)
            lineToRelative(1.18f, 2.05f)
            quadToRelative(0.35f, 0.58f, 0.2f, 1.23f)
            reflectiveQuadTo(20.8f, 10.33f)
            lineToRelative(-1.32f, 1f)
            quadToRelative(0.02f, 0.18f, 0.02f, 0.34f)
            reflectiveQuadToRelative(0f, 0.34f)
            reflectiveQuadToRelative(0f, 0.34f)
            reflectiveQuadToRelative(-0.05f, 0.34f)
            lineToRelative(1.32f, 1f)
            quadToRelative(0.52f, 0.43f, 0.68f, 1.08f)
            reflectiveQuadToRelative(-0.2f, 1.22f)
            lineToRelative(-1.2f, 2.05f)
            quadToRelative(-0.35f, 0.58f, -0.98f, 0.8f)
            reflectiveQuadTo(17.83f, 18.77f)
            lineToRelative(-1.5f, -0.65f)
            quadToRelative(-0.27f, 0.2f, -0.57f, 0.38f)
            reflectiveQuadToRelative(-0.6f, 0.3f)
            lineToRelative(-0.22f, 1.65f)
            quadToRelative(-0.1f, 0.65f, -0.59f, 1.1f)
            reflectiveQuadTo(13.18f, 22f)
            horizontalLineTo(10.83f)
            close()
            moveToRelative(1.22f, -6.5f)
            quadToRelative(1.45f, 0f, 2.47f, -1.03f)
            reflectiveQuadTo(15.55f, 12f)
            reflectiveQuadTo(14.53f, 9.52f)
            reflectiveQuadTo(12.05f, 8.5f)
            quadToRelative(-1.47f, 0f, -2.49f, 1.02f)
            reflectiveQuadTo(8.55f, 12f)
            reflectiveQuadToRelative(1.01f, 2.47f)
            reflectiveQuadToRelative(2.49f, 1.03f)
            close()
        }
    }.build()
}

private val SettingGroupShape = RoundedCornerShape(20.dp)
private val SettingRowPaddingHorizontal = 16.dp
private val SettingDividerThickness = 0.5.dp

@Composable
fun MeowsicSettingGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            ),
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SettingRowPaddingHorizontal,
                end = SettingRowPaddingHorizontal,
                bottom = 8.dp
            )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SettingGroupShape)
                .background(colorScheme.surfaceContainer)
                .drawWithContent {
                    clipRect(top = SettingDividerThickness.toPx()) {
                        this@drawWithContent.drawContent()
                    }
                },
            content = content
        )
    }
}

@Composable
fun MeowsicSettingItem(
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    switch: Pair<Boolean, (Boolean) -> Unit>? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val dividerColor = colorScheme.outlineVariant.copy(alpha = 0.35f)
    Box(
        modifier = Modifier
            .drawBehind {
                val y = SettingDividerThickness.toPx() / 2f
                val inset = SettingRowPaddingHorizontal.toPx()
                val rtl = layoutDirection == LayoutDirection.Rtl
                drawLine(
                    color = dividerColor,
                    start = Offset(if (rtl) 0f else inset, y),
                    end = Offset(if (rtl) size.width - inset else size.width, y),
                    strokeWidth = SettingDividerThickness.toPx()
                )
            }
            .then(if (onClick != null && enabled) Modifier.clickable { onClick() } else Modifier)
            .alpha(if (enabled) 1f else 0.48f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = SettingRowPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            if (switch != null) {
                Spacer(Modifier.width(12.dp))
                Switch(
                    modifier = Modifier.wrapContentWidth(),
                    checked = switch.first,
                    enabled = enabled,
                    onCheckedChange = { if (enabled) switch.second(it) }
                )
            }
        }
    }
}

@Composable
fun MeowsicSettingScreen(
    searchViewModel: SearchViewModel = viewModel(),
    homeChrome: MeowsicHomeChromeBridge? = null,
    onBack: () -> Unit
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val currentSong by searchViewModel.currentSong.collectAsState()
    val sleepTimerState by searchViewModel.sleepTimerState.collectAsState()
    val liquidGlassEnabled by MeowsicGlassPreferences.enabled.collectAsState()
    val glassVariant by MeowsicGlassPreferences.glassVariant.collectAsState()
    val currentSliderStyle by MeowsicSliderPreferences.style.collectAsState()
    val simpleUiEnabled by MeowsicSimpleUiPreferences.enabled.collectAsState()
    val simpleUiVariant by MeowsicSimpleUiPreferences.variant.collectAsState()
    val compactNavMode by MeowsicAppearancePrefs.compactNavMode.collectAsState()
    val highRefreshRate by MeowsicAppearancePrefs.highRefreshRate.collectAsState()
    val downloadQuality by MeowsicAppearancePrefs.downloadQuality.collectAsState()
    val themeConfig by MeowsicThemeManager.config.collectAsState()
    val eqState by MeowsicEqualizerEngine.state.collectAsState()

    var showSliderStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showDownloadQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showSpotifyLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var activeSubScreen by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var manualRemoteCheck by remember { mutableStateOf<MeowsicRemoteCheckResult?>(null) }

    val context = LocalContext.current
    val spotifyAuthStore = remember(context) { SpotifyAuthStore(context) }
    val isSpotifyLoggedIn by spotifyAuthStore.isLoggedIn.collectAsState()
    val isCanvasEnabled by spotifyAuthStore.canvasEnabled.collectAsState()
    val isAnimatedArtworkEnabled by spotifyAuthStore.animatedArtworkEnabled.collectAsState()
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val screenBackdrop = rememberLayerBackdrop()

    SideEffect {
        homeChrome?.currentRoute = activeSubScreen
    }
    DisposableEffect(homeChrome) {
        onDispose {
            homeChrome?.currentRoute = null
        }
    }

    LaunchedEffect(Unit) {
        MeowsicSliderPreferences.init(context)
        MeowsicSimpleUiPreferences.init(context)
        MeowsicAppearancePrefs.init(context)
        MeowsicThemeManager.init(context)
        MeowsicEqualizerEngine.init(context)
    }

    when (activeSubScreen) {
        "equalizer" -> {
            MeowsicEqualizerScreen(onBack = { activeSubScreen = null })
            return
        }
        "theme_colours" -> {
            MeowsicThemeAndColoursScreen(onBack = { activeSubScreen = null })
            return
        }
        "spotify_login" -> {
            MeowsicSpotifyLoginScreen(
                onLoginSuccess = { cookie ->
                    spotifyAuthStore.saveSpDc(cookie)
                    activeSubScreen = null
                },
                onBack = { activeSubScreen = null }
            )
            return
        }
        "glass_debug" -> {
            if (BuildConfig.DEBUG) {
                GlassDebugScreen(onBack = { activeSubScreen = null })
                return
            } else {
                activeSubScreen = null
            }
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(screenBackdrop)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = statusBarTop + 8.dp,
                bottom = barsBottomPadding(currentSong != null)
            )
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 52.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = colorScheme.onBackground
                    )
                }
            }

            item {
                MeowsicSettingGroup(title = "Updates") {
                    MeowsicSettingItem(
                        title = "Check for updates",
                        subtitle = when {
                            isCheckingUpdate -> "Checking for updates…"
                            updateStatusMessage != null -> updateStatusMessage!!
                            else -> "v${BuildConfig.VERSION_NAME}"
                        },
                        onClick = if (isCheckingUpdate) {
                            null
                        } else {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isCheckingUpdate = true
                                updateStatusMessage = null
                                scope.launch {
                                    val result = MeowsicUpdateManager.checkRemote(
                                        context = context,
                                        isManualCheck = true
                                    )
                                    isCheckingUpdate = false
                                    when {
                                        result.update != null || result.announcement != null -> {
                                            manualRemoteCheck = result
                                        }
                                        else -> {
                                            val upToDateMsg = "You're on the latest version (v${BuildConfig.VERSION_NAME})"
                                            updateStatusMessage = upToDateMsg
                                            Toast.makeText(context, upToDateMsg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }

            item {
                MeowsicSettingGroup(title = "Appearance") {
                    MeowsicSettingItem(
                        title = "Theme & Colours",
                        subtitle = buildString {
                            append(themeConfig.mode.label)
                            if (themeConfig.dynamicColor) append(" • Dynamic")
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeSubScreen = "theme_colours"
                        }
                    )
                    MeowsicSettingItem(
                        title = "Compact Mode",
                        subtitle = "Hide navigation bar labels and use a slimmer icon-only bar",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicAppearancePrefs.setCompactNavMode(context, !compactNavMode)
                        },
                        switch = compactNavMode to { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicAppearancePrefs.setCompactNavMode(context, enabled)
                        }
                    )
                    MeowsicSettingItem(
                        title = "Enable high refresh rate",
                        subtitle = "Force the display to run at the highest supported refresh rate (e.g. 120Hz)",
                        onClick = {
                            val next = !highRefreshRate
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicAppearancePrefs.setHighRefreshRate(context, next)
                            (context as? Activity)?.let { MeowsicDisplayRefreshHelper.apply(it, next) }
                        },
                        switch = highRefreshRate to { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicAppearancePrefs.setHighRefreshRate(context, enabled)
                            (context as? Activity)?.let { MeowsicDisplayRefreshHelper.apply(it, enabled) }
                        }
                    )
                    if (BuildConfig.DEBUG) {
                        MeowsicSettingItem(
                            title = "Liquid Glass Debug",
                            subtitle = "Inspect refraction, blur, lens & rim over high-contrast stripes",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSubScreen = "glass_debug"
                            }
                        )
                    }
                }
            }

            item {
                MeowsicSettingGroup(title = "Spotify") {
                    MeowsicSettingItem(
                        title = if (isSpotifyLoggedIn) "Log out of Spotify" else "Log in to Spotify",
                        subtitle = if (isSpotifyLoggedIn) {
                            "Connected • Tap to disconnect Spotify"
                        } else {
                            "Log in for Spotify Canvas and more"
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isSpotifyLoggedIn) {
                                showSpotifyLogoutDialog = true
                            } else {
                                activeSubScreen = "spotify_login"
                            }
                        }
                    )
                    MeowsicSettingItem(
                        title = "Enable Canvas",
                        subtitle = "Show looping Spotify Canvas videos in Now Playing. No account needed.",
                        enabled = true,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            spotifyAuthStore.setCanvasEnabled(!isCanvasEnabled)
                        },
                        switch = isCanvasEnabled to { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            spotifyAuthStore.setCanvasEnabled(checked)
                        }
                    )
                    MeowsicSettingItem(
                        title = "Animated Artwork",
                        subtitle = "Play the album's animated cover instead of a Canvas. No account needed. Albums without one keep the still cover.",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            spotifyAuthStore.setAnimatedArtworkEnabled(!isAnimatedArtworkEnabled)
                        },
                        switch = isAnimatedArtworkEnabled to { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            spotifyAuthStore.setAnimatedArtworkEnabled(checked)
                        }
                    )
                }
            }

            item {
                MeowsicSettingGroup(title = "Audio & Downloads") {
                    val activePresetLabel = eqState.activeAutoEqName
                        ?: MeowsicEqPresets.ALL.firstOrNull { it.id == eqState.activePresetId }?.label
                        ?: "Custom"
                    MeowsicSettingItem(
                        title = "Equalizer",
                        subtitle = if (eqState.enabled) {
                            "Enabled • $activePresetLabel"
                        } else {
                            "Adjust frequencies, presets and AutoEQ"
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeSubScreen = "equalizer"
                        }
                    )
                    MeowsicSettingItem(
                        title = "Download quality",
                        subtitle = downloadQuality.displayLabel,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showDownloadQualityDialog = true
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                BackgroundPlaybackBatteryCard()
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassAppearanceCard(
                    enabled = liquidGlassEnabled,
                    selectedVariant = glassVariant,
                    onToggle = { newValue ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MeowsicGlassPreferences.setEnabled(context, newValue)
                    },
                    onSelectVariant = { variant ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MeowsicGlassPreferences.setGlassVariant(context, variant)
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                PlayerSliderStyleCard(
                    currentStyle = currentSliderStyle,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSliderStyleDialog = true
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                SimpleUiThemeCard(
                    enabled = simpleUiEnabled,
                    selectedVariant = simpleUiVariant,
                    onToggle = { newValue ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MeowsicSimpleUiPreferences.setEnabled(context, newValue)
                    },
                    onSelectVariant = { variant ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MeowsicSimpleUiPreferences.setVariant(context, variant)
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                SleepTimerCard(
                    sleepTimerState = sleepTimerState,
                    onStartTimer = { mins -> searchViewModel.startSleepTimer(mins) },
                    onStartEndOfTrack = { searchViewModel.startSleepTimerEndOfTrack() },
                    onAddFiveMinutes = { searchViewModel.addFiveMinutesToSleepTimer() },
                    onCancelTimer = { searchViewModel.cancelSleepTimer() }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                SpotifyImportCard()
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                YouTubePlaylistImportCard()
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "©2026 Meowsic v${BuildConfig.VERSION_NAME}\nsiddharth-dev",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }
        }

        // Sibling Floating 42.dp Liquid Glass Back Button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp)
                .size(42.dp)
                .liquidGlassIconButton(
                    backdrop = screenBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                )
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }

        if (showSliderStyleDialog) {
            MeowsicSliderStyleDialog(
                currentStyle = currentSliderStyle,
                onSelect = { style ->
                    MeowsicSliderPreferences.setStyle(context, style)
                    showSliderStyleDialog = false
                },
                onDismiss = { showSliderStyleDialog = false }
            )
        }

        if (showDownloadQualityDialog) {
            MeowsicDownloadQualityDialog(
                currentQuality = downloadQuality,
                onDismiss = { showDownloadQualityDialog = false },
                onConfirm = { chosen ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    MeowsicAppearancePrefs.setDownloadQuality(context, chosen)
                    showDownloadQualityDialog = false
                }
            )
        }

        if (showSpotifyLogoutDialog) {
            AlertDialog(
                onDismissRequest = { showSpotifyLogoutDialog = false },
                containerColor = colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = "Log out of Spotify?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "This removes your saved Spotify session cookie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            spotifyAuthStore.logout()
                            showSpotifyLogoutDialog = false
                        }
                    ) {
                        Text("Log out", color = MeowsicNavTokens.AppleRed, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSpotifyLogoutDialog = false }) {
                        Text("Cancel", color = colorScheme.onSurfaceVariant)
                    }
                }
            )
        }

        when {
            manualRemoteCheck?.update != null -> {
                MeowsicUpdateDialog(
                    updateInfo = manualRemoteCheck!!.update!!,
                    onDismiss = { manualRemoteCheck = manualRemoteCheck?.copy(update = null) }
                )
            }
            manualRemoteCheck?.announcement != null -> {
                MeowsicAnnouncementDialog(
                    announcement = manualRemoteCheck!!.announcement!!,
                    onDismiss = { manualRemoteCheck = manualRemoteCheck?.copy(announcement = null) }
                )
            }
        }
    }
}

@Composable
fun MeowsicDownloadQualityDialog(
    currentQuality: MeowsicDownloadQuality,
    onDismiss: () -> Unit,
    onConfirm: (MeowsicDownloadQuality) -> Unit
) {
    var pendingSelection by remember(currentQuality) { mutableStateOf(currentQuality) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Download quality",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MeowsicDownloadQuality.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { pendingSelection = option }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = pendingSelection == option,
                            onClick = { pendingSelection = option }
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = option.displayLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pendingSelection) }) {
                Text("Change", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun BackgroundPlaybackBatteryCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme

    fun queryUnrestricted(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    var isUnrestricted by remember(context) { mutableStateOf(queryUnrestricted()) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isUnrestricted = queryUnrestricted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openBatterySettings = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
    }

    val activeGreen = Color(0xFF30D158)
    val accentCrimson = Color(0xFFFA243C)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = !isUnrestricted) { openBatterySettings() },
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isUnrestricted) {
                activeGreen.copy(alpha = 0.35f)
            } else {
                colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (isUnrestricted) {
                    activeGreen.copy(alpha = 0.16f)
                } else {
                    colorScheme.surfaceContainerHigh
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = "Background playback",
                        tint = if (isUnrestricted) activeGreen else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Background playback",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (isUnrestricted) {
                        "Unrestricted · Plays continuously when screen is off"
                    } else {
                        "Battery optimization active · Tap to allow unrestricted playback"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (isUnrestricted) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(activeGreen)
                )
            } else {
                Surface(
                    onClick = { openBatterySettings() },
                    shape = CircleShape,
                    color = accentCrimson
                ) {
                    Text(
                        text = "Allow",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassAppearanceCard(
    enabled: Boolean,
    selectedVariant: MeowsicGlassVariant,
    onToggle: (Boolean) -> Unit,
    onSelectVariant: (MeowsicGlassVariant) -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitle = remember(enabled, selectedVariant) {
        if (enabled) {
            "${selectedVariant.label} • ${selectedVariant.subtitle}"
        } else {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                    "Real-time GPU glass refraction across bars, player & buttons"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    "Hardware frosted glass across bars, player & buttons"
                else ->
                    "Translucent glass surfaces (full refraction requires Android 13+)"
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(!enabled) }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = if (enabled) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Liquid Glass",
                            tint = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Liquid Glass",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colorScheme.outlineVariant.copy(alpha = 0.45f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MeowsicGlassVariant.entries.forEach { variant ->
                            val isSelected = selectedVariant == variant
                            Surface(
                                onClick = { onSelectVariant(variant) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = variant.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            ),
                                            color = if (isSelected) colorScheme.primary else colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = variant.subtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) colorScheme.primary else Color.Transparent,
                                        border = if (isSelected) {
                                            null
                                        } else {
                                            BorderStroke(1.5.dp, colorScheme.outlineVariant.copy(alpha = 0.7f))
                                        },
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        if (isSelected) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = colorScheme.onPrimary,
                                                    modifier = Modifier.size(13.dp)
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
    }
}

@Composable
private fun SimpleUiThemeCard(
    enabled: Boolean,
    selectedVariant: MeowsicSimpleUiVariant,
    onToggle: (Boolean) -> Unit,
    onSelectVariant: (MeowsicSimpleUiVariant) -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitle = if (enabled) {
        selectedVariant.subtitle
    } else {
        "Switch between full-bleed immersive & classic clean player themes"
    }

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(!enabled) }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = if (enabled) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "UI theme",
                            tint = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UI theme",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colorScheme.outlineVariant.copy(alpha = 0.45f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MeowsicSimpleUiVariant.entries.forEach { variant ->
                            val isSelected = selectedVariant == variant
                            Surface(
                                onClick = { onSelectVariant(variant) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = variant.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            ),
                                            color = if (isSelected) colorScheme.primary else colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isSelected) {
                                            Surface(
                                                shape = CircleShape,
                                                color = colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "Selected",
                                                        tint = colorScheme.onPrimary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = variant.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 2,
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
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onToggle(!enabled) },
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (enabled) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = enabled,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
private fun PlayerSliderStyleCard(
    currentStyle: MeowsicSliderStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Player slider style",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Player slider style",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = currentStyle.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerCard(
    sleepTimerState: SleepTimerUiState,
    onStartTimer: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onCancelTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var customMinutesText by rememberSaveable { mutableStateOf("") }
    val canSet = customMinutesText.toIntOrNull()?.let { it in 1..720 } == true
    val onSetMinutes = {
        customMinutesText.toIntOrNull()?.let { mins ->
            if (mins in 1..720) {
                onStartTimer(mins)
                focusManager.clearFocus()
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // 1. Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = if (sleepTimerState.isActive) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerState.isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    when {
                        !sleepTimerState.isActive -> {
                            Text(
                                text = "Automatically pause playback",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        sleepTimerState.isEndOfTrackMode -> {
                            Text(
                                text = "Pauses after current song",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.primary
                            )
                        }
                        else -> {
                            val formattedTime = formatRemainingTime(sleepTimerState.remainingMillis)
                            Text(
                                text = "$formattedTime remaining",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Preset Chips Row
            Text(
                text = "PRESETS",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(15, 30, 45, 60)
                presets.forEach { mins ->
                    val isSelected = sleepTimerState.isActive &&
                        !sleepTimerState.isEndOfTrackMode &&
                        sleepTimerState.selectedMinutes == mins
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            customMinutesText = mins.toString()
                            onStartTimer(mins)
                        },
                        label = { Text("$mins min") },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colorScheme.surfaceContainerHigh,
                            labelColor = colorScheme.onSurface,
                            selectedContainerColor = colorScheme.primary,
                            selectedLabelColor = colorScheme.onPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = colorScheme.outlineVariant.copy(alpha = 0.5f),
                            selectedBorderColor = colorScheme.primary
                        )
                    )
                }

                val isEndSelected = sleepTimerState.isActive && sleepTimerState.isEndOfTrackMode
                FilterChip(
                    selected = isEndSelected,
                    onClick = { onStartEndOfTrack() },
                    label = { Text("End of track") },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colorScheme.surfaceContainerHigh,
                        labelColor = colorScheme.onSurface,
                        selectedContainerColor = colorScheme.primary,
                        selectedLabelColor = colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isEndSelected,
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        selectedBorderColor = colorScheme.primary
                    )
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. Custom Duration Typed Input
            Text(
                text = "CUSTOM TIME",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        customMinutesText = input.filter { it.isDigit() }.take(3)
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Custom minutes") },
                    placeholder = { Text("e.g. 25") },
                    suffix = { Text("min") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSet) onSetMinutes()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = colorScheme.outlineVariant,
                        focusedLabelColor = colorScheme.primary,
                        unfocusedLabelColor = colorScheme.onSurfaceVariant,
                        focusedTextColor = colorScheme.onSurface,
                        unfocusedTextColor = colorScheme.onSurface,
                        cursorColor = colorScheme.primary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )

                Button(
                    onClick = { onSetMinutes() },
                    enabled = canSet,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
                ) {
                    Text("Set", fontWeight = FontWeight.Bold)
                }
            }

            // 4. Active Controls Row
            if (sleepTimerState.isActive) {
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!sleepTimerState.isEndOfTrackMode) {
                        OutlinedButton(
                            onClick = onAddFiveMinutes,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "+5 min",
                                color = colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = onCancelTimer,
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.errorContainer,
                            contentColor = colorScheme.onErrorContainer
                        )
                    ) {
                        Text(
                            text = "Cancel Timer",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpotifyImportCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val importProgress by SpotifyPlaylistImporter.progress.collectAsState()

    var playlistUrl by rememberSaveable { mutableStateOf("") }
    val isImporting = importProgress is SpotifyImportProgress.FetchingSpotify ||
        importProgress is SpotifyImportProgress.MatchingTracks

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = Color(0xFF1DB954).copy(alpha = 0.16f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Import Spotify Playlist",
                            tint = Color(0xFF1DB954),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import Spotify Playlist",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Paste a public Spotify playlist link to add it to your Library",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // URL input
            OutlinedTextField(
                value = playlistUrl,
                onValueChange = {
                    playlistUrl = it
                    if (importProgress !is SpotifyImportProgress.Idle && !isImporting) {
                        SpotifyPlaylistImporter.resetState()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("https://open.spotify.com/playlist/...") },
                trailingIcon = {
                    if (playlistUrl.isNotBlank() && !isImporting) {
                        IconButton(onClick = {
                            playlistUrl = ""
                            SpotifyPlaylistImporter.resetState()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear",
                                tint = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                enabled = !isImporting,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF1DB954),
                    unfocusedBorderColor = colorScheme.outlineVariant,
                    focusedTextColor = colorScheme.onSurface,
                    unfocusedTextColor = colorScheme.onSurface,
                    cursorColor = Color(0xFF1DB954)
                ),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Button
            Button(
                onClick = {
                    focusManager.clearFocus()
                    scope.launch {
                        SpotifyPlaylistImporter.importPlaylist(context, playlistUrl)
                    }
                },
                enabled = playlistUrl.isNotBlank() && !isImporting,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1DB954),
                    contentColor = Color(0xFF031A0B)
                )
            ) {
                Text(
                    text = if (isImporting) "Importing..." else "Import Playlist",
                    fontWeight = FontWeight.Bold
                )
            }

            // Live progress & status area
            when (val progress = importProgress) {
                is SpotifyImportProgress.FetchingSpotify -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF1DB954),
                        trackColor = colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Reading Spotify playlist...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                is SpotifyImportProgress.MatchingTracks -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    val fraction = progress.current.toFloat() / progress.total.coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF1DB954),
                        trackColor = colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Importing \"${progress.playlistName}\": ${progress.current} / ${progress.total} tracks",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color(0xFF1DB954)
                    )
                }
                is SpotifyImportProgress.Completed -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Success",
                            tint = Color(0xFF1DB954),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Imported ${progress.importedCount} of ${progress.totalCount} songs into \"${progress.playlistName}\" (check Library)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF1DB954)
                        )
                    }
                }
                is SpotifyImportProgress.Error -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = progress.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                SpotifyImportProgress.Idle -> {
                    // Nothing to display
                }
            }
        }
    }
}

@Composable
fun YouTubePlaylistImportCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val importProgress by YouTubePlaylistImporter.progress.collectAsState()

    var playlistUrl by rememberSaveable { mutableStateOf("") }
    val isImporting = importProgress is YouTubeImportProgress.FetchingPlaylist ||
        importProgress is YouTubeImportProgress.SavingTracks

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MeowsicNavTokens.AppleRed.copy(alpha = 0.16f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Import YouTube Music Playlist",
                            tint = MeowsicNavTokens.AppleRed,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import YouTube Music Playlist",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Paste a YouTube or YouTube Music playlist link to add it to your Library",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // URL input
            OutlinedTextField(
                value = playlistUrl,
                onValueChange = {
                    playlistUrl = it
                    if (importProgress !is YouTubeImportProgress.Idle && !isImporting) {
                        YouTubePlaylistImporter.resetState()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("https://music.youtube.com/playlist?list=...") },
                trailingIcon = {
                    if (playlistUrl.isNotBlank() && !isImporting) {
                        IconButton(onClick = {
                            playlistUrl = ""
                            YouTubePlaylistImporter.resetState()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear",
                                tint = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                enabled = !isImporting,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MeowsicNavTokens.AppleRed,
                    unfocusedBorderColor = colorScheme.outlineVariant,
                    focusedTextColor = colorScheme.onSurface,
                    unfocusedTextColor = colorScheme.onSurface,
                    cursorColor = MeowsicNavTokens.AppleRed
                ),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Button
            Button(
                onClick = {
                    focusManager.clearFocus()
                    scope.launch {
                        YouTubePlaylistImporter.importPlaylist(context, playlistUrl)
                    }
                },
                enabled = playlistUrl.isNotBlank() && !isImporting,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MeowsicNavTokens.AppleRed,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (isImporting) "Importing..." else "Import Playlist",
                    fontWeight = FontWeight.Bold
                )
            }

            // Live progress & status area
            when (val progress = importProgress) {
                is YouTubeImportProgress.FetchingPlaylist -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MeowsicNavTokens.AppleRed,
                        trackColor = colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Loading YouTube Music playlist...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                is YouTubeImportProgress.SavingTracks -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    val fraction = progress.current.toFloat() / progress.total.coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MeowsicNavTokens.AppleRed,
                        trackColor = colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Saving \"${progress.playlistName}\": ${progress.current} / ${progress.total} tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                is YouTubeImportProgress.Completed -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Success",
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Imported ${progress.importedCount} songs into \"${progress.playlistName}\" (check Library)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFF81C784)
                        )
                    }
                }
                is YouTubeImportProgress.Error -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = progress.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                YouTubeImportProgress.Idle -> {
                    // Nothing to display
                }
            }
        }
    }
}

private fun formatRemainingTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
