package com.surya.meowsic.data.cache

import android.content.Context
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class HomeSnapshot(
    val scope: String, val updated: Long, val raw: List<HomeFeedSection>, val ranked: List<HomeFeedSection>
) {
    fun fresh(now: Long) = now - updated in 0L until 30 * 60_000L
}

internal object MeowsicHomeDiskCache {
    private val ioMutex = Mutex()

    private fun snapshot(context: Context, scope: String) = File(context.cacheDir, "home-$scope.json")
    private fun sessions(context: Context, scope: String) = File(context.filesDir, "home-sessions-$scope.json")

    suspend fun loadSnapshot(context: Context, scope: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock { runCatching { decode(snapshot(context, scope).readText(), scope) }.getOrNull() }
    }

    suspend fun saveSnapshot(context: Context, data: HomeSnapshot) = withContext(Dispatchers.IO) {
        ioMutex.withLock { write(snapshot(context, data.scope), encode(data)) }
    }

    private fun write(target: File, text: String) {
        runCatching {
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(text)
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun readSessions(file: File) = runCatching {
        items(JSONArray(file.readText())).filterIsInstance<HomeFeedItem.Collection>()
    }.getOrDefault(emptyList())

    suspend fun loadSessions(context: Context, scope: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock { readSessions(sessions(context, scope)) }
    }

    suspend fun rememberSession(context: Context, scope: String, item: HomeFeedItem.Collection) =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val file = sessions(context, scope)
                val recent = (listOf(item) + readSessions(file)).distinctBy { it.source }.take(60)
                write(file, JSONArray(recent.map(::serializeItem)).toString())
                recent
            }
        }

    private fun sections(rows: List<HomeFeedSection>) = JSONArray(rows.map { row ->
        JSONObject().put("key", row.key).put("title", row.title).put("strap", row.strapline)
            .put("art", row.headerThumbnailUrl).put("seed", row.seed).put("layout", row.layout.name)
            .put("items", JSONArray(row.items.map(::serializeItem)))
    })

    internal fun encode(data: HomeSnapshot): String = JSONObject()
        .put("version", 3).put("scope", data.scope).put("updated", data.updated)
        .put("raw", sections(data.raw)).put("ranked", sections(data.ranked)).toString()

    internal fun decode(text: String, scope: String): HomeSnapshot? {
        val json = JSONObject(text)
        if (json.optInt("version") != 3 || json.optString("scope") != scope) return null
        fun rows(key: String): List<HomeFeedSection> {
            val array = json.getJSONArray(key)
            return (0 until array.length()).map { index ->
                val row = array.getJSONObject(index)
                HomeFeedSection(row.getString("key"), row.getString("title"),
                    row.optString("strap").ifBlank { null }, row.optString("art").ifBlank { null },
                    layout = HomeShelfLayout.valueOf(row.getString("layout")),
                    items = items(row.getJSONArray("items")), seed = row.optString("seed"))
            }
        }
        return HomeSnapshot(scope, json.getLong("updated"), rows("raw"), rows("ranked"))
    }

    private fun items(array: JSONArray): List<HomeFeedItem> =
        (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::deserializeItem) }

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
                put("artistId", item.artistId)
                put("albumId", item.albumId)
                put("albumName", item.albumName)
            }
            is HomeFeedItem.Collection -> {
                put("type", "collection")
                put("isAlbum", item.isAlbum)
                put("source", item.source)
                put("year", item.year)
                if (item.queue.isNotEmpty()) put("queue", JSONArray(item.queue.map(::serializeItem)))
                if (item.portraits.isNotEmpty()) put("portraits", JSONArray(item.portraits))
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
                duration = obj.optString("duration", ""),
                artistId = obj.optString("artistId"), albumId = obj.optString("albumId"),
                albumName = obj.optString("albumName")
            )
            "collection" -> HomeFeedItem.Collection(
                id = id,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                isAlbum = obj.optBoolean("isAlbum", false),
                year = obj.optInt("year").takeIf { it > 0 }, source = obj.optString("source"),
                queue = obj.optJSONArray("queue")?.let { items(it).filterIsInstance<HomeFeedItem.Track>() }.orEmpty(),
                portraits = obj.optJSONArray("portraits")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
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
