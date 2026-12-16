package com.surya.meowsic.player

import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory audio stream URL cache (4-hour TTL under YouTube's ~6h URL expiry) with
 * single-flight deduplication and background pre-resolution for upcoming queue tracks.
 */
object MeowsicStreamCache {

    private const val TTL_MS = 4L * 60L * 60L * 1000L // 4 hours
    private const val MAX_ENTRIES = 120
    private const val PREFETCH_LOOKAHEAD = 2

    private data class CachedStream(
        val url: String,
        val cachedAtMs: Long
    ) {
        fun isFresh(nowMs: Long): Boolean = (nowMs - cachedAtMs) < TTL_MS
    }

    @Volatile
    private var clockMs: () -> Long = { System.currentTimeMillis() }

    private val cacheLock = Any()
    private val urlCache = object : LinkedHashMap<String, CachedStream>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedStream>?): Boolean {
            return size > MAX_ENTRIES
        }
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun getCachedUrl(videoId: String): String? {
        if (videoId.isBlank()) return null
        val now = clockMs()
        synchronized(cacheLock) {
            val entry = urlCache[videoId] ?: return null
            return if (entry.isFresh(now)) {
                entry.url
            } else {
                urlCache.remove(videoId)
                null
            }
        }
    }

    fun putCachedUrl(videoId: String, url: String) {
        if (videoId.isNotBlank() && url.startsWith("http", ignoreCase = true)) {
            val now = clockMs()
            synchronized(cacheLock) {
                urlCache[videoId] = CachedStream(url = url, cachedAtMs = now)
            }
        }
    }

    fun invalidate(videoId: String) {
        if (videoId.isBlank()) return
        synchronized(cacheLock) {
            urlCache.remove(videoId)
        }
        inFlight.remove(videoId)
    }

    /**
     * Resolves [videoId] using [resolver], returning immediately from cache if fresh
     * or joining an already-running request for the same ID.
     */
    suspend fun getOrResolve(
        videoId: String,
        resolver: suspend (String) -> String?
    ): String? {
        if (videoId.isBlank()) return null
        getCachedUrl(videoId)?.let { return it }

        inFlight[videoId]?.let { existing ->
            return existing.await()
        }

        val deferred = CompletableDeferred<String?>()
        val raced = inFlight.putIfAbsent(videoId, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val resolved = resolver(videoId)
            if (!resolved.isNullOrBlank()) {
                putCachedUrl(videoId, resolved)
            }
            deferred.complete(resolved)
            resolved
        } catch (ce: CancellationException) {
            deferred.complete(null)
            throw ce
        } catch (_: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(videoId, deferred)
        }
    }

    /**
     * Silently pre-resolves up to the next 2 uncached upcoming tracks in the queue on Dispatchers.IO
     * so skipping or jumping to upcoming songs starts without stream extraction delay.
     */
    fun prefetchUpcoming(
        upcomingVideoIds: List<String>,
        resolver: suspend (String) -> String?
    ) {
        upcomingVideoIds
            .asSequence()
            .map { it.trim() }
            .distinct()
            .filter { it.isNotBlank() && getCachedUrl(it) == null && !inFlight.containsKey(it) }
            .take(PREFETCH_LOOKAHEAD)
            .forEach { videoId ->
                prefetchScope.launch {
                    runCatching { getOrResolve(videoId, resolver) }
                }
            }
    }

    @VisibleForTesting
    internal fun resetForTesting(clock: () -> Long = { System.currentTimeMillis() }) {
        clockMs = clock
        synchronized(cacheLock) {
            urlCache.clear()
        }
        inFlight.clear()
    }
}
