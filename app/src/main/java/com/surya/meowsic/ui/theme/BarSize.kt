package com.surya.meowsic.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object BarSize {
    val SideMargin = 18.dp      // same as the card/content edge margin
    val Gap = 8.dp              // between mini player and nav bar
    val NavHeight = 64.dp
    val NavInset = 4.dp         // padding inside the nav bar around the selected capsule
    val MiniHeight = 56.dp
    val MiniArt = 40.dp
    val MiniArtRadius = 10.dp
    val MiniPadStart = 8.dp
    val IconSize = 24.dp
    val TapTarget = 48.dp
    val BottomExtra = 8.dp      // space between the bars and the system navigation inset
}

@Composable
fun barsBottomPadding(miniPlayerVisible: Boolean): Dp {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return computeBarsBottomPadding(inset = inset, miniPlayerVisible = miniPlayerVisible)
}

internal fun computeBarsBottomPadding(inset: Dp, miniPlayerVisible: Boolean): Dp {
    val mini = if (miniPlayerVisible) BarSize.MiniHeight + BarSize.Gap else 0.dp
    return inset + BarSize.BottomExtra + BarSize.NavHeight + mini + 16.dp
}

internal fun dockOverlayBottomClearance(miniPlayerVisible: Boolean): Dp {
    val mini = if (miniPlayerVisible) BarSize.MiniHeight + BarSize.Gap else 0.dp
    return BarSize.BottomExtra + BarSize.NavHeight + mini + BarSize.Gap
}
