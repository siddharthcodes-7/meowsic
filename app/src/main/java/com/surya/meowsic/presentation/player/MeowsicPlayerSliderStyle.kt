package com.surya.meowsic.presentation.player

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

enum class MeowsicSliderStyle(val label: String) {
    BAR("Bar"),
    WAVY("Wavy"),
    SLIM("Slim"),
    SQUIGGLY("Squiggly")
}

/**
 * Persistent preference store for the Meowsic full-screen player seekbar style.
 */
object MeowsicSliderPreferences {
    private const val PREFS_NAME = "meowsic_ui_prefs"
    private const val KEY_SLIDER_STYLE = "player_slider_style"

    private val _style = MutableStateFlow(MeowsicSliderStyle.WAVY)
    val style: StateFlow<MeowsicSliderStyle> = _style.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SLIDER_STYLE, MeowsicSliderStyle.WAVY.name)
        _style.value = runCatching { MeowsicSliderStyle.valueOf(saved ?: "") }
            .getOrDefault(MeowsicSliderStyle.WAVY)
    }

    fun setStyle(context: Context, style: MeowsicSliderStyle) {
        _style.value = style
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SLIDER_STYLE, style.name)
            .apply()
    }
}

/**
 * Unified player seekbar that renders the active [MeowsicSliderStyle] from [MeowsicSliderPreferences].
 */
@Composable
fun MeowsicPlayerSeekbar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MeowsicSliderPreferences.init(context) }
    val sliderStyle by MeowsicSliderPreferences.style.collectAsState()

    when (sliderStyle) {
        MeowsicSliderStyle.BAR -> MeowsicBarSlider(
            value = value,
            valueRange = valueRange,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = modifier
        )

        MeowsicSliderStyle.WAVY -> MeowsicWavySlider(
            value = value,
            valueRange = valueRange,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = modifier
        )

        MeowsicSliderStyle.SLIM -> MeowsicSlimSlider(
            value = value,
            valueRange = valueRange,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = modifier
        )

        MeowsicSliderStyle.SQUIGGLY -> MeowsicSquigglySlider(
            value = value,
            valueRange = valueRange,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = modifier
        )
    }
}

/**
 * Material 3 expressive thick bar seekbar with a vertical pill handle and stop dot.
 */
@Composable
fun MeowsicBarSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }

    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 32.dp else 28.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "barThumbHeight"
    )

    val thumbWidthPx = with(density) { 4.dp.toPx() }
    val barHeightPx = with(density) { 12.dp.toPx() }
    val gapPx = with(density) { 6.dp.toPx() }
    val stopDotRadiusPx = with(density) { 1.5.dp.toPx() }
    val fraction = normalizeFraction(value, valueRange)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .meowsicSeekbarGestures(
                valueRange = valueRange,
                horizontalInsetPx = thumbWidthPx / 2f,
                onInteractionChanged = { isDragging = it },
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
    ) {
        drawBarSliderGeometry(
            fraction = fraction,
            activeColor = activeColor,
            inactiveTrackColor = inactiveColor.copy(alpha = 0.28f),
            stopDotColor = activeColor.copy(alpha = 0.6f),
            barHeightPx = barHeightPx,
            thumbWidthPx = thumbWidthPx,
            thumbHeightPx = with(density) { thumbHeight.toPx() },
            gapPx = gapPx,
            stopDotRadiusPx = stopDotRadiusPx
        )
    }
}

/**
 * Flowing animated sine-wave seekbar with a circular dot thumb that flattens when paused or dragged.
 */
@Composable
fun MeowsicWavySlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    val animateWave = isPlaying && !isDragging

    val amplitudePx by animateFloatAsState(
        targetValue = if (animateWave) with(density) { 4.5.dp.toPx() } else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "wavyAmplitude"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 7.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "wavyThumbRadius"
    )
    val phaseRad = rememberWavePhase(isActive = animateWave, speedRadPerSec = 2.4f)

    val strokeWidthPx = with(density) { 3.5.dp.toPx() }
    val waveLengthPx = with(density) { 42.dp.toPx() }
    val maxThumbRadiusPx = with(density) { 9.dp.toPx() }
    val thumbGapPx = with(density) { 2.dp.toPx() }
    val endDotRadiusPx = with(density) { 1.5.dp.toPx() }
    val wavePath = remember { Path() }
    val fraction = normalizeFraction(value, valueRange)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .meowsicSeekbarGestures(
                valueRange = valueRange,
                horizontalInsetPx = maxThumbRadiusPx,
                onInteractionChanged = { isDragging = it },
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
    ) {
        drawWavySliderGeometry(
            wavePath = wavePath,
            fraction = fraction,
            activeColor = activeColor,
            inactiveTrackColor = inactiveColor.copy(alpha = 0.30f),
            endDotColor = activeColor.copy(alpha = 0.6f),
            strokeWidthPx = strokeWidthPx,
            amplitudePx = amplitudePx,
            waveLengthPx = waveLengthPx,
            phaseRad = phaseRad,
            thumbRadiusPx = with(density) { thumbRadius.toPx() },
            trackInsetPx = maxThumbRadiusPx,
            gapPx = thumbGapPx,
            endDotRadiusPx = endDotRadiusPx
        )
    }
}

