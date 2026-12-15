package com.surya.meowsic.data.cache

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Mirrors TanStack Query's state model for native Kotlin / Jetpack Compose.
 */
data class QueryState<T>(
    val data: T? = null,
    val isLoading: Boolean = false,       // True only on initial fetch when data == null
    val isFetching: Boolean = false,      // True on both initial fetch and background SWR refresh
    val isStale: Boolean = false,
    val error: Throwable? = null,
    val dataUpdatedAt: Long = 0L
) {
    val isSuccess: Boolean get() = data != null && error == null
    val isError: Boolean get() = error != null && data == null
}

data class QueryOptions(
    /** Duration in ms before cached data is considered stale (triggers background SWR). */
    val staleTimeMs: Long = 5 * 60_000L,  // 5 minutes default
    /** Duration in ms before unused cache entries are garbage-collected. */
    val gcTimeMs: Long = 30 * 60_000L,    // 30 minutes default
    /** Automatic retries on transient network failure with exponential backoff. */
    val retryCount: Int = 2,
    val initialRetryDelayMs: Long = 600L
)

/**
 * Standardized hierarchical query keys (just like TanStack Query's queryKey arrays).
 */
object MeowsicQueryKeys {
    const val HOME_FEED = "home:feed"
    const val HOME_EXPLORE = "home:explore"
    fun searchResults(query: String) = "search:results:${query.trim().lowercase()}"
    fun searchSuggestions(query: String) = "search:suggest:${query.trim().lowercase()}"
    fun playlistDetail(playlistId: String) = "playlist:detail:$playlistId"
    fun lyrics(videoId: String) = "lyrics:$videoId"
    fun albumDetail(browseId: String) = "album:detail:$browseId"
    fun artistDetail(browseId: String) = "artist:detail:$browseId"
}

/**
 * Zero-dependency, thread-safe TanStack Query equivalent for Meowsic.
 * Features:
 * - Instant cache-first reads + Stale-While-Revalidate (SWR) background refresh
 * - In-flight request deduplication (concurrent callers share a single network call)
 * - Exponential backoff retry on transient errors
 * - Prefix & exact key invalidation (`invalidateQueries("home:")`)
 * - Optimistic cache updates (`setQueryData`) with snapshot/rollback support
 * - Automatic GC sweep of expired entries
 */
object MeowsicQueryClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class CacheEntry<T>(
        val key: String,
        @Volatile var options: QueryOptions,
        val stateFlow: MutableStateFlow<QueryState<T>> = MutableStateFlow(QueryState()),
        @Volatile var lastAccessedAt: Long = System.currentTimeMillis(),
        @Volatile var inFlight: Deferred<Result<T>>? = null
    )

    private val cache = ConcurrentHashMap<String, CacheEntry<*>>()

    @Suppress("UNCHECKED_CAST")
    private fun <T> getOrCreateEntry(key: String, options: QueryOptions): CacheEntry<T> {
        val entry = cache.computeIfAbsent(key) {
            CacheEntry<T>(key = key, options = options)
        } as CacheEntry<T>
        entry.options = options
        return entry
    }

    /**
     * Observe a query's live [StateFlow] and automatically fetch if missing or stale (SWR).
     */
    fun <T> observeQuery(
        key: String,
        options: QueryOptions = QueryOptions(),
        forceRefresh: Boolean = false,
        fetcher: suspend () -> T
    ): StateFlow<QueryState<T>> {
        sweepExpiredEntries()
        val entry = getOrCreateEntry<T>(key, options)
        entry.lastAccessedAt = System.currentTimeMillis()

        val current = entry.stateFlow.value
        val now = System.currentTimeMillis()
        val isStale = current.data == null || (now - current.dataUpdatedAt) >= options.staleTimeMs

        if (forceRefresh || isStale) {
            triggerFetch(entry, options, fetcher)
        }
        return entry.stateFlow.asStateFlow()
    }

    /**
     * Imperative suspend fetch that uses cache + in-flight deduplication.
     * Ideal for repositories (e.g., Lyrics, Playlist Details, Search).
     */
    suspend fun <T> fetchQuery(
        key: String,
        options: QueryOptions = QueryOptions(),
        forceRefresh: Boolean = false,
        fetcher: suspend () -> T
    ): Result<T> {
        sweepExpiredEntries()
        val entry = getOrCreateEntry<T>(key, options)
        entry.lastAccessedAt = System.currentTimeMillis()

        val current = entry.stateFlow.value
        val now = System.currentTimeMillis()
        val isFresh = current.data != null && (now - current.dataUpdatedAt) < options.staleTimeMs

        if (!forceRefresh && isFresh) {
            return Result.success(current.data!!)
        }
        return triggerFetch(entry, options, fetcher).await()
    }

    /**
     * Fire-and-forget prefetch (e.g., prefetch next track's lyrics or home sections).
     */
    fun <T> prefetchQuery(
        key: String,
        options: QueryOptions = QueryOptions(),
        fetcher: suspend () -> T
    ) {
        sweepExpiredEntries()
        val entry = getOrCreateEntry<T>(key, options)
        entry.lastAccessedAt = System.currentTimeMillis()
        val current = entry.stateFlow.value
        val isFresh = current.data != null &&
            (System.currentTimeMillis() - current.dataUpdatedAt) < options.staleTimeMs
        if (!isFresh) {
            triggerFetch(entry, options, fetcher)
        }
    }

    /**
     * Directly update cached data (for optimistic UI updates). Returns previous data for rollback.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> setQueryData(key: String, updater: (T?) -> T): T? {
        val entry = cache[key] as? CacheEntry<T> ?: return null
        val previous = entry.stateFlow.value.data
        val updated = updater(previous)
        entry.lastAccessedAt = System.currentTimeMillis()
        entry.stateFlow.value = entry.stateFlow.value.copy(
            data = updated,
            dataUpdatedAt = System.currentTimeMillis(),
            isStale = false,
            error = null
        )
        return previous
    }

    /**
     * Seeds cached data from disk without marking it fresh so SWR revalidates silently in background.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> seedIfEmpty(key: String, data: T, dataUpdatedAt: Long = 0L) {
        val entry = getOrCreateEntry<T>(key, QueryOptions())
        if (entry.stateFlow.value.data == null) {
            entry.lastAccessedAt = System.currentTimeMillis()
            entry.stateFlow.value = entry.stateFlow.value.copy(
                data = data,
                isLoading = false,
                isStale = true,
                error = null,
                dataUpdatedAt = dataUpdatedAt
            )
        }
    }

    /**
     * Mark matching queries as stale (e.g., `invalidateQueries("home:")` or `invalidateQueries("playlist:")`).
     * Next observer/fetch will immediately revalidate in the background while keeping cached data visible.
     */
    fun invalidateQueries(keyPrefix: String) {
        cache.forEach { (key, entry) ->
            if (key.startsWith(keyPrefix)) {
                markEntryStale(entry)
            }
        }
    }

    /**
     * Completely remove cached entries matching a prefix (e.g., on user logout / account switch).
     */
    fun removeQueries(keyPrefix: String) {
        cache.keys.filter { it.startsWith(keyPrefix) }.forEach { key ->
            cache.remove(key)?.inFlight?.cancel()
        }
    }

    fun clearAll() {
        cache.values.forEach { it.inFlight?.cancel() }
        cache.clear()
    }

    private fun <T> markEntryStale(entry: CacheEntry<T>) {
        entry.stateFlow.value = entry.stateFlow.value.copy(
            dataUpdatedAt = 0L,
            isStale = true
        )
    }

    private fun <T> triggerFetch(
        entry: CacheEntry<T>,
        options: QueryOptions,
        fetcher: suspend () -> T
    ): Deferred<Result<T>> {
        synchronized(entry) {
            val existing = entry.inFlight
            if (existing != null && existing.isActive) {
                return existing // Deduplicate identical concurrent requests
            }

            val hasCachedData = entry.stateFlow.value.data != null
            entry.stateFlow.value = entry.stateFlow.value.copy(
                isLoading = !hasCachedData,
                isFetching = true,
                error = if (hasCachedData) entry.stateFlow.value.error else null
            )

            val deferred = scope.async {
                var attempt = 0
                var lastError: Throwable? = null
                while (attempt <= options.retryCount) {
                    try {
                        val result = fetcher()
                        entry.stateFlow.value = QueryState(
                            data = result,
                            isLoading = false,
                            isFetching = false,
                            isStale = false,
                            error = null,
                            dataUpdatedAt = System.currentTimeMillis()
                        )
                        return@async Result.success(result)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        lastError = t
                        if (attempt < options.retryCount) {
                            delay(options.initialRetryDelayMs * (1L shl attempt))
                        }
                        attempt++
                    }
                }
                val finalErr = lastError ?: IllegalStateException("Unknown query error")
                entry.stateFlow.value = entry.stateFlow.value.copy(
                    isLoading = false,
                    isFetching = false,
                    error = finalErr
                )
                Result.failure(finalErr)
            }

            entry.inFlight = deferred
            scope.launch {
                try {
                    deferred.await()
                } finally {
                    synchronized(entry) {
                        if (entry.inFlight === deferred) entry.inFlight = null
                    }
                }
            }
            return deferred
        }
    }

    private fun sweepExpiredEntries() {
        val now = System.currentTimeMillis()
        cache.entries.removeIf { (_, entry) ->
            val inactive = entry.inFlight?.isActive != true
            val expired = (now - entry.lastAccessedAt) > entry.options.gcTimeMs
            inactive && expired
        }
    }
}
