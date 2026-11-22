package com.surya.meowsic.data.search

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class BrowseCategory(
    val id: String,
    val title: String,
    val searchQuery: String,
    val startColorHex: Long,
    val endColorHex: Long,
    val thumbnailUrl: String = ""
)

object MeowsicBrowseCategories {

    private const val TAG = "MeowsicBrowseCategories"
    private const val SUGGESTIONS_URL =
        "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false"
    private const val SEARCH_URL =
        "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20260213.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val artworkSemaphore = Semaphore(4)
    private val inFlightIds = ConcurrentHashMap.newKeySet<String>()
    private val thumbnailCache = ConcurrentHashMap<String, String>()

    val curatedCategories: List<BrowseCategory> = listOf(
        BrowseCategory("chill_relax", "Chill & Relax", "chill relax lofi music", 0xFF00897B, 0xFF00695C),
        BrowseCategory("on_the_road", "On The Road", "road trip driving songs", 0xFF1D4ED8, 0xFF1E3A8A),
        BrowseCategory("pure_energy", "Pure Energy", "high energy upbeat music", 0xFFE68A00, 0xFFB45309),
        BrowseCategory("feel_good", "Feel Good", "feel good happy hits", 0xFFF59E0B, 0xFFD97706),
        BrowseCategory("focus_study", "Focus & Study", "focus study instrumental lofi", 0xFF15803D, 0xFF166534),
        BrowseCategory("gaming_beats", "Gaming Beats", "gaming beats electronic phonk", 0xFF059669, 0xFF047857),
        BrowseCategory("party_dance", "Party & Dance", "party dance club hits", 0xFF9333EA, 0xFF6B21A8),
        BrowseCategory("love_romance", "Love & Romance", "romantic love songs", 0xFFE11D48, 0xFF9F1239),
        BrowseCategory("sad_melancholy", "Sad & Melancholy", "sad emotional heartbreak songs", 0xFF475569, 0xFF334155),
        BrowseCategory("night_sleep", "Night & Sleep", "late night sleep ambient songs", 0xFF312E81, 0xFF1E1B4B),
        BrowseCategory("workout_gym", "Workout & Gym", "workout gym motivation songs", 0xFFEA580C, 0xFF9A3412),
        BrowseCategory("bollywood_desi", "Bollywood & Desi", "bollywood top hits hindi", 0xFFDC2626, 0xFF991B1B),
        BrowseCategory("tamil", "Tamil", "tamil hits songs", 0xFFB91C1C, 0xFF7F1D1D),
        BrowseCategory("malayalam", "Malayalam", "malayalam hits songs", 0xFF15803D, 0xFF14532D),
        BrowseCategory("telugu", "Telugu", "telugu hits songs", 0xFFC026D3, 0xFF86198F),
        BrowseCategory("punjabi_hits", "Punjabi Hits", "punjabi hits songs", 0xFFEA580C, 0xFFC2410C),
        BrowseCategory("hip_hop_rap", "Hip-Hop & Rap", "hip hop rap hits", 0xFFD97706, 0xFF92400E),
        BrowseCategory("indie_alt", "Indie & Alt", "indie alternative songs", 0xFF4D7C0F, 0xFF365314),
        BrowseCategory("pop_hits", "Pop Hits", "pop top hits", 0xFFDB2777, 0xFF9D174D),
        BrowseCategory("k_pop", "K-Pop", "kpop hits", 0xFFBE185D, 0xFF831843),
        BrowseCategory("rock_classics", "Rock Classics", "classic rock anthems", 0xFF991B1B, 0xFF450A0A),
        BrowseCategory("classical", "Classical", "classical instrumental music", 0xFF1D4ED8, 0xFF1E40AF),
        BrowseCategory("ghazal_sufi", "Ghazal / Sufi", "sufi ghazal songs", 0xFF0891B2, 0xFF155E75),
        BrowseCategory("rnb_soul", "R&B & Soul", "rnb soul hits", 0xFF7E22CE, 0xFF581C87),
        BrowseCategory("smooth_jazz", "Smooth Jazz", "smooth jazz instrumental", 0xFF92400E, 0xFF451A03),
        BrowseCategory("spiritual_divine", "Spiritual & Divine", "devotional spiritual music", 0xFFEA580C, 0xFFC2410C)
    )

    private val _categories = MutableStateFlow(curatedCategories)
    val categories: StateFlow<List<BrowseCategory>> = _categories.asStateFlow()

