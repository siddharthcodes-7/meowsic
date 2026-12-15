package com.surya.meowsic.data.recommendation

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object MeowsicFeedQualityFilter {
    private const val BLOCKLIST_FILE = "meowsic_feed_blocklist.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val blockedSongIds = mutableSetOf<String>()
    private val blockedArtists = mutableSetOf<String>()
    @Volatile private var appContext: Context? = null

    private val BLOCKED_SHELF_KEYWORDS = listOf(
        "covers and remixes",
        "music videos",
        "recommended music videos",
        "videos for you",
        "shorts",
        "podcasts",
        "episodes for you",
        "live performances",
        "community playlists"
    )

    private val SPAM_TITLE_PATTERNS = listOf(
        Regex("\\b(deejay|d\\.?j\\.?)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(ultra\\s+slowed|slowed\\s*(\\+|&|and)?\\s*reverb|sped\\s+up|nightcore)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(8d\\s+audio|bass\\s+boosted|whatsapp\\s+status|ringtone|karaoke)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(jukebox|nonstop|non-stop|mashup|bgm\\s+edit|edit\\s+audio)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(trance\\s+mix|dj\\s+remix|hard\\s+bass|club\\s+mix|lofi\\s+flip)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(full\\s+video|lyrical\\s+video|official\\s+teaser|trailer|promo|reaction)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(reels|tiktok\\s+version|shorts)\\b", RegexOption.IGNORE_CASE)
    )

    private val SPAM_ARTIST_PATTERNS = listOf(
        Regex("\\b(deejay|dj\\s+[a-z0-9]|d\\.j\\.)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(edits?|status|ringtones?|lofi|slowed|reverb|mashups?|beats\\s+official)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(footballer|gamer|vlogs?|gaming|shorts|status\\s+zone)\\b", RegexOption.IGNORE_CASE)
    )

    private val RAW_YOUTUBE_VIDEO_PATTERN = Regex(
        "\\b\\d+(?:\\.\\d+)?\\s*[KMB]?\\s+views?\\b",
        RegexOption.IGNORE_CASE
    )

    private val EMOJI_SPAM_PATTERN = Regex("(?:✨|🔥|💀|⚡|💯|👑|🎧|💔|🚀|🎶)")

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        scope.launch {
            loadFromDisk()
        }
    }

    fun isAllowedShelf(shelfTitle: String): Boolean {
        val lower = shelfTitle.trim().lowercase()
        if (lower.isBlank()) return false
        return BLOCKED_SHELF_KEYWORDS.none { lower.contains(it) }
    }

    fun isGenuineItem(
        id: String,
        title: String,
        subtitleOrArtist: String,
        browseId: String? = null
    ): Boolean {
        val cleanTitle = title.trim()
        val cleanSub = subtitleOrArtist.trim()
        if (cleanTitle.isBlank()) return false

        val isOfficialCollection = browseId != null && (
            browseId.startsWith("VLRDCLAK5uy_") ||
                browseId.startsWith("MPREb_") ||
                browseId.startsWith("OLAK5uy_")
            )

        synchronized(lock) {
            if (id.isNotBlank() && id in blockedSongIds) return false
            val lowerSub = cleanSub.lowercase()
            if (blockedArtists.any { it.length >= 3 && lowerSub.contains(it) }) return false
        }

        if (isOfficialCollection) return true
        if (RAW_YOUTUBE_VIDEO_PATTERN.containsMatchIn(cleanSub)) return false
        if (EMOJI_SPAM_PATTERN.containsMatchIn(cleanTitle) || EMOJI_SPAM_PATTERN.containsMatchIn(cleanSub)) return false
        if (SPAM_TITLE_PATTERNS.any { it.containsMatchIn(cleanTitle) }) return false
        if (SPAM_ARTIST_PATTERNS.any { it.containsMatchIn(cleanSub) }) return false

        if (Regex("\\s+x\\s+", RegexOption.IGNORE_CASE).containsMatchIn(cleanTitle) &&
            !cleanTitle.contains("From \"", ignoreCase = true)
        ) {
            return false
        }

        if (cleanTitle.contains("trance", ignoreCase = true) &&
            !cleanTitle.contains("From \"", ignoreCase = true)
        ) {
            return false
        }

        return true
    }

    fun isOfficialSquareThumbnail(url: String): Boolean =
        url.contains("lh3.googleusercontent.com", ignoreCase = true)

    fun crispSquareThumbnailUrl(rawUrl: String): String {
        if (rawUrl.isBlank()) return rawUrl
        if (rawUrl.contains("lh3.googleusercontent.com", ignoreCase = true)) {
            if (rawUrl.contains("=")) {
                return "${rawUrl.substringBefore("=")}=w544-h544-l90-rj"
            }
            return "$rawUrl=w544-h544-l90-rj"
        }
        return rawUrl
    }

    fun markNotInterested(songId: String, artistName: String? = null) {
        synchronized(lock) {
            if (songId.isNotBlank()) blockedSongIds.add(songId)
            val primaryArtist = artistName
                ?.substringBefore(",")
                ?.substringBefore("&")
                ?.substringBefore("•")
                ?.trim()
                ?.lowercase()
            if (!primaryArtist.isNullOrBlank() && primaryArtist.length >= 3) {
                blockedArtists.add(primaryArtist)
            }
        }
        scope.launch {
            saveToDisk()
        }
    }

    internal fun clearInMemoryForTest() {
        synchronized(lock) {
            blockedSongIds.clear()
            blockedArtists.clear()
        }
    }

    private fun saveToDisk() {
        val ctx = appContext ?: return
        runCatching {
            val root = JSONObject()
            synchronized(lock) {
                root.put("ids", JSONArray(blockedSongIds.toList()))
                root.put("artists", JSONArray(blockedArtists.toList()))
            }
            File(ctx.filesDir, BLOCKLIST_FILE).writeText(root.toString())
        }
    }

    private fun loadFromDisk() {
        val ctx = appContext ?: return
        val file = File(ctx.filesDir, BLOCKLIST_FILE)
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            synchronized(lock) {
                root.optJSONArray("ids")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(blockedSongIds::add)
                    }
                }
                root.optJSONArray("artists")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(blockedArtists::add)
                    }
                }
            }
        }
    }
}
