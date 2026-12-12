package com.surya.meowsic.ui.glass

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.surya.meowsic.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Apple-matched nav bar tab-switch motion constants.
 * Supersedes earlier TabMotion values; keep all LiquidBottomTabs motion values centralized here.
 */
object TabMotion {
    const val LiftDelayMs = 0L               // Reacts in the next frame
    val IdleThumbHeight = 56.dp              // BarSize.NavHeight - 2 * BarSize.NavInset

    // Thumb
    const val PeakHeightScale = 1.2f         // Thumb fills bar height and slightly beyond
    const val LiftWidthScale = 1.1f
    const val StretchAtMaxSpeed = 0.8f       // width * (1 + 0.8 * speed): ~1.8x to 2x at peak speed
    const val MaxSpeedTabsPerSec = 18f
    const val IconMagnify = 1.1f             // Accent-coloured icon and label inside thumb

    // Whole bar while interacting
    const val BarInflateScale = 1.04f        // Anchored at bar centre; stays inside 18dp side margin
    const val BarScrimAlphaActive = 0.04f    // Glass gets clearer (idle uses Glass.Scrim alpha)

    // Idle capsule (dark smoke, not light grey)
    val IdleFill = Color.Black.copy(alpha = 0.28f)
    const val IdleRimAlpha = 0.25f

    // About 160 ms to first reach the target, under 5% overshoot
    val PositionSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 450f)

    // About 100 ms
    val LiftSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 900f)

    // Visually settled about 200 ms after arrival (total about 400 ms)
    val RelaxSpring = spring<Float>(dampingRatio = 0.85f, stiffness = 350f)

    // Supporting calibration tokens (kept out of composables)
    const val ActiveRimAlpha = 1f
    const val RelaxArrivalThreshold = 0.05f
    const val VisibilityThreshold = 0.001f
    const val BarActiveBlurFraction = 0.25f
    val ThumbLensHeightIdle = 10.dp
    val ThumbLensHeightLifted = 16.dp
    val ThumbLensAmountIdle = 8.dp
    val ThumbLensAmountLifted = 28.dp
    const val IdleTabAlphaDark = 0.68f
    const val IdleTabAlphaLight = 0.58f
    const val LiftedLensSurfaceAlpha = 0.02f
    const val LightFallbackRimFactor = 0.35f
    val ThumbInnerShadowRadius = 8.dp
    val FallbackRimWidth = 1.dp
    val PanelMaxDragShift = 4.dp
    val PanelOffsetSpring = spring<Float>(
        dampingRatio = 1f,
        stiffness = 300f,
        visibilityThreshold = 0.5f
    )
}

data class TabThumbFrame(
    val widthScale: Float,
    val heightScale: Float,
    val barScale: Float,
    val idleFillAlpha: Float,
    val rimAlpha: Float,
) {
    fun barScrimAlpha(idleScrimAlpha: Float): Float =
        lerp(idleScrimAlpha, TabMotion.BarScrimAlphaActive, (1f - idleFillAlpha).coerceIn(0f, 1f))
}

internal object TabThumbMetrics {
    fun compute(lift: Float, velocityTabsPerSec: Float): TabThumbFrame {
        val clampedLift = lift.coerceIn(0f, 1f)
        val speed = (abs(velocityTabsPerSec) / TabMotion.MaxSpeedTabsPerSec).coerceIn(0f, 1f)
        val widthScale = lerp(1f, TabMotion.LiftWidthScale, clampedLift) *
            (1f + TabMotion.StretchAtMaxSpeed * speed)
        val heightScale = lerp(1f, TabMotion.PeakHeightScale, clampedLift)
        val barScale = lerp(1f, TabMotion.BarInflateScale, clampedLift)
        val idleFillAlpha = 1f - clampedLift
        val rimAlpha = lerp(TabMotion.IdleRimAlpha, TabMotion.ActiveRimAlpha, clampedLift)
        return TabThumbFrame(
            widthScale = widthScale,
            heightScale = heightScale,
            barScale = barScale,
            idleFillAlpha = idleFillAlpha,
            rimAlpha = rimAlpha,
        )
    }
}

