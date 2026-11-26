package com.surya.meowsic.data.search

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class BrowseCategory(
    val id: String,
    val title: String,
    val searchQuery: String,
    val startColorHex: Long,
    val endColorHex: Long,
    val thumbnailUrl: String = "",
    val params: String = ""
)

object MeowsicBrowseCategories {

    private const val TAG = "MeowsicBrowseCategories"
    private const val SUGGESTIONS_URL =
        "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false"
    private const val BROWSE_URL =
        "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20250101.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    private const val BROWSE_MOODS_AND_GENRES = "FEmusic_moods_and_genres"
    private const val BROWSE_CATEGORY = "FEmusic_moods_and_genres_category"

    private const val PREFS_NAME = "meowsic_browse_categories_cache"
    private const val KEY_CATEGORIES_JSON = "categories_json"
    private const val KEY_CACHE_TIMESTAMP = "cache_timestamp_ms"
    private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

    private data class CategoryStyleSpec(
        val id: String,
        val displayTitle: String,
        val searchQuery: String,
        val startColorHex: Long,
        val endColorHex: Long,
        val priority: Int
    )

    private val fallbackGradientPalette: List<Pair<Long, Long>> = listOf(
        0xFF0F766E to 0xFF134E4A,
        0xFF2563EB to 0xFF1E3A8A,
        0xFFD97706 to 0xFF92400E,
        0xFF7C3AED to 0xFF4C1D95,
        0xFFE11D48 to 0xFF881337,
        0xFF059669 to 0xFF064E3B,
        0xFF0891B2 to 0xFF164E63,
        0xFFC026D3 to 0xFF701A75,
        0xFFEA580C to 0xFF9A3412,
        0xFF4F46E5 to 0xFF312E81,
        0xFF65A30D to 0xFF365314,
        0xFFBE185D to 0xFF831843
    )

