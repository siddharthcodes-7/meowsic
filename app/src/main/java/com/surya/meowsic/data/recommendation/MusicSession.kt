package com.surya.meowsic.data.recommendation

import com.surya.meowsic.domain.Song

internal enum class Transition { MANUAL, AUTOMATIC, ENDED, FAILED, STOPPED, CHECKPOINT, REPLAY, SEEK }

internal fun outcome(elapsed: Long, duration: Long, reason: Transition): InteractionType = when {
    duration > 0 && elapsed >= duration * .75 -> InteractionType.COMPLETED
    reason == Transition.ENDED && duration <= 0 && elapsed >= 30_000 -> InteractionType.COMPLETED
    elapsed >= 90_000 -> InteractionType.STRONG
    elapsed >= 30_000 -> InteractionType.PARTIAL
    reason == Transition.MANUAL && elapsed in 1L..<15_000L && duration <= 0 -> InteractionType.SHORT_UNKNOWN
    reason == Transition.MANUAL && elapsed in 1L..<15_000L && elapsed < duration * .20 -> InteractionType.SKIPPED_EARLY
    else -> InteractionType.PLAYED
}

// One clock for foreground and service-only playback. Player position never contributes time.
internal class MusicSession(private val record: (TrackInteraction) -> Unit) {
    private var song: Song? = null
    private var source: String? = null
    private var since: Long? = null
    private var elapsed = 0L
    private var duration = 0L
    private var started = 0L
    private var chosen = false
    private var failed = false
    private var requested: String? = null
    private var checkpoint: InteractionType? = null

    private var sought = false
    private var restarting = false
    private var nextPressed = false
    fun seek() { if (song != null) sought = true }
    fun transition(id: String?) {
        restarting = id != null && id == song?.id && requested == id && !failed
    }
    fun requested(id: String?) { requested = id; nextPressed = false }
    fun requestedNext() { requested = null; nextPressed = true }

    fun sample(
        next: Song?, playing: Boolean, durationMs: Long, sourceKey: String?,
        now: Long, wall: Long, ended: Boolean = false, error: Boolean = false, stop: Boolean = false
    ) {
        since?.let { elapsed += (now - it).coerceAtLeast(0) }
        since = null
        val same = song != null && next?.id == song?.id
        if (same && durationMs > 0) duration = durationMs
        if (error) {
            if (same) failed = true
            requested(null)
        }
        if (stop || ended || restarting || !same && (playing || next == null)) {
            finish(when {
                failed -> Transition.FAILED
                stop -> Transition.STOPPED
                restarting -> Transition.REPLAY
                sought -> Transition.SEEK
                ended -> Transition.ENDED
                next != null && (nextPressed || requested == next.id) -> Transition.MANUAL
                else -> Transition.AUTOMATIC
            })
            song = null
            restarting = false
            if (stop || ended || next == null) {
                requested(null)
                return
            }
        }
        if (playing && next != null && !error) {
            if (song == null) {
                song = next
                started = wall
                source = sourceKey
                chosen = requested == next.id && !nextPressed
                requested(null)
                elapsed = 0
                duration = durationMs
                checkpoint = null
                failed = false
                sought = false
            }
            since = now
        }
        if (elapsed > 0 && song != null) {
            val type = outcome(elapsed, duration, Transition.CHECKPOINT)
            if (type != InteractionType.PLAYED && type != checkpoint) {
                finish(Transition.CHECKPOINT)
                checkpoint = type
            }
        }
    }

    private fun finish(reason: Transition) {
        val item = song ?: return
        if (elapsed <= 0) return
        record(TrackInteraction(item.id, item.title, item.artist, item.thumbnailUrl,
            outcome(elapsed, duration, reason), (elapsed / 1000).toInt(), started,
            duration, source, chosen, reason.name, timeBucket(started)))
    }
}