/**
 * Minimal thumb-free capsule seekbar that expands smoothly with a spring while pressed or dragged.
 */
@Composable
fun MeowsicSlimSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isInteracting by remember { mutableStateOf(false) }

    val capsuleHeight by animateDpAsState(
        targetValue = if (isInteracting) 14.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slimHeight"
    )
    val clipPath = remember { Path() }
    val fraction = normalizeFraction(value, valueRange)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .meowsicSeekbarGestures(
                valueRange = valueRange,
                horizontalInsetPx = 0f,
                onInteractionChanged = { isInteracting = it },
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
    ) {
        drawSlimSliderGeometry(
            clipPath = clipPath,
            fraction = fraction,
            activeColor = activeColor,
            inactiveTrackColor = inactiveColor.copy(alpha = 0.26f),
            barHeightPx = with(density) { capsuleHeight.toPx() }
        )
    }
}

/**
 * High-frequency squiggly sine-wave seekbar with a compact vertical pill handle.
 */
@Composable
fun MeowsicSquigglySlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    val animateWave = isPlaying && !isDragging

    val amplitudePx by animateFloatAsState(
        targetValue = if (animateWave) with(density) { 3.5.dp.toPx() } else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "squigglyAmplitude"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 24.dp else 20.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "squigglyThumbHeight"
    )
    val phaseRad = rememberWavePhase(isActive = animateWave, speedRadPerSec = 3.2f)

    val strokeWidthPx = with(density) { 3.5.dp.toPx() }
    val waveLengthPx = with(density) { 26.dp.toPx() }
    val thumbWidthPx = with(density) { 4.dp.toPx() }
    val thumbGapPx = with(density) { 4.dp.toPx() }
    val wavePath = remember { Path() }
    val fraction = normalizeFraction(value, valueRange)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .meowsicSeekbarGestures(
                valueRange = valueRange,
                horizontalInsetPx = thumbWidthPx / 2f,
                onInteractionChanged = { isDragging = it },
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
    ) {
        drawSquigglySliderGeometry(
            wavePath = wavePath,
            fraction = fraction,
            activeColor = activeColor,
            inactiveTrackColor = inactiveColor.copy(alpha = 0.30f),
            strokeWidthPx = strokeWidthPx,
            amplitudePx = amplitudePx,
            waveLengthPx = waveLengthPx,
            phaseRad = phaseRad,
            thumbWidthPx = thumbWidthPx,
            thumbHeightPx = with(density) { thumbHeight.toPx() },
            gapPx = thumbGapPx
        )
    }
}

/**
 * Modal 2x2 visual preview dialog for choosing the active [MeowsicSliderStyle].
 */
