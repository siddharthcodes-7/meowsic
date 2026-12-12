package com.surya.meowsic.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MeowsicThemeMode(val label: String) {
    FOLLOW_SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
    MONOCHROME("Monochrome"),
    MONOCHROME_OLED("Monochrome OLED")
}

data class MeowsicThemeConfig(
    val mode: MeowsicThemeMode = MeowsicThemeMode.AMOLED,
    val dynamicColor: Boolean = false,
    val hueDegrees: Float = 344f // Defaults to Meowsic vibrant crimson-pink
)

object MeowsicThemeManager {
    private const val PREFS = "meowsic_theme_prefs"
    private val _config = MutableStateFlow(MeowsicThemeConfig())
    val config: StateFlow<MeowsicThemeConfig> = _config.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mode = MeowsicThemeMode.entries.firstOrNull { it.name == p.getString("mode", null) }
            ?: MeowsicThemeMode.AMOLED
        val dyn = p.getBoolean("dynamic", false)
        val hue = p.getFloat("hue", 344f)
        _config.value = MeowsicThemeConfig(mode, dyn, hue)
    }

    fun setMode(context: Context, mode: MeowsicThemeMode) = update(context) { it.copy(mode = mode) }
    fun setDynamic(context: Context, enabled: Boolean) = update(context) { it.copy(dynamicColor = enabled) }
    fun setHue(context: Context, hue: Float) = update(context) { it.copy(hueDegrees = hue.coerceIn(0f, 360f)) }

    private fun update(context: Context, block: (MeowsicThemeConfig) -> MeowsicThemeConfig) {
        val next = block(_config.value)
        _config.value = next
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("mode", next.mode.name)
            .putBoolean("dynamic", next.dynamicColor)
            .putFloat("hue", next.hueDegrees)
            .apply()
    }

    fun accentFromHue(hue: Float, saturation: Float = 0.72f, value: Float = 0.92f): Color {
        val rgb = android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), saturation, value))
        return Color(rgb)
    }

    @Composable
    fun isMonochrome(config: MeowsicThemeConfig): Boolean =
        config.mode == MeowsicThemeMode.MONOCHROME ||
            config.mode == MeowsicThemeMode.MONOCHROME_OLED

    @Composable
    fun isDarkTheme(config: MeowsicThemeConfig): Boolean {
        val systemDark = isSystemInDarkTheme()
        return when (config.mode) {
            MeowsicThemeMode.FOLLOW_SYSTEM -> systemDark
            MeowsicThemeMode.LIGHT -> false
            else -> true
        }
    }

    @Composable
    fun resolveColorScheme(config: MeowsicThemeConfig): ColorScheme {
        val context = LocalContext.current
        val isDark = isDarkTheme(config)
        val isMonochrome = config.mode == MeowsicThemeMode.MONOCHROME ||
            config.mode == MeowsicThemeMode.MONOCHROME_OLED
        val isOled = config.mode == MeowsicThemeMode.AMOLED ||
            config.mode == MeowsicThemeMode.MONOCHROME_OLED

        val base = when {
            isMonochrome -> darkColorScheme(
                primary = Color.White,
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF2B2B2B),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFBDBDBD),
                onSecondary = Color.Black,
                secondaryContainer = Color(0xFF222222),
                onSecondaryContainer = Color(0xFFE0E0E0),
                background = if (isOled) Color.Black else Color(0xFF121212),
                onBackground = Color.White,
                surface = if (isOled) Color.Black else Color(0xFF121212),
                onSurface = Color.White,
                surfaceVariant = if (isOled) Color(0xFF1A1A1A) else Color(0xFF242424),
                onSurfaceVariant = Color(0xFFB0B0B0),
                surfaceContainerLowest = if (isOled) Color.Black else Color(0xFF0D0D0D),
                surfaceContainerLow = if (isOled) Color(0xFF080808) else Color(0xFF161616),
                surfaceContainer = if (isOled) Color(0xFF0E0E0E) else Color(0xFF1A1A1A),
                surfaceContainerHigh = if (isOled) Color(0xFF161616) else Color(0xFF242424),
                surfaceContainerHighest = if (isOled) Color(0xFF1E1E1E) else Color(0xFF2C2C2C),
                outline = Color(0xFF707070),
                outlineVariant = Color(0xFF2E2E2E)
            )
            config.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isDark -> {
                val primary = accentFromHue(config.hueDegrees, saturation = 0.65f, value = 0.94f)
                val container = accentFromHue(config.hueDegrees, saturation = 0.45f, value = 0.28f)
                darkColorScheme(
                    primary = primary,
                    onPrimary = Color.Black,
                    primaryContainer = container,
                    onPrimaryContainer = Color.White,
                    secondary = accentFromHue((config.hueDegrees + 18f) % 360f, 0.45f, 0.85f),
                    onSecondary = Color.Black,
                    background = Color(0xFF111114),
                    onBackground = Color(0xFFF5F5F7),
                    surface = Color(0xFF111114),
                    onSurface = Color(0xFFF5F5F7),
                    surfaceVariant = Color(0xFF232329),
                    onSurfaceVariant = Color(0xFFA8A8B3),
                    surfaceContainer = Color(0xFF1A1A1F),
                    surfaceContainerHigh = Color(0xFF232329),
                    surfaceContainerHighest = Color(0xFF2B2B33),
                    outline = Color(0xFF6B6B76),
                    outlineVariant = Color(0xFF32323B)
                )
            }
            else -> {
                val primary = accentFromHue(config.hueDegrees, saturation = 0.72f, value = 0.68f)
                val container = accentFromHue(config.hueDegrees, saturation = 0.28f, value = 0.94f)
                lightColorScheme(
                    primary = primary,
                    onPrimary = Color.White,
                    primaryContainer = container,
                    onPrimaryContainer = Color(0xFF1A1A1A),
                    secondary = accentFromHue((config.hueDegrees + 18f) % 360f, 0.55f, 0.56f),
                    onSecondary = Color.White,
                    background = Color(0xFFF7F7FA),
                    onBackground = Color(0xFF16161A),
                    surface = Color(0xFFF7F7FA),
                    onSurface = Color(0xFF16161A),
                    surfaceVariant = Color(0xFFE8E8F0),
                    onSurfaceVariant = Color(0xFF5A5A66),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFFBFBFE),
                    surfaceContainer = Color(0xFFFFFFFF),
                    surfaceContainerHigh = Color(0xFFEEEEF3),
                    surfaceContainerHighest = Color(0xFFE4E4EC),
                    outline = Color(0xFF747482),
                    outlineVariant = Color(0xFFD5D5E0)
                )
            }
        }

        return if (isOled && isDark) {
            base.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0C),
                surfaceContainer = Color(0xFF121215),
                surfaceContainerHigh = Color(0xFF1A1A1F),
                surfaceContainerHighest = Color(0xFF222229)
            )
        } else {
            base
        }
    }
}
