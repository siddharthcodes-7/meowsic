package com.surya.meowsic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Meowsic Material 3 Expressive Morphing Polygon Pull-to-Refresh Indicator.
 * Morphs smoothly between:
 *  0 -> 10-point spiky scalloped star (Soft Burst)
 *  1 -> Rounded Pentagon
 *  2 -> 4-lobe Clover
 *  3 -> 8-point Scalloped Cookie
 *  4 -> Soft Rounded Triangle / Shield
 *  5 -> 12-point Starburst
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressivePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    containerColor: Color = Color(0xFF3E4F66),
    indicatorColor: Color = Color(0xFFD6E3FF),
    threshold: Dp = PullToRefreshDefaults.PositionalThreshold,
    indicatorSize: Dp = 48.dp
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { threshold.toPx() }
    val pullFraction = state.distanceFraction.coerceIn(0f, 1.5f)
    val visibleProgress = if (isRefreshing) 1f else pullFraction.coerceIn(0f, 1f)

    if (!isRefreshing && pullFraction <= 0.01f) return

    val translateY = if (isRefreshing) {
        thresholdPx * 0.72f
    } else {
        (pullFraction.coerceAtMost(1.25f) * thresholdPx * 0.72f)
    }

    val scale = if (isRefreshing) {
        1f
    } else {
        (0.35f + 0.65f * visibleProgress).coerceIn(0.35f, 1.05f)
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                translationY = translateY
                scaleX = scale
                scaleY = scale
                alpha = visibleProgress.coerceIn(0f, 1f)
            }
            .size(indicatorSize)
            .shadow(elevation = 8.dp, shape = CircleShape),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            ExpressiveMorphingShape(
                isRefreshing = isRefreshing,
                pullFraction = pullFraction,
                color = indicatorColor,
                modifier = Modifier.size(indicatorSize * 0.66f)
            )
        }
    }
}

@Composable
private fun ExpressiveMorphingShape(
    isRefreshing: Boolean,
    pullFraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shapeCount = 6
    var currentShapeIdx by remember { mutableIntStateOf(0) }
    var nextShapeIdx by remember { mutableIntStateOf(1) }
    val morphProgress = remember { Animatable(0f) }

    // Continuous smooth rotation while refreshing
    val infiniteTransition = rememberInfiniteTransition(label = "expressiveRefreshRot")
    val continuousRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "refreshSpin"
    )

    // Spring-damped polygon morph cycle (matches Material 3 Expressive LoadingIndicator cadence)
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            while (true) {
                morphProgress.snapTo(0f)
                morphProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessLow
                    )
                )
                currentShapeIdx = nextShapeIdx
                nextShapeIdx = (nextShapeIdx + 1) % shapeCount
                delay(180L)
            }
        } else {
            morphProgress.snapTo(0f)
            currentShapeIdx = 0
            nextShapeIdx = 1
        }
    }

    val path = remember { Path() }
    val activeMorph = if (isRefreshing) {
        morphProgress.value.coerceIn(0f, 1f)
    } else {
        // While user drags down, smoothly morph from Spiky Burst (0) toward Rounded Pentagon (1)
        pullFraction.coerceIn(0f, 1f)
    }

    val rotationDegrees = if (isRefreshing) {
        continuousRotation
    } else {
        pullFraction * 140f
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxRadius = minOf(size.width, size.height) * 0.48f
        val steps = 120
        val rotRad = (rotationDegrees * PI / 180.0)

        path.reset()
        for (i in 0 until steps) {
            val theta = (2.0 * PI * i) / steps
            val rFrom = sampleExpressiveShapeRadius(currentShapeIdx, theta)
            val rTo = sampleExpressiveShapeRadius(nextShapeIdx, theta)
            val rNorm = rFrom + (rTo - rFrom) * activeMorph
            val r = maxRadius * rNorm

            val angle = theta + rotRad
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        drawPath(path = path, color = color)
    }
}

/**
 * Polar radius functions [0f..1f] producing the exact Material 3 Expressive LoadingIndicator shapes.
 */
private fun sampleExpressiveShapeRadius(shapeIndex: Int, theta: Double): Float {
    return when (shapeIndex % 6) {
        // 0: 10-point Spiky Scalloped Star (Soft Burst — Screenshot 2)
        0 -> {
            val wave = cos(10.0 * theta)
            (0.84 + 0.16 * wave).toFloat()
        }
        // 1: Rounded Pentagon (Screenshot 1)
        1 -> {
            roundedPolygonRadius(sides = 5, theta = theta, roundness = 0.24)
        }
        // 2: 4-Lobe Clover
        2 -> {
            val wave = cos(4.0 * theta)
            (0.80 + 0.20 * wave).toFloat()
        }
        // 3: 8-Point Scalloped Cookie
        3 -> {
            val wave = abs(cos(4.0 * theta)).pow(0.65)
            (0.78 + 0.22 * wave).toFloat()
        }
        // 4: Rounded Hexagon / Cushion
        4 -> {
            roundedPolygonRadius(sides = 6, theta = theta, roundness = 0.28)
        }
        // 5: 12-Point Expressive Starburst
        else -> {
            val wave = cos(12.0 * theta)
            (0.86 + 0.14 * wave).toFloat()
        }
    }
}

private fun roundedPolygonRadius(sides: Int, theta: Double, roundness: Double): Float {
    val sector = (2.0 * PI) / sides
    val localAngle = ((theta % sector) + sector) % sector - sector / 2.0
    val rawPoly = cos(PI / sides) / cos(localAngle)
    // Blend polygon radius with unit circle based on roundness for smooth M3 Expressive corners
    val blended = rawPoly * (1.0 - roundness) + 0.92 * roundness
    return (blended * 0.92).coerceIn(0.55, 1.0).toFloat()
}
