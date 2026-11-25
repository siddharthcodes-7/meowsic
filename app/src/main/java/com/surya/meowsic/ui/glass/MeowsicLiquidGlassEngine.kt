package com.surya.meowsic.ui.glass

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Persistent global toggle for Meowsic Liquid Glass (OFF by default so existing theme stays 100% untouched). */
object MeowsicGlassPreferences {
    private const val PREFS_NAME = "meowsic_ui_prefs"
    private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _enabled.value = prefs.getBoolean(KEY_LIQUID_GLASS, false)
    }

    fun setEnabled(context: Context, value: Boolean) {
        _enabled.value = value
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIQUID_GLASS, value)
            .apply()
    }
}

@Stable
class MeowsicBackdropState(val layer: GraphicsLayer) {
    var rootOffset by mutableStateOf(Offset.Zero)
    var hasRecorded by mutableStateOf(false)
}

@Composable
fun rememberMeowsicBackdropState(): MeowsicBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { MeowsicBackdropState(layer) }
}

val LocalMeowsicLiquidGlassEnabled = staticCompositionLocalOf { false }
val LocalMeowsicBackdrop = compositionLocalOf<MeowsicBackdropState?> { null }

/**
 * Marks the scrolling/background content as a live Liquid Glass backdrop source.
 * Only records into the offscreen GraphicsLayer when Liquid Glass is enabled (zero overhead when OFF).
 */
fun Modifier.meowsicBackdropSource(backdrop: MeowsicBackdropState): Modifier = composed {
    val enabled = LocalMeowsicLiquidGlassEnabled.current
    if (!enabled) return@composed this

    this
        .onGloballyPositioned { coords ->
            backdrop.rootOffset = coords.positionInRoot()
        }
        .drawWithContent {
            backdrop.layer.record {
                this@drawWithContent.drawContent()
            }
            backdrop.hasRecorded = true
            drawLayer(backdrop.layer)
        }
}

/**
 * Pure GPU AGSL Liquid Glass modifier for floating pills, bars, buttons, and cards.
 * MUST be applied to a SIBLING of [meowsicBackdropSource], NEVER nested inside it.
 * When Liquid Glass is OFF, returns [this] completely unchanged!
 */
fun Modifier.meowsicLiquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadius: Dp = 24.dp,
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 22.dp,
    refractionAmount: Dp = 22.dp,
    chromaticAberration: Boolean = true,
    tintColor: Color = Color(0xFF0C0C10).copy(alpha = 0.42f),
    interactivePress: Boolean = true,
    backdropOverride: MeowsicBackdropState? = null
): Modifier = composed {
    val enabled = LocalMeowsicLiquidGlassEnabled.current
    if (!enabled) return@composed this

    val backdrop = backdropOverride ?: LocalMeowsicBackdrop.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val glassLayer = rememberGraphicsLayer()
    var myRootOffset by remember { mutableStateOf(Offset.Zero) }

    // Interactive liquid press response (observe-only so clickable() still works!)
    val pressScale = remember { Animatable(1f) }
    var pointerPos by remember { mutableStateOf<Offset?>(null) }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(MEOWSIC_LIQUID_GLASS_AGSL) }.getOrNull()
        } else null
    }

    val blurPx = with(density) { blurRadius.toPx() }
    val cornerPx = with(density) { cornerRadius.toPx() }
    val refrHeightPx = with(density) { refractionHeight.toPx() }
    val refrAmountPx = with(density) { refractionAmount.toPx() }

    val pressModifier = if (interactivePress) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPos = down.position
                scope.launch { pressScale.animateTo(1.035f, spring(dampingRatio = 0.65f, stiffness = 450f)) }
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.changedToUpIgnoreConsumed() || !change.pressed) {
                        pointerPos = null
                        scope.launch { pressScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 350f)) }
                        break
                    } else {
                        pointerPos = change.position
                    }
                }
            }
        }
    } else Modifier

    this
        .then(pressModifier)
        .graphicsLayer {
            scaleX = pressScale.value
            scaleY = pressScale.value
        }
        .onGloballyPositioned { coords ->
            myRootOffset = coords.positionInRoot()
        }
        .clip(shape)
        .drawWithContent {
            val maxCorner = minOf(size.width, size.height) * 0.5f
            val effectiveCornerPx = if (shape == CircleShape) {
                maxCorner
            } else {
                cornerPx.coerceAtMost(maxCorner)
            }

            // 1. Sample & refract sibling backdrop on GPU (API 31+ blur, API 33+ AGSL lens refraction)
            if (backdrop != null && backdrop.hasRecorded && size.width > 1f && size.height > 1f) {
                val relX = backdrop.rootOffset.x - myRootOffset.x
                val relY = backdrop.rootOffset.y - myRootOffset.y

                glassLayer.record {
                    translate(left = relX, top = relY) {
                        drawLayer(backdrop.layer)
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val satMatrix = ColorMatrix().apply { setSaturation(1.45f) }
                    val vibrancyEffect = AndroidRenderEffect.createColorFilterEffect(
                        ColorMatrixColorFilter(satMatrix)
                    )
                    val blurEffect = if (blurPx > 0.5f) {
                        AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    } else null

                    val baseEffect = if (blurEffect != null) {
                        AndroidRenderEffect.createChainEffect(blurEffect, vibrancyEffect)
                    } else vibrancyEffect

                    val finalEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                        shader.setFloatUniform("size", size.width, size.height)
                        shader.setFloatUniform(
                            "cornerRadii",
                            effectiveCornerPx,
                            effectiveCornerPx,
                            effectiveCornerPx,
                            effectiveCornerPx
                        )
                        shader.setFloatUniform(
                            "refractionHeight",
                            refrHeightPx.coerceAtMost(minOf(size.width, size.height) * 0.45f)
                        )
                        shader.setFloatUniform("refractionAmount", refrAmountPx)
                        shader.setFloatUniform("depthEffect", 0.35f)
                        shader.setFloatUniform("chromaticAberration", if (chromaticAberration) 0.38f else 0f)
                        val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
                        AndroidRenderEffect.createChainEffect(lensEffect, baseEffect)
                    } else {
                        baseEffect
                    }

                    glassLayer.renderEffect = finalEffect.asComposeRenderEffect()
                }
                drawLayer(glassLayer)
            }

            // 2. Adaptive dark glass tint (keeps white icons/text readable over bright artwork)
            drawRect(color = tintColor)

            // 3. Interactive pointer radial glow on press
            pointerPos?.let { pos ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = pos,
                        radius = maxOf(size.width, size.height) * 0.55f
                    ),
                    radius = maxOf(size.width, size.height) * 0.55f,
                    center = pos
                )
            }

            // 4. Crisp 45-degree specular liquid glass rim highlight
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.48f),
                    0.35f to Color.White.copy(alpha = 0.08f),
                    0.70f to Color.White.copy(alpha = 0.05f),
                    1f to Color.White.copy(alpha = 0.26f)
                ),
                cornerRadius = CornerRadius(effectiveCornerPx, effectiveCornerPx),
                style = Stroke(width = 1.25.dp.toPx())
            )

            // 5. Draw child content (icons, labels, artwork) crisply above the glass
            drawContent()
        }
}