    // Official title mappings preserving exact curated labels, gradients, and grid priority
    private val knownCategorySpecs: Map<String, CategoryStyleSpec> = mapOf(
        // Moods & Moments
        "chill" to CategoryStyleSpec("chill_relax", "Chill & Relax", "chill relax lofi music", 0xFF00897B, 0xFF00695C, 0),
        "commute" to CategoryStyleSpec("on_the_road", "On The Road", "road trip driving songs", 0xFF1D4ED8, 0xFF1E3A8A, 1),
        "energize" to CategoryStyleSpec("pure_energy", "Pure Energy", "high energy upbeat music", 0xFFE68A00, 0xFFB45309, 2),
        "feelgood" to CategoryStyleSpec("feel_good", "Feel Good", "feel good happy hits", 0xFFF59E0B, 0xFFD97706, 3),
        "focus" to CategoryStyleSpec("focus_study", "Focus & Study", "focus study instrumental lofi", 0xFF15803D, 0xFF166534, 4),
        "gaming" to CategoryStyleSpec("gaming_beats", "Gaming Beats", "gaming beats electronic phonk", 0xFF059669, 0xFF047857, 5),
        "party" to CategoryStyleSpec("party_dance", "Party & Dance", "party dance club hits", 0xFF9333EA, 0xFF6B21A8, 6),
        "romance" to CategoryStyleSpec("love_romance", "Love & Romance", "romantic love songs", 0xFFE11D48, 0xFF9F1239, 7),
        "sad" to CategoryStyleSpec("sad_melancholy", "Sad & Melancholy", "sad emotional heartbreak songs", 0xFF475569, 0xFF334155, 8),
        "sleep" to CategoryStyleSpec("night_sleep", "Night & Sleep", "late night sleep ambient songs", 0xFF312E81, 0xFF1E1B4B, 9),
        "workout" to CategoryStyleSpec("workout_gym", "Workout & Gym", "workout gym motivation songs", 0xFFEA580C, 0xFF9A3412, 10),
        // Core Curated Genres
        "bollywood" to CategoryStyleSpec("bollywood_desi", "Bollywood & Desi", "bollywood top hits hindi", 0xFFDC2626, 0xFF991B1B, 20),
        "hindi" to CategoryStyleSpec("bollywood_desi", "Bollywood & Desi", "bollywood top hits hindi", 0xFFDC2626, 0xFF991B1B, 20),
        "tamil" to CategoryStyleSpec("tamil", "Tamil", "tamil hits songs", 0xFFB91C1C, 0xFF7F1D1D, 21),
        "malayalam" to CategoryStyleSpec("malayalam", "Malayalam", "malayalam hits songs", 0xFF15803D, 0xFF14532D, 22),
        "telugu" to CategoryStyleSpec("telugu", "Telugu", "telugu hits songs", 0xFFC026D3, 0xFF86198F, 23),
        "punjabi" to CategoryStyleSpec("punjabi", "Punjabi", "punjabi hits songs", 0xFFEA580C, 0xFFC2410C, 24),
        "indianpop" to CategoryStyleSpec("indian_pop", "Indian Pop", "indian pop hits", 0xFFE11D48, 0xFF881337, 25),
        "desihiphop" to CategoryStyleSpec("desi_hip_hop", "Desi Hip-Hop", "desi hip hop rap", 0xFFB45309, 0xFF78350F, 26),
        "hiphop" to CategoryStyleSpec("hip_hop", "Hip-Hop", "hip hop rap hits", 0xFFD97706, 0xFF92400E, 27),
        "pop" to CategoryStyleSpec("pop", "Pop", "pop top hits", 0xFFDB2777, 0xFF9D174D, 28),
        "kpop" to CategoryStyleSpec("k_pop", "K-Pop", "kpop hits", 0xFFBE185D, 0xFF831843, 29),
        "indiealternative" to CategoryStyleSpec("indie_alt", "Indie", "indie alternative songs", 0xFF4D7C0F, 0xFF365314, 30),
        "indie" to CategoryStyleSpec("indie_alt", "Indie", "indie alternative songs", 0xFF4D7C0F, 0xFF365314, 30),
        "rock" to CategoryStyleSpec("rock", "Rock", "classic rock anthems", 0xFF991B1B, 0xFF450A0A, 31),
        "classical" to CategoryStyleSpec("classical", "Classical", "classical instrumental music", 0xFF1D4ED8, 0xFF1E40AF, 32),
        "ghazalsufi" to CategoryStyleSpec("ghazal_sufi", "Ghazal / Sufi", "sufi ghazal songs", 0xFF0891B2, 0xFF155E75, 33),
        "rnbsoul" to CategoryStyleSpec("rnb_soul", "R&B & Soul", "rnb soul hits", 0xFF7E22CE, 0xFF581C87, 34),
        "jazz" to CategoryStyleSpec("jazz", "Jazz", "smooth jazz instrumental", 0xFF92400E, 0xFF451A03, 35),
        "danceelectronic" to CategoryStyleSpec("dance_electronic", "Dance & Electronic", "dance electronic edm hits", 0xFF7C3AED, 0xFF4C1D95, 36),
        "devotional" to CategoryStyleSpec("spiritual_divine", "Spiritual & Divine", "devotional spiritual music", 0xFFEA580C, 0xFFC2410C, 37),
        "indianindie" to CategoryStyleSpec("indian_indie", "Indian Indie", "indian indie music", 0xFF0D9488, 0xFF115E59, 38),
        "folkacoustic" to CategoryStyleSpec("folk_acoustic", "Folk & Acoustic", "folk acoustic songs", 0xFF65A30D, 0xFF3F6212, 39)
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val artworkSemaphore = Semaphore(4)
    private val syncMutex = Mutex()
    private val inFlightIds = ConcurrentHashMap.newKeySet<String>()
    private val thumbnailCache = ConcurrentHashMap<String, String>()
    private val usedCoverKeys = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var directorySyncDeferred: CompletableDeferred<Unit>? = null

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
        BrowseCategory("punjabi", "Punjabi", "punjabi hits songs", 0xFFEA580C, 0xFFC2410C),
        BrowseCategory("hip_hop", "Hip-Hop", "hip hop rap hits", 0xFFD97706, 0xFF92400E),
        BrowseCategory("indie_alt", "Indie", "indie alternative songs", 0xFF4D7C0F, 0xFF365314),
        BrowseCategory("pop", "Pop", "pop top hits", 0xFFDB2777, 0xFF9D174D),
        BrowseCategory("k_pop", "K-Pop", "kpop hits", 0xFFBE185D, 0xFF831843),
        BrowseCategory("rock", "Rock", "classic rock anthems", 0xFF991B1B, 0xFF450A0A),
        BrowseCategory("classical", "Classical", "classical instrumental music", 0xFF1D4ED8, 0xFF1E40AF),
        BrowseCategory("ghazal_sufi", "Ghazal / Sufi", "sufi ghazal songs", 0xFF0891B2, 0xFF155E75),
        BrowseCategory("rnb_soul", "R&B & Soul", "rnb soul hits", 0xFF7E22CE, 0xFF581C87),
        BrowseCategory("jazz", "Jazz", "smooth jazz instrumental", 0xFF92400E, 0xFF451A03),
        BrowseCategory("spiritual_divine", "Spiritual & Divine", "devotional spiritual music", 0xFFEA580C, 0xFFC2410C)
    )

