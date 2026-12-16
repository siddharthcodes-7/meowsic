package com.surya.meowsic

import com.surya.meowsic.presentation.search.shouldAttemptPlaybackRetry
import com.surya.meowsic.presentation.search.shouldIgnorePlaybackEnded
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRaceGuardTest {

    @Test
    fun shouldIgnorePlaybackEnded_blocksLeftoverOrEmptyTransitions() {
        // Active track transition always ignores leftover STATE_ENDED
        assertTrue(shouldIgnorePlaybackEnded(isSwitchingTrack = true, durationMs = 200_000L, positionMs = 199_000L))
        // Empty/early jump (duration > 5s while position < 1.5s) ignores stale STATE_ENDED even after switch flag clears
        assertTrue(shouldIgnorePlaybackEnded(isSwitchingTrack = false, durationMs = 180_000L, positionMs = 0L))
        assertTrue(shouldIgnorePlaybackEnded(isSwitchingTrack = false, durationMs = 10_000L, positionMs = 1_499L))
        // Genuine end of playback (> 5s track finished near end, not switching) is allowed to advance
        assertFalse(shouldIgnorePlaybackEnded(isSwitchingTrack = false, durationMs = 180_000L, positionMs = 179_500L))
        // Short clip (< 5s) completing normally is not falsely blocked
        assertFalse(shouldIgnorePlaybackEnded(isSwitchingTrack = false, durationMs = 3_000L, positionMs = 1_000L))
    }

    @Test
    fun shouldAttemptPlaybackRetry_allowsExactlyOneSilentRetryPerTrackId() {
        assertTrue(shouldAttemptPlaybackRetry(trackId = "vid_a", retriedVideoId = null))
        assertTrue(shouldAttemptPlaybackRetry(trackId = "vid_b", retriedVideoId = "vid_a"))
        // Second error for same track ID must not retry again
        assertFalse(shouldAttemptPlaybackRetry(trackId = "vid_a", retriedVideoId = "vid_a"))
        assertFalse(shouldAttemptPlaybackRetry(trackId = "", retriedVideoId = null))
        assertFalse(shouldAttemptPlaybackRetry(trackId = null, retriedVideoId = null))
    }
}
