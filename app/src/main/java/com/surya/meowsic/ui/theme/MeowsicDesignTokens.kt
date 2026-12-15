package com.surya.meowsic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Semantic theme-aware design tokens (layered neutral hierarchy, concentric radii, 4dp spacing scale).
 */
object MeowsicDesignTokens {
    // Layered Surface Hierarchy: body -> surface -> muted -> neutral
    val BackgroundBody: Color
        @Composable get() = MaterialTheme.colorScheme.background

    val BackgroundSurface: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainer

    val BackgroundMuted: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh

    val NeutralFill: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    val BorderSubtle: Color
        @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    val OverlayPressed: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    // Text Hierarchy
    val TextPrimary: Color
        @Composable get() = MaterialTheme.colorScheme.onBackground

    val TextSecondary: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

    val TextDisabled: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    val Divider: Color
        @Composable get() = if (LocalMeowsicDarkTheme.current) {
            MeowsicNavTokens.Divider
        } else {
            MeowsicNavTokens.LightDivider
        }

    // Semantic Accent Badges (subtle icon-only tinting, never loud full-card gradients)
    val LikedIconBg = Color(0x29FA243C)
    val LikedIconTint: Color
        @Composable get() = if (LocalMeowsicMonochromeTheme.current) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MeowsicNavTokens.AppleRed
        }
    val DownloadIconBg = Color(0x2910B981)
    val DownloadIconTint = Color(0xFF34D399)

    // 4dp Spacing Scale
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 20.dp
    val Space6 = 24.dp

    // Concentric Radius Scale (r_inner = r_outer - gap)
    val RadiusContainer = 18.dp                  // Bento cards & grid covers
    val RadiusElement = 12.dp                    // List cover thumbnails
    val RadiusInner = 10.dp                      // Nested inner elements
    val BorderHairline = 1.dp
}

/**
 * Exact Apple Music glass & accent colour constants (zero neon glow, neutral glass only).
 */
object MeowsicNavTokens {
    // Fallback: if #FA243C still feels too intense on dark glass, swap to Color(0xFFE5334A)
    val AppleRed = Color(0xFFFA243C)
    val NavSelectedFill = Color.White.copy(alpha = 0.12f)
    val NavSelectedBorder = Color.White.copy(alpha = 0.18f)
    val NavIdleIcon = Color.White.copy(alpha = 0.94f)
    val NavIdleLabel = Color.White.copy(alpha = 0.88f)
    val NavIdle = NavIdleIcon
    val GlassTint = Color(0xFF1C1C1E).copy(alpha = 0.72f)
    val GlassBorder = Color.White.copy(alpha = 0.20f)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xFFEBEBF5).copy(alpha = 0.60f)
    val Divider = Color.White.copy(alpha = 0.12f)

    // Matching neutral frosted glass tokens for Light mode
    val LightNavSelectedFill = Color.Black.copy(alpha = 0.08f)
    val LightNavSelectedBorder = Color.Black.copy(alpha = 0.10f)
    val LightNavIdleIcon = Color.Black.copy(alpha = 0.72f)
    val LightNavIdleLabel = Color.Black.copy(alpha = 0.72f)
    val LightNavIdle = LightNavIdleIcon
    val LightGlassTint = Color(0xFFF2F2F7).copy(alpha = 0.82f)
    val LightGlassBorder = Color.Black.copy(alpha = 0.10f)
    val LightTextPrimary = Color(0xFF16161A)
    val LightTextSecondary = Color(0xFF5A5A66)
    val LightDivider = Color.Black.copy(alpha = 0.12f)
}