@Stable
class TabThumbState(
    initial: Int,
) {
    val position = Animatable(initial.toFloat(), TabMotion.VisibilityThreshold)
    val lift = Animatable(0f, TabMotion.VisibilityThreshold)

    @Volatile
    var maxIndex: Int = 2

    private val positionMutex = MutatorMutex()
    private val liftMutex = MutatorMutex()

    private var pressJob: Job? = null
    private var travelJob: Job? = null

    var activeTargetIndex: Int = initial
        private set

    fun frame(): TabThumbFrame = TabThumbMetrics.compute(
        lift = lift.value,
        velocityTabsPerSec = position.velocity
    )

    suspend fun onPress() {
        if (TabMotion.LiftDelayMs > 0L) {
            delay(TabMotion.LiftDelayMs)
        }
        liftMutex.mutate {
            lift.animateTo(1f, TabMotion.LiftSpring)
        }
    }

    fun startPress(scope: CoroutineScope) {
        pressJob?.cancel()
        pressJob = scope.launch {
            onPress()
        }
    }

    fun holdLifted(scope: CoroutineScope) {
        pressJob?.cancel()
        pressJob = scope.launch {
            liftMutex.mutate {
                lift.animateTo(1f, TabMotion.LiftSpring)
            }
        }
    }

    fun dragTo(targetValue: Float, scope: CoroutineScope) {
        val clamped = targetValue.coerceIn(0f, maxIndex.coerceAtLeast(0).toFloat())
        activeTargetIndex = clamped.roundToInt().coerceIn(0, maxIndex.coerceAtLeast(0))
        travelJob?.cancel()
        travelJob = scope.launch {
            positionMutex.mutate {
                position.animateTo(clamped, TabMotion.PositionSpring)
            }
        }
    }

    fun relax(scope: CoroutineScope) {
        pressJob?.cancel()
        scope.launch {
            liftMutex.mutate {
                lift.animateTo(0f, TabMotion.RelaxSpring)
            }
        }
    }

    suspend fun select(index: Int, scope: CoroutineScope) {
        val target = index.coerceIn(0, maxIndex.coerceAtLeast(0))
        activeTargetIndex = target
        pressJob?.cancel()

        val targetFloat = target.toFloat()
        if (abs(position.value - targetFloat) < TabMotion.RelaxArrivalThreshold) {
            scope.launch {
                liftMutex.mutate {
                    lift.animateTo(0f, TabMotion.RelaxSpring)
                }
            }
            positionMutex.mutate {
                position.animateTo(targetFloat, TabMotion.PositionSpring)
            }
            return
        }

        var relaxed = false
        scope.launch {
            liftMutex.mutate {
                lift.animateTo(1f, TabMotion.LiftSpring)
            }
        }
        positionMutex.mutate {
            position.animateTo(targetFloat, TabMotion.PositionSpring) {
                if (!relaxed && abs(value - targetFloat) < TabMotion.RelaxArrivalThreshold) {
                    relaxed = true
                    scope.launch {
                        liftMutex.mutate {
                            lift.animateTo(0f, TabMotion.RelaxSpring)
                        }
                    }
                }
            }
        }
        if (!relaxed) {
            scope.launch {
                liftMutex.mutate {
                    lift.animateTo(0f, TabMotion.RelaxSpring)
                }
            }
        }
    }

    fun triggerSelect(index: Int, scope: CoroutineScope) {
        travelJob?.cancel()
        travelJob = scope.launch {
            select(index, scope)
        }
    }

    fun snapTo(index: Int, scope: CoroutineScope) {
        val target = index.coerceIn(0, maxIndex.coerceAtLeast(0))
        activeTargetIndex = target
        pressJob?.cancel()
        travelJob?.cancel()
        scope.launch {
            positionMutex.mutate {
                position.snapTo(target.toFloat())
            }
        }
        scope.launch {
            liftMutex.mutate {
                lift.snapTo(0f)
            }
        }
    }
}

/**
 * Debug-only tab switch latency tracker logging touch-down, tap-up, animStart, and screen first-frame times.
 */
internal class TabSwitchTimingTracker {
    @Volatile private var touchDownMs: Long = 0L
    @Volatile private var tapUpMs: Long = 0L
    @Volatile private var pendingFirstFrameTab: Int? = null

    fun onTouchDown(tab: Int) {
        if (!BuildConfig.DEBUG) return
        val now = SystemClock.uptimeMillis()
        touchDownMs = now
        Log.d("TabTiming", "touchDown tab=$tab t=${now}ms")
    }

    fun onTapUp(tab: Int) {
        if (!BuildConfig.DEBUG) return
        val now = SystemClock.uptimeMillis()
        tapUpMs = now
        val sinceDown = if (touchDownMs > 0L) now - touchDownMs else -1L
        Log.d("TabTiming", "tapUp tab=$tab sinceTouchDown=${sinceDown}ms t=${now}ms")
    }

    fun onAnimStart(tab: Int) {
        if (!BuildConfig.DEBUG) return
        val now = SystemClock.uptimeMillis()
        pendingFirstFrameTab = tab
        val sinceTapUp = if (tapUpMs > 0L) now - tapUpMs else -1L
        val sinceDown = if (touchDownMs > 0L) now - touchDownMs else -1L
        Log.d("TabTiming", "animStart tab=$tab sinceTapUp=${sinceTapUp}ms sinceTouchDown=${sinceDown}ms")
    }

    fun onFirstFrameIfPending(tab: Int) {
        if (!BuildConfig.DEBUG) return
        val expected = pendingFirstFrameTab ?: return
        if (expected != tab) return
        pendingFirstFrameTab = null
        val now = SystemClock.uptimeMillis()
        val sinceTapUp = if (tapUpMs > 0L) now - tapUpMs else -1L
        val sinceDown = if (touchDownMs > 0L) now - touchDownMs else -1L
        Log.d("TabTiming", "firstFrame screen=$tab sinceTapUp=${sinceTapUp}ms sinceTouchDown=${sinceDown}ms")
    }
}

internal fun areAnimationsDisabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
}.getOrDefault(false)