@Composable
fun MeowsicSliderStyleDialog(
    currentStyle: MeowsicSliderStyle,
    onSelect: (MeowsicSliderStyle) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val haptic = LocalHapticFeedback.current
    val onAccentColor = remember(accentColor) {
        if (accentColor.luminance() > 0.45f) Color(0xFF111113) else Color.White
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(
                        start = 22.dp,
                        end = 22.dp,
                        top = 22.dp,
                        bottom = 16.dp
                    )
                ) {
                    Text(
                        text = "Player slider style",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose seekbar wave & style",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val styleRows = remember {
                        listOf(
                            MeowsicSliderStyle.BAR to MeowsicSliderStyle.WAVY,
                            MeowsicSliderStyle.SLIM to MeowsicSliderStyle.SQUIGGLY
                        )
                    }
                    styleRows.forEach { (firstStyle, secondStyle) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            listOf(firstStyle, secondStyle).forEach { style ->
                                SliderStylePreviewCard(
                                    style = style,
                                    isSelected = currentStyle == style,
                                    accentColor = accentColor,
                                    onAccentColor = onAccentColor,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(style)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderStylePreviewCard(
    style: MeowsicSliderStyle,
    isSelected: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val previewActive = if (isSelected) accentColor else onSurface.copy(alpha = 0.85f)
    val previewInactive = onSurface.copy(alpha = 0.22f)
    val path = remember { Path() }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.height(116.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 14.dp)
                ) {
                    val progress = 0.45f
                    when (style) {
                        MeowsicSliderStyle.BAR -> {
                            drawBarSliderGeometry(
                                fraction = progress,
                                activeColor = previewActive,
                                inactiveTrackColor = previewInactive,
                                stopDotColor = previewActive.copy(alpha = 0.6f),
                                barHeightPx = with(density) { 8.dp.toPx() },
                                thumbWidthPx = with(density) { 3.dp.toPx() },
                                thumbHeightPx = with(density) { 20.dp.toPx() },
                                gapPx = with(density) { 3.5.dp.toPx() },
                                stopDotRadiusPx = with(density) { 1.25.dp.toPx() }
                            )
                        }

                        MeowsicSliderStyle.WAVY -> {
                            val thumbRadiusPx = with(density) { 5.dp.toPx() }
                            drawWavySliderGeometry(
                                wavePath = path,
                                fraction = progress,
                                activeColor = previewActive,
                                inactiveTrackColor = previewInactive,
                                endDotColor = previewActive.copy(alpha = 0.6f),
                                strokeWidthPx = with(density) { 2.8.dp.toPx() },
                                amplitudePx = with(density) { 3.2.dp.toPx() },
                                waveLengthPx = with(density) { 24.dp.toPx() },
                                phaseRad = 0f,
                                thumbRadiusPx = thumbRadiusPx,
                                trackInsetPx = thumbRadiusPx,
                                gapPx = with(density) { 1.5.dp.toPx() },
                                endDotRadiusPx = with(density) { 1.25.dp.toPx() }
                            )
                        }

                        MeowsicSliderStyle.SLIM -> {
                            drawSlimSliderGeometry(
                                clipPath = path,
                                fraction = progress,
                                activeColor = previewActive,
                                inactiveTrackColor = previewInactive,
                                barHeightPx = with(density) { 7.dp.toPx() }
                            )
                        }

                        MeowsicSliderStyle.SQUIGGLY -> {
                            drawSquigglySliderGeometry(
                                wavePath = path,
                                fraction = progress,
                                activeColor = previewActive,
                                inactiveTrackColor = previewInactive,
                                strokeWidthPx = with(density) { 2.6.dp.toPx() },
                                amplitudePx = with(density) { 2.8.dp.toPx() },
                                waveLengthPx = with(density) { 13.dp.toPx() },
                                phaseRad = 0f,
                                thumbWidthPx = with(density) { 3.dp.toPx() },
                                thumbHeightPx = with(density) { 15.dp.toPx() },
                                gapPx = with(density) { 3.dp.toPx() }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = onAccentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = style.label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) onAccentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun rememberWavePhase(isActive: Boolean, speedRadPerSec: Float): Float {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isActive, speedRadPerSec) {
        if (!isActive) return@LaunchedEffect
        var lastFrameMs = withFrameMillis { it }
        while (true) {
            val frameMs = withFrameMillis { it }
            val dtSec = ((frameMs - lastFrameMs).coerceIn(0L, 100L)) / 1000f
            lastFrameMs = frameMs
            phase = (phase + dtSec * speedRadPerSec) % TWO_PI
        }
    }
    return phase
}

private fun normalizeFraction(value: Float, valueRange: ClosedFloatingPointRange<Float>): Float {
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f || value.isNaN()) return 0f
    return ((value - valueRange.start) / span).coerceIn(0f, 1f)
}

private fun xToValue(
    x: Float,
    totalWidth: Float,
    horizontalInsetPx: Float,
    valueRange: ClosedFloatingPointRange<Float>
): Float {
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f) return valueRange.start
    val usableWidth = (totalWidth - 2f * horizontalInsetPx).coerceAtLeast(1f)
    val fraction = ((x - horizontalInsetPx) / usableWidth).coerceIn(0f, 1f)
    return valueRange.start + fraction * span
}

private fun Modifier.meowsicSeekbarGestures(
    valueRange: ClosedFloatingPointRange<Float>,
    horizontalInsetPx: Float,
    onInteractionChanged: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentRange by rememberUpdatedState(valueRange)
    val currentInset by rememberUpdatedState(horizontalInsetPx)
    val currentOnInteracting by rememberUpdatedState(onInteractionChanged)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            currentOnInteracting(true)
            var isDragging = false
            var didFinish = false
            var totalDx = 0f
            var totalDy = 0f
            var activePointerId = down.id

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == activePointerId }
                        ?: event.changes.firstOrNull()
                        ?: break
                    activePointerId = change.id

                    if (change.changedToUpIgnoreConsumed()) {
                        if (!isDragging) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnValueChange(
                                xToValue(change.position.x, size.width.toFloat(), currentInset, currentRange)
                            )
                        }
                        change.consume()
                        didFinish = true
                        currentOnFinished()
                        break
                    }

                    if (change.isConsumed && !isDragging) {
                        break
                    }

                    val delta = change.position - change.previousPosition
                    if (!isDragging) {
                        totalDx += delta.x
                        totalDy += delta.y
                        // Yield to vertical scroll or player dismiss gestures if vertical movement leads.
                        if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                            break
                        }
                        if (abs(totalDx) > touchSlop) {
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            change.consume()
                            currentOnValueChange(
                                xToValue(change.position.x, size.width.toFloat(), currentInset, currentRange)
                            )
                        }
                    } else {
                        change.consume()
                        currentOnValueChange(
                            xToValue(change.position.x, size.width.toFloat(), currentInset, currentRange)
                        )
                    }
                }
            } finally {
                currentOnInteracting(false)
                if (isDragging && !didFinish) {
                    currentOnFinished()
                }
            }
        }
    }
}

