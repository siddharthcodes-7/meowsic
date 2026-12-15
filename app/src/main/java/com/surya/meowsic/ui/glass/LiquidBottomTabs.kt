/*
 * Copyright 2024 Kyant
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported and adapted from Kyant0/AndroidLiquidGlass (tag 2.0.0)
 * catalog/components/LiquidBottomTabs.kt
 */
package com.surya.meowsic.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.surya.meowsic.ui.theme.BarSize
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.rim
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    height: Dp = BarSize.NavHeight,
    contentPadding: Dp = BarSize.NavInset,
    accentColor: Color = MeowsicNavTokens.AppleRed,
    containerColor: Color = Glass.Scrim,
    indicatorColor: Color = TabMotion.IdleFill,
    isDark: Boolean = true,
    liquidGlassEnabled: Boolean = true,
    thumbState: TabThumbState? = null,
    onTouchDown: ((Int) -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val thumbHeight = (height - contentPadding * 2).coerceAtLeast(TabMotion.ThumbInnerShadowRadius)
    val useRefractionShaders = liquidGlassEnabled && Glass.supportsShaders
    val useBlurBackdrop = liquidGlassEnabled && Glass.supportsBlur

    val context = LocalContext.current
    val tabsBackdrop = rememberLayerBackdrop()
    val haptic = LocalHapticFeedback.current
    val animationScope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val currentTabsCount by rememberUpdatedState(tabsCount.coerceAtLeast(1))
        val paddingPx = with(density) { contentPadding.toPx() }
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val tabsWidthPx = (barWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val tabWidthPx = (tabsWidthPx / currentTabsCount).coerceAtLeast(1f)
        val currentTabWidthPx by rememberUpdatedState(tabWidthPx)

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                if (!useRefractionShaders) return@derivedStateOf 0f
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    TabMotion.PanelMaxDragShift.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentIsLtr by rememberUpdatedState(isLtr)
        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        val currentOnTouchDown by rememberUpdatedState(onTouchDown)

        var currentIndex by remember {
            mutableIntStateOf(selectedTabIndex().coerceIn(0, currentTabsCount - 1))
        }

        val resolvedThumbState = thumbState ?: remember(animationScope) {
            TabThumbState(initial = selectedTabIndex().coerceIn(0, currentTabsCount - 1))
        }
        SideEffect {
            resolvedThumbState.maxIndex = currentTabsCount - 1
        }

        LaunchedEffect(selectedTabIndex, tabsCount, resolvedThumbState) {
            snapshotFlow { selectedTabIndex().coerceIn(0, (tabsCount - 1).coerceAtLeast(0)) }
                .collectLatest { index ->
                    val alreadyTargeted = resolvedThumbState.activeTargetIndex == index
                    if (currentIndex != index) {
                        currentIndex = index
                    }
                    if (!alreadyTargeted) {
                        if (areAnimationsDisabled(context)) {
                            resolvedThumbState.snapTo(index, animationScope)
                        } else {
                            resolvedThumbState.triggerSelect(index, animationScope)
                        }
                    }
                }
        }

        // Light segment tick haptic whenever thumb crosses onto a new tab
        LaunchedEffect(resolvedThumbState) {
            snapshotFlow {
                val maxIdx = (currentTabsCount - 1).coerceAtLeast(0)
                resolvedThumbState.position.value.fastRoundToInt().fastCoerceIn(0, maxIdx)
            }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
        }

        val interactiveHighlight = remember(animationScope, resolvedThumbState) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (currentIsLtr) (resolvedThumbState.position.value + 0.5f) * currentTabWidthPx + panelOffset
                        else size.width - (resolvedThumbState.position.value + 0.5f) * currentTabWidthPx + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        // Unified instant touch-down lift, tap-up navigation, and horizontal drag across all tabs
        val barPointerModifier = Modifier.pointerInput(resolvedThumbState, context, useRefractionShaders) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val removeAnimations = areAnimationsDisabled(context)
                val maxIdx = (currentTabsCount - 1).coerceAtLeast(0)
                val liveTabsWidth = (size.width.toFloat() - paddingPx * 2f).coerceAtLeast(1f)
                val tabW = (liveTabsWidth / currentTabsCount.coerceAtLeast(1)).coerceAtLeast(1f)
                val dir = if (currentIsLtr) 1f else -1f

                fun tabIndexForX(x: Float): Int {
                    val relX = (x - paddingPx)
                    val raw = if (currentIsLtr) relX / tabW else (liveTabsWidth - relX) / tabW
                    return raw.toInt().fastCoerceIn(0, maxIdx)
                }

                val downTab = tabIndexForX(down.position.x)
                currentOnTouchDown?.invoke(downTab)

                if (!removeAnimations) {
                    resolvedThumbState.startPress(animationScope)
                    if (useRefractionShaders) {
                        interactiveHighlight.onPressStart(down.position)
                    }
                }

                var isDragging = false
                var dragStartValue = resolvedThumbState.position.value
                var dragAnchorX = down.position.x
                var upInside = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val tracked = event.changes.fastFirstOrNull { it.id == down.id } ?: break
                    if (tracked.changedToUpIgnoreConsumed() || !tracked.pressed) {
                        if (isDragging) {
                            tracked.consume()
                        }
                        upInside = tracked.changedToUpIgnoreConsumed() &&
                            tracked.position.x in 0f..size.width.toFloat() &&
                            tracked.position.y in -viewConfiguration.touchSlop..(size.height.toFloat() + viewConfiguration.touchSlop)
                        break
                    }

                    val dx = tracked.position.x - down.position.x
                    val dy = tracked.position.y - down.position.y
                    if (!isDragging && abs(dx) > viewConfiguration.touchSlop && abs(dx) >= abs(dy)) {
                        isDragging = true
                        dragStartValue = resolvedThumbState.position.value
                        dragAnchorX = tracked.position.x
                        if (!removeAnimations) {
                            resolvedThumbState.holdLifted(animationScope)
                        }
                    }

                    if (isDragging) {
                        tracked.consume()
                        val deltaX = tracked.position.x - dragAnchorX
                        val dragTarget = (dragStartValue + deltaX / tabW * dir).fastCoerceIn(0f, maxIdx.toFloat())
                        if (removeAnimations) {
                            resolvedThumbState.snapTo(dragTarget.fastRoundToInt(), animationScope)
                        } else {
                            resolvedThumbState.dragTo(dragTarget, animationScope)
                            if (useRefractionShaders) {
                                interactiveHighlight.onPressMove(tracked.position)
                                animationScope.launch {
                                    offsetAnimation.snapTo(tracked.position.x - down.position.x)
                                }
                            }
                        }
                    }
                }

                if (useRefractionShaders) {
                    interactiveHighlight.onPressEnd()
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, TabMotion.PanelOffsetSpring)
                    }
                }

                if (isDragging) {
                    val nearest = resolvedThumbState.activeTargetIndex.fastCoerceIn(0, maxIdx)
                    if (!removeAnimations) {
                        resolvedThumbState.triggerSelect(nearest, animationScope)
                    } else {
                        resolvedThumbState.snapTo(nearest, animationScope)
                    }
                    currentOnTabSelected(nearest)
                } else if (!upInside && !removeAnimations) {
                    resolvedThumbState.relax(animationScope)
                }
            }
        }

        val barShape = Capsule()

        // 1. Base Liquid Glass Bar (inflates symmetrically & clears scrim/blur while interacting)
        val containerModifier = if (useBlurBackdrop) {
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { barShape },
                    effects = {
                        val lift = resolvedThumbState.lift.value
                        if (useRefractionShaders) vibrancy()
                        blur(Glass.BlurRadius.toPx() * lerp(1f, TabMotion.BarActiveBlurFraction, lift))
                        if (useRefractionShaders) {
                            lens(Glass.LensHeight.toPx(), Glass.LensAmount.toPx())
                        }
                    },
                    highlight = { Highlight.Default.copy(alpha = Glass.RimAlpha) },
                    layerBlock = {
                        val barScale = resolvedThumbState.frame().barScale
                        scaleX = barScale
                        scaleY = barScale
                    },
                    onDrawSurface = {
                        val scrimAlpha = resolvedThumbState.frame().barScrimAlpha(containerColor.alpha)
                        drawRect(containerColor.copy(alpha = scrimAlpha))
                    }
                )
                .then(if (useRefractionShaders) interactiveHighlight.modifier else Modifier)
        } else {
            val fallbackFill = if (liquidGlassEnabled) containerColor else Glass.fallbackFill(isDark)
            Modifier
                .graphicsLayer {
                    val barScale = resolvedThumbState.frame().barScale
                    scaleX = barScale
                    scaleY = barScale
                }
                .clip(barShape)
                .drawBehind {
                    val scrimAlpha = resolvedThumbState.frame().barScrimAlpha(fallbackFill.alpha)
                    drawRect(fallbackFill.copy(alpha = scrimAlpha))
                }
                .rim(shape = barShape, isDark = isDark)
        }

        val barHeightPx = with(density) { height.roundToPx() }
        // Unified layout modifier resizing & positioning the single thumb (stretches wide along travel velocity)
        val thumbLayoutModifier = Modifier.layout { measurable, constraints ->
            val pos = resolvedThumbState.position.value
            val frame = resolvedThumbState.frame()
            val w = (currentTabWidthPx * frame.widthScale).roundToInt().coerceAtLeast(1)
            val h = (thumbHeightPx * frame.heightScale).roundToInt().coerceAtLeast(1)
            val placeable = measurable.measure(Constraints.fixed(w, h))
            val rawStart = paddingPx + if (currentIsLtr) {
                pos * currentTabWidthPx
            } else {
                tabsWidthPx - (pos + 1f) * currentTabWidthPx
            }
            val centerX = rawStart + currentTabWidthPx / 2f + panelOffset
            val centerY = barHeightPx / 2f
            val placeX = (centerX - w / 2f).roundToInt()
            val placeY = (centerY - h / 2f).roundToInt()
            val layoutW = if (constraints.hasBoundedWidth) constraints.maxWidth else barWidthPx.roundToInt()
            layout(layoutW, barHeightPx) {
                placeable.placeRelative(x = placeX, y = placeY)
            }
        }

        // Parent Box captures Initial pointer events across ALL siblings (Row 1, Row 2a, Row 3b)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .then(barPointerModifier),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = containerModifier
                    .height(height)
                    .fillMaxWidth()
                    .padding(horizontal = contentPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val idleAlpha = if (isDark) TabMotion.IdleTabAlphaDark else TabMotion.IdleTabAlphaLight
                val tabsContentModifier = if (useRefractionShaders) {
                    Modifier.alpha(idleAlpha)
                } else {
                    // Cut out the active thumb bounds so unselected ink does not fringe under accentColor
                    Modifier
                        .alpha(idleAlpha)
                        .drawWithContent {
                            val pos = resolvedThumbState.position.value
                            val frame = resolvedThumbState.frame()
                            val tabW = size.width / currentTabsCount.coerceAtLeast(1)
                            val centerX = if (isLtr) {
                                (pos + 0.5f) * tabW
                            } else {
                                size.width - (pos + 0.5f) * tabW
                            }
                            val halfW = (tabW * frame.widthScale) / 2f
                            clipRect(
                                left = (centerX - halfW).coerceIn(0f, size.width),
                                top = -size.height,
                                right = (centerX + halfW).coerceIn(0f, size.width),
                                bottom = size.height * 2f,
                                clipOp = ClipOp.Difference
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                }
                Row(
                    modifier = tabsContentModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }

            if (useRefractionShaders) {
                // 2a. API 33+: Accent-tinted magnified (IconMagnify) copy captured into tabsBackdrop
                CompositionLocalProvider(
                    LocalLiquidBottomTabScale provides { TabMotion.IconMagnify }
                ) {
                    Row(
                        Modifier
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .layerBackdrop(tabsBackdrop)
                            .graphicsLayer { translationX = panelOffset }
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { barShape },
                                effects = {
                                    val lift = resolvedThumbState.lift.value
                                    vibrancy()
                                    blur(Glass.BlurRadius.toPx() * lerp(1f, TabMotion.BarActiveBlurFraction, lift))
                                },
                                onDrawSurface = {
                                    val scrimAlpha = resolvedThumbState.frame().barScrimAlpha(containerColor.alpha)
                                    drawRect(containerColor.copy(alpha = scrimAlpha))
                                }
                            )
                            .then(interactiveHighlight.modifier)
                            .height(thumbHeight)
                            .fillMaxWidth()
                            .padding(horizontal = contentPadding)
                            .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }

                // 3a. API 33+: Single Draggable / Travelling Lens Thumb (8dp -> 28dp edge refraction)
                Box(
                    Modifier
                        .then(thumbLayoutModifier)
                        .drawBackdrop(
                            backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                            shape = { barShape },
                            effects = {
                                val lift = resolvedThumbState.lift.value
                                val lensH = lerp(
                                    TabMotion.ThumbLensHeightIdle.toPx(),
                                    TabMotion.ThumbLensHeightLifted.toPx(),
                                    lift
                                )
                                val lensAmt = lerp(
                                    TabMotion.ThumbLensAmountIdle.toPx(),
                                    TabMotion.ThumbLensAmountLifted.toPx(),
                                    lift
                                )
                                lens(lensH, lensAmt, chromaticAberration = true)
                            },
                            highlight = {
                                Highlight.Default.copy(alpha = resolvedThumbState.frame().rimAlpha)
                            },
                            shadow = { Shadow(alpha = resolvedThumbState.lift.value) },
                            innerShadow = {
                                val lift = resolvedThumbState.lift.value
                                InnerShadow(
                                    radius = TabMotion.ThumbInnerShadowRadius * lift,
                                    alpha = lift
                                )
                            },
                            onDrawSurface = {
                                val frame = resolvedThumbState.frame()
                                val lift = resolvedThumbState.lift.value
                                if (frame.idleFillAlpha > 0f) {
                                    drawRect(indicatorColor, alpha = frame.idleFillAlpha)
                                }
                                drawRect(Color.Black.copy(alpha = TabMotion.LiftedLensSurfaceAlpha * lift))
                            }
                        )
                )
            } else {
                // 2b & 3b. Below API 33 (or Glass OFF): plain neutral capsule with identical TabMotion physics
                Box(
                    Modifier
                        .then(thumbLayoutModifier)
                        .drawBehind {
                            val frame = resolvedThumbState.frame()
                            val radius = size.minDimension / 2f
                            val corner = CornerRadius(radius, radius)
                            val fillTint = indicatorColor.copy(alpha = indicatorColor.alpha * frame.idleFillAlpha)
                            if (fillTint.alpha > 0f) {
                                drawRoundRect(color = fillTint, cornerRadius = corner)
                            }
                            val rimBase = if (isDark) Color.White else Color.Black
                            val rimEdgeAlpha = frame.rimAlpha * if (isDark) 1f else TabMotion.LightFallbackRimFactor
                            val rimBrush = Brush.verticalGradient(
                                0.0f to rimBase.copy(alpha = rimEdgeAlpha),
                                0.5f to rimBase.copy(alpha = rimEdgeAlpha * TabMotion.IdleRimAlpha),
                                1.0f to rimBase.copy(alpha = rimEdgeAlpha)
                            )
                            drawRoundRect(
                                brush = rimBrush,
                                cornerRadius = corner,
                                style = Stroke(width = TabMotion.FallbackRimWidth.toPx())
                            )
                        }
                )

                CompositionLocalProvider(
                    LocalLiquidBottomTabScale provides { TabMotion.IconMagnify }
                ) {
                    Row(
                        Modifier
                            .clearAndSetSemantics {}
                            .height(thumbHeight)
                            .fillMaxWidth()
                            .padding(horizontal = contentPadding)
                            .drawWithContent {
                                val pos = resolvedThumbState.position.value
                                val frame = resolvedThumbState.frame()
                                val tabW = size.width / currentTabsCount.coerceAtLeast(1)
                                val centerX = if (isLtr) {
                                    (pos + 0.5f) * tabW
                                } else {
                                    size.width - (pos + 0.5f) * tabW
                                }
                                val halfW = (tabW * frame.widthScale) / 2f
                                clipRect(
                                    left = (centerX - halfW).coerceIn(0f, size.width),
                                    top = -size.height,
                                    right = (centerX + halfW).coerceIn(0f, size.width),
                                    bottom = size.height * 2f
                                ) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                            .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}
