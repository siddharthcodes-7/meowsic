package com.surya.meowsic.data.recommendation

import com.surya.meowsic.domain.Song
import java.time.Instant
import java.time.ZoneId
import kotlin.math.pow

internal const val DAY = 86_400_000L

internal fun timeBucket(time: Long, zone: ZoneId = ZoneId.systemDefault()) =
    when (Instant.ofEpochMilli(time).atZone(zone).hour) {
        in 5..10 -> 0
        in 11..16 -> 1
        in 17..21 -> 2
        else -> 3
    }

internal fun decay(age: Long) = .5.pow(age.coerceAtLeast(0) / (14.0 * DAY))

internal fun artistKey(credit: String) = credit.substringBefore(" • ").substringBefore(" · ")
    .substringBefore(", ").substringBefore(" feat. ").trim().lowercase()

internal data class MeowsicTasteProfile(
    val affinity: Map<String, Double>, val context: Map<String, Double>,
    val recent: Map<String, Long>, val saved: Set<String>, val suppressed: Set<String>,
    val cooled: Set<String>, val groups: List<Set<String>>, val seeds: List<Song>,
    val cold: Boolean, val now: Long
) {
    fun eligible(id: String) = id.isNotBlank() && id !in suppressed
}

private fun Map<String, Double>.normalized(): Map<String, Double> {
    val peak = values.maxOrNull()?.coerceAtLeast(1.0) ?: return emptyMap()
    return mapValues { (it.value / peak).coerceIn(0.0, 1.0) }
}

internal fun buildTaste(
    events: List<TrackInteraction>, savedMusic: List<Song>, savedArtists: List<String>,
    now: Long, zone: ZoneId = ZoneId.systemDefault()
): MeowsicTasteProfile {
    val saves = savedMusic.distinctBy { it.id }
    val saved = saves.mapTo(mutableSetOf()) { it.id }
    val scores = mutableMapOf<String, Double>()
    val context = mutableMapOf<String, Double>()
    val recent = mutableMapOf<String, Long>()
    val suppressed = mutableSetOf<String>()
    val cooled = mutableSetOf<String>()
    val bucket = timeBucket(now, zone)
    val lastReplay = mutableMapOf<String, Long>()
    val samples = mutableListOf<Song>()
    val sessions = mutableListOf<MutableSet<String>>()
    var previous = 0L
    var contextPlays = 0
    val ordered = events.sortedBy { it.timestampMs }
    val saveTimes = ordered.filter { it.save }.associate { it.songId to it.timestampMs }
    fun boost(artist: String, amount: Double) {
        if (artist.isNotBlank() && artist != "unknown artist") scores[artist] = scores.getOrDefault(artist, 0.0) + amount
    }
    // Room membership is authoritative even when a like was removed outside Home.
    for (song in saves) {
        val age = saveTimes[song.id]?.let { now - it }
        boost(artistKey(song.artist), if (age == null) 3.0 else 3.0 + 3.0 * decay(age))
    }
    savedArtists.distinct().forEach { boost(artistKey(it), 3.0) }
    for (event in ordered) {
        if (event.save) continue
        val artist = artistKey(event.artist)
        val age = (now - event.timestampMs).coerceAtLeast(0)
        val id = event.songId
        if (event.type == InteractionType.DISMISSED) {
            if (age < 2 * DAY) cooled.add(artist)
            continue
        }
        if (event.type == InteractionType.SKIPPED_EARLY) {
            if (id in saved && (saveTimes[id] ?: 0) >= event.timestampMs - 15_000) continue
            if (age < 7 * DAY) suppressed.add(id)
            if (age < 2 * DAY) {
                cooled.add(artist)
                boost(artist, event.type.weight * .25 * decay(age))
            }
            continue
        }
        if (!event.meaningful) {
            if (event.type == InteractionType.SHORT_UNKNOWN && age < 2 * DAY) boost(artist, -.5 * decay(age))
            continue
        }
        val last = recent.put(id, event.timestampMs)
        val replay = event.chosen && last != null && event.timestampMs - last in 1..DAY &&
            (lastReplay[id]?.let { event.timestampMs - it >= DAY } ?: true)
        if (replay) lastReplay[id] = event.timestampMs
        val weight = (event.type.weight + if (replay) 3.0 else 0.0) * decay(age)
        boost(artist, weight)
        if (event.bucket == bucket && artist.isNotBlank()) {
            contextPlays++
            context[artist] = context.getOrDefault(artist, 0.0) + weight
        }
        if (sessions.isEmpty() || event.timestampMs - previous > 30 * 60_000L) sessions.add(mutableSetOf())
        if (artist.isNotBlank()) sessions.last().add(artist)
        previous = event.timestampMs
        samples.add(Song(id, event.title, event.artist, event.thumbnailUrl))
    }
    val top = scores.entries.filter { it.value > 0 && it.key !in cooled }
        .sortedByDescending { it.value }.take(24).map { it.key }
    // Two separate sessions are needed before a shared queue can link artists.
    val groups = mutableListOf<MutableSet<String>>()
    for (artist in top) {
        val group = groups.firstOrNull { group ->
            group.any { other -> sessions.count { artist in it && other in it } >= 2 }
        }
        if (group != null) group.add(artist)
        else if (groups.size < 5) groups.add(mutableSetOf(artist))
    }
    val cold = samples.size < 5
    val pool = (if (cold) saves + samples.asReversed() else samples.asReversed() + saves)
        .filter { it.id !in suppressed && it.id.isNotBlank() && artistKey(it.artist) !in cooled }
    val seeds = groups.mapNotNull { group -> pool.firstOrNull { artistKey(it.artist) in group } }
    return MeowsicTasteProfile(scores.normalized(), if (contextPlays >= 3) context.normalized() else emptyMap(),
        recent, saved, suppressed, cooled, groups, seeds, cold, now)
}
