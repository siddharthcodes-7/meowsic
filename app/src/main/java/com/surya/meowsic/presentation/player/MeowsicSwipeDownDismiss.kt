package com.surya.meowsic.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

@Composable
fun MeowsicSwipeDownDismissContainer(
    enabled: Boolean = true,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissDistancePx = with(density) { 120.dp.toPx() }
    val dismissVelocityPx = with(density) { 650.dp.toPx() }

    val offsetY = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(2400f) }
    var isDismissing by remember { mutableStateOf(false) }

    fun finishDrag(velocityY: Float) {
        if (isDismissing) return
        val shouldDismiss = offsetY.value > dismissDistancePx ||
            (offsetY.value > 24f && velocityY > dismissVelocityPx)

        if (shouldDismiss) {
            isDismissing = true
            scope.launch {
                // Animate smoothly all the way past the bottom of the screen.
                // NEVER call offsetY.snapTo(0f) after onDismiss() — doing so causes
                // the player to flash/stick back onscreen during parent AnimatedVisibility exit.
                offsetY.animateTo(
                    targetValue = containerHeightPx.coerceAtLeast(1600f),
                    initialVelocity = velocityY.coerceAtLeast(0f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                onDismiss()
            }
        } else {
            scope.launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    // Handles drags that start inside a scrollable child (e.g. lyrics LazyColumn/verticalScroll)
    // ONLY after the child reaches top scroll offset == 0.
    val nestedScrollConnection = remember(enabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || isDismissing) return Offset.Zero
                if (offsetY.value > 0f && available.y < 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumedY = next - offsetY.value
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetY.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!enabled || isDismissing || source != NestedScrollSource.UserInput) {
                    return Offset.Zero
                }
                if (available.y > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!enabled || isDismissing || offsetY.value <= 0f) return Velocity.Zero
                finishDrag(available.y)
                return available
            }
        }
    }

    val progress = (offsetY.value / (containerHeightPx * 0.5f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val scale = 1f - (progress * 0.04f)
    val cornerDp = (progress * 28f).dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.height > 0) containerHeightPx = size.height.toFloat()
            }
            .nestedScroll(nestedScrollConnection)
            // Handles drags on NON-scrollable areas (album art, header, background) without
            // fighting scrollable children: skips any pointer change already consumed by a child.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onVerticalDrag = { change, dragAmount ->
                        if (isDismissing || change.isConsumed) return@detectVerticalDragGestures
                        if (dragAmount > 0f || offsetY.value > 0f) {
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val next = (offsetY.value + dragAmount).coerceAtLeast(0f)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { offsetY.snapTo(next) }
                            if (next > 0f) change.consume()
                        }
                    },
                    onDragEnd = {
                        if (!isDismissing && offsetY.value > 0f) {
                            finishDrag(tracker.calculateVelocity().y)
                        }
                    },
                    onDragCancel = {
                        if (!isDismissing && offsetY.value > 0f) finishDrag(0f)
                    }
                )
            }
            .graphicsLayer {
                translationY = offsetY.value
                scaleX = scale
                scaleY = scale
                shape = RoundedCornerShape(cornerDp)
                clip = offsetY.value > 1f
            },
        content = content
    )
}