    private val _categories = MutableStateFlow(curatedCategories)
    val categories: StateFlow<List<BrowseCategory>> = _categories.asStateFlow()

    /**
     * Synchronously hydrates Browse Categories from the 24-hour disk cache so
     * Search opens with instant cached square playlist covers on zero latency.
     */
    fun initializeFromCache(context: Context) {
        val app = context.applicationContext
        appContext = app

        val cached = loadCacheSnapshot(app) ?: return
        if (cached.categories.isNotEmpty()) {
            usedCoverKeys.clear()
            thumbnailCache.clear()

            val dedupedList = cached.categories.map { category ->
                val cleanUrl = sanitizeCachedCoverUrl(category.thumbnailUrl)
                val key = coverDedupKey(cleanUrl)
                if (cleanUrl.isNotBlank() && usedCoverKeys.add(key)) {
                    thumbnailCache[category.id] = cleanUrl
                    category.copy(thumbnailUrl = cleanUrl)
                } else {
                    category.copy(thumbnailUrl = "")
                }
            }
            _categories.value = dedupedList
        }
    }

    /**
     * Loads the live FEmusic_moods_and_genres directory and resolves official square
     * YouTube Music playlist covers in parallel when the 24-hour cache is missing or stale.
     */
    suspend fun loadCategoriesIfNeeded(context: Context) {
        val app = context.applicationContext
        appContext = app

        syncMutex.withLock {
            val cached = loadCacheSnapshot(app)
            val now = System.currentTimeMillis()
            val isCacheFresh = cached != null &&
                cached.categories.isNotEmpty() &&
                (now - cached.timestampMs) in 0 until CACHE_TTL_MS

            if (isCacheFresh) {
                val missingArtwork = _categories.value.filter {
                    it.params.isNotBlank() && it.thumbnailUrl.isBlank()
                }
                if (missingArtwork.isEmpty()) return@withLock

                resolveCategoriesArtwork(missingArtwork)
                saveCategoriesToPrefs(app, _categories.value, preserveTimestampMs = cached.timestampMs)
                return@withLock
            }

            val syncSignal = CompletableDeferred<Unit>()
            directorySyncDeferred = syncSignal
            try {
                val liveDirectory = withContext(Dispatchers.IO) {
                    fetchMoodsAndGenresDirectory()
                }

                if (liveDirectory.isNotEmpty()) {
                    usedCoverKeys.clear()
                    thumbnailCache.clear()
                    _categories.value = liveDirectory
                    syncSignal.complete(Unit)

                    resolveCategoriesArtwork(liveDirectory)

                    val resolvedList = _categories.value
                    if (resolvedList.any { it.thumbnailUrl.isNotBlank() }) {
                        saveCategoriesToPrefs(app, resolvedList, preserveTimestampMs = null)
                    }
                } else {
                    syncSignal.complete(Unit)
                }
            } catch (t: Throwable) {
                if (!syncSignal.isCompleted) syncSignal.complete(Unit)
                Log.w(TAG, "Browse categories sync failed: ${t.message}")
            } finally {
                if (!syncSignal.isCompleted) syncSignal.complete(Unit)
            }
        }
    }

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
     * Resolves an official YouTube Music 1:1 square playlist cover for a single category
     * via FEmusic_moods_and_genres_category with global deduplication across all cards.
     */
    suspend fun ensureCategoryArtwork(category: BrowseCategory) {
        if (category.thumbnailUrl.isNotBlank()) {
            usedCoverKeys.add(coverDedupKey(category.thumbnailUrl))
            return
        }

        val cached = thumbnailCache[category.id]
        if (!cached.isNullOrBlank()) {
            applyCategoryArtwork(category.id, cached)
            return
        }

        // Wait briefly if live FEmusic_moods_and_genres directory sync is in progress
        directorySyncDeferred?.let { deferred ->
            if (!deferred.isCompleted) {
                runCatching { deferred.await() }
            }
        }

        val latest = _categories.value.firstOrNull { it.id == category.id } ?: category
        if (latest.thumbnailUrl.isNotBlank()) return

        if (latest.params.isBlank()) {
            val ctx = appContext
            if (ctx != null && !syncMutex.isLocked) {
                loadCategoriesIfNeeded(ctx)
            }
            return
        }

        val resolved = resolveSingleCategoryArtwork(latest)
        if (resolved && !syncMutex.isLocked) {
            appContext?.let { ctx ->
                val list = _categories.value
                if (list.any { it.thumbnailUrl.isNotBlank() }) {
                    val existingTs = loadCacheSnapshot(ctx)?.timestampMs
                    saveCategoriesToPrefs(ctx, list, preserveTimestampMs = existingTs)
                }
            }
        }
    }

