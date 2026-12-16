package com.surya.meowsic.service

import android.os.SystemClock
import com.surya.meowsic.data.local.dao.CollectionDao
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.dao.ListeningDay
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.*
import java.time.*

internal fun weekStart(today: LocalDate): Long = today.toEpochDay() - today.dayOfWeek.value + 1

internal fun listeningSlices(song: Song, start: Instant, elapsedMs: Long, first: Boolean, zone: ZoneId): List<ListeningDay> {
    var cursor = start
    val end = start.plusMillis(elapsedMs)
    return buildList {
        while (cursor < end) {
            val day = cursor.atZone(zone).toLocalDate()
            val until = minOf(end, day.plusDays(1).atStartOfDay(zone).toInstant())
            add(ListeningDay(day.toEpochDay(), song.id, song.title, song.artist, song.thumbnailUrl,
                until.toEpochMilli() - cursor.toEpochMilli(), if (first && isEmpty()) 1 else 0))
            cursor = until
        }
    }
}

internal class ListeningHistory(private val dao: CollectionDao) {
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var current: Song? = null
    private var started: Long? = null
    private var first = true

    // Elapsed time is independent of seeks, playback position and wall-clock adjustments.
    fun sample(snapshot: ServiceQueueSnapshot, id: String?, playing: Boolean, restart: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        val previous = current
        val since = started
        if (previous != null && since != null && now > since) {
            val elapsed = now - since
            val rows = listeningSlices(previous, Instant.now().minusMillis(elapsed), elapsed, first, ZoneId.systemDefault())
            first = false
            writer.launch { rows.forEach { dao.add(it) } }
        }
        val next = snapshot.current?.takeIf { !snapshot.podcast && it.id == id }
        if (restart || next?.id != previous?.id) first = true
        current = next
        started = if (playing && next != null) now else null
        if (started != null && first) {
            snapshot.source?.let { key ->
                writer.launch { dao.remember(CollectionRecord(key), played = true) }
            }
        }
    }
}
