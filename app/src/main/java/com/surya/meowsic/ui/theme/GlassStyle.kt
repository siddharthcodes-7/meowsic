package com.surya.meowsic.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import kotlin.math.sign

/**
 * Unified Liquid Glass tokens & modifiers backed by `io.github.kyant0:backdrop`.
 * Keep all glass geometry, scrims, and fallback colors centralized here.
 */
object Glass {
    val Scrim = Color(0xFF1C1C1E).copy(alpha = 0.15f)   // neutral, no colour cast
    val ScrimLight = Color(0xFFF2F2F7).copy(alpha = 0.35f)
    val MiniPlayerScrim = Color(0xFF1C1C1E).copy(alpha = 0.25f)
    val MiniPlayerScrimLight = Color(0xFFF2F2F7).copy(alpha = 0.42f)
    val SearchBarScrim = Color(0xFF1C1C1E).copy(alpha = 0.20f)
    val SearchBarScrimLight = Color(0xFFF2F2F7).copy(alpha = 0.38f)
    val SheetScrim = Color(0xFF141416).copy(alpha = 0.62f)
    val SheetScrimLight = Color(0xFFF5F5F7).copy(alpha = 0.78f)
    val CapsuleFill = Color.White.copy(alpha = 0.12f)   // selected tab, neutral
    val CapsuleFillLight = Color.Black.copy(alpha = 0.08f)
    val FlatFill = Color(0xFF161618)                     // cards and rows (no outline)
    val BlurRadius = 2.dp
    val MiniPlayerBlurRadius = 4.dp
    val SearchBarBlurRadius = 4.dp
    val SheetBlurRadius = 14.dp
    val LensHeight = 16.dp
    val LensAmount = 32.dp
    val TopButtonLensHeight = 14.dp
    val TopButtonLensAmount = 28.dp
    val RimAlpha = 1.0f          // tune 0.5 to 1.0

    val DarkFallbackFill = Color(0xFF1C1C1E).copy(alpha = 0.88f)
    val DarkSheetFallbackFill = Color(0xFF18181B).copy(alpha = 0.95f)
    val StatusBarScrimDark = Color.Black.copy(alpha = 0.6f)

    // Light-mode neutral equivalents
    val LightScrim = ScrimLight
    val LightCapsuleFill = CapsuleFillLight
    val LightFlatFill = Color(0xFFFFFFFF)
    val LightFallbackFill = Color(0xFFEBEBF0).copy(alpha = 0.92f)
    val LightSheetFallbackFill = Color(0xFFF5F5F7).copy(alpha = 0.96f)
    val StatusBarScrimLight = Color(0xFFF2F2F7).copy(alpha = 0.72f)

    val supportsBlur get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val supportsShaders get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun scrim(isDark: Boolean): Color = scrimFor(isDark = isDark, isSheet = false)
    fun scrimFor(isDark: Boolean, isSheet: Boolean = false): Color = when {
        isSheet && isDark -> SheetScrim
        isSheet && !isDark -> SheetScrimLight
        isDark -> Scrim
        else -> ScrimLight
    }
    fun miniPlayerScrim(isDark: Boolean): Color = if (isDark) MiniPlayerScrim else MiniPlayerScrimLight
    fun searchBarScrim(isDark: Boolean): Color = if (isDark) SearchBarScrim else SearchBarScrimLight
    fun capsuleFill(isDark: Boolean): Color = if (isDark) CapsuleFill else CapsuleFillLight
    fun flatFill(isDark: Boolean): Color = if (isDark) FlatFill else LightFlatFill
    fun fallbackFill(isDark: Boolean): Color = if (isDark) DarkFallbackFill else LightFallbackFill
    fun sheetFallbackFill(isDark: Boolean): Color = if (isDark) DarkSheetFallbackFill else LightSheetFallbackFill
}

internal fun frostedBlurPx(
    luminance: Float,
    densityPxPerDp: Float,
    blurScale: Float = 1f,
): Float {
    val l = (luminance * 2f - 1f).let { sign(it) * it * it }
    val dpValue = if (l > 0f) lerp(8f, 16f, l) else lerp(8f, 2f, -l)
    return dpValue * densityPxPerDp * blurScale
}

internal fun frostedScrimAlpha(
    luminance: Float,
    minScrim: Float = 0.12f,
    maxScrim: Float = 0.50f,
): Float = lerp(minScrim, maxScrim, ((luminance - 0.3f) / 0.5f).coerceIn(0f, 1f))

