package com.surya.meowsic.ui.glass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.liquidGlassIconButton

internal const val DetachedSearch = false

internal val DetachedSearchGap = 16.dp

data class NavItemUi(
    val label: String,
    val icon: ImageVector,
    val unselectedIcon: ImageVector = icon,
)

@Composable
fun GlassNavBar(
    backdrop: Backdrop,
    items: List<NavItemUi>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = BarSize.NavHeight,
    contentPadding: Dp = BarSize.NavInset,
    showLabels: Boolean = true,
    thumbState: TabThumbState? = null,
    onTouchDown: ((Int) -> Unit)? = null,
) {
    val isDark = LocalMeowsicDarkTheme.current
    val isMonochrome = LocalMeowsicMonochromeTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current

    val contentInk = if (isDark) MeowsicNavTokens.TextPrimary else MeowsicNavTokens.LightTextPrimary
    val accentColor = if (isMonochrome) contentInk else MeowsicNavTokens.AppleRed
    val containerColor = Glass.scrimFor(isDark = isDark)
    val indicatorColor = if (isDark) TabMotion.IdleFill else Glass.capsuleFill(isDark = false)

    LiquidBottomTabs(
        selectedTabIndex = { selectedIndex },
        onTabSelected = onSelect,
        backdrop = backdrop,
        tabsCount = items.size,
        modifier = modifier,
        height = height,
        contentPadding = contentPadding,
        accentColor = accentColor,
        containerColor = containerColor,
        indicatorColor = indicatorColor,
        isDark = isDark,
        liquidGlassEnabled = liquidGlassEnabled,
        thumbState = thumbState,
        onTouchDown = onTouchDown,
    ) {
        items.forEachIndexed { i, item ->
            val isSelected = selectedIndex == i
            LiquidBottomTab(
                onClick = { onSelect(i) },
                isSelected = isSelected
            ) {
                Icon(
                    imageVector = if (isSelected) item.icon else item.unselectedIcon,
                    contentDescription = if (showLabels) null else item.label,
                    tint = contentInk,
                    modifier = Modifier.size(BarSize.IconSize)
                )
                if (showLabels) {
                    val labelColor = if (isDark && !isSelected) {
                        contentInk.copy(alpha = 0.88f / TabMotion.IdleTabAlphaDark)
                    } else {
                        contentInk
                    }
                    Text(
                        text = item.label,
                        color = labelColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun DetachedSearchGlassNavRow(
    backdrop: Backdrop,
    items: List<NavItemUi>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    height: Dp,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
    thumbState: TabThumbState? = null,
    onTouchDown: ((Int) -> Unit)? = null,
) {
    val isDark = LocalMeowsicDarkTheme.current
    val isMonochrome = LocalMeowsicMonochromeTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val contentInk = if (isDark) MeowsicNavTokens.TextPrimary else MeowsicNavTokens.LightTextPrimary
    val accentColor = if (isMonochrome) contentInk else MeowsicNavTokens.AppleRed

    val pillItems = if (items.size >= 3) listOf(items[0], items[2]) else items
    val pillSelectedIndex = if (selectedTab == 2 && pillItems.size > 1) 1 else 0

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DetachedSearchGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassNavBar(
            backdrop = backdrop,
            items = pillItems,
            selectedIndex = pillSelectedIndex,
            onSelect = { barIdx ->
                onSelectTab(if (barIdx == 1) 2 else 0)
            },
            height = height,
            showLabels = showLabels,
            modifier = Modifier.weight(1f),
            thumbState = thumbState,
            onTouchDown = { barIdx ->
                onTouchDown?.invoke(if (barIdx == 1) 2 else 0)
            }
        )

        Box(
            modifier = Modifier
                .size(BarSize.NavHeight)
                .liquidGlassIconButton(
                    backdrop = backdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                )
                .liquidInteractivePress(enabled = liquidGlassEnabled)
                .clip(CircleShape)
                .clickable { onSelectTab(1) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = when {
                    selectedTab == 1 -> accentColor
                    isDark -> MeowsicNavTokens.NavIdleIcon
                    else -> MeowsicNavTokens.LightNavIdleIcon
                },
                modifier = Modifier.size(BarSize.IconSize)
            )
        }
    }
}
