package com.surya.meowsic.presentation.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.MeowsicThemeManager
import com.surya.meowsic.ui.theme.MeowsicThemeMode
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import kotlin.math.roundToInt

@Composable
fun MeowsicThemeAndColoursScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val themeConfig by MeowsicThemeManager.config.collectAsState()
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val screenBackdrop = rememberLayerBackdrop()

    val isMonochrome = themeConfig.mode == MeowsicThemeMode.MONOCHROME ||
        themeConfig.mode == MeowsicThemeMode.MONOCHROME_OLED
    val canUseDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isMonochrome

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(screenBackdrop)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 128.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, top = 12.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Theme & Colours",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = colorScheme.onBackground
                )
            }

            // 1. Theme Mode 2x3 Grid
            Text(
                text = "THEME MODE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            val rows = MeowsicThemeMode.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowModes.forEach { mode ->
                            val selected = themeConfig.mode == mode
                            ThemeModeCard(
                                mode = mode,
                                selected = selected,
                                activeAccent = colorScheme.primary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    MeowsicThemeManager.setMode(context, mode)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 2. Colour Palette Card
            Text(
                text = "COLOUR PALETTE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dynamic",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when {
                                    isMonochrome -> "Disabled in Monochrome mode"
                                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> "Requires Android 12 or newer"
                                    else -> "Match your device wallpaper colours"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = themeConfig.dynamicColor && canUseDynamic,
                            enabled = canUseDynamic,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MeowsicThemeManager.setDynamic(context, enabled)
                            }
                        )
                    }

                    // Live Solid Preview Pill Bar
                    val previewColor = colorScheme.primary
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, colorScheme.onSurface.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val labelText = when {
                            isMonochrome -> "Monochrome"
                            themeConfig.dynamicColor && canUseDynamic -> "Dynamic"
                            else -> "Hue ${themeConfig.hueDegrees.roundToInt()}°"
                        }
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onPrimary
                        )
                    }

                    // Continuous Rainbow Hue Slider (0f..360f)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Hue",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "${themeConfig.hueDegrees.roundToInt()}°",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        RainbowHueSlider(
                            hueDegrees = themeConfig.hueDegrees,
                            enabled = !isMonochrome,
                            onHueChange = { newHue ->
                                if (themeConfig.dynamicColor) {
                                    MeowsicThemeManager.setDynamic(context, false)
                                }
                                MeowsicThemeManager.setHue(context, newHue)
                            }
                        )
                    }
                }
            }
        }

        // Sibling Floating 42.dp Liquid Glass Back Button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp)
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
    }
}

@Composable
private fun ThemeModeCard(
    mode: MeowsicThemeMode,
    selected: Boolean,
    activeAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val (swatchBg, swatchCard, swatchAccent) = when (mode) {
        MeowsicThemeMode.FOLLOW_SYSTEM -> Triple(Color(0xFF1B1D24), Color(0xFF323643), activeAccent)
        MeowsicThemeMode.LIGHT -> Triple(Color(0xFFF4F5FA), Color(0xFFE0E3EF), activeAccent)
        MeowsicThemeMode.DARK -> Triple(Color(0xFF141418), Color(0xFF26262E), activeAccent)
        MeowsicThemeMode.AMOLED -> Triple(Color(0xFF000000), Color(0xFF18181D), activeAccent)
        MeowsicThemeMode.MONOCHROME -> Triple(Color(0xFF161616), Color(0xFF2A2A2A), Color.White)
        MeowsicThemeMode.MONOCHROME_OLED -> Triple(Color(0xFF000000), Color(0xFF1A1A1A), Color.White)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colorScheme.primaryContainer.copy(alpha = 0.35f) else colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 46.dp, height = 28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(swatchBg)
                        .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp))
                            .background(swatchCard)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(swatchAccent)
                        )
                    }
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = mode.label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RainbowHueSlider(
    hueDegrees: Float,
    enabled: Boolean,
    onHueChange: (Float) -> Unit
) {
    val rainbowColors = listOf(
        Color(0xFFFF0000),
        Color(0xFFFFFF00),
        Color(0xFF00FF00),
        Color(0xFF00FFFF),
        Color(0xFF0000FF),
        Color(0xFFFF00FF),
        Color(0xFFFF0000)
    )
    val thumbColor = MeowsicThemeManager.accentFromHue(hueDegrees, saturation = 0.85f, value = 0.96f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { pos ->
                    val pad = 12.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                    val frac = ((pos.x - pad) / usableW).coerceIn(0f, 1f)
                    onHueChange(frac * 360f)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val pad = 12.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                    val frac = ((change.position.x - pad) / usableW).coerceIn(0f, 1f)
                    onHueChange(frac * 360f)
                }
            }
    ) {
        val pad = 12.dp.toPx()
        val trackH = 14.dp.toPx()
        val topY = (size.height - trackH) / 2f
        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)

        drawRoundRect(
            brush = Brush.horizontalGradient(rainbowColors),
            topLeft = Offset(pad, topY),
            size = Size(usableW, trackH),
            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            alpha = if (enabled) 1f else 0.4f
        )

        val thumbX = pad + (hueDegrees.coerceIn(0f, 360f) / 360f) * usableW
        val centerY = size.height / 2f
        drawCircle(
            color = Color.White,
            radius = 12.dp.toPx(),
            center = Offset(thumbX, centerY)
        )
        drawCircle(
            color = if (enabled) thumbColor else Color.Gray,
            radius = 8.5.dp.toPx(),
            center = Offset(thumbX, centerY)
        )
    }
}
