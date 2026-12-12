package com.surya.meowsic.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.surya.meowsic.ui.theme.BarSize

internal val MeowsicExpandedBarHeight = BarSize.NavHeight
internal val MeowsicCollapsedCircleSize = BarSize.MiniHeight
internal val MeowsicMiniPlayerHeight = BarSize.MiniHeight
internal val MeowsicDockEdgePadding = BarSize.SideMargin
internal val MeowsicDockGap = BarSize.Gap

// ============================================================================
// 1. Fold / Unfold Modifiers for Meowsic's Bottom Bar
// ============================================================================
private fun meowsicFoldProgress(currentWidthPx: Int, fullWidthPx: Float, foldedPx: Float): Float {
    val range = (fullWidthPx - foldedPx).coerceAtLeast(1f)
    return ((currentWidthPx - foldedPx) / range).coerceIn(0f, 1f)
}

@Composable
fun MeowsicNavTabIcon(
    imageVector: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(iconSize),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Keeps the nav bar at full width while clipping & fading smoothly as it squeezes. */
fun Modifier.meowsicUnfoldingTabs(
    fullWidth: Dp,
    clipShape: Shape? = null,
    foldedSize: Dp = MeowsicCollapsedCircleSize,
): Modifier =
    layout { measurable, constraints ->
        val progress = meowsicFoldProgress(
            currentWidthPx = constraints.maxWidth,
            fullWidthPx = fullWidth.toPx(),
            foldedPx = foldedSize.toPx()
        )
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            val tabsAlpha = ((progress - 0.3f) / 0.7f).coerceIn(0f, 1f)
            if (tabsAlpha > 0f) {
                placeable.placeRelativeWithLayer(0, 0) {
                    alpha = tabsAlpha
                    if (clipShape != null) {
                        // Clip only while squeezing so the inflated lens thumb protrudes freely at rest
                        clip = progress < 1f
                        shape = clipShape
                    }
                }
            }
        }
    }

/** Crossfades the single active-tab icon into the collapsed circle as the bar finishes squeezing. */
fun Modifier.meowsicFoldedCircle(
    fullWidth: Dp,
    foldedSize: Dp = MeowsicCollapsedCircleSize
): Modifier =
    layout { measurable, constraints ->
        val progress = meowsicFoldProgress(
            currentWidthPx = constraints.maxWidth,
            fullWidthPx = fullWidth.toPx(),
            foldedPx = foldedSize.toPx()
        )
        val circlePx = foldedSize.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(circlePx, circlePx))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val circleAlpha = (1f - progress / 0.4f).coerceIn(0f, 1f)
            if (circleAlpha > 0f) {
                placeable.placeRelativeWithLayer(0, (constraints.maxHeight - circlePx) / 2) {
                    alpha = circleAlpha
                }
            }
        }
    }

// ============================================================================
// 2. Continuous Squeeze-and-Align Morphing Dock Layout (Zero Hard Swaps)
// ============================================================================
/**
 * Continuously morphs Meowsic's persistent [navBarContent] and persistent [miniPlayerContent]
 * between:
 *  - Expanded (`isExpanded = true`): Full-width MiniPlayer stacked above full-width Nav Bar
 *  - Collapsed (`isExpanded = false`): `[ Collapsed Active Tab Circle | Squeezed MiniPlayer ]` on 1 row
 *
 * Neither composable is destroyed or swapped across dock states so motion stays continuous.
 */
@Composable
fun MeowsicMorphingDockLayout(
    isExpanded: Boolean,
    showMiniPlayer: Boolean,
    isCompactMode: Boolean = false,
    modifier: Modifier = Modifier,
    navBarContent: @Composable (fullBarWidth: Dp, expandedBarHeight: Dp, foldedSize: Dp) -> Unit,
    miniPlayerContent: @Composable () -> Unit,
) {
    val targetExpanded = isExpanded || !showMiniPlayer
    val progress by animateFloatAsState(
        targetValue = if (targetExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "meowsic_dock_morph"
    )

    val targetExpandedBarDp = if (isCompactMode) BarSize.MiniHeight else BarSize.NavHeight
    val targetFoldedDp = BarSize.MiniHeight
    val animatedExpandedBarDp by animateDpAsState(
        targetValue = targetExpandedBarDp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "compact_nav_height"
    )
    val animatedFoldedDp by animateDpAsState(
        targetValue = targetFoldedDp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "compact_folded_size"
    )

    BoxWithConstraints(modifier = modifier) {
        val fullBarWidth = maxWidth.coerceAtLeast(animatedFoldedDp)

        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                navBarContent(fullBarWidth, animatedExpandedBarDp, animatedFoldedDp)
                if (showMiniPlayer) {
                    miniPlayerContent()
                }
            }
        ) { measurables, constraints ->
            val gapPx = BarSize.Gap.roundToPx()
            val foldedPx = animatedFoldedDp.roundToPx()
            val expandedBarHeightPx = animatedExpandedBarDp.roundToPx()
            val miniHeightPx = BarSize.MiniHeight.roundToPx()

            val maxW = constraints.maxWidth
            val fullContentWidthPx = maxW.coerceAtLeast(foldedPx)

            // 1. Nav bar continuously squeezes from full width -> BarSize.MiniHeight circle at bottom-start
            val navW = lerp(foldedPx, fullContentWidthPx, progress)
            val navH = lerp(foldedPx, expandedBarHeightPx, progress)
            val navPlaceable = measurables[0].measure(Constraints.fixed(navW, navH))

            // 2. MiniPlayer continuously glides down and narrows to sit beside the folded circle
            val collapsedMiniW = (fullContentWidthPx - foldedPx - gapPx).coerceAtLeast(120)
            val miniW = lerp(collapsedMiniW, fullContentWidthPx, progress)
            val miniPlaceable = if (showMiniPlayer && measurables.size > 1) {
                measurables[1].measure(Constraints.fixed(miniW, miniHeightPx))
            } else {
                null
            }

            // 3. Total dock height smoothly shrinks from (mini + gap + bar) -> max(mini, circle)
            val expandedTotalH = if (miniPlaceable != null) {
                miniHeightPx + gapPx + expandedBarHeightPx
            } else {
                expandedBarHeightPx
            }
            val collapsedTotalH = if (miniPlaceable != null) {
                maxOf(miniHeightPx, foldedPx)
            } else {
                foldedPx
            }
            val totalH = lerp(collapsedTotalH, expandedTotalH, progress)

            layout(maxW, totalH) {
                // Place MiniPlayer first (lower z-order) so nav bar's inflated thumb overlaps it cleanly
                if (miniPlaceable != null) {
                    val miniX = lerp(foldedPx + gapPx, 0, progress)
                    val miniY = lerp(totalH - miniHeightPx, 0, progress)
                    miniPlaceable.placeRelative(x = miniX, y = miniY)
                }

                // Place Nav Bar second (higher z-order -> draws above MiniPlayer)
                val navY = totalH - navH
                navPlaceable.placeRelative(x = 0, y = navY)
            }
        }
    }
}