    private suspend fun resolveCategoriesArtwork(targets: List<BrowseCategory>) {
        if (targets.isEmpty()) return
        coroutineScope {
            targets.map { category ->
                async(Dispatchers.IO) {
                    resolveSingleCategoryArtwork(category)
                }
            }.awaitAll()
        }
    }

    private suspend fun resolveSingleCategoryArtwork(category: BrowseCategory): Boolean {
        if (category.params.isBlank()) return false
        if (!inFlightIds.add(category.id)) return false

        try {
            val candidates = withContext(Dispatchers.IO) {
                artworkSemaphore.withPermit {
                    fetchCategoryPlaylistCoverCandidates(category.params)
                }
            }
            if (candidates.isEmpty()) return false

            // Claim the first official 1:1 cover not yet used by any other category card
            val uniqueCover = candidates.firstOrNull { url ->
                usedCoverKeys.add(coverDedupKey(url))
            }
            if (!uniqueCover.isNullOrBlank()) {
                thumbnailCache[category.id] = uniqueCover
                applyCategoryArtwork(category.id, uniqueCover)
                return true
            }
            return false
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

    private fun fetchMoodsAndGenresDirectory(): List<BrowseCategory> {
        return runCatching {
            val payload = JSONObject().apply {
                put("browseId", BROWSE_MOODS_AND_GENRES)
                put("context", buildContextJson())
            }.toString()

            postBrowseRequest(payload)?.let { root ->
                parseMoodsAndGenresDirectory(root)
            }.orEmpty()
        }.onFailure { err ->
            Log.d(TAG, "Failed fetching moods and genres directory: ${err.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseMoodsAndGenresDirectory(root: JSONObject): List<BrowseCategory> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?: return emptyList()

        val parsed = mutableListOf<Pair<Int, BrowseCategory>>()
        val seenNormalizedTitles = HashSet<String>()
        val seenIds = HashSet<String>()
        var dynamicFallbackIndex = 0

        for (i in 0 until sections.length()) {
            val items = sections.optJSONObject(i)
                ?.optJSONObject("gridRenderer")
                ?.optJSONArray("items")
                ?: continue

            for (j in 0 until items.length()) {
                val renderer = items.optJSONObject(j)
                    ?.optJSONObject("musicNavigationButtonRenderer")
                    ?: continue

                val rawTitle = extractButtonTitle(renderer)
                if (rawTitle.isBlank()) continue

                val browseEndpoint = renderer.optJSONObject("clickCommand")
                    ?.optJSONObject("browseEndpoint")
                    ?: continue
                val endpointBrowseId = browseEndpoint.optString("browseId").trim()
                val params = browseEndpoint.optString("params").trim()
                if (params.isBlank()) continue
                if (endpointBrowseId.isNotBlank() && endpointBrowseId != BROWSE_CATEGORY) continue

                val normalizedKey = normalizeTitleKey(rawTitle)
                val spec = knownCategorySpecs[normalizedKey]

                val displayTitle: String
                val id: String
                val searchQuery: String
                val startColor: Long
                val endColor: Long
                val priority: Int

                if (spec != null) {
                    displayTitle = spec.displayTitle
                    id = spec.id
                    searchQuery = spec.searchQuery
                    startColor = spec.startColorHex
                    endColor = spec.endColorHex
                    priority = spec.priority
                } else {
                    displayTitle = formatGenreDisplayTitle(rawTitle)
                    id = "genre_${slugify(displayTitle)}"
                    searchQuery = "${displayTitle.lowercase(Locale.US)} music"
                    val colors = fallbackGradientPalette[dynamicFallbackIndex % fallbackGradientPalette.size]
                    dynamicFallbackIndex++
                    startColor = colors.first
                    endColor = colors.second
                    priority = 100 + parsed.size
                }

                val dedupTitleKey = normalizeTitleKey(displayTitle)
                if (!seenNormalizedTitles.add(dedupTitleKey)) continue
                if (!seenIds.add(id)) continue

                parsed.add(
                    priority to BrowseCategory(
                        id = id,
                        title = displayTitle,
                        searchQuery = searchQuery,
                        startColorHex = startColor,
                        endColorHex = endColor,
                        thumbnailUrl = "",
                        params = params
                    )
                )
            }
        }

        return parsed
            .sortedBy { it.first }
            .map { it.second }
    }

    private fun fetchCategoryPlaylistCoverCandidates(params: String): List<String> {
        return runCatching {
            val payload = JSONObject().apply {
                put("browseId", BROWSE_CATEGORY)
                put("params", params)
                put("context", buildContextJson())
            }.toString()

            val root = postBrowseRequest(payload) ?: return@runCatching emptyList()
            extractOfficialSquareCoverCandidates(root)
        }.onFailure { err ->
            Log.d(TAG, "Failed fetching category covers for params '$params': ${err.message}")
        }.getOrDefault(emptyList())
    }

    private fun extractOfficialSquareCoverCandidates(root: JSONObject): List<String> {
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?: return emptyList()

        val playlistCovers = mutableListOf<String>()
        val secondarySquareCovers = mutableListOf<String>()
        val seenKeys = HashSet<String>()

        fun processTwoRowItem(renderer: JSONObject?) {
            if (renderer == null) return

            val browseEndpoint = renderer.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
            val targetBrowseId = browseEndpoint?.optString("browseId").orEmpty()
            val pageType = browseEndpoint?.optJSONObject("browseEndpointContextSupportedConfigs")
                ?.optJSONObject("browseEndpointContextMusicConfig")
                ?.optString("pageType")
                .orEmpty()

            // Skip artist profile cards so category covers showcase curated playlist/album artwork
            if (pageType == "MUSIC_PAGE_TYPE_ARTIST" || targetBrowseId.startsWith("UC")) {
                return
            }

            val thumbs = renderer.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")

            val coverUrl = extractOfficialSquareThumbnailUrl(thumbs) ?: return
            val key = coverDedupKey(coverUrl)
            if (!seenKeys.add(key)) return

            val isPlaylist = pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || targetBrowseId.startsWith("VL")
            if (isPlaylist) {
                playlistCovers.add(coverUrl)
            } else {
                secondarySquareCovers.add(coverUrl)
            }
        }

        for (i in 0 until sections.length()) {
            val section = sections.optJSONObject(i) ?: continue

            section.optJSONObject("musicCarouselShelfRenderer")
                ?.optJSONArray("contents")
                ?.let { carouselItems ->
                    for (j in 0 until carouselItems.length()) {
                        val itemObj = carouselItems.optJSONObject(j) ?: continue
                        processTwoRowItem(itemObj.optJSONObject("musicTwoRowItemRenderer"))
                    }
                }

            section.optJSONObject("gridRenderer")
                ?.optJSONArray("items")
                ?.let { gridItems ->
                    for (j in 0 until gridItems.length()) {
                        val itemObj = gridItems.optJSONObject(j) ?: continue
                        processTwoRowItem(itemObj.optJSONObject("musicTwoRowItemRenderer"))
                    }
                }
        }

        return playlistCovers + secondarySquareCovers
    }

    private fun extractOfficialSquareThumbnailUrl(thumbs: JSONArray?): String? {
        if (thumbs == null || thumbs.length() == 0) return null

        // Iterate from highest-res to lowest-res thumbnail entry
        for (i in thumbs.length() - 1 downTo 0) {
            val entry = thumbs.optJSONObject(i) ?: continue
            val rawUrl = entry.optString("url").trim()
            if (rawUrl.isBlank()) continue

            val width = entry.optInt("width", 0)
            val height = entry.optInt("height", 0)
            // Enforce strict 1:1 square dimensions whenever dimensions are reported
            if (width > 0 && height > 0 && width != height) continue

            val upgraded = normalizeOfficialSquareUrl(rawUrl)
            if (upgraded.isNotBlank()) return upgraded
        }
        return null
    }

    private fun normalizeOfficialSquareUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return ""
        val lower = clean.lowercase(Locale.US)
        if (lower.contains("ytimg.com") || lower.contains("youtube.com")) return ""

        val isOfficialCdn = lower.contains("lh3.googleusercontent.com") ||
            lower.contains("yt3.googleusercontent.com") ||
            lower.contains("googleusercontent.com") ||
            lower.contains("yt3.ggpht.com") ||
            lower.contains("ggpht.com")
        if (!isOfficialCdn) return ""

        val baseUrl = clean.substringBefore("=")
        return "$baseUrl=w544-h544-l90-rj"
    }

    private fun sanitizeCachedCoverUrl(url: String): String {
        return normalizeOfficialSquareUrl(url)
    }

    private fun postBrowseRequest(payload: String): JSONObject? {
        val request = Request.Builder()
            .url(BROWSE_URL)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val rawBody = response.body?.string().orEmpty()
            if (rawBody.isBlank()) return null
            return JSONObject(rawBody)
        }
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

    private fun extractButtonTitle(renderer: JSONObject): String {
        val runs = renderer.optJSONObject("buttonText")?.optJSONArray("runs") ?: return ""
        return buildString {
            for (k in 0 until runs.length()) {
                append(runs.optJSONObject(k)?.optString("text").orEmpty())
            }
        }.trim()
    }

    private fun normalizeTitleKey(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace("&", "and")
            .replace("r and b", "rnb")
            .replace("r&b", "rnb")
            .replace(Regex("[^a-z0-9]"), "")
            .let { key ->
                // Normalize slight wording variants
                when (key) {
                    "randsoul", "rbsoul" -> "rnbsoul"
                    "indieandalternative" -> "indiealternative"
                    "danceandelectronic" -> "danceelectronic"
                    "folkandacoustic" -> "folkacoustic"
                    else -> key
                }
            }
    }

    private fun formatGenreDisplayTitle(raw: String): String {
        return raw.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                when (token.lowercase(Locale.US)) {
                    "&" -> "&"
                    "r&b" -> "R&B"
                    "k-pop" -> "K-Pop"
                    "j-pop" -> "J-Pop"
                    "edm" -> "EDM"
                    else -> token.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                    }
                }
            }
    }

    private fun slugify(title: String): String {
        return title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "category" }
    }

