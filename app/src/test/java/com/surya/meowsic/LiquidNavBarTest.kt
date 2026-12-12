package com.surya.meowsic

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.surya.meowsic.ui.glass.DetachedSearch
import com.surya.meowsic.ui.glass.DetachedSearchGap
import com.surya.meowsic.ui.glass.NavItemUi
import com.surya.meowsic.ui.glass.TabMotion
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidNavBarTest {

    @Test
    fun thumbPeakScale_fillsAndSlightlyExceedsNavBar() {
        assertEquals(1.2f, TabMotion.PeakHeightScale, 0.0001f)
        assertEquals(1.1f, TabMotion.LiftWidthScale, 0.0001f)

        val idleThumbHeight = BarSize.NavHeight - BarSize.NavInset * 2
        assertEquals(TabMotion.IdleThumbHeight, idleThumbHeight)
        assertEquals(56.dp, idleThumbHeight)

        val inflatedHeight = idleThumbHeight.value * TabMotion.PeakHeightScale
        assertEquals(67.2f, inflatedHeight, 0.01f)
        assertTrue(inflatedHeight > BarSize.NavHeight.value)
    }

    @Test
    fun detachedSearch_defaultsOffAndGapIs16dp() {
        assertFalse(DetachedSearch)
        assertEquals(16.dp, DetachedSearchGap)
    }

    @Test
    fun glassTokensAndNavItems_preserveExpectedModel() {
        val items = listOf(
            NavItemUi("Home", Icons.Rounded.Home),
            NavItemUi("Search", Icons.Rounded.Search),
            NavItemUi("Library", Icons.Rounded.LibraryMusic)
        )
        assertEquals(3, items.size)
        assertEquals(Glass.Scrim, Glass.scrimFor(isDark = true))
        assertEquals(Color(0xFF1C1C1E).copy(alpha = 0.15f), Glass.Scrim)
        assertEquals(2.dp, Glass.BlurRadius)
        assertEquals(16.dp, Glass.LensHeight)
        assertEquals(32.dp, Glass.LensAmount)
        assertEquals(1.0f, Glass.RimAlpha, 0.0001f)
        assertEquals(4.dp, Glass.MiniPlayerBlurRadius)
        assertEquals(Color(0xFF1C1C1E).copy(alpha = 0.25f), Glass.MiniPlayerScrim)
        assertEquals(4.dp, Glass.SearchBarBlurRadius)
        assertEquals(Color(0xFF1C1C1E).copy(alpha = 0.20f), Glass.SearchBarScrim)
        assertEquals(Glass.CapsuleFill, Glass.capsuleFill(isDark = true))
        assertEquals(0xFFFA243C.toInt(), MeowsicNavTokens.AppleRed.toArgb())
    }
}
