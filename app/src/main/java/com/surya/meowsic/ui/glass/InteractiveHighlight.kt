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
 * catalog/utils/InteractiveHighlight.kt
 */
package com.surya.meowsic.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

    private val shader =
        if (isRuntimeShaderSupported()) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
            )
        } else {
            null
        }

    fun onPressStart(downPosition: Offset) {
        startPosition = downPosition
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { positionAnimation.snapTo(startPosition) }
        }
    }

    fun onPressMove(currentPosition: Offset) {
        animationScope.launch { positionAnimation.snapTo(currentPosition) }
    }

    fun onPressEnd() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
        }
    }

    val modifier: Modifier =
        Modifier.drawWithContent {
            val progress = pressProgressAnimation.value
            if (progress > 0f) {
                if (shader != null) {
                    drawRect(
                        Color.White.copy(0.08f * progress),
                        blendMode = BlendMode.Plus
                    )
                    shader.apply {
                        val pos = position(size, positionAnimation.value)
                        setFloatUniform("size", size.width, size.height)
                        setColorUniform("color", Color.White.copy(0.15f * progress))
                        setFloatUniform("radius", size.minDimension * 1.5f)
                        setFloatUniform(
                            "position",
                            pos.x.fastCoerceIn(0f, size.width),
                            pos.y.fastCoerceIn(0f, size.height)
                        )
                    }
                    drawRect(
                        ShaderBrush(shader.asComposeShader()),
                        blendMode = BlendMode.Plus
                    )
                } else {
                    drawRect(
                        Color.White.copy(0.25f * progress),
                        blendMode = BlendMode.Plus
                    )
                }
            }

            drawContent()
        }

    val gestureModifier: Modifier =
        Modifier.pointerInput(animationScope) {
            inspectDragGestures(
                onDragStart = { down -> onPressStart(down.position) },
                onDragEnd = { onPressEnd() },
                onDragCancel = { onPressEnd() }
            ) { change, _ ->
                onPressMove(change.position)
            }
        }
}

/**
 * Observe-only [InteractiveHighlight] + subtle LiquidButton press scale/squash.
 * Uses [PointerEventPass.Initial] without consuming events so taps & swipes pass through cleanly.
 */
@Composable
fun Modifier.liquidInteractivePress(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val animationScope = rememberCoroutineScope()
    val highlight = remember(animationScope) { InteractiveHighlight(animationScope) }

    return this
        .pointerInput(highlight) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val down = event.changes.fastFirstOrNull { it.pressed && !it.previousPressed }
                    if (down != null) {
                        val pointerId = down.id
                        highlight.onPressStart(down.position)
                        while (true) {
                            val moveEvent = awaitPointerEvent(PointerEventPass.Initial)
                            val tracked = moveEvent.changes.fastFirstOrNull { it.id == pointerId }
                            if (tracked == null || tracked.changedToUpIgnoreConsumed() || !tracked.pressed) {
                                highlight.onPressEnd()
                                break
                            } else if (tracked.position != tracked.previousPosition) {
                                highlight.onPressMove(tracked.position)
                            }
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val p = highlight.pressProgress
            if (p > 0.0005f) {
                val h = size.height.coerceAtLeast(1f)
                val w = size.width.coerceAtLeast(1f)
                val scale = lerp(1f, 1f + 4f.dp.toPx() / h, p)
                val maxOffset = size.minDimension.coerceAtLeast(1f)
                val offset = highlight.offset
                translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)
                val maxDragScale = 4f.dp.toPx() / h
                val angle = atan2(offset.y, offset.x)
                val maxDim = size.maxDimension.coerceAtLeast(1f)
                scaleX = scale + maxDragScale * abs(cos(angle) * offset.x / maxDim) * (w / h).fastCoerceAtMost(1f)
                scaleY = scale + maxDragScale * abs(sin(angle) * offset.y / maxDim) * (h / w).fastCoerceAtMost(1f)
            }
        }
        .then(highlight.modifier)
}
