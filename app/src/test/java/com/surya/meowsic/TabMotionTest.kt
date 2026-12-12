package com.surya.meowsic

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.surya.meowsic.ui.glass.TabMotion
import com.surya.meowsic.ui.glass.TabThumbMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TabMotionTest {

    @Test
    fun tabMotion_constantsMatchAppleCalibration() {
        assertEquals(0L, TabMotion.LiftDelayMs)
        assertEquals(56.dp, TabMotion.IdleThumbHeight)
        assertEquals(1.2f, TabMotion.PeakHeightScale, 0.0001f)
        assertEquals(1.1f, TabMotion.LiftWidthScale, 0.0001f)
        assertEquals(0.8f, TabMotion.StretchAtMaxSpeed, 0.0001f)
        assertEquals(18f, TabMotion.MaxSpeedTabsPerSec, 0.0001f)
        assertEquals(1.1f, TabMotion.IconMagnify, 0.0001f)
        assertEquals(1.04f, TabMotion.BarInflateScale, 0.0001f)
        assertEquals(0.04f, TabMotion.BarScrimAlphaActive, 0.0001f)
        assertEquals(Color.Black.copy(alpha = 0.28f), TabMotion.IdleFill)
        assertEquals(0.25f, TabMotion.IdleRimAlpha, 0.0001f)

        assertEquals(0.72f, TabMotion.PositionSpring.dampingRatio, 0.0001f)
        assertEquals(450f, TabMotion.PositionSpring.stiffness, 0.0001f)
        assertEquals(0.8f, TabMotion.LiftSpring.dampingRatio, 0.0001f)
        assertEquals(900f, TabMotion.LiftSpring.stiffness, 0.0001f)
        assertEquals(0.85f, TabMotion.RelaxSpring.dampingRatio, 0.0001f)
        assertEquals(350f, TabMotion.RelaxSpring.stiffness, 0.0001f)
    }

    @Test
    fun tabThumbMetrics_stretchesWideDuringTravelAndClearsBarScrim() {
        val idle = TabThumbMetrics.compute(lift = 0f, velocityTabsPerSec = 0f)
        assertEquals(1f, idle.widthScale, 0.0001f)
        assertEquals(1f, idle.heightScale, 0.0001f)
        assertEquals(1f, idle.barScale, 0.0001f)
        assertEquals(1f, idle.idleFillAlpha, 0.0001f)
        assertEquals(0.25f, idle.rimAlpha, 0.0001f)
        assertEquals(0.15f, idle.barScrimAlpha(0.15f), 0.0001f)

        val fastTravel = TabThumbMetrics.compute(lift = 1f, velocityTabsPerSec = 18f)
        assertEquals(1.98f, fastTravel.widthScale, 0.0001f) // ~2 tab widths wide at peak speed
        assertEquals(1.2f, fastTravel.heightScale, 0.0001f)
        assertEquals(1.04f, fastTravel.barScale, 0.0001f)
        assertEquals(0f, fastTravel.idleFillAlpha, 0.0001f)
        assertEquals(1f, fastTravel.rimAlpha, 0.0001f)
        assertEquals(0.04f, fastTravel.barScrimAlpha(0.15f), 0.0001f)
    }

    @Test
    fun positionSpring_reachesTargetAround160msWithUnder5PercentOvershoot() {
        val vectorized = TabMotion.PositionSpring.vectorize(Float.VectorConverter)
        val start = AnimationVector1D(0f)
        val end = AnimationVector1D(2f)
        val v0 = AnimationVector1D(0f)

        var firstArriveMs = -1L
        var peakValue = 0f
        for (ms in 0L..500L) {
            val value = vectorized.getValueFromNanos(
                playTimeNanos = ms * 1_000_000L,
                initialValue = start,
                targetValue = end,
                initialVelocity = v0
            ).value
            if (firstArriveMs < 0 && abs(value - 2f) < TabMotion.RelaxArrivalThreshold) {
                firstArriveMs = ms
            }
            if (value > peakValue) {
                peakValue = value
            }
        }

        assertTrue("Expected first arrival around ~160ms, got ${firstArriveMs}ms", firstArriveMs in 140L..180L)
        val overshootRatio = (peakValue - 2f) / 2f
        assertTrue("Expected < 5% overshoot (~3.8%), got $overshootRatio", overshootRatio in 0.01f..0.05f)
    }
}
