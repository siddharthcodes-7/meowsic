package com.surya.meowsic.data.lyrics

import android.icu.text.Transliterator
import android.os.Build

object MeowsicLyricsRomanizer {

    // Detects any non-Latin letter (Tamil, Devanagari/Hindi, Malayalam, Telugu, Kannada,
    // Bengali, Gurmukhi, Hangul, Hiragana/Katakana, CJK, Cyrillic, Arabic, Thai, etc.)
    private val NON_LATIN_SCRIPT_REGEX = Regex(
        "[\\u0900-\\u0D7F\\u0E00-\\u0E7F\\u0400-\\u04FF\\u0600-\\u06FF\\u3040-\\u30FF\\u3400-\\u9FFF\\uAC00-\\uD7AF]"
    )

    private val transliterator: Transliterator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                Transliterator.getInstance("Any-Latin; NFD; [:Nonspacing Mark:] Remove; NFC; Latin-ASCII")
            }.getOrElse {
                runCatching {
                    Transliterator.getInstance("Any-Latin; NFD; [:Nonspacing Mark:] Remove; NFC")
                }.getOrElse {
                    runCatching {
                        Transliterator.getInstance("Any-Latin")
                    }.getOrNull()
                }
            }
        } else {
            null
        }
    }

    fun containsNonLatinScript(text: String): Boolean = NON_LATIN_SCRIPT_REGEX.containsMatchIn(text)

    /**
     * Converts any non-Latin lyric line (Tamil, Hindi, Malayalam, Telugu, Korean, Japanese, etc.)
     * into readable English pronunciation (Romanized Latin).
     * Returns the original line untouched if it is already in English/Latin script.
     */
    fun romanizeLine(line: String): String {
        if (line.isBlank() || !containsNonLatinScript(line)) return line
        val engine = transliterator ?: return line
        return runCatching {
            val raw = engine.transliterate(line)
            // Polish common ISO-15919 transliteration artifacts into natural readable English spelling
            raw.replace(Regex("\\s+"), " ")
                .replace("'", "")
                .replace("`", "")
                .trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }.getOrDefault(line)
    }

    fun romanizeLyrics(lyrics: MeowsicLyrics): MeowsicLyrics {
        if (lyrics.isEmpty) return lyrics
        val hasNonLatin = lyrics.syncedLines.any { containsNonLatinScript(it.text) } ||
            lyrics.plainLines.any { containsNonLatinScript(it) }
        if (!hasNonLatin) return lyrics

        return lyrics.copy(
            syncedLines = lyrics.syncedLines.map { line ->
                if (containsNonLatinScript(line.text)) {
                    line.copy(romanizedText = romanizeLine(line.text))
                } else {
                    line
                }
            },
            plainLines = lyrics.plainLines,
            romanizedPlainLines = lyrics.plainLines.map { line ->
                if (containsNonLatinScript(line)) romanizeLine(line) else line
            },
            hasRomanization = true
        )
    }
}
