package com.surya.meowsic.data.recommendation

import android.content.Context
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.pow

enum class InteractionType(val weight: Double) {
    ADDED_TO_PLAYLIST(5.0),
    LIKED(3.0),
    COMPLETED(2.0),
    PLAYED(1.0),
    SKIPPED_EARLY(-2.0)
}

data class TrackInteraction(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val type: InteractionType,
    val listenDurationSec: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ArtistAffinity(
    val artistName: String,
    val score: Double,
    val sampleThumbnailUrl: String
)

object MeowsicRecommendationEngine {
    private const val PROFILE_FILE = "meowsic_taste_profile.json"
    private const val MAX_HISTORY_EVENTS = 400
    private const val DECAY_BASE_PER_DAY = 0.94

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val events = mutableListOf<TrackInteraction>()

    private val _recentSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSongs: StateFlow<List<Song>> = _recentSongs.asStateFlow()

    private val _topArtists = MutableStateFlow<List<ArtistAffinity>>(emptyList())
    val topArtists: StateFlow<List<ArtistAffinity>> = _topArtists.asStateFlow()

    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        scope.launch {
            loadFromDisk()
            recomputeProfile()
        }
    }

    fun recordEvent(song: Song, type: InteractionType, listenDurationSec: Int = 0) {
        if (song.id.isBlank() || song.title.isBlank()) return
        val event = TrackInteraction(
            songId = song.id,
            title = song.title,
            artist = primaryArtist(song.artist),
            thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(song.thumbnailUrl),
            type = type,
            listenDurationSec = listenDurationSec
        )
        synchronized(lock) {
            events.add(0, event)
            if (events.size > MAX_HISTORY_EVENTS) {
                events.subList(MAX_HISTORY_EVENTS, events.size).clear()
            }
        }
        scope.launch {
            recomputeProfile()
            saveToDisk()
        }
    }

    fun scoreCandidate(id: String, title: String, subtitleOrArtist: String): Double {
        val now = System.currentTimeMillis()
        val lowerText = "$title $subtitleOrArtist".lowercase()
        val artistScores = _topArtists.value.associate { it.artistName.lowercase() to it.score }

        var score = 0.0
        artistScores.forEach { (artist, affinity) ->
            if (artist.length >= 3 && lowerText.contains(artist)) score += affinity
        }

        val recentlyPlayedPenalty = synchronized(lock) {
            events.any {
                it.songId == id &&
                    (now - it.timestampMs) < 2 * 60 * 60 * 1000L &&
                    it.type != InteractionType.SKIPPED_EARLY
            }
        }
        if (recentlyPlayedPenalty) score -= 4.0

        val skipPenalty = synchronized(lock) {
            events.count { it.songId == id && it.type == InteractionType.SKIPPED_EARLY } * 2.5
        }
        return score - skipPenalty
    }

    fun <T> rankWithExploration(
        candidates: List<T>,
        idSelector: (T) -> String,
        titleSelector: (T) -> String,
        subtitleSelector: (T) -> String
    ): List<T> {
        if (candidates.size <= 3) return candidates
        val scored = candidates.map { item ->
            item to scoreCandidate(idSelector(item), titleSelector(item), subtitleSelector(item))
        }.sortedByDescending { it.second }

        val exploitCount = ((scored.size * 0.80).toInt()).coerceAtLeast(1)
        val exploit = scored.take(exploitCount).map { it.first }
        val explore = scored.drop(exploitCount).map { it.first }.shuffled()

        val merged = mutableListOf<T>()
        var eIdx = 0
        var xIdx = 0
        while (eIdx < exploit.size || xIdx < explore.size) {
            repeat(4) { if (eIdx < exploit.size) merged.add(exploit[eIdx++]) }
            if (xIdx < explore.size) merged.add(explore[xIdx++])
        }
        return merged
    }

    internal fun clearInMemoryForTest() {
        synchronized(lock) {
            events.clear()
        }
        _recentSongs.value = emptyList()
        _topArtists.value = emptyList()
    }

    private fun recomputeProfile() {
        val now = System.currentTimeMillis()
        val artistMap = LinkedHashMap<String, Pair<Double, String>>()
        val recentList = mutableListOf<Song>()
        val seenRecent = mutableSetOf<String>()

        synchronized(lock) {
            for (ev in events) {
                val ageDays = ((now - ev.timestampMs).coerceAtLeast(0L) / 86_400_000.0)
                val decayedWeight = ev.type.weight * DECAY_BASE_PER_DAY.pow(ageDays)
                val key = ev.artist.trim()
                if (key.isNotBlank() && !key.equals("Unknown Artist", ignoreCase = true)) {
                    val prev = artistMap[key]
                    artistMap[key] = ((prev?.first ?: 0.0) + decayedWeight) to
                        (prev?.second?.ifBlank { ev.thumbnailUrl } ?: ev.thumbnailUrl)
                }
                if (ev.type != InteractionType.SKIPPED_EARLY && seenRecent.add(ev.songId) && recentList.size < 12) {
                    recentList.add(Song(id = ev.songId, title = ev.title, artist = ev.artist, thumbnailUrl = ev.thumbnailUrl))
                }
            }
        }

        _recentSongs.value = recentList
        _topArtists.value = artistMap.entries
            .filter { it.value.first > 0.5 }
            .sortedByDescending { it.value.first }
            .take(10)
            .map { ArtistAffinity(it.key, it.value.first, it.value.second) }
    }

    private fun primaryArtist(raw: String): String =
        raw.substringBefore(",").substringBefore("&").substringBefore("•").trim()

    private fun saveToDisk() {
        val ctx = appContext ?: return
        runCatching {
            val arr = JSONArray()
            synchronized(lock) {
                events.forEach { ev ->
                    arr.put(JSONObject().apply {
                        put("id", ev.songId)
                        put("t", ev.title)
                        put("a", ev.artist)
                        put("u", ev.thumbnailUrl)
                        put("ty", ev.type.name)
                        put("d", ev.listenDurationSec)
                        put("ts", ev.timestampMs)
                    })
                }
            }
            File(ctx.filesDir, PROFILE_FILE).writeText(arr.toString())
        }
    }

    private fun loadFromDisk() {
        val ctx = appContext ?: return
        val file = File(ctx.filesDir, PROFILE_FILE)
        if (!file.exists()) return
        runCatching {
            val arr = JSONArray(file.readText())
            val diskEvents = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val type = runCatching { InteractionType.valueOf(o.optString("ty")) }
                        .getOrDefault(InteractionType.PLAYED)
                    add(
                        TrackInteraction(
                            songId = o.optString("id"),
                            title = o.optString("t"),
                            artist = o.optString("a"),
                            thumbnailUrl = o.optString("u"),
                            type = type,
                            listenDurationSec = o.optInt("d", 0),
                            timestampMs = o.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
            synchronized(lock) {
                if (events.isEmpty()) {
                    events.addAll(diskEvents.take(MAX_HISTORY_EVENTS))
                } else {
                    val combined = (events + diskEvents).take(MAX_HISTORY_EVENTS)
                    events.clear()
                    events.addAll(combined)
                }
            }
        }
    }
}
