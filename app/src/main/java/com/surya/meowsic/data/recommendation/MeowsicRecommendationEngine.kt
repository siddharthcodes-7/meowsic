package com.surya.meowsic.data.recommendation

import android.content.Context
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

enum class InteractionType(val weight: Double) {
    ADDED_TO_PLAYLIST(6.0), LIKED(6.0), COMPLETED(4.0), STRONG(3.0), PARTIAL(1.5),
    PLAYED(0.0), SKIPPED_EARLY(-3.5), SHORT_UNKNOWN(-.5), DISMISSED(0.0)
}

data class TrackInteraction(
    val songId: String, val title: String, val artist: String, val thumbnailUrl: String,
    val type: InteractionType, val listenDurationSec: Int, val timestampMs: Long = System.currentTimeMillis(),
    val durationMs: Long = 0, val source: String? = null, val chosen: Boolean = false,
    val reason: String = "", val bucket: Int = -1
) {
    val save get() = type == InteractionType.LIKED || type == InteractionType.ADDED_TO_PLAYLIST
    val meaningful get() = !save && type.weight > 0
}

object MeowsicRecommendationEngine {
    private const val PROFILE_FILE = "meowsic_taste_profile.json"
    private const val MAX_EVENTS = 600
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val history = MutableStateFlow<List<TrackInteraction>>(emptyList())
    internal val events = history.asStateFlow()
    internal val loaded = CompletableDeferred<Unit>()
    internal val playback = MusicSession(::record)
    private var file: File? = null

    @Synchronized fun init(context: Context) {
        if (file != null) return
        val path = File(context.applicationContext.filesDir, PROFILE_FILE)
        file = path
        writer.launch {
            val disk = runCatching { decode(path.readText()) }.getOrDefault(emptyList())
            history.update { (it + disk).distinctBy { event -> event.identity() }.take(MAX_EVENTS) }
            loaded.complete(Unit)
        }
    }

    fun recordEvent(song: Song, type: InteractionType, listenDurationSec: Int = 0) {
        if (song.id.isBlank() || song.title.isBlank()) return
        record(TrackInteraction(song.id, song.title, song.artist, song.thumbnailUrl, type, listenDurationSec))
    }

    private fun TrackInteraction.identity() = Triple(songId, timestampMs, if (reason.isEmpty()) type else null)

    private fun record(event: TrackInteraction) {
        if (event.songId.isBlank()) return
        history.update { rows ->
            // A checkpoint and the final outcome describe the same play.
            val prior = if (event.reason.isEmpty()) rows else rows.filterNot {
                it.timestampMs == event.timestampMs && it.songId == event.songId && it.reason.isNotEmpty()
            }
            (listOf(event) + prior).take(MAX_EVENTS)
        }
        val path = file ?: return
        writer.launch {
            loaded.await()
            runCatching {
                val tmp = File(path.parentFile, path.name + ".tmp")
                tmp.writeText(encode(history.value))
                Files.move(tmp.toPath(), path.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    internal fun clearInMemoryForTest() { history.value = emptyList() }

    internal fun encode(rows: List<TrackInteraction>): String {
        val events = JSONArray()
        rows.forEach { e ->
            events.put(JSONObject().put("id", e.songId).put("t", e.title).put("a", e.artist)
                .put("u", e.thumbnailUrl).put("ty", e.type.name).put("d", e.listenDurationSec)
                .put("ts", e.timestampMs).put("duration", e.durationMs).put("source", e.source)
                .put("chosen", e.chosen).put("reason", e.reason).put("bucket", e.bucket))
        }
        return JSONObject().put("version", 2).put("events", events).toString()
    }

    internal fun decode(text: String): List<TrackInteraction> {
        val legacy = text.trimStart().startsWith("[")
        val rows = if (legacy) JSONArray(text) else JSONObject(text).let {
            if (it.optInt("version") != 2) return emptyList()
            it.getJSONArray("events")
        }
        return buildList {
            for (i in 0 until minOf(MAX_EVENTS, rows.length())) {
                val o = rows.optJSONObject(i) ?: continue
                val raw = runCatching { InteractionType.valueOf(o.optString("ty")) }.getOrNull() ?: continue
                val type = when {
                    legacy && raw == InteractionType.SKIPPED_EARLY -> InteractionType.SHORT_UNKNOWN
                    legacy && raw == InteractionType.COMPLETED -> InteractionType.PARTIAL
                    else -> raw
                }
                if (o.optString("id").isBlank() || o.optLong("ts") <= 0) continue
                add(TrackInteraction(o.getString("id"), o.optString("t"), o.optString("a"), o.optString("u"),
                    type, o.optInt("d"), o.optLong("ts"), o.optLong("duration"),
                    o.optString("source").ifBlank { null }, o.optBoolean("chosen"), o.optString("reason"),
                    o.optInt("bucket", -1)))
            }
        }
    }
}
