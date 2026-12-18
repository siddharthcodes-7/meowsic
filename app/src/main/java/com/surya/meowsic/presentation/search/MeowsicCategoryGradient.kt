package com.surya.meowsic.presentation.search

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Generates a deterministic pair of vibrant dual-tone HSV colors from [title],
 * so each category tile gets a unique luminous two-color gradient without flickering
 * across recompositions.
 */
fun meowsicCategoryGradient(title: String): List<Color> {
    val hash = title.hashCode()
    val hue1 = ((hash and 0xFF) / 255f) * 360f
    val hue2 = (((hash shr 8) and 0xFF) / 255f) * 360f

    val color1 = hsvToComposeColor(hue1, saturation = 0.70f, value = 0.90f)
    val color2 = hsvToComposeColor(hue2, saturation = 0.70f, value = 0.85f)
    return listOf(color1, color2)
}

private fun hsvToComposeColor(hue: Float, saturation: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f / 60f
    val c = value * saturation
    val x = c * (1f - abs((h % 2f) - 1f))
    val m = value - c

    val (r, g, b) = when (h.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/**
 * Smoothstep-eased color stops (24 steps per segment) so dual-tone gradients transition
 * smoothly across wide rectangular tiles without harsh mid-band muddiness.
 */
internal fun easedColorStops(
    colors: List<Color>,
    stepsPerSegment: Int = 24,
): Array<Pair<Float, Color>> {
    val segments = colors.size - 1
    val total = segments * stepsPerSegment
    return Array(total + 1) { i ->
        val segment = minOf(i / stepsPerSegment, segments - 1)
        val t = (i - segment * stepsPerSegment) / stepsPerSegment.toFloat()
        val smoothT = t * t * (3f - 2f * t)
        (i / total.toFloat()) to lerp(colors[segment], colors[segment + 1], smoothT)
    }
}

/**
 * Draws a true geometric angled linear gradient at [degrees] across any rectangular
 * tile without distorting the angle on wide 2:1 cards.
 */
fun Modifier.meowsicAngledGradientBackground(
    colors: List<Color>,
    degrees: Float = 45f,
): Modifier = this.then(
    if (colors.size < 2) {
        Modifier
    } else {
        Modifier.drawBehind {
            val (x, y) = size
            val gamma = atan2(y, x)
            if (gamma == 0f || gamma == (PI / 2).toFloat()) return@drawBehind

            val degreesNormalized = (degrees % 360f).let { if (it < 0f) it + 360f else it }
            val alpha = (degreesNormalized * PI / 180.0).toFloat()

            val gradientLength = when (alpha) {
                in 0f..gamma, in (2 * PI - gamma).toFloat()..(2 * PI).toFloat() -> x / cos(alpha)
                in gamma..(PI - gamma).toFloat() -> y / sin(alpha)
                in (PI - gamma).toFloat()..(PI + gamma).toFloat() -> x / -cos(alpha)
                in (PI + gamma).toFloat()..(2 * PI - gamma).toFloat() -> y / -sin(alpha)
                else -> hypot(x, y)
            }

            val centerOffsetX = cos(alpha) * gradientLength / 2f
            val centerOffsetY = sin(alpha) * gradientLength / 2f

            drawRect(
                brush = Brush.linearGradient(
                    colorStops = easedColorStops(colors),
                    start = Offset(center.x - centerOffsetX, center.y - centerOffsetY),
                    end = Offset(center.x + centerOffsetX, center.y + centerOffsetY),
                ),
                size = size,
            )
        }
    },
)
