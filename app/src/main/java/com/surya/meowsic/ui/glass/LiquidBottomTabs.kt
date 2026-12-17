package com.surya.meowsic.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.liquidGlass
import com.surya.meowsic.ui.theme.rememberMeowsicGlassLuminance
import com.surya.meowsic.ui.theme.rim
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.roundToInt

private val NavBarHeight = 64.dp
private val NavBarInset = 5.dp
private val NavCapsuleShape = RoundedCornerShape(percent = 50)

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    items: List<NavItemUi>,
    modifier: Modifier = Modifier,
    height: Dp = NavBarHeight,
    contentPadding: Dp = NavBarInset,
    showLabels: Boolean = true,
    accentColor: Color = Color(0xFFFF3B57),
    inactiveColor: Color = Color.White.copy(alpha = 0.88f),
    containerColor: Color = Glass.Scrim,
    indicatorColor: Color = TabMotion.IdleFill,
    isDark: Boolean = true,
    liquidGlassEnabled: Boolean = true,
    onTouchDown: ((Int) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val tabsCount = items.size
    val resolvedBlobHeight = (height - contentPadding * 2).coerceAtLeast(1.dp)
    val useRefractionShaders = liquidGlassEnabled && Glass.supportsShaders
    val useBlurBackdrop = liquidGlassEnabled && Glass.supportsBlur
    val isFrostedVariant = LocalMeowsicGlassVariant.current == MeowsicGlassVariant.FROSTED

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val animationScope = rememberCoroutineScope()
    val frostLayer = rememberGraphicsLayer()
    val frostLuminance = rememberMeowsicGlassLuminance(
        source = frostLayer,
        enabled = useBlurBackdrop && isFrostedVariant,
    )
    val selectedTab = selectedTabIndex().coerceIn(0, tabsCount - 1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val touchSlopPx = LocalViewConfiguration.current.touchSlop
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val tabWidth = ((maxWidth - contentPadding * 2) / tabsCount).coerceAtLeast(1.dp)
        val tabWidthPx = with(density) { tabWidth.toPx() }.coerceAtLeast(1f)
        val barInsetPx = with(density) { contentPadding.toPx() }
        val currentTabWidthPx by rememberUpdatedState(tabWidthPx)
        val currentIsLtr by rememberUpdatedState(isLtr)
        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        val currentOnTouchDown by rememberUpdatedState(onTouchDown)

        var currentIndex by remember { mutableIntStateOf(selectedTab) }
        val draggedFlag = remember { booleanArrayOf(false) }
        val totalDragX = remember { floatArrayOf(0f) }

        val dampedDrag = remember(animationScope, tabsCount) {
            MeowsicDampedTabDrag(
                animationScope = animationScope,
                initialValue = selectedTab.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                pressedScale = 1.18f,
                onDragStarted = { position ->
                    draggedFlag[0] = false
                    totalDragX[0] = 0f
                    val relX = position.x
                    val raw = if (currentIsLtr) relX / currentTabWidthPx else tabsCount - (relX / currentTabWidthPx)
                    currentOnTouchDown?.invoke(raw.toInt().coerceIn(0, tabsCount - 1))
                },
                onDragStopped = {
                    if (draggedFlag[0]) {
                        val target = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                        draggedFlag[0] = false
                        currentIndex = target
                        if (areAnimationsDisabled(context)) {
                            snapToValue(target.toFloat())
                        } else {
                            animateToValue(target.toFloat())
                        }
                        currentOnTabSelected(target)
                    }
                },
                onDrag = { _, dragAmount ->
                    if (dragAmount.x != 0f) {
                        totalDragX[0] += dragAmount.x
                        // Ignore sub-slop finger jitter during taps so clickable wins cleanly
                        if (!draggedFlag[0] && abs(totalDragX[0]) > touchSlopPx) {
                            draggedFlag[0] = true
                        }
                        if (draggedFlag[0]) {
                            updateValue(
                                (targetValue + dragAmount.x / currentTabWidthPx * if (currentIsLtr) 1f else -1f)
                                    .coerceIn(0f, (tabsCount - 1).toFloat()),
                            )
                        }
                    }
                },
            )
        }

        LaunchedEffect(selectedTab) {
            if (currentIndex != selectedTab) {
                currentIndex = selectedTab
            }
        }

        LaunchedEffect(dampedDrag) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    if (areAnimationsDisabled(context)) {
                        dampedDrag.snapToValue(index.toFloat())
                    } else {
                        dampedDrag.animateToValue(index.toFloat())
                    }
                }
        }

        LaunchedEffect(dampedDrag) {
            snapshotFlow { dampedDrag.value.fastRoundToInt().fastCoerceIn(0, tabsCount - 1) }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
        }

        // Outer Box intentionally has NO .clip(NavCapsuleShape) so the lifted pill bulges freely
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart,
        ) {
            // LAYER 1 (Bottom): Full-bar glass capsule (respects Pure Liquid Glass vs Frosted Glass)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .liquidGlass(
                        backdrop = backdrop,
                        shape = NavCapsuleShape,
                        scrim = containerColor,
                        fallbackColor = Glass.fallbackFill(isDark),
                        enabled = liquidGlassEnabled,
                        isDark = isDark,
                        frostedLayer = frostLayer,
                        frostedLuminance = { frostLuminance.value },
                    ),
            )

            // LAYER 2 (Middle): Sliding frosted glass selection pill
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX =
                            (if (currentIsLtr) dampedDrag.value else (tabsCount - 1) - dampedDrag.value) *
                            currentTabWidthPx + barInsetPx
                    }
                    .then(
                        if (useBlurBackdrop) {
                            Modifier.drawBackdrop(
                                backdrop = backdrop,
                                shape = { NavCapsuleShape },
                                effects = {
                                    val progress = dampedDrag.pressProgress
                                    if (useRefractionShaders) {
                                        vibrancy()
                                        colorControls(
                                            brightness = 0.05f,
                                            contrast = 1f,
                                            saturation = 1.5f,
                                        )
                                    }
                                    blur(24f.dp.toPx())
                                    if (useRefractionShaders && progress > 0.001f) {
                                        lens(
                                            10f.dp.toPx() * progress,
                                            14f.dp.toPx() * progress,
                                            chromaticAberration = true,
                                        )
                                    }
                                },
                                highlight = { Highlight.Default.copy(alpha = 0.65f) },
                                shadow = { Shadow(radius = 4f.dp, alpha = 0.35f) },
                                innerShadow = {
                                    val progress = dampedDrag.pressProgress
                                    InnerShadow(radius = 8f.dp * progress, alpha = progress)
                                },
                                layerBlock = {
                                    scaleX = dampedDrag.scaleX
                                    scaleY = dampedDrag.scaleY
                                    val velocity = dampedDrag.velocity / 10f
                                    scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                    scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                },
                                onDrawSurface = {
                                    if (isDark) {
                                        drawRect(Color.White.copy(alpha = 0.14f))
                                        drawRect(Color.Black.copy(alpha = 0.18f))
                                    } else {
                                        drawRect(Color.Black.copy(alpha = 0.06f))
                                        drawRect(Color.White.copy(alpha = 0.22f))
                                    }
                                },
                            )
                        } else {
                            Modifier
                                .graphicsLayer {
                                    scaleX = dampedDrag.scaleX
                                    scaleY = dampedDrag.scaleY
                                    val velocity = dampedDrag.velocity / 10f
                                    scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                    scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                }
                                .background(indicatorColor, NavCapsuleShape)
                                .rim(shape = NavCapsuleShape, isDark = isDark)
                        },
                    )
                    .width(tabWidth)
                    .height(resolvedBlobHeight),
            )

            // LAYER 3 (Top): Crisp icons + labels, each exactly tabWidth wide (no weight drift)
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = contentPadding)
                    .then(dampedDrag.modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { position, tab ->
                    val isSelected = currentIndex == position
                    val contentColor = if (isSelected) accentColor else inactiveColor
                    Column(
                        modifier = Modifier
                            .width(tabWidth)
                            .fillMaxHeight()
                            .semantics { selected = isSelected }
                            .clip(NavCapsuleShape)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Tab,
                            ) {
                                if (position == currentIndex) {
                                    currentOnTabSelected(position)
                                } else {
                                    draggedFlag[0] = false
                                    currentIndex = position
                                    currentOnTabSelected(position)
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.icon else tab.unselectedIcon,
                            contentDescription = if (showLabels) null else tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(BarSize.IconSize),
                        )
                        if (showLabels) {
                            Text(
                                text = tab.label,
                                style = TextStyle(
                                    color = contentColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    shadow = if (isDark) {
                                        TextShadow(
                                            color = Color.Black.copy(alpha = if (isSelected) 0.45f else 0.25f),
                                            offset = Offset(0f, 1f),
                                            blurRadius = 3f,
                                        )
                                    } else {
                                        null
                                    },
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