    /**
     * Fetches up to 4 music autocomplete text suggestions via InnerTube WEB_REMIX.
     * Falls back cleanly to NewPipe suggestion extractor if needed.
     */
    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val innerTubeSuggestions = runCatching {
            val payload = JSONObject().apply {
                put("context", buildContextJson())
                put("input", trimmed)
            }.toString()

            val request = Request.Builder()
                .url(SUGGESTIONS_URL)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) return@use emptyList()
                parseInnerTubeSuggestions(JSONObject(rawBody))
            }
        }.getOrDefault(emptyList())

        val results = if (innerTubeSuggestions.isNotEmpty()) {
            innerTubeSuggestions
        } else {
            runCatching {
                ServiceList.YouTube.suggestionExtractor
                    .suggestionList(trimmed)
                    .orEmpty()
            }.getOrDefault(emptyList())
        }

        val blocked = listOf("breaking news", "live news", "news today")
        results
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            .filter { s -> blocked.none { kw -> s.contains(kw, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
            .take(4)
            .toList()
    }

    /**
     * Lazily resolves and caches a real music thumbnail URL for a single browse category.
     */
    suspend fun ensureCategoryArtwork(category: BrowseCategory) {
        if (category.thumbnailUrl.isNotBlank()) return
        val cached = thumbnailCache[category.id]
        if (!cached.isNullOrBlank()) {
            applyCategoryArtwork(category.id, cached)
            return
        }
        if (!inFlightIds.add(category.id)) return

        try {
            val resolvedUrl = withContext(Dispatchers.IO) {
                artworkSemaphore.withPermit {
                    fetchFirstThumbnailForQuery(category.searchQuery)
                }
            }
            if (!resolvedUrl.isNullOrBlank()) {
                thumbnailCache[category.id] = resolvedUrl
                applyCategoryArtwork(category.id, resolvedUrl)
            }
        } finally {
            inFlightIds.remove(category.id)
        }
    }

    private fun applyCategoryArtwork(categoryId: String, thumbUrl: String) {
        _categories.update { list ->
            list.map { item ->
                if (item.id == categoryId && item.thumbnailUrl != thumbUrl) {
                    item.copy(thumbnailUrl = thumbUrl)
                } else {
                    item
                }
            }
        }
    }

    private fun fetchFirstThumbnailForQuery(query: String): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", buildContextJson())
                put("query", query)
                put("params", "EgWKAQIIAWoKEAMQBBAJEAoQBQ==")
            }.toString()

            val request = Request.Builder()
                .url(SEARCH_URL)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) return@use null
                extractFirstThumbnailUrl(JSONObject(rawBody))
            }
        }.onFailure { err ->
            Log.d(TAG, "Category artwork lookup skipped for '$query': ${err.message}")
        }.getOrNull()
    }

    private fun buildContextJson(): JSONObject {
        return JSONObject().apply {
            put(
                "client",
                JSONObject().apply {
                    put("clientName", CLIENT_NAME)
                    put("clientVersion", CLIENT_VERSION)
                    put("gl", "IN")
                    put("hl", "en")
                }
            )
        }
    }

    private fun parseInnerTubeSuggestions(root: JSONObject): List<String> {
        val suggestions = mutableListOf<String>()
        val contents = root.optJSONArray("contents") ?: return emptyList()
        for (i in 0 until contents.length()) {
            val section = contents.optJSONObject(i)
                ?.optJSONObject("searchSuggestionsSectionRenderer") ?: continue
            val sectionContents = section.optJSONArray("contents") ?: continue
            for (j in 0 until sectionContents.length()) {
                val itemObj = sectionContents.optJSONObject(j) ?: continue
                val renderer = itemObj.optJSONObject("searchSuggestionRenderer") ?: continue
                val navQuery = renderer.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("searchEndpoint")
                    ?.optString("query")
                    ?.trim()
                    .orEmpty()
                val text = if (navQuery.isNotBlank()) {
                    navQuery
                } else {
                    val runs = renderer.optJSONObject("suggestion")?.optJSONArray("runs")
                    buildString {
                        if (runs != null) {
                            for (k in 0 until runs.length()) {
                                append(runs.optJSONObject(k)?.optString("text").orEmpty())
                            }
                        }
                    }.trim()
                }
                if (text.isNotBlank()) {
                    suggestions.add(text)
                }
            }
        }
        return suggestions
    }

    private fun extractFirstThumbnailUrl(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer") || node.has("musicTwoRowItemRenderer")) {
                    val renderer = node.optJSONObject("musicResponsiveListItemRenderer")
                        ?: node.optJSONObject("musicTwoRowItemRenderer")
                    val thumbs = renderer?.optJSONObject("thumbnail")
                        ?.optJSONObject("musicThumbnailRenderer")
                        ?.optJSONObject("thumbnail")
                        ?.optJSONArray("thumbnails")
                    val url = pickBestThumbUrl(thumbs)
                    if (!url.isNullOrBlank()) return url
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val found = extractFirstThumbnailUrl(node.opt(key))
                    if (!found.isNullOrBlank()) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = extractFirstThumbnailUrl(node.opt(i))
                    if (!found.isNullOrBlank()) return found
                }
            }
        }
        return null
    }

    private fun pickBestThumbUrl(thumbs: JSONArray?): String? {
        if (thumbs == null || thumbs.length() == 0) return null
        val raw = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty().trim()
        if (raw.isBlank()) return null
        return if (raw.contains("googleusercontent.com") || raw.contains("ggpht.com")) {
            "${raw.substringBefore("=")}=w300-h300-l90-rj"
        } else {
            raw
        }
    }
}