    private fun coverDedupKey(url: String): String {
        return url.trim().substringBefore("=")
    }

    private data class CachedSnapshot(
        val timestampMs: Long,
        val categories: List<BrowseCategory>
    )

    private fun loadCacheSnapshot(context: Context): CachedSnapshot? {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val timestamp = prefs.getLong(KEY_CACHE_TIMESTAMP, 0L)
            val rawJson = prefs.getString(KEY_CATEGORIES_JSON, null) ?: return null
            val array = JSONArray(rawJson)
            val list = buildList {
                val seenIds = HashSet<String>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isBlank() || title.isBlank() || !seenIds.add(id)) continue

                    add(
                        BrowseCategory(
                            id = id,
                            title = title,
                            searchQuery = obj.optString("searchQuery", "${title.lowercase(Locale.US)} music"),
                            startColorHex = obj.optLong("startColorHex", 0xFF1D4ED8),
                            endColorHex = obj.optLong("endColorHex", 0xFF1E3A8A),
                            thumbnailUrl = obj.optString("thumbnailUrl", ""),
                            params = obj.optString("params", "")
                        )
                    )
                }
            }
            CachedSnapshot(timestampMs = timestamp, categories = list)
        }.onFailure { err ->
            Log.d(TAG, "Skipping unreadable browse cache: ${err.message}")
        }.getOrNull()
    }

    private fun saveCategoriesToPrefs(
        context: Context,
        categories: List<BrowseCategory>,
        preserveTimestampMs: Long?
    ) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val array = JSONArray()
            categories.forEach { category ->
                array.put(
                    JSONObject().apply {
                        put("id", category.id)
                        put("title", category.title)
                        put("searchQuery", category.searchQuery)
                        put("startColorHex", category.startColorHex)
                        put("endColorHex", category.endColorHex)
                        put("thumbnailUrl", category.thumbnailUrl)
                        put("params", category.params)
                    }
                )
            }
            val ts = preserveTimestampMs ?: System.currentTimeMillis()
            prefs.edit()
                .putString(KEY_CATEGORIES_JSON, array.toString())
                .putLong(KEY_CACHE_TIMESTAMP, ts)
                .apply()
        }.onFailure { err ->
            Log.d(TAG, "Failed saving browse categories cache: ${err.message}")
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
}
