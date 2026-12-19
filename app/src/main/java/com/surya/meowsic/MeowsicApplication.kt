package com.surya.meowsic

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.size.Precision
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.data.stream.YouTubeStreamResolver
import com.surya.meowsic.data.update.MeowsicUpdateCheckWorker
import com.surya.meowsic.data.update.MeowsicUpdateNotifier
import okhttp3.OkHttpClient

class MeowsicApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        com.surya.meowsic.widget.MeowsicWidgetManager.refresh(this)
        MeowsicFeedQualityFilter.init(this)
        MeowsicRecommendationEngine.init(this)
        YouTubeStreamResolver.initialize()
        runCatching {
            MeowsicUpdateNotifier.ensureChannel(applicationContext)
            MeowsicUpdateCheckWorker.schedulePeriodicCheck(applicationContext)
        }
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    )
                    .build()
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("meowsic_image_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L) // 150 MB persistent disk image cache
                    .build()
            }
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .crossfade(140)
            .respectCacheHeaders(false)
            .build()
    }
}
