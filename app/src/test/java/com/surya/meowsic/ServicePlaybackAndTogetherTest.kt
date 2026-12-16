package com.surya.meowsic

import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.together.formatTogetherRoomCode
import com.surya.meowsic.service.ServiceQueueSnapshot
import com.surya.meowsic.service.resolveServiceStepIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServicePlaybackAndTogetherTest {

    private fun song(id: String) = Song(id = id, title = "Track $id", artist = "Artist", thumbnailUrl = "")

    @Test
    fun resolveServiceStepIndex_handlesRepeatModesShuffleAndBounds() {
        val queue = listOf(song("1"), song("2"), song("3"))

        assertNull(resolveServiceStepIndex(ServiceQueueSnapshot(emptyList(), -1), forward = true))
        assertEquals(1, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 0, "OFF"), forward = true))
        assertNull(resolveServiceStepIndex(ServiceQueueSnapshot(queue, 2, "OFF"), forward = true))
        assertEquals(0, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 2, "ALL"), forward = true))
        assertEquals(1, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 1, "ONE"), forward = true))
        assertEquals(0, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 1, "OFF"), forward = false))
        assertEquals(2, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 0, "ALL"), forward = false))
        assertEquals(0, resolveServiceStepIndex(ServiceQueueSnapshot(queue, 0, "OFF"), forward = false))
        assertEquals(
            2,
            resolveServiceStepIndex(
                ServiceQueueSnapshot(queue, 0, "OFF", isShuffle = true),
                forward = true,
                randomIndexProvider = { it.last() }
            )
        )
    }

    @Test
    fun formatTogetherRoomCode_groupsCodeInFoursWithDotSeparator() {
        assertEquals("W27B  ·  W1N4", formatTogetherRoomCode("W27BW1N4"))
    }
}
