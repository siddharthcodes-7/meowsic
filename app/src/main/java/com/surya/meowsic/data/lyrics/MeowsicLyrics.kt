package com.surya.meowsic.data.lyrics

data class SyncedLyricLine(
    val timeMs: Long,
    val text: String,
    val romanizedText: String? = null
)

data class MeowsicLyrics(
    val syncedLines: List<SyncedLyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val romanizedPlainLines: List<String> = emptyList(),
    val hasRomanization: Boolean = false,
    val source: String = ""
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = plainLines.isNotEmpty()
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

sealed class LyricsUiState {
    data object Idle : LyricsUiState()
    data object Loading : LyricsUiState()
    data class Success(val lyrics: MeowsicLyrics) : LyricsUiState()
    data class NotFound(val message: String = "No lyrics available for this song") : LyricsUiState()
}

object MeowsicLyricsParser {
    private val LRC_TAG_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{2,3}))?]")
    private val LRC_META_REGEX = Regex("^\\[[a-zA-Z]+:.*]$")
    private val WORD_TAG_REGEX = Regex("<\\d{1,2}:\\d{2}[.:]\\d{2,3}>")

    fun parseLrc(rawLrc: String?, source: String): MeowsicLyrics {
        if (rawLrc.isNullOrBlank()) return MeowsicLyrics()
        val synced = mutableListOf<SyncedLyricLine>()
        val plain = mutableListOf<String>()

        rawLrc.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || LRC_META_REGEX.matches(trimmed)) return@forEach

            val matches = LRC_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val cleanText = trimmed
                    .replace(LRC_TAG_REGEX, "")
                    .replace(WORD_TAG_REGEX, "")
                    .trim()
                if (cleanText.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val ms = when (fracStr.length) {
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        synced.add(SyncedLyricLine(timeMs = min * 60_000L + sec * 1_000L + ms, text = cleanText))
                    }
                }
            } else {
                plain.add(trimmed)
            }
        }

        return if (synced.isNotEmpty()) {
            val sortedSynced = synced.sortedBy { it.timeMs }
            MeowsicLyrics(
                syncedLines = sortedSynced,
                plainLines = sortedSynced.map { it.text },
                source = source
            )
        } else {
            MeowsicLyrics(plainLines = plain, source = source)
        }
    }

    fun parsePlain(rawText: String?, source: String): MeowsicLyrics {
        if (rawText.isNullOrBlank()) return MeowsicLyrics()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return MeowsicLyrics(plainLines = lines, source = source)
    }

    /** Cleans YouTube Music titles so LRCLIB matches Tamil/Hindi/English songs accurately. */
    fun cleanTrackTitle(title: String): String {
        return title
            .replace(Regex("\\s*\\((?:From|Official|Lyric|Video|Audio|Full|HD|4K|Remix|Live|Acoustic)[^)]*\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\[(?:From|Official|Lyric|Video|Audio|Full|HD|4K|Remix|Live|Acoustic)[^]]*]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*(?:feat\\.|ft\\.|featuring)\\s+.*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\|.*$"), "")
            .trim()
    }

    fun cleanArtistName(artist: String): String {
        return artist
            .substringBefore(",")
            .substringBefore("&")
            .substringBefore("•")
            .substringBefore("feat.")
            .substringBefore("ft.")
            .trim()
    }

    /** Binary/linear lookup for the active synced line index at current playback position. */
    fun findActiveLineIndex(lines: List<SyncedLyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun parseDurationStringToSeconds(durationStr: String): Int {
        val parts = durationStr.split(":").mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }
}
