package com.surya.meowsic.data.audio

data class MeowsicEqPreset(
    val id: String,
    val label: String,
    val category: String,
    val bandsDb: List<Float> // 10 bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
)

data class MeowsicAutoEqProfile(
    val name: String,
    val brand: String,
    val bandsDb: List<Float>
)

object MeowsicEqPresets {
    val ALL = listOf(
        MeowsicEqPreset("flat", "Flat", "Standard", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        MeowsicEqPreset("signature", "Meowsic Signature", "Standard", listOf(3f, 2.5f, 1.5f, 0f, -0.5f, 0.5f, 1.5f, 2.5f, 3f, 2f)),
        MeowsicEqPreset("acoustic", "Acoustic", "Standard", listOf(1.5f, 1f, 0.5f, 0.5f, 1f, 1.5f, 2f, 2.5f, 2f, 1f)),
        MeowsicEqPreset("bass_boost", "Bass Boost", "Standard", listOf(6f, 5f, 3.5f, 1.5f, 0f, 0f, 0f, 0.5f, 1f, 1f)),
        MeowsicEqPreset("pure_clarity", "Pure Clarity", "Standard", listOf(-1f, -0.5f, 0f, 0.5f, 1.5f, 2.5f, 3.5f, 4f, 3.5f, 2.5f)),
        MeowsicEqPreset("soft_bass", "Soft Bass", "Standard", listOf(3.5f, 3f, 2f, 0.5f, 0f, 0f, 0.5f, 0.5f, 0f, 0f)),
        MeowsicEqPreset("electronic", "Electronic", "Standard", listOf(4.5f, 3.5f, 1.5f, 0f, -1f, 0.5f, 1.5f, 3f, 4f, 3.5f)),
        MeowsicEqPreset("rock", "Rock", "Standard", listOf(3.5f, 2.5f, 1f, -0.5f, -1f, 0.5f, 2f, 3.5f, 3f, 2f)),
        MeowsicEqPreset("pop", "Pop", "Standard", listOf(1f, 2f, 2.5f, 1.5f, 0f, 0.5f, 1.5f, 2.5f, 2f, 1f)),
        MeowsicEqPreset("jazz", "Jazz", "Standard", listOf(2f, 1.5f, 0.5f, 1f, 1.5f, 1f, 1.5f, 2f, 2.5f, 1.5f)),
        MeowsicEqPreset("voice", "Voice", "Standard", listOf(-2f, -1.5f, -0.5f, 1f, 3f, 4f, 3.5f, 2f, 0.5f, -1f)),
        MeowsicEqPreset("dolby_open", "Dolby Open", "Dolby", listOf(2f, 1.5f, 0.5f, 0f, 0.5f, 1f, 2f, 3f, 3.5f, 3f)),
        MeowsicEqPreset("dolby_rich", "Dolby Rich", "Dolby", listOf(4f, 3.5f, 2.5f, 1.5f, 1f, 0.5f, 1f, 1.5f, 2f, 1.5f)),
        MeowsicEqPreset("dolby_focused", "Dolby Focused", "Dolby", listOf(0.5f, 0.5f, 0.5f, 1.5f, 2.5f, 3f, 2.5f, 1.5f, 1f, 0.5f)),
        MeowsicEqPreset("dirac_music", "Dirac Music", "Dirac", listOf(2.5f, 2f, 1f, 0.5f, 0f, 0.5f, 1.5f, 2f, 2.5f, 2f)),
        MeowsicEqPreset("dirac_movie", "Dirac Movie", "Dirac", listOf(4.5f, 3.5f, 2f, 1f, 1.5f, 2.5f, 2f, 2.5f, 2f, 1.5f)),
        MeowsicEqPreset("dirac_game", "Dirac Game", "Dirac", listOf(2f, 1.5f, 0f, -0.5f, 1f, 2.5f, 4f, 4.5f, 3.5f, 2f))
    )

    val AUTO_EQ_PROFILES = listOf(
        MeowsicAutoEqProfile("Sony WH-1000XM5", "Sony", listOf(-2.5f, -3.5f, -3.0f, -1.5f, 0.5f, 1.5f, 2.5f, 1.0f, -0.5f, 1.5f)),
        MeowsicAutoEqProfile("Sony WH-1000XM4", "Sony", listOf(-3.5f, -4.0f, -3.5f, -1.0f, 1.0f, 1.5f, 2.0f, 2.5f, 1.0f, 0.5f)),
        MeowsicAutoEqProfile("Apple AirPods Pro (2nd Gen)", "Apple", listOf(0.5f, 0.0f, -0.5f, -0.5f, 0.5f, 1.0f, 1.5f, 0.5f, -1.0f, 1.0f)),
        MeowsicAutoEqProfile("Samsung Galaxy Buds2 Pro", "Samsung", listOf(-1.0f, -0.5f, 0.0f, 0.5f, 0.0f, -0.5f, -1.0f, -1.5f, -2.0f, 0.5f)),
        MeowsicAutoEqProfile("OnePlus Buds Pro 2", "OnePlus", listOf(-2.5f, -2.0f, -1.5f, 0.0f, 1.0f, 1.5f, 1.0f, -0.5f, -1.5f, 0.5f)),
        MeowsicAutoEqProfile("Nothing Ear (2)", "Nothing", listOf(-1.5f, -1.0f, -0.5f, 0.5f, 1.0f, 0.5f, -0.5f, 1.5f, 0.5f, 0.0f)),
        MeowsicAutoEqProfile("Sennheiser HD 650", "Sennheiser", listOf(4.5f, 3.0f, 1.0f, -1.0f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 1.5f)),
        MeowsicAutoEqProfile("Audio-Technica ATH-M50x", "Audio-Technica", listOf(1.5f, 0.0f, -1.5f, -1.0f, 1.0f, 0.5f, 1.0f, -1.5f, 0.5f, -1.0f)),
        MeowsicAutoEqProfile("Moondrop Chu II", "Moondrop", listOf(0.5f, 0.0f, -0.5f, 0.0f, 0.5f, 0.0f, -0.5f, 0.5f, -1.0f, 0.5f)),
        MeowsicAutoEqProfile("KZ ZSN Pro X", "KZ", listOf(-1.5f, -1.0f, -0.5f, 1.0f, 1.5f, 0.0f, -2.5f, -3.0f, -2.0f, -1.0f))
    )
}
