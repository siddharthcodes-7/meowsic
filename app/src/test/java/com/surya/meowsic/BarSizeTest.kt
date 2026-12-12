package com.surya.meowsic

import androidx.compose.ui.unit.dp
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.computeBarsBottomPadding
import com.surya.meowsic.ui.theme.dockOverlayBottomClearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarSizeTest {

    @Test
    fun barSize_maintainsDocumentedProportions() {
        // Mini player to nav bar height is 7:8
        assertEquals(7f / 8f, BarSize.MiniHeight.value / BarSize.NavHeight.value, 0.0001f)

        // Selected capsule to nav bar height is 7:8 (NavInset = 4dp top + 4dp bottom)
        val capsuleHeight = BarSize.NavHeight - BarSize.NavInset * 2
        assertEquals(BarSize.MiniHeight, capsuleHeight)
        assertEquals(7f / 8f, capsuleHeight.value / BarSize.NavHeight.value, 0.0001f)

        // Album art to mini player height is 5:7
        assertEquals(5f / 7f, BarSize.MiniArt.value / BarSize.MiniHeight.value, 0.0001f)

        // Icon to nav bar height is 3:8
        assertEquals(3f / 8f, BarSize.IconSize.value / BarSize.NavHeight.value, 0.0001f)

        // Tap targets meet 48dp minimum
        assertTrue(BarSize.TapTarget >= 48.dp)
    }

    @Test
    fun barsBottomPadding_clearsExpandedDockWithAndWithoutMiniPlayer() {
        val navInset = 24.dp

        val dockHeightWithMini = BarSize.BottomExtra + BarSize.NavHeight + BarSize.Gap + BarSize.MiniHeight
        val padWithMini = computeBarsBottomPadding(inset = navInset, miniPlayerVisible = true)
        assertEquals(navInset + dockHeightWithMini + 16.dp, padWithMini)

        val dockHeightNoMini = BarSize.BottomExtra + BarSize.NavHeight
        val padNoMini = computeBarsBottomPadding(inset = navInset, miniPlayerVisible = false)
        assertEquals(navInset + dockHeightNoMini + 16.dp, padNoMini)

        assertEquals(dockHeightWithMini + BarSize.Gap, dockOverlayBottomClearance(true))
        assertEquals(dockHeightNoMini + BarSize.Gap, dockOverlayBottomClearance(false))
    }

    @Test
    fun narrowScreen360dp_collapsedMiniPlayerLeavesPositiveTitleSpace() {
        val screenWidth = 360.dp
        val dockWidth = screenWidth - BarSize.SideMargin * 2
        val collapsedMiniWidth = dockWidth - BarSize.MiniHeight - BarSize.Gap
        val controlsAndArtWidth =
            BarSize.MiniPadStart + // start padding
                BarSize.MiniArt +  // artwork
                BarSize.MiniPadStart + // gap before text
                BarSize.TapTarget * 2 + // play/pause + next
                BarSize.NavInset    // end padding
        val titleAvailableWidth = collapsedMiniWidth - controlsAndArtWidth

        assertEquals(324.dp, dockWidth)
        assertEquals(260.dp, collapsedMiniWidth)
        assertEquals(104.dp, titleAvailableWidth)
        assertTrue(titleAvailableWidth >= 96.dp)
    }
}
