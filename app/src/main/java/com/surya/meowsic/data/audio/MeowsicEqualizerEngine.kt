package com.surya.meowsic.data.audio

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class MeowsicEqState(
    val enabled: Boolean = false,
    val bandsDb: List<Float> = List(10) { 0f }, // 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
    val activePresetId: String = "flat",
    val activeAutoEqName: String? = null,
    val isAdvancedMode: Boolean = false
)

object MeowsicEqualizerEngine {
    private const val TAG = "MeowsicEQ"
    private const val PREFS_NAME = "meowsic_eq_prefs"

    val BAND_FREQUENCIES_HZ = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
    )
    val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    private val _state = MutableStateFlow(MeowsicEqState())
    val state: StateFlow<MeowsicEqState> = _state.asStateFlow()

    private var currentSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("eq_enabled", false)
        val presetId = prefs.getString("eq_preset", "flat") ?: "flat"
        val autoEq = prefs.getString("eq_autoeq", null)
        val isAdv = prefs.getBoolean("eq_advanced", false)
        val savedBands = prefs.getString("eq_bands", null)
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: List(10) { 0f }

        val loaded = MeowsicEqState(
            enabled = enabled,
            bandsDb = savedBands,
            activePresetId = presetId,
            activeAutoEqName = autoEq,
            isAdvancedMode = isAdv
        )
        _state.value = loaded
        pushToHardware(loaded)
    }

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    1,
                    false, 0,
                    false, 0,
                    true, 10,
                    true
                ).build()
                dynamicsProcessing = DynamicsProcessing(0, audioSessionId, config).also { dp ->
                    val eq = DynamicsProcessing.Eq(true, true, 10)
                    for (i in 0 until 10) {
                        eq.getBand(i).apply {
                            isEnabled = true
                            cutoffFrequency = BAND_FREQUENCIES_HZ[i]
                            gain = _state.value.bandsDb[i]
                        }
                    }
                    dp.setPostEqAllChannelsTo(eq)
                    dp.enabled = _state.value.enabled
                }
            } else {
                legacyEqualizer = Equalizer(0, audioSessionId).also { eq ->
                    eq.enabled = _state.value.enabled
                    applyLegacyBands(eq, _state.value.bandsDb)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach EQ to session $audioSessionId", e)
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        currentSessionId = 0
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        updateState(context) { it.copy(enabled = enabled) }
    }

    fun setAdvancedMode(context: Context, advanced: Boolean) {
        updateState(context) { it.copy(isAdvancedMode = advanced) }
    }

    fun setBandGain(context: Context, bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..9) return
        val clamped = gainDb.coerceIn(-12f, 12f)
        updateState(context) { current ->
            val updated = current.bandsDb.toMutableList().apply { this[bandIndex] = clamped }
            current.copy(bandsDb = updated, activePresetId = "custom", activeAutoEqName = null)
        }
    }

    fun applyPreset(context: Context, preset: MeowsicEqPreset) {
        updateState(context) {
            it.copy(
                bandsDb = preset.bandsDb,
                activePresetId = preset.id,
                activeAutoEqName = null
            )
        }
    }

    fun applyAutoEq(context: Context, profile: MeowsicAutoEqProfile?) {
        if (profile == null) {
            updateState(context) { it.copy(activeAutoEqName = null) }
            return
        }
        updateState(context) {
            it.copy(
                enabled = true,
                bandsDb = profile.bandsDb,
                activePresetId = "autoeq",
                activeAutoEqName = profile.name
            )
        }
    }

    fun applySimple3Axis(context: Context, bassDb: Float, midsDb: Float, trebleDb: Float) {
        val b = bassDb.coerceIn(-10f, 10f)
        val m = midsDb.coerceIn(-10f, 10f)
        val t = trebleDb.coerceIn(-10f, 10f)
        val bands = listOf(
            b, b * 0.9f, b * 0.65f,
            m * 0.7f, m, m, m * 0.8f,
            t * 0.7f, t * 0.95f, t
        )
        updateState(context) {
            it.copy(bandsDb = bands, activePresetId = "custom", activeAutoEqName = null)
        }
    }

    fun reset(context: Context) {
        applyPreset(context, MeowsicEqPresets.ALL.first())
    }

    private fun updateState(context: Context, transform: (MeowsicEqState) -> MeowsicEqState) {
        val next = transform(_state.value)
        _state.value = next
        persist(context, next)
        pushToHardware(next)
    }

    private fun pushToHardware(state: MeowsicEqState) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dynamicsProcessing?.let { dp ->
                    dp.enabled = state.enabled
                    for (i in 0 until 10) {
                        dp.setPostEqBandAllChannelsTo(
                            i,
                            DynamicsProcessing.EqBand(true, BAND_FREQUENCIES_HZ[i], state.bandsDb[i])
                        )
                    }
                }
            } else {
                legacyEqualizer?.let { eq ->
                    eq.enabled = state.enabled
                    applyLegacyBands(eq, state.bandsDb)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "EQ hardware update failed", e)
        }
    }

    private fun applyLegacyBands(eq: Equalizer, bandsDb: List<Float>) {
        val count = eq.numberOfBands.toInt()
        if (count <= 0) return
        val range = eq.bandLevelRange
        for (i in 0 until count) {
            val mappedIdx = ((i.toFloat() / count) * 10).toInt().coerceIn(0, 9)
            val milliBel = (bandsDb[mappedIdx] * 100f).roundToInt()
                .coerceIn(range[0].toInt(), range[1].toInt()).toShort()
            eq.setBandLevel(i.toShort(), milliBel)
        }
    }

    private fun persist(context: Context, s: MeowsicEqState) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("eq_enabled", s.enabled)
            .putString("eq_preset", s.activePresetId)
            .putString("eq_autoeq", s.activeAutoEqName)
            .putBoolean("eq_advanced", s.isAdvancedMode)
            .putString("eq_bands", s.bandsDb.joinToString(","))
            .apply()
    }
}
