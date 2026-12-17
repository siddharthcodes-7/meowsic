package com.surya.meowsic.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

private const val GLASS_SAMPLE_SIZE = 5
private const val GLASS_SAMPLE_INTERVAL_MS = 2_500L
private const val GLASS_LUMINANCE_THRESHOLD = 0.02f

/**
 * Periodically samples a 5x5 GPU-rendered copy of the backdrop behind a frosted
 * glass surface so blur radius and dark scrim adapt smoothly to bright vs. dark artwork.
 */
@Composable
fun rememberMeowsicGlassLuminance(
    source: GraphicsLayer,
    enabled: Boolean,
): State<Float> {
    val sample = rememberGraphicsLayer()
    val luminance = remember { Animatable(0.45f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(source, sample, enabled, lifecycle, density, layoutDirection) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val pixels = IntArray(GLASS_SAMPLE_SIZE * GLASS_SAMPLE_SIZE)
            while (isActive) {
                val sourceSize = source.size
                if (sourceSize.width > 0 && sourceSize.height > 0) {
                    val target = try {
                        sample.record(
                            density,
                            layoutDirection,
                            IntSize(GLASS_SAMPLE_SIZE, GLASS_SAMPLE_SIZE),
                        ) {
                            scale(
                                scaleX = GLASS_SAMPLE_SIZE.toFloat() / sourceSize.width,
                                scaleY = GLASS_SAMPLE_SIZE.toFloat() / sourceSize.height,
                                pivot = Offset.Zero,
                            ) {
                                drawLayer(source)
                            }
                        }
                        sample.toImageBitmap().readPixels(pixels)
                        val average = pixels.sumOf { color ->
                            val r = (color shr 16 and 0xFF) / 255.0
                            val g = (color shr 8 and 0xFF) / 255.0
                            val b = (color and 0xFF) / 255.0
                            0.2126 * r + 0.7152 * g + 0.0722 * b
                        } / pixels.size
                        average.toFloat().coerceIn(0.3f, 0.8f)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Keep the last valid luminance and retry on next lifecycle start
                        return@repeatOnLifecycle
                    }
                    if (abs(target - luminance.targetValue) >= GLASS_LUMINANCE_THRESHOLD) {
                        luminance.animateTo(target, tween(500))
                    }
                }
                delay(GLASS_SAMPLE_INTERVAL_MS)
            }
        }
    }
    return luminance.asState()
}
