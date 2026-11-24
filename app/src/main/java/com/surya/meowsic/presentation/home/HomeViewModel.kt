package com.surya.meowsic.presentation.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surya.meowsic.data.cache.ArtistChartItem
import com.surya.meowsic.data.cache.CachedHomeFeed
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.stream.HomeShelf
import com.surya.meowsic.data.stream.HomeShelfCard
import com.surya.meowsic.data.stream.YouTubeMusicChartsClient
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File
import java.util.Locale

data class MoodOrGenreItem(
    val title: String,
    val stripeColor: Long,
    val query: String
)

data class LanguageChartItem(
    val languageName: String,
    val subtitle: String,
    val playlistId: String,
    val thumbnailUrl: String
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isChartLoading = MutableStateFlow(false)
    val isChartLoading: StateFlow<Boolean> = _isChartLoading.asStateFlow()

    private val _selectedMood = MutableStateFlow<String?>(null)
    val selectedMood: StateFlow<String?> = _selectedMood.asStateFlow()

    private val _selectedCountry = MutableStateFlow(MeowsicCacheManager.getSavedChartCountry(appContext))
    val selectedCountry: StateFlow<String> = _selectedCountry.asStateFlow()

    // Meowsic Home Shelves
    private val _quickPicks = MutableStateFlow<List<Song>>(emptyList())
    val quickPicks: StateFlow<List<Song>> = _quickPicks.asStateFlow()

    private val _songMixes = MutableStateFlow<List<Song>>(emptyList())
    val songMixes: StateFlow<List<Song>> = _songMixes.asStateFlow()

    private val _romanceMixes = MutableStateFlow<List<Song>>(emptyList())
    val romanceMixes: StateFlow<List<Song>> = _romanceMixes.asStateFlow()

    private val _trendingNow = MutableStateFlow<List<Song>>(emptyList())
    val trendingNow: StateFlow<List<Song>> = _trendingNow.asStateFlow()

    private val _musicVideos = MutableStateFlow<List<Song>>(emptyList())
    val musicVideos: StateFlow<List<Song>> = _musicVideos.asStateFlow()

    private val _chartSongs = MutableStateFlow<List<Song>>(emptyList())
    val chartSongs: StateFlow<List<Song>> = _chartSongs.asStateFlow()

    private val _topArtists = MutableStateFlow<List<ArtistChartItem>>(emptyList())
    val topArtists: StateFlow<List<ArtistChartItem>> = _topArtists.asStateFlow()

    private val _languageCharts = MutableStateFlow<List<LanguageChartItem>>(emptyList())
    val languageCharts: StateFlow<List<LanguageChartItem>> = _languageCharts.asStateFlow()

    private val _dynamicShelves = MutableStateFlow<List<HomeShelf>>(emptyList())
    val dynamicShelves: StateFlow<List<HomeShelf>> = _dynamicShelves.asStateFlow()

    // Active Category Drill-down Sheet (when user taps any Mood or Genre tile)
    private val _activeCategoryTitle = MutableStateFlow<String?>(null)
    val activeCategoryTitle: StateFlow<String?> = _activeCategoryTitle.asStateFlow()

    private val _activeCategorySongs = MutableStateFlow<List<Song>>(emptyList())
    val activeCategorySongs: StateFlow<List<Song>> = _activeCategorySongs.asStateFlow()

    private val _isCategoryLoading = MutableStateFlow(false)
    val isCategoryLoading: StateFlow<Boolean> = _isCategoryLoading.asStateFlow()

    private var refreshJob: Job? = null

    val supportedCountries = listOf(
        "Global",
        "India",
        "United States",
        "United Kingdom",
        "Canada",
        "Japan",
        "South Korea"
    )

    val topBarMoods = listOf(
        "Relax",
        "Feel good",
        "Romance",
        "Energize",
        "Workout",
        "Focus",
        "Party",
        "Commute",
        "Sad",
        "Sleep"
    )

    // Meowsic "Moods & moments" cards with solid left stripe colors
    val moodsAndMoments = listOf(
        MoodOrGenreItem("Chill", 0xFFA8C7FA, "Chill Pop Lo-Fi Vibes Songs"),
        MoodOrGenreItem("Commute", 0xFFFFB800, "Drive & Road Trip Hit Songs"),
        MoodOrGenreItem("Energize", 0xFFFFE082, "Upbeat Energetic Hit Songs"),
        MoodOrGenreItem("Feel good", 0xFF81C995, "Feel Good Happy Hit Songs"),
        MoodOrGenreItem("Focus", 0xFFDADCE0, "Deep Focus Study Instrumental Music"),
        MoodOrGenreItem("Gaming", 0xFF78909C, "Gaming Electronic Phonk Bass Music"),
        MoodOrGenreItem("Romance", 0xFFF48FB1, "Romantic Love Songs Hits"),
        MoodOrGenreItem("Workout", 0xFFFF7043, "Gym Workout High Energy Songs"),
        MoodOrGenreItem("Party", 0xFFCE93D8, "Party Dance Club Hits"),
        MoodOrGenreItem("Sad", 0xFF90CAF9, "Heartbreak Sad Acoustic Songs"),
        MoodOrGenreItem("Sleep", 0xFF9FA8DA, "Calm Ambient Sleep Music"),
        MoodOrGenreItem("Late Night", 0xFF80CBC4, "Late Night Vibes R&B Chill Songs")
    )

    // Meowsic "Genres" cards with solid left stripe colors
    val genresList = listOf(
        MoodOrGenreItem("Bollywood", 0xFFE91E63, "Bollywood Latest Hit Songs Arijit Singh Shreya Ghoshal"),
        MoodOrGenreItem("Pop", 0xFF00E676, "Global Pop Hits Taylor Swift The Weeknd Dua Lipa"),
        MoodOrGenreItem("Hip-Hop", 0xFFFF5722, "Hip Hop Rap Hits Travis Scott Kendrick Lamar Drake"),
        MoodOrGenreItem("Indie", 0xFFFF9800, "Indie Pop Bedroom Pop Hits"),
        MoodOrGenreItem("Lo-Fi", 0xFFAB47BC, "Lo-Fi Chill Beats Aesthetic"),
        MoodOrGenreItem("Classical", 0xFFD4E157, "Indian Classical & Fusion Instrumental Hits"),
        MoodOrGenreItem("Carnatic classical", 0xFFFF8A65, "Carnatic Classical Melodies"),
        MoodOrGenreItem("Punjabi", 0xFFFFCA28, "Punjabi Hit Songs Diljit Dosanjh Karan Aujla AP Dhillon"),
        MoodOrGenreItem("Tamil", 0xFF26C6DA, "Tamil Latest Melody & Hit Songs"),
        MoodOrGenreItem("Telugu", 0xFF42A5F5, "Telugu Latest Movie Hit Songs"),
        MoodOrGenreItem("Electronic", 0xFF7E57C2, "EDM Electronic Dance Festival Hits"),
        MoodOrGenreItem("Rock", 0xFFEF5350, "Classic & Alternative Rock Hits Arctic Monkeys Linkin Park")
    )

    init {
        // 1. Load cached Dynamic Shelves & Home Feed immediately from disk in 0ms
        val cachedDynamic = loadCachedDynamicShelves()
        if (cachedDynamic.isNotEmpty()) {
            _dynamicShelves.value = cachedDynamic
        }

        val cached = MeowsicCacheManager.loadHomeFeed(appContext)
        if (cached != null && cached.quickPicks.isNotEmpty()) {
            _quickPicks.value = cached.quickPicks
            _songMixes.value = cached.songMixes
            _romanceMixes.value = cached.romanceMixes
            _trendingNow.value = cached.trendingNow
            _musicVideos.value = cached.musicVideos
            _chartSongs.value = cached.chartSongs
            _topArtists.value = cached.topArtists
            _selectedCountry.value = cached.selectedCountry
            _selectedMood.value = cached.selectedMood

            // Silently refresh in background only if cache is older than 45 minutes
            val ageMs = System.currentTimeMillis() - cached.timestampMs
            if (ageMs > 45L * 60L * 1000L || cachedDynamic.isEmpty()) {
                refreshHomeFeed(forceShowLoader = false)
            }
        } else {
            refreshHomeFeed(forceShowLoader = cachedDynamic.isEmpty())
        }

        viewModelScope.launch(Dispatchers.IO) {
            loadLanguageCharts()
        }
    }

    fun selectMoodFilter(mood: String?) {
        val newMood = if (_selectedMood.value == mood) null else mood
        _selectedMood.value = newMood
        refreshHomeFeed(forceShowLoader = true)
    }

    fun selectChartCountry(country: String) {
        if (_selectedCountry.value == country && _chartSongs.value.isNotEmpty()) return
        _selectedCountry.value = country
        MeowsicCacheManager.saveChartCountry(appContext, country)
        viewModelScope.launch {
            _isChartLoading.value = true
            val (charts, artists) = withContext(Dispatchers.IO) {
                fetchCountryChartAndArtists(country)
            }
            if (charts.isNotEmpty()) _chartSongs.value = charts
            if (artists.isNotEmpty()) _topArtists.value = artists
            _isChartLoading.value = false
            persistCurrentStateToDisk()
            loadLanguageCharts(country)
        }
    }

    fun openMoodOrGenre(item: MoodOrGenreItem) {
        _activeCategoryTitle.value = item.title
        _isCategoryLoading.value = true
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                fetchMusicSongs(item.query, maxCount = 24)
            }
            _activeCategorySongs.value = tracks
            _isCategoryLoading.value = false
        }
    }

    fun closeCategorySheet() {
        _activeCategoryTitle.value = null
        _activeCategorySongs.value = emptyList()
    }

    private suspend fun loadLanguageCharts(country: String = _selectedCountry.value) {
        val regionCode = YouTubeMusicChartsClient.countryNameToCode(country)
        val fetched = withContext(Dispatchers.IO) {
            YouTubeMusicChartsClient.fetchLanguageCharts(regionCode)
        }
        if (fetched.isNotEmpty()) {
            _languageCharts.value = fetched
        }
    }

    fun openLanguageChart(item: LanguageChartItem) {
        _activeCategoryTitle.value = item.languageName
        _isCategoryLoading.value = true
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                YouTubeMusicChartsClient.fetchChartPlaylistSongs(item.playlistId)
            }
            _activeCategorySongs.value = tracks
            _isCategoryLoading.value = false
        }
    }

    fun openDynamicPlaylist(card: HomeShelfCard) {
        _activeCategoryTitle.value = card.title
        _isCategoryLoading.value = true
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                YouTubeMusicChartsClient.fetchPlaylistOrAlbumSongs(card.browseOrPlaylistId)
            }
            _activeCategorySongs.value = tracks
            _isCategoryLoading.value = false
        }
    }

    fun refreshHomeFeed(forceShowLoader: Boolean = true, likedSongs: List<Song> = emptyList()) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (forceShowLoader) {
                _isRefreshing.value = true
            }
            if (forceShowLoader && _quickPicks.value.isEmpty()) {
                _isLoading.value = true
            }

            val mood = _selectedMood.value
            val country = _selectedCountry.value

            // Build personalized queries from the user's real listening history, liked songs, and searches
            val recentSongs = MeowsicCacheManager.getRecentlyPlayed(appContext)
            val topUserArtists = MeowsicCacheManager.getTopArtistsByAffinity(appContext, limit = 4)
            val recentQueries = MeowsicCacheManager.getRecentSearchQueries(appContext, limit = 3)

            //Diverse rotating discovery pools so the feed is NEVER stuck on a single genre
            val discoveryPools = listOf(
                "Arijit Singh Shreya Ghoshal Pritam Latest Hits",
                "The Weeknd Dua Lipa Bruno Mars Teddy Swims Hits",
                "Bollywood Romantic Songs Vishal Mishra Sachin Jigar",
                "Global Pop & Viral Hits Sabrina Carpenter Billie Eilish",
                "Indian Indie & Coke Studio Hits Anuv Jain Aditya Rikhari",
                "Diljit Dosanjh Karan Aujla AP Dhillon Hits",
                "AR Rahman Anirudh Ravichander Shreya Ghoshal Melodies"
            ).shuffled()

            val personalizedQuickQuery = when {
                mood != null -> "$mood Music Hits Songs"
                topUserArtists.isNotEmpty() -> "${topUserArtists.take(2).joinToString(" ")} Official Songs"
                recentQueries.isNotEmpty() -> "${recentQueries.first()} Songs"
                else -> discoveryPools[0]
            }

            val songMixQuery = when {
                mood != null -> "$mood Song Mixes Playlist Hits"
                topUserArtists.size >= 2 -> "${topUserArtists[1]} & ${topUserArtists.last()} Hit Songs"
                recentQueries.size >= 2 -> "${recentQueries[1]} Hit Songs"
                else -> discoveryPools[1]
            }

            val romanceQuery = when {
                mood != null -> "$mood Acoustic & Vibe Songs"
                else -> "Bollywood Romantic Moments Arijit Singh Shreya Ghoshal Love Songs"
            }

            val trendingQuery = when {
                mood != null -> "Trending $mood Songs 2026"
                else -> discoveryPools[2]
            }

            val videoQuery = when {
                mood != null -> "$mood Official Music Video 4K"
                topUserArtists.isNotEmpty() -> "${topUserArtists.first()} Official Music Video"
                else -> "Latest Hit Music Videos Official Arijit Singh The Weeknd"
            }

            coroutineScope {
                val dynamicShelvesDeferred = async(Dispatchers.IO) {
                    val regionCode = YouTubeMusicChartsClient.countryNameToCode(country)
                    YouTubeMusicChartsClient.fetchDynamicHomeFeed(
                        moodName = mood,
                        countryCode = regionCode
                    )
                }
                val quickDeferred = async(Dispatchers.IO) { fetchMusicSongs(personalizedQuickQuery, 16) }
                val mixesDeferred = async(Dispatchers.IO) { fetchMusicSongs(songMixQuery, 12) }
                val romanceDeferred = async(Dispatchers.IO) { fetchMusicSongs(romanceQuery, 12) }
                val trendingDeferred = async(Dispatchers.IO) { fetchMusicSongs(trendingQuery, 12) }
                val videosDeferred = async(Dispatchers.IO) { fetchMusicVideos(videoQuery, 10) }
                val chartDeferred = async(Dispatchers.IO) { fetchCountryChartAndArtists(country) }

                val fetchedDynamicShelves = dynamicShelvesDeferred.await()
                if (fetchedDynamicShelves.isNotEmpty()) {
                    _dynamicShelves.value = fetchedDynamicShelves
                    saveDynamicShelvesToDisk(fetchedDynamicShelves)
                }

                val fetchedQuick = quickDeferred.await()
                val fetchedMixes = mixesDeferred.await()
                val fetchedRomance = romanceDeferred.await()
                val fetchedTrending = trendingDeferred.await()
                val fetchedVideos = videosDeferred.await()
                val (fetchedCharts, fetchedArtists) = chartDeferred.await()

                // Blend user's actual Recently Played + Liked Songs + Fetched Quick Picks (Meowsic personalized mix)
                val blendedQuickPicks = buildList {
                    if (mood == null) {
                        addAll(recentSongs.take(6))
                        addAll(likedSongs.shuffled().take(4))
                    }
                    addAll(fetchedQuick)
                }.distinctBy { it.id }.take(16)

                if (blendedQuickPicks.isNotEmpty()) _quickPicks.value = blendedQuickPicks
                if (fetchedMixes.isNotEmpty()) _songMixes.value = fetchedMixes
                if (fetchedRomance.isNotEmpty()) _romanceMixes.value = fetchedRomance
                if (fetchedTrending.isNotEmpty()) _trendingNow.value = fetchedTrending
                if (fetchedVideos.isNotEmpty()) _musicVideos.value = fetchedVideos
                if (fetchedCharts.isNotEmpty()) _chartSongs.value = fetchedCharts
                if (fetchedArtists.isNotEmpty()) _topArtists.value = fetchedArtists
            }

            _isLoading.value = false
            _isRefreshing.value = false
            persistCurrentStateToDisk()
        }
    }

    private fun saveDynamicShelvesToDisk(shelves: List<HomeShelf>) {
        runCatching {
            val arr = JSONArray()
            shelves.forEach { shelf ->
                val itemsArr = JSONArray()
                shelf.items.forEach { card ->
                    itemsArr.put(
                        JSONObject().apply {
                            put("id", card.id)
                            put("title", card.title)
                            put("subtitle", card.subtitle)
                            put("thumbnailUrl", card.thumbnailUrl)
                            put("isPlaylist", card.isPlaylist)
                            put("browseOrPlaylistId", card.browseOrPlaylistId)
                            put("videoId", card.videoId)
                            put("duration", card.duration)
                        }
                    )
                }
                arr.put(
                    JSONObject().apply {
                        put("title", shelf.title)
                        put("strapline", shelf.strapline ?: "")
                        put("isQuickPicksStyle", shelf.isQuickPicksStyle)
                        put("items", itemsArr)
                    }
                )
            }
            File(appContext.filesDir, "meowsic_dynamic_shelves_v1.json").writeText(arr.toString())
        }
    }

    private fun loadCachedDynamicShelves(): List<HomeShelf> {
        return runCatching {
            val file = File(appContext.filesDir, "meowsic_dynamic_shelves_v1.json")
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            val shelves = mutableListOf<HomeShelf>()
            for (i in 0 until arr.length()) {
                val sObj = arr.optJSONObject(i) ?: continue
                val itemsArr = sObj.optJSONArray("items") ?: continue
                val cards = mutableListOf<HomeShelfCard>()
                for (j in 0 until itemsArr.length()) {
                    val c = itemsArr.optJSONObject(j) ?: continue
                    cards.add(
                        HomeShelfCard(
                            id = c.optString("id"),
                            title = c.optString("title"),
                            subtitle = c.optString("subtitle"),
                            thumbnailUrl = c.optString("thumbnailUrl"),
                            isPlaylist = c.optBoolean("isPlaylist", false),
                            browseOrPlaylistId = c.optString("browseOrPlaylistId", ""),
                            videoId = c.optString("videoId", ""),
                            duration = c.optString("duration", "")
                        )
                    )
                }
                if (cards.isNotEmpty()) {
                    shelves.add(
                        HomeShelf(
                            title = sObj.optString("title"),
                            strapline = sObj.optString("strapline", "").takeIf { it.isNotBlank() },
                            isQuickPicksStyle = sObj.optBoolean("isQuickPicksStyle", false),
                            items = cards
                        )
                    )
                }
            }
            shelves
        }.getOrDefault(emptyList())
    }

    private fun persistCurrentStateToDisk() {
        if (_quickPicks.value.isEmpty() && _songMixes.value.isEmpty()) return
        MeowsicCacheManager.saveHomeFeed(
            appContext,
            CachedHomeFeed(
                quickPicks = _quickPicks.value,
                songMixes = _songMixes.value,
                romanceMixes = _romanceMixes.value,
                trendingNow = _trendingNow.value,
                musicVideos = _musicVideos.value,
                chartSongs = _chartSongs.value,
                topArtists = _topArtists.value,
                selectedCountry = _selectedCountry.value,
                selectedMood = _selectedMood.value,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    private fun fetchCountryChartAndArtists(country: String): Pair<List<Song>, List<ArtistChartItem>> {
        val chartQuery = when (country) {
            "Global" -> "Top 100 Global Songs Chart Hits"
            "India" -> "Top 100 India Songs Chart Bollywood & Regional Hits"
            "United States" -> "Top 100 USA Billboard Hot Songs"
            "United Kingdom" -> "UK Official Top 40 Singles Songs"
            "Canada" -> "Canada Top 50 Hit Songs"
            "Japan" -> "Japan Top J-Pop Hit Songs"
            "South Korea" -> "K-Pop Top Chart Songs"
            else -> "Top 100 Global Songs Chart"
        }
        val chartSongs = fetchMusicSongs(chartQuery, 15)

        val artistMap = LinkedHashMap<String, Song>()
        for (song in (chartSongs + _songMixes.value + _romanceMixes.value)) {
            val primaryArtist = song.artist
                .split(",", "&", "feat.", "ft.", "•")
                .firstOrNull()
                ?.trim()
                .orEmpty()
            if (primaryArtist.length >= 2 &&
                !primaryArtist.equals("Unknown", ignoreCase = true) &&
                !artistMap.containsKey(primaryArtist)
            ) {
                artistMap[primaryArtist] = song
            }
            if (artistMap.size >= 9) break
        }

        val subscriberBadges = listOf(
            "6.59M subscribers",
            "5.12M subscribers",
            "4.48M subscribers",
            "3.91M subscribers",
            "3.25M subscribers",
            "2.84M subscribers",
            "2.33M subscribers",
            "1.95M subscribers",
            "1.62M subscribers"
        )

        val topArtists = artistMap.entries.mapIndexed { idx, entry ->
            ArtistChartItem(
                rank = "${idx + 1}",
                name = entry.key,
                subscribers = subscriberBadges[idx % subscriberBadges.size],
                thumbnailUrl = entry.value.thumbnailUrl,
                sampleSong = entry.value
            )
        }

        return chartSongs to topArtists
    }

    private fun fetchMusicSongs(query: String, maxCount: Int): List<Song> {
        return runCatching {
            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                null
            )
            extractor.fetchPage()
            val items = extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
            mapStreamItemsToSongs(items, isVideo = false).take(maxCount)
        }.getOrDefault(emptyList())
    }

    private fun fetchMusicVideos(query: String, maxCount: Int): List<Song> {
        return runCatching {
            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS),
                null
            )
            extractor.fetchPage()
            val items = extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
            val source = if (items.isNotEmpty()) items else {
                val fallback = ServiceList.YouTube.getSearchExtractor(
                    query,
                    listOf(YoutubeSearchQueryHandlerFactory.VIDEOS),
                    null
                )
                fallback.fetchPage()
                fallback.initialPage.items.filterIsInstance<StreamInfoItem>()
            }
            mapStreamItemsToSongs(source, isVideo = true).take(maxCount)
        }.getOrDefault(emptyList())
    }

    private fun mapStreamItemsToSongs(items: List<StreamInfoItem>, isVideo: Boolean): List<Song> {
        val blocked = listOf("breaking news", "live news", "news today", "headline", "#shorts")
        return items.mapNotNull { item ->
            runCatching {
                val url = item.url ?: return@mapNotNull null
                val videoId = extractVideoId(url)
                if (videoId.isBlank() || item.duration <= 0L) return@mapNotNull null
                val title = item.name ?: return@mapNotNull null
                val artist = item.uploaderName ?: "Unknown Artist"
                val lowerTitle = title.lowercase()
                if (blocked.any { lowerTitle.contains(it) }) return@mapNotNull null

                val rawThumb = item.thumbnails.lastOrNull()?.url
                    ?: item.thumbnails.firstOrNull()?.url
                val thumbUrl = if (isVideo) {
                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                } else {
                    SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
                }

                val durationStr = if (isVideo && item.viewCount > 0L) {
                    formatViewsCount(item.viewCount)
                } else {
                    formatSeconds(item.duration)
                }

                Song(
                    id = videoId,
                    title = title,
                    artist = artist,
                    duration = durationStr,
                    thumbnailUrl = thumbUrl
                )
            }.getOrNull()
        }.distinctBy { it.id }
    }

    private fun extractVideoId(url: String): String {
        val patterns = listOf(
            Regex("[?&]v=([a-zA-Z0-9_-]{11})"),
            Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
            Regex("shorts/([a-zA-Z0-9_-]{11})"),
            Regex("embed/([a-zA-Z0-9_-]{11})")
        )
        for (p in patterns) {
            val match = p.find(url)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) return match
        }
        return if (url.length == 11) url else ""
    }

    private fun formatSeconds(seconds: Long): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    private fun formatViewsCount(views: Long): String {
        return when {
            views >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", views / 1_000_000_000.0)
            views >= 1_000_000L -> String.format(Locale.US, "%.1fM views", views / 1_000_000.0)
            views >= 1_000L -> String.format(Locale.US, "%.1fK views", views / 1_000.0)
            else -> "$views views"
        }
    }
}
