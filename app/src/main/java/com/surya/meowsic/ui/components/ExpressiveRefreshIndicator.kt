package com.surya.meowsic.ui.components

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

private const val MORPH_STEP_DURATION_MS = 650

/**
 * Meowsic Material 3 Expressive Pull-to-Refresh Indicator.
 *
 * Uses Material 3 [PullToRefreshDefaults.IndicatorBox] for native spring-retract placement
 * together with precomputed normalized [RoundedPolygon] [Morph] pairs rendered via
 * zero-allocation path reuse at 60/120fps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressivePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    elevation: Dp = 6.dp,
    maxDistance: Dp = 64.dp,
) {
    val distanceFraction = state.distanceFraction
    val morphPairs = remember { buildExpressiveMorphSequence() }

    val targetGlyphScale = if (isRefreshing) {
        1f
    } else {
        (distanceFraction * 1.15f).coerceIn(0f, 1f)
    }
    val glyphScale by animateFloatAsState(
        targetValue = targetGlyphScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "expressiveRefreshScale"
    )

    val cycleRotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "expressiveRefreshSpin")
        val animPhase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = morphPairs.size.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = MORPH_STEP_DURATION_MS * morphPairs.size,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "expressiveMorphPhase"
        )
        animPhase
    } else {
        0f
    }

    val pullFraction = distanceFraction.coerceIn(0f, 1.35f)
    var settledPhase by remember { mutableFloatStateOf(0f) }
    var settledRotation by remember { mutableFloatStateOf(0f) }

    val phase = if (isRefreshing) cycleRotation else settledPhase
    val morphCount = morphPairs.size
    val normalizedPhase = ((phase % morphCount) + morphCount) % morphCount
    val segmentIndex = normalizedPhase.toInt().coerceIn(0, morphCount - 1)
    val rawSegmentFraction = normalizedPhase - segmentIndex
    val easedSegmentProgress = FastOutSlowInEasing.transform(rawSegmentFraction)

    val rotationDegrees = if (isRefreshing) {
        // Combine continuous base spin with per-morph eased turn (720 deg / cycle -> 0 mod 360 seamless wrap).
        val morphTurn = (segmentIndex + easedSegmentProgress) * (360f / morphCount)
        val continuousTurn = normalizedPhase * (360f / morphCount)
        morphTurn + continuousTurn
    } else if (settledPhase > 0f) {
        // Coast smoothly from the final refresh angle while retracting back behind the top bar.
        settledRotation + (1f - pullFraction.coerceAtMost(1f)) * 45f
    } else {
        pullFraction * 180f
    }

    SideEffect {
        if (isRefreshing) {
            settledPhase = normalizedPhase
            settledRotation = rotationDegrees
        }
    }

    val isHidden = !isRefreshing && distanceFraction <= 0.01f
    LaunchedEffect(isHidden) {
        if (isHidden) {
            settledPhase = 0f
            settledRotation = 0f
        }
    }

    val androidPath = remember { AndroidPath() }
    val composePath = remember(androidPath) { androidPath.asComposePath() }
    val scaleMatrix = remember { Matrix() }

    PullToRefreshDefaults.IndicatorBox(
        state = state,
        isRefreshing = isRefreshing,
        modifier = modifier,
        maxDistance = maxDistance,
        shape = CircleShape,
        containerColor = containerColor,
        elevation = elevation
    ) {
        Canvas(
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = glyphScale
                    scaleY = glyphScale
                    rotationZ = rotationDegrees
                }
        ) {
            androidPath.rewind()
            morphPairs[segmentIndex].toPath(easedSegmentProgress, androidPath)
            scaleMatrix.reset()
            scaleMatrix.setScale(size.width, size.height)
            androidPath.transform(scaleMatrix)
            drawPath(
                path = composePath,
                color = indicatorColor
            )
        }
    }
}

private fun buildExpressiveMorphSequence(): List<Morph> {
    val softCircle = RoundedPolygon.circle(numVertices = 10).normalized()
    val fourLeafClover = RoundedPolygon.star(
        numVerticesPerRadius = 4,
        radius = 1f,
        innerRadius = 0.56f,
        rounding = CornerRounding(radius = 0.35f, smoothing = 0.25f),
        innerRounding = CornerRounding(radius = 0.28f, smoothing = 0.25f)
    ).normalized()
    val squircle = RoundedPolygon.rectangle(
        width = 1.6f,
        height = 1.6f,
        rounding = CornerRounding(radius = 0.45f, smoothing = 0.35f)
    ).normalized()
    val sunnyBurst = RoundedPolygon.star(
        numVerticesPerRadius = 8,
        radius = 1f,
        innerRadius = 0.74f,
        rounding = CornerRounding(radius = 0.22f, smoothing = 0.15f),
        innerRounding = CornerRounding(radius = 0.22f, smoothing = 0.15f)
    ).normalized()
    val sixPetalScallop = RoundedPolygon.star(
        numVerticesPerRadius = 6,
        radius = 1f,
        innerRadius = 0.68f,
        rounding = CornerRounding(radius = 0.32f, smoothing = 0.2f),
        innerRounding = CornerRounding(radius = 0.28f, smoothing = 0.2f)
    ).normalized()
    val softDiamond = RoundedPolygon.star(
        numVerticesPerRadius = 4,
        radius = 1f,
        innerRadius = 0.72f,
        rounding = CornerRounding(radius = 0.42f, smoothing = 0.3f),
        innerRounding = CornerRounding(radius = 0.42f, smoothing = 0.3f)
    ).normalized()

    val shapes = listOf(
        softCircle,
        fourLeafClover,
        squircle,
        sunnyBurst,
        sixPetalScallop,
        softDiamond
    )

    return List(shapes.size) { index ->
        Morph(
            start = shapes[index],
            end = shapes[(index + 1) % shapes.size]
        )
    }
}
