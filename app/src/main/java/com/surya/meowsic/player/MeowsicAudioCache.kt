package com.surya.meowsic.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Shared 256 MB Media3 LRU disk audio cache so replays and recent skips load offline chunks instantly.
 */
@OptIn(UnstableApi::class)
object MeowsicAudioCache {

    private const val CACHE_DIR_NAME = "meowsic_audio_cache"
    private const val MAX_CACHE_BYTES = 256L * 1024L * 1024L // 256 MB LRU chunk cache
    private const val DEFAULT_CONNECT_TIMEOUT_MS = 6_000
    private const val DEFAULT_READ_TIMEOUT_MS = 6_000
    private const val CACHE_FRAGMENT_SIZE_BYTES = 2L * 1024L * 1024L

    @Volatile
    private var simpleCache: SimpleCache? = null

    fun getInstance(context: Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: SimpleCache(
                File(context.applicationContext.cacheDir, CACHE_DIR_NAME),
                LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                StandaloneDatabaseProvider(context.applicationContext)
            ).also { simpleCache = it }
        }
    }

    fun getCache(context: Context): SimpleCache = getInstance(context)

    fun get(context: Context): SimpleCache = getInstance(context)

    fun removeResource(context: Context, key: String?) {
        if (key.isNullOrBlank()) return
        runCatching {
            getInstance(context).removeResource(key)
        }
    }

    fun buildCacheDataSourceFactory(
        context: Context,
        upstreamFactory: DataSource.Factory? = null,
        cacheKeyFactory: CacheKeyFactory? = null
    ): CacheDataSource.Factory {
        val cache = getCache(context)
        val effectiveUpstream = upstreamFactory ?: DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(DEFAULT_CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(DEFAULT_READ_TIMEOUT_MS)

        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(effectiveUpstream)
            .apply {
                if (cacheKeyFactory != null) {
                    setCacheKeyFactory(cacheKeyFactory)
                }
            }
            .setCacheWriteDataSinkFactory(
                CacheDataSink.Factory()
                    .setCache(cache)
                    .setFragmentSize(CACHE_FRAGMENT_SIZE_BYTES)
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}