private fun DrawScope.drawBarSliderGeometry(
    fraction: Float,
    activeColor: Color,
    inactiveTrackColor: Color,
    stopDotColor: Color,
    barHeightPx: Float,
    thumbWidthPx: Float,
    thumbHeightPx: Float,
    gapPx: Float,
    stopDotRadiusPx: Float
) {
    val centerY = size.height / 2f
    val trackStart = thumbWidthPx / 2f
    val trackEnd = (size.width - thumbWidthPx / 2f).coerceAtLeast(trackStart)
    val thumbCenterX = trackStart + (trackEnd - trackStart) * fraction
    val barTop = centerY - barHeightPx / 2f
    val barCorner = CornerRadius(barHeightPx / 2f)

    val activeEnd = (thumbCenterX - thumbWidthPx / 2f - gapPx).coerceAtLeast(trackStart)
    if (fraction > 0f && activeEnd - trackStart > 1f) {
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(trackStart, barTop),
            size = Size(activeEnd - trackStart, barHeightPx),
            cornerRadius = barCorner
        )
    }

    val inactiveStart = (thumbCenterX + thumbWidthPx / 2f + gapPx).coerceAtMost(trackEnd)
    if (trackEnd - inactiveStart > 1f) {
        drawRoundRect(
            color = inactiveTrackColor,
            topLeft = Offset(inactiveStart, barTop),
            size = Size(trackEnd - inactiveStart, barHeightPx),
            cornerRadius = barCorner
        )
        if (trackEnd - inactiveStart > barHeightPx) {
            drawCircle(
                color = stopDotColor,
                radius = stopDotRadiusPx,
                center = Offset(trackEnd - barHeightPx / 2f, centerY)
            )
        }
    }

    drawRoundRect(
        color = activeColor,
        topLeft = Offset(thumbCenterX - thumbWidthPx / 2f, centerY - thumbHeightPx / 2f),
        size = Size(thumbWidthPx, thumbHeightPx),
        cornerRadius = CornerRadius(thumbWidthPx / 2f)
    )
}

private fun DrawScope.drawWavySliderGeometry(
    wavePath: Path,
    fraction: Float,
    activeColor: Color,
    inactiveTrackColor: Color,
    endDotColor: Color,
    strokeWidthPx: Float,
    amplitudePx: Float,
    waveLengthPx: Float,
    phaseRad: Float,
    thumbRadiusPx: Float,
    trackInsetPx: Float,
    gapPx: Float,
    endDotRadiusPx: Float
) {
    val centerY = size.height / 2f
    val trackStart = trackInsetPx
    val trackEnd = (size.width - trackInsetPx).coerceAtLeast(trackStart)
    val thumbCenterX = trackStart + (trackEnd - trackStart) * fraction

    val inactiveStart = (thumbCenterX + thumbRadiusPx + gapPx).coerceAtMost(trackEnd)
    if (trackEnd > inactiveStart) {
        drawLine(
            color = inactiveTrackColor,
            start = Offset(inactiveStart, centerY),
            end = Offset(trackEnd, centerY),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round
        )
        if (trackEnd - inactiveStart > endDotRadiusPx * 3f) {
            drawCircle(
                color = endDotColor,
                radius = endDotRadiusPx,
                center = Offset(trackEnd - endDotRadiusPx, centerY)
            )
        }
    }

    val activeEnd = (thumbCenterX - thumbRadiusPx - gapPx).coerceAtLeast(trackStart)
    if (fraction > 0f && activeEnd > trackStart) {
        drawSineWaveSegment(
            path = wavePath,
            startX = trackStart,
            endX = activeEnd,
            centerY = centerY,
            amplitudePx = amplitudePx,
            waveLengthPx = waveLengthPx,
            phaseRad = phaseRad,
            strokeWidthPx = strokeWidthPx,
            color = activeColor
        )
    }

    drawCircle(
        color = activeColor,
        radius = thumbRadiusPx,
        center = Offset(thumbCenterX, centerY)
    )
}