internal fun BackdropEffectScope.applyFrostedGlassEffects(
    luminance: Float,
    blurScale: Float = 1f,
    lensHeightPx: Float? = null,
    lensAmountPx: Float? = null,
    includeLens: Boolean = true,
) {
    vibrancy()
    colorControls(
        brightness = 0.05f,
        contrast = 1f,
        saturation = 1.5f,
    )
    blur(frostedBlurPx(luminance = luminance, densityPxPerDp = 1f.dp.toPx(), blurScale = blurScale))
    if (includeLens && Glass.supportsShaders) {
        lens(
            lensHeightPx ?: (size.minDimension / 4f),
            lensAmountPx ?: (size.minDimension / 2f),
            false,
        )
    }
}

/**
 * Renders the Frosted Glass surface effect:
 * - vibrancy() + neutral colorControls (brightness 0.05, contrast 1.0, saturation 1.5)
 *   so colors glow through without washing out to milky white.
 * - Luminance-adaptive Gaussian blur (8dp-16dp on bright content, 2dp-8dp on dark content).
 * - Shallow seam-free lens refraction (minDimension / 4 height, depthEffect = false).
 * - Directional glass rim highlight (Highlight.Default).
 * - Adaptive frosted scrim (12%-50% black in dark mode, 12%-50% white in light mode).
 */
fun Modifier.drawFrostedGlass(
    backdrop: Backdrop,
    shape: Shape,
    isDark: Boolean = true,
    layer: GraphicsLayer? = null,
    luminance: () -> Float = { 0.5f },
    highlight: Highlight = Highlight.Default,
    blurScale: Float = 1f,
    minScrim: Float = 0.12f,
    maxScrim: Float = 0.50f,
    lensHeight: Dp? = null,
    lensAmount: Dp? = null,
): Modifier = this.drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    highlight = { highlight },
    effects = {
        applyFrostedGlassEffects(
            luminance = luminance(),
            blurScale = blurScale,
            lensHeightPx = lensHeight?.toPx(),
            lensAmountPx = lensAmount?.toPx(),
            includeLens = true,
        )
    },
    onDrawBackdrop = { drawBackdrop ->
        drawBackdrop()
        layer?.record { drawBackdrop() }
    },
    onDrawSurface = {
        val darken = frostedScrimAlpha(luminance(), minScrim, maxScrim)
        drawRect((if (isDark) Color.Black else Color.White).copy(alpha = darken))
    },
)

@Composable
fun Modifier.liquidGlass(
    backdrop: Backdrop,
    shape: CornerBasedShape = RoundedCornerShape(percent = 50),
    blurRadius: Dp = Glass.BlurRadius,
    lensHeight: Dp = Glass.LensHeight,
    lensAmount: Dp = Glass.LensAmount,
    scrim: Color = Glass.Scrim,
    fallbackColor: Color = Glass.DarkFallbackFill,
    enabled: Boolean = true,
    isDark: Boolean = true,
    transparentWhenDisabled: Boolean = false,
    frostedLayer: GraphicsLayer? = null,
    frostedLuminance: () -> Float = { 0.5f },
): Modifier = if (enabled && Glass.supportsBlur) {
    if (LocalMeowsicGlassVariant.current == MeowsicGlassVariant.FROSTED) {
        this.drawFrostedGlass(
            backdrop = backdrop,
            shape = shape,
            isDark = isDark,
            layer = frostedLayer,
            luminance = frostedLuminance,
        )
    } else {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (Glass.supportsShaders) vibrancy()                 // 1) colour
                blur(blurRadius.toPx())                               // 2) blur
                if (Glass.supportsShaders) lens(lensHeight.toPx(), lensAmount.toPx()) // 3) refraction
            },
            highlight = { Highlight.Default.copy(alpha = Glass.RimAlpha) }, // directional rim light
            onDrawSurface = { drawRect(scrim) },
        )
    }
} else if (transparentWhenDisabled) {
    // Borderless icon/control mode for player buttons when Liquid Glass is OFF
    this
} else {
    // Liquid Glass OFF or API below 31: neutral translucent fallback + directional rim
    this
        .background(fallbackColor, shape)
        .rim(shape, isDark = isDark)
}

/**
 * Circular floating Liquid Glass icon button (40.dp - 52.dp).
 */
@Composable
fun Modifier.liquidGlassIconButton(
    backdrop: Backdrop,
    enabled: Boolean = true,
    isDark: Boolean = true,
    blurRadius: Dp = Glass.BlurRadius,
    scrim: Color = Glass.scrimFor(isDark = isDark),
    lensHeight: Dp = Glass.TopButtonLensHeight,
    lensAmount: Dp = Glass.TopButtonLensAmount,
    transparentWhenDisabled: Boolean = false,
): Modifier = this.liquidGlass(
    backdrop = backdrop,
    shape = CircleShape,
    blurRadius = blurRadius,
    lensHeight = lensHeight,
    lensAmount = lensAmount,
    scrim = scrim,
    fallbackColor = Glass.fallbackFill(isDark),
    enabled = enabled,
    isDark = isDark,
    transparentWhenDisabled = transparentWhenDisabled,
)

