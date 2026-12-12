package com.surya.meowsic.ui.glass

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.MeowsicNavTokens
import com.surya.meowsic.ui.theme.liquidGlass
import com.surya.meowsic.ui.theme.liquidGlassIconButton

/**
 * Debug-only target screen for visually inspecting Liquid Glass refraction,
 * blur, rim highlights, and scrim over high-contrast 24.dp alternating stripes.
 */
@Composable
fun GlassDebugScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val backdrop = rememberLayerBackdrop()
    val isDark = LocalMeowsicDarkTheme.current
    val appGlassToggle = LocalMeowsicLiquidGlassEnabled.current

    Box(modifier = Modifier.fillMaxSize()) {
        // High-contrast 24.dp vertical #FFFFFF / #FA243C stripe field captured by LayerBackdrop
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            val stripeWidthPx = 24.dp.toPx()
            if (stripeWidthPx > 0f) {
                var x = 0f
                var index = 0
                while (x < size.width) {
                    drawRect(
                        color = if (index % 2 == 0) Color.White else MeowsicNavTokens.AppleRed,
                        topLeft = Offset(x, 0f),
                        size = Size(width = stripeWidthPx, height = size.height)
                    )
                    x += stripeWidthPx
                    index++
                }
            }
        }

        // Centered Glass test specimens (always active in debug target)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 260.dp, height = 72.dp)
                    .liquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(percent = 50),
                        enabled = true,
                        isDark = isDark
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "260 x 72  •  Liquid Glass",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.72f),
                            offset = Offset(0f, 1f),
                            blurRadius = 6f
                        )
                    )
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .size(88.dp)
                    .liquidGlass(
                        backdrop = backdrop,
                        shape = CircleShape,
                        enabled = true,
                        isDark = isDark
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "88dp",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.72f),
                            offset = Offset(0f, 1f),
                            blurRadius = 6f
                        )
                    )
                )
            }
        }

        // Top-left back button using top-button Liquid Glass parameters
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .size(44.dp)
                .liquidGlassIconButton(
                    backdrop = backdrop,
                    enabled = true,
                    isDark = isDark
                )
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = if (isDark) Color.White else MeowsicNavTokens.LightTextPrimary
            )
        }

        // Diagnostic readout footer
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD91C1C1E))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "API ${Build.VERSION.SDK_INT}  |  blur=${Glass.supportsBlur}  shaders=${Glass.supportsShaders}",
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "blur=${Glass.BlurRadius}  scrim=${Glass.Scrim.alpha}  lens=${Glass.LensHeight}/${Glass.LensAmount}  rim=${Glass.RimAlpha}",
                color = Color(0xFFD1D1D6),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "Settings Toggle: ${if (appGlassToggle) "ON" else "OFF"} (specimens forced ON)",
                color = Color(0xFFAEAEB2),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
