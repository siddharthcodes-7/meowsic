package com.surya.meowsic.data.preferences

enum class MeowsicDownloadQuality(
    val displayLabel: String,
    val preferredItags: List<Int>,
    val maxBitrateBps: Int,
    val preferOpus: Boolean
) {
    LOW_66(
        displayLabel = "Low - 66kbps",
        preferredItags = listOf(250, 249, 140, 251),
        maxBitrateBps = 75_000,
        preferOpus = true
    ),
    MEDIUM_129(
        displayLabel = "Medium - 129kbps",
        preferredItags = listOf(251, 140, 250),
        maxBitrateBps = 170_000,
        preferOpus = true
    ),
    HIGH_OPUS_256(
        displayLabel = "High Opus - 256kbps (YT Premium)",
        preferredItags = listOf(774, 251, 141, 140),
        maxBitrateBps = 320_000,
        preferOpus = true
    ),
    HIGH_AAC_256(
        displayLabel = "High AAC - 256kbps (YT Premium)",
        preferredItags = listOf(141, 140, 774, 251),
        maxBitrateBps = 320_000,
        preferOpus = false
    );

    companion object {
        fun fromName(name: String?): MeowsicDownloadQuality =
            entries.firstOrNull { it.name == name } ?: MEDIUM_129
    }
}
