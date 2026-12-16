package com.surya.meowsic

import com.surya.meowsic.player.MeowsicStreamCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class StreamCacheTest {

    private val fakeNowMs = AtomicLong(1_000_000L)

    @Before
    fun setUp() {
        fakeNowMs.set(1_000_000L)
        MeowsicStreamCache.resetForTesting { fakeNowMs.get() }
    }

    @Test
    fun getOrResolve_cachesHitWithinTtlAndRefetchesAfter4hExpiry() = runBlocking {
        val calls = AtomicInteger(0)
        val resolver: suspend (String) -> String? = { id ->
            val n = calls.incrementAndGet()
            "https://example.com/$id?v=$n"
        }

        val first = MeowsicStreamCache.getOrResolve("vid1", resolver)
        val second = MeowsicStreamCache.getOrResolve("vid1", resolver)
        assertEquals("https://example.com/vid1?v=1", first)
        assertEquals(first, second)
        assertEquals(1, calls.get())

        // Advance past the 4-hour TTL
        fakeNowMs.addAndGet(4L * 60L * 60L * 1000L + 1L)
        assertNull(MeowsicStreamCache.getCachedUrl("vid1"))

        val refreshed = MeowsicStreamCache.getOrResolve("vid1", resolver)
        assertEquals("https://example.com/vid1?v=2", refreshed)
        assertEquals(2, calls.get())
    }

    @Test
    fun getOrResolve_deduplicatesConcurrentInFlightLookupsAndInvalidatesCleanly() = runBlocking {
        val calls = AtomicInteger(0)
        val gate = CompletableDeferred<Unit>()
        val resolver: suspend (String) -> String? = { id ->
            val n = calls.incrementAndGet()
            gate.await()
            "https://example.com/$id?v=$n"
        }

        val deferredA = async { MeowsicStreamCache.getOrResolve("vid2", resolver) }
        val deferredB = async { MeowsicStreamCache.getOrResolve("vid2", resolver) }
        delay(50)
        gate.complete(Unit)

        assertEquals("https://example.com/vid2?v=1", deferredA.await())
        assertEquals("https://example.com/vid2?v=1", deferredB.await())
        assertEquals(1, calls.get())

        MeowsicStreamCache.invalidate("vid2")
        assertNull(MeowsicStreamCache.getCachedUrl("vid2"))
    }

    @Test
    fun prefetchUpcoming_warmsAtMostTwoDistinctUncachedTracks() = runBlocking {
        MeowsicStreamCache.putCachedUrl("cached_id", "https://example.com/cached_id")
        val resolvedIds = CopyOnWriteArrayList<String>()

        MeowsicStreamCache.prefetchUpcoming(
            upcomingVideoIds = listOf("cached_id", "next1", "next1", "next2", "next3"),
            resolver = { id ->
                resolvedIds.add(id)
                "https://example.com/$id"
            }
        )

        val deadline = System.currentTimeMillis() + 2_000L
        while (resolvedIds.size < 2 && System.currentTimeMillis() < deadline) {
            delay(20)
        }

        assertEquals(2, resolvedIds.size)
        assertEquals(setOf("next1", "next2"), resolvedIds.toSet())
        assertEquals("https://example.com/next1", MeowsicStreamCache.getCachedUrl("next1"))
        assertEquals("https://example.com/next2", MeowsicStreamCache.getCachedUrl("next2"))
        assertNull(MeowsicStreamCache.getCachedUrl("next3"))
    }
}