private fun DrawScope.drawSquigglySliderGeometry(
    wavePath: Path,
    fraction: Float,
    activeColor: Color,
    inactiveTrackColor: Color,
    strokeWidthPx: Float,
    amplitudePx: Float,
    waveLengthPx: Float,
    phaseRad: Float,
    thumbWidthPx: Float,
    thumbHeightPx: Float,
    gapPx: Float
) {
    val centerY = size.height / 2f
    val trackStart = thumbWidthPx / 2f
    val trackEnd = (size.width - thumbWidthPx / 2f).coerceAtLeast(trackStart)
    val thumbCenterX = trackStart + (trackEnd - trackStart) * fraction

    val inactiveStart = (thumbCenterX + thumbWidthPx / 2f + gapPx).coerceAtMost(trackEnd)
    if (trackEnd > inactiveStart) {
        drawLine(
            color = inactiveTrackColor,
            start = Offset(inactiveStart, centerY),
            end = Offset(trackEnd, centerY),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round
        )
    }

    val activeEnd = (thumbCenterX - thumbWidthPx / 2f - gapPx).coerceAtLeast(trackStart)
    if (fraction > 0f && activeEnd > trackStart) {
        drawSineWaveSegment(
            path = wavePath,
            startX = trackStart,
            endX = activeEnd,
            centerY = centerY,
            amplitudePx = amplitudePx,
            waveLengthPx = waveLengthPx,
            phaseRad = phaseRad,
            strokeWidthPx = strokeWidthPx,
            color = activeColor
        )
    }

    drawRoundRect(
        color = activeColor,
        topLeft = Offset(thumbCenterX - thumbWidthPx / 2f, centerY - thumbHeightPx / 2f),
        size = Size(thumbWidthPx, thumbHeightPx),
        cornerRadius = CornerRadius(thumbWidthPx / 2f)
    )
}

private fun DrawScope.drawSlimSliderGeometry(
    clipPath: Path,
    fraction: Float,
    activeColor: Color,
    inactiveTrackColor: Color,
    barHeightPx: Float
) {
    val centerY = size.height / 2f
    val top = centerY - barHeightPx / 2f
    val corner = CornerRadius(barHeightPx / 2f)

    clipPath.reset()
    clipPath.addRoundRect(
        RoundRect(
            rect = Rect(0f, top, size.width, top + barHeightPx),
            cornerRadius = corner
        )
    )

    clipPath(clipPath) {
        drawRect(
            color = inactiveTrackColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, barHeightPx)
        )
        val fillWidth = (size.width * fraction).coerceIn(0f, size.width)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, top),
                size = Size(fillWidth, barHeightPx),
                cornerRadius = corner
            )
        }
    }
}

private fun DrawScope.drawSineWaveSegment(
    path: Path,
    startX: Float,
    endX: Float,
    centerY: Float,
    amplitudePx: Float,
    waveLengthPx: Float,
    phaseRad: Float,
    strokeWidthPx: Float,
    color: Color
) {
    if (endX <= startX) return
    if (amplitudePx <= 0.1f || waveLengthPx <= 0f) {
        drawLine(
            color = color,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round
        )
        return
    }

    val frequency = TWO_PI / waveLengthPx
    val stepPx = (waveLengthPx / 20f).coerceIn(1.5f, 4f)

    fun yAt(x: Float): Float {
        return centerY + amplitudePx * sin(frequency * (x - startX) - phaseRad)
    }

    path.reset()
    var prevX = startX
    var prevY = yAt(prevX)
    path.moveTo(prevX, prevY)

    var x = prevX + stepPx
    while (x < endX) {
        val y = yAt(x)
        path.quadraticTo(prevX, prevY, (prevX + x) * 0.5f, (prevY + y) * 0.5f)
        prevX = x
        prevY = y
        x += stepPx
    }
    path.quadraticTo(prevX, prevY, endX, yAt(endX))

    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
