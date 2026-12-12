package com.surya.meowsic.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object MeowsicAppearancePrefs {
    private const val PREFS_NAME = "meowsic_appearance_prefs"
    private const val KEY_COMPACT_NAV = "compact_nav_mode"
    private const val KEY_HIGH_REFRESH_RATE = "high_refresh_rate_enabled"
    private const val KEY_DOWNLOAD_QUALITY = "download_quality"

    private val _compactNavMode = MutableStateFlow(false)
    val compactNavMode: StateFlow<Boolean> = _compactNavMode.asStateFlow()

    private val _highRefreshRate = MutableStateFlow(false)
    val highRefreshRate: StateFlow<Boolean> = _highRefreshRate.asStateFlow()

    private val _downloadQuality = MutableStateFlow(MeowsicDownloadQuality.MEDIUM_129)
    val downloadQuality: StateFlow<MeowsicDownloadQuality> = _downloadQuality.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _compactNavMode.value = prefs.getBoolean(KEY_COMPACT_NAV, false)
        _highRefreshRate.value = prefs.getBoolean(KEY_HIGH_REFRESH_RATE, false)
        val savedQuality = prefs.getString(KEY_DOWNLOAD_QUALITY, MeowsicDownloadQuality.MEDIUM_129.name)
        _downloadQuality.value = MeowsicDownloadQuality.fromName(savedQuality)
    }

    fun setCompactNavMode(context: Context, enabled: Boolean) {
        _compactNavMode.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COMPACT_NAV, enabled)
            .apply()
    }

    fun setHighRefreshRate(context: Context, enabled: Boolean) {
        _highRefreshRate.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIGH_REFRESH_RATE, enabled)
            .apply()
    }

    fun setDownloadQuality(context: Context, quality: MeowsicDownloadQuality) {
        _downloadQuality.value = quality
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DOWNLOAD_QUALITY, quality.name)
            .apply()
    }
}