/**
 * Floating Liquid Glass pill (top action groups, Playing Queue pill, segmented controls, search pill).
 */
@Composable
fun Modifier.liquidGlassPill(
    backdrop: Backdrop,
    enabled: Boolean = true,
    isDark: Boolean = true,
    shape: CornerBasedShape = RoundedCornerShape(percent = 50),
    blurRadius: Dp = Glass.BlurRadius,
    scrim: Color = Glass.scrimFor(isDark = isDark),
    lensHeight: Dp = Glass.LensHeight,
    lensAmount: Dp = Glass.LensAmount,
    transparentWhenDisabled: Boolean = false,
    frostedLayer: GraphicsLayer? = null,
    frostedLuminance: () -> Float = { 0.5f },
): Modifier = this.liquidGlass(
    backdrop = backdrop,
    shape = shape,
    blurRadius = blurRadius,
    lensHeight = lensHeight,
    lensAmount = lensAmount,
    scrim = scrim,
    fallbackColor = Glass.fallbackFill(isDark),
    enabled = enabled,
    isDark = isDark,
    transparentWhenDisabled = transparentWhenDisabled,
    frostedLayer = frostedLayer,
    frostedLuminance = frostedLuminance,
)

/**
 * Floating Liquid Glass bottom sheet / modal overlay (Playing Queue, Add to Playlist, Track 3-Dot Menu).
 */
@Composable
fun Modifier.liquidGlassSheet(
    backdrop: Backdrop,
    enabled: Boolean = true,
    isDark: Boolean = true,
    cornerRadius: Dp = 28.dp,
): Modifier = this.liquidGlass(
    backdrop = backdrop,
    shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius),
    blurRadius = Glass.SheetBlurRadius,
    lensHeight = 14.dp,
    lensAmount = 24.dp,
    scrim = Glass.scrimFor(isDark = isDark, isSheet = true),
    fallbackColor = Glass.sheetFallbackFill(isDark),
    enabled = enabled,
    isDark = isDark,
)

// Directional rim for NON-glass shapes (selected capsule, etc.). Replaces uniform borders.
val RimBrush = Brush.linearGradient(
    0.00f to Color.White.copy(alpha = 0.45f),  // top-left: bright
    0.35f to Color.White.copy(alpha = 0.05f),
    0.65f to Color.White.copy(alpha = 0.05f),
    1.00f to Color.White.copy(alpha = 0.20f),  // bottom-right: soft
)

val LightRimBrush = Brush.linearGradient(
    0.00f to Color.Black.copy(alpha = 0.16f),
    0.35f to Color.Black.copy(alpha = 0.03f),
    0.65f to Color.Black.copy(alpha = 0.03f),
    1.00f to Color.Black.copy(alpha = 0.10f),
)

private val FrostedRimBrush = Brush.linearGradient(
    0.00f to Color.White.copy(alpha = 0.45f * 0.35f),
    0.35f to Color.White.copy(alpha = 0.05f * 0.35f),
    0.65f to Color.White.copy(alpha = 0.05f * 0.35f),
    1.00f to Color.White.copy(alpha = 0.20f * 0.35f),
)

private val LightFrostedRimBrush = Brush.linearGradient(
    0.00f to Color.Black.copy(alpha = 0.16f * 0.35f),
    0.35f to Color.Black.copy(alpha = 0.03f * 0.35f),
    0.65f to Color.Black.copy(alpha = 0.03f * 0.35f),
    1.00f to Color.Black.copy(alpha = 0.10f * 0.35f),
)

@Composable
fun Modifier.rim(
    shape: Shape,
    width: Dp = 0.75.dp,
    isDark: Boolean = true,
): Modifier {
    val softenForFrosted =
        LocalMeowsicLiquidGlassEnabled.current &&
            LocalMeowsicGlassVariant.current == MeowsicGlassVariant.FROSTED
    val brush = when {
        softenForFrosted && isDark -> FrostedRimBrush
        softenForFrosted && !isDark -> LightFrostedRimBrush
        isDark -> RimBrush
        else -> LightRimBrush
    }
    return this.border(width, brush, shape)
}

fun Modifier.horizontalFade(width: Dp = 16.dp) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (w > 0f && size.width > w * 2f) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = w,
                ),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Transparent),
                    startX = size.width - w,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - w, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

fun Modifier.trailingFade(width: Dp = 16.dp) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (w > 0f && size.width > w) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Transparent),
                    startX = size.width - w,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - w, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

@Composable
fun StatusBarScrim(
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalMeowsicDarkTheme.current,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topColor = if (isDark) Glass.StatusBarScrimDark else Glass.StatusBarScrimLight
    Box(
        modifier
            .fillMaxWidth()
            .height(top + 16.dp)
            .background(Brush.verticalGradient(listOf(topColor, Color.Transparent)))
    )
}
