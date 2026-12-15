package com.surya.meowsic.data.cache

import android.content.Context
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedPage
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Layer 2 persistent disk snapshot cache for the Home feed.
 * Reads/writes strictly on [Dispatchers.IO] so Frame 1 renders cleanly without main-thread I/O.
 */
object MeowsicHomeDiskCache {

    private const val SNAPSHOT_FILE_NAME = "meowsic_home_snapshot.json"
    private const val LEGACY_FILE_NAME = "meowsic_home_feed_v2.json"
    private val ioMutex = Mutex()

    suspend fun loadSnapshot(context: Context): HomeFeedPage? = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runCatching {
                val appCtx = context.applicationContext
                val snapshotFile = File(appCtx.cacheDir, SNAPSHOT_FILE_NAME)
                val sourceFile = when {
                    snapshotFile.exists() -> snapshotFile
                    else -> File(appCtx.filesDir, LEGACY_FILE_NAME).takeIf { it.exists() }
                } ?: return@withContext null

                val root = JSONObject(sourceFile.readText())
                val heroArr = root.optJSONArray("heroTracks") ?: JSONArray()
                val heroTracks = buildList {
                    for (i in 0 until heroArr.length()) {
                        val obj = heroArr.optJSONObject(i) ?: continue
                        val track = deserializeItem(obj) as? HomeFeedItem.Track ?: continue
                        if (MeowsicFeedQualityFilter.isGenuineItem(track.id, track.title, track.subtitle)) {
                            add(track)
                        }
                    }
                }

                val secArr = root.optJSONArray("sections") ?: JSONArray()
                val sections = buildList {
                    for (i in 0 until secArr.length()) {
                        val sObj = secArr.optJSONObject(i) ?: continue
                        val title = sObj.optString("title")
                        if (!MeowsicFeedQualityFilter.isAllowedShelf(title)) continue
                        val itemsArr = sObj.optJSONArray("items") ?: continue
                        val items = buildList {
                            for (j in 0 until itemsArr.length()) {
                                val iObj = itemsArr.optJSONObject(j) ?: continue
                                val item = deserializeItem(iObj) ?: continue
                                val browseId = if (item is HomeFeedItem.Collection || item is HomeFeedItem.Artist) item.id else null
                                if (MeowsicFeedQualityFilter.isGenuineItem(item.id, item.title, item.subtitle, browseId)) {
                                    add(item)
                                }
                            }
                        }
                        if (items.isNotEmpty()) {
                            val layout = runCatching {
                                HomeShelfLayout.valueOf(sObj.optString("layout"))
                            }.getOrDefault(HomeShelfLayout.CAROUSEL_PLAYLIST)
                            add(
                                HomeFeedSection(
                                    key = sObj.optString("key"),
                                    title = title,
                                    strapline = sObj.optString("strapline", "").takeIf { it.isNotBlank() },
                                    headerThumbnailUrl = sObj.optString("headerThumbnailUrl", "").takeIf { it.isNotBlank() },
                                    browseMoreId = sObj.optString("browseMoreId", "").takeIf { it.isNotBlank() },
                                    layout = layout,
                                    items = items
                                )
                            )
                        }
                    }
                }
                if (sections.isEmpty()) null else HomeFeedPage(heroTracks = heroTracks, sections = sections)
            }.getOrNull()
        }
    }

    suspend fun saveSnapshot(context: Context, page: HomeFeedPage) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                runCatching {
                    val appCtx = context.applicationContext
                    val root = JSONObject().apply {
                        put("heroTracks", JSONArray().apply {
                            page.heroTracks.forEach { put(serializeItem(it)) }
                        })
                        put("sections", JSONArray().apply {
                            page.sections.forEach { section ->
                                put(JSONObject().apply {
                                    put("key", section.key)
                                    put("title", section.title)
                                    put("strapline", section.strapline ?: "")
                                    put("headerThumbnailUrl", section.headerThumbnailUrl ?: "")
                                    put("browseMoreId", section.browseMoreId ?: "")
                                    put("layout", section.layout.name)
                                    put("items", JSONArray().apply {
                                        section.items.forEach { put(serializeItem(it)) }
                                    })
                                })
                            }
                        })
                    }
                    val target = File(appCtx.cacheDir, SNAPSHOT_FILE_NAME)
                    val tmp = File(appCtx.cacheDir, "$SNAPSHOT_FILE_NAME.tmp")
                    tmp.writeText(root.toString())
                    if (!tmp.renameTo(target)) {
                        target.writeText(root.toString())
                        tmp.delete()
                    }
                }
            }
        }
    }

    private fun serializeItem(item: HomeFeedItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("title", item.title)
        put("subtitle", item.subtitle)
        put("thumbnailUrl", item.thumbnailUrl)
        when (item) {
            is HomeFeedItem.Track -> {
                put("type", "track")
                put("isExplicit", item.isExplicit)
                put("durationMs", item.durationMs)
                put("duration", item.duration)
            }
            is HomeFeedItem.Collection -> {
                put("type", "collection")
                put("isAlbum", item.isAlbum)
            }
            is HomeFeedItem.Artist -> {
                put("type", "artist")
            }
        }
    }

    private fun deserializeItem(obj: JSONObject): HomeFeedItem? {
        val id = obj.optString("id")
        val title = obj.optString("title")
        if (id.isBlank() || title.isBlank()) return null
        val subtitle = obj.optString("subtitle")
        val thumbnailUrl = obj.optString("thumbnailUrl")
        return when (obj.optString("type")) {
            "track" -> HomeFeedItem.Track(
                id = id,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                isExplicit = obj.optBoolean("isExplicit", false),
                durationMs = obj.optLong("durationMs", 0L),
                duration = obj.optString("duration", "")
            )
            "collection" -> HomeFeedItem.Collection(
                id = id,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                isAlbum = obj.optBoolean("isAlbum", false)
            )
            "artist" -> HomeFeedItem.Artist(
                id = id,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl
            )
            else -> null
        }
    }
}
