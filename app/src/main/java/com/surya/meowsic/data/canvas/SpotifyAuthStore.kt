package com.surya.meowsic.data.canvas

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpotifyAuthStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    init {
        ensureInit(appContext, prefs)
    }

    val spDc: StateFlow<String> = sharedSpDc.asStateFlow()
    val isLoggedIn: StateFlow<Boolean> = sharedIsLoggedIn.asStateFlow()
    val canvasEnabled: StateFlow<Boolean> = sharedCanvasEnabled.asStateFlow()
    val animatedArtworkEnabled: StateFlow<Boolean> = sharedAnimatedArtworkEnabled.asStateFlow()

    fun saveSpDc(rawCookieOrToken: String): Boolean {
        val extracted = extractSpDcValue(rawCookieOrToken)
        if (extracted.isBlank()) return false
        prefs.edit()
            .putString(KEY_SP_DC, extracted)
            .putBoolean(KEY_CANVAS_ENABLED, true) // Auto-enable Canvas on fresh login
            .apply()
        sharedSpDc.value = extracted
        sharedIsLoggedIn.value = true
        sharedCanvasEnabled.value = true
        return true
    }

    fun logout() {
        prefs.edit()
            .remove(KEY_SP_DC)
            .apply()
        sharedSpDc.value = ""
        sharedIsLoggedIn.value = false
    }

    fun setCanvasEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CANVAS_ENABLED, enabled).apply()
        sharedCanvasEnabled.value = enabled
    }

    fun setAnimatedArtworkEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIMATED_ARTWORK_ENABLED, enabled).apply()
        sharedAnimatedArtworkEnabled.value = enabled
    }

    companion object {
        private const val PREFS_NAME = "meowsic_spotify_canvas_prefs"
        private const val LEGACY_APPEARANCE_PREFS = "meowsic_appearance_prefs"
        private const val KEY_SP_DC = "spotify_sp_dc"
        private const val KEY_CANVAS_ENABLED = "spotify_canvas_enabled"
        private const val KEY_ANIMATED_ARTWORK_ENABLED = "animated_artwork_enabled"

        @Volatile
        private var initialized = false

        // Shared reactive backing flows so Settings and ViewModel observe updates immediately across instances.
        private val sharedSpDc = MutableStateFlow("")
        private val sharedIsLoggedIn = MutableStateFlow(false)
        private val sharedCanvasEnabled = MutableStateFlow(false)
        private val sharedAnimatedArtworkEnabled = MutableStateFlow(false)

        @Synchronized
        private fun ensureInit(context: Context, prefs: SharedPreferences) {
            if (initialized) return
            val savedSpDc = prefs.getString(KEY_SP_DC, "").orEmpty()
            val savedCanvas = prefs.getBoolean(KEY_CANVAS_ENABLED, false)
            val savedAnimated = if (prefs.contains(KEY_ANIMATED_ARTWORK_ENABLED)) {
                prefs.getBoolean(KEY_ANIMATED_ARTWORK_ENABLED, false)
            } else {
                // Migrate any prior Animated Artwork toggle stored in meowsic_appearance_prefs once
                val legacy = context.getSharedPreferences(LEGACY_APPEARANCE_PREFS, Context.MODE_PRIVATE)
                    .getBoolean(KEY_ANIMATED_ARTWORK_ENABLED, false)
                if (legacy) {
                    prefs.edit().putBoolean(KEY_ANIMATED_ARTWORK_ENABLED, true).apply()
                }
                legacy
            }
            sharedSpDc.value = savedSpDc
            sharedIsLoggedIn.value = savedSpDc.isNotBlank()
            sharedCanvasEnabled.value = savedCanvas
            sharedAnimatedArtworkEnabled.value = savedAnimated
            initialized = true
        }

        internal fun extractSpDcValue(input: String): String {
            val trimmed = input.trim()
            if (trimmed.isBlank()) return ""
            if (!trimmed.contains("=")) return trimmed
            return trimmed.split(";")
                .map { it.trim() }
                .firstOrNull { it.startsWith("sp_dc=", ignoreCase = true) }
                ?.substringAfter("=")
                ?.trim()
                .orEmpty()
        }
    }
}
