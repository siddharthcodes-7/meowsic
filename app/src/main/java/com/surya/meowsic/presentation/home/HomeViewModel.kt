package com.surya.meowsic.presentation.home

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import com.surya.meowsic.data.download.DownloadedSong
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedPage
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.home.MeowsicHomeFeedClient
import com.surya.meowsic.data.recommendation.ArtistAffinity
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File

/**
 * Retained in com.surya.meowsic.presentation.home for external client model compatibility.
 */
data class LanguageChartItem(
    val languageName: String,
    val subtitle: String,
    val playlistId: String,
    val thumbnailUrl: String
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _homeFeedPage = MutableStateFlow<HomeFeedPage?>(null)
    val homeFeedPage: StateFlow<HomeFeedPage?> = _homeFeedPage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _activeCollection = MutableStateFlow<HomeFeedItem.Collection?>(null)
    val activeCollection: StateFlow<HomeFeedItem.Collection?> = _activeCollection.asStateFlow()

    private val _activeCollectionIsArtist = MutableStateFlow(false)
    val activeCollectionIsArtist: StateFlow<Boolean> = _activeCollectionIsArtist.asStateFlow()

    private val _activeCollectionSongs = MutableStateFlow<List<Song>>(emptyList())
    val activeCollectionSongs: StateFlow<List<Song>> = _activeCollectionSongs.asStateFlow()

    private val _isCollectionLoading = MutableStateFlow(false)
    val isCollectionLoading: StateFlow<Boolean> = _isCollectionLoading.asStateFlow()

    private val _isLoadingMoreState = MutableStateFlow(false)
    val isLoadingMoreState: StateFlow<Boolean> = _isLoadingMoreState.asStateFlow()

    private val filterRevision = MutableStateFlow(0L)

    val personalizedSections: StateFlow<List<MeowsicHomeSection>> = combine(
        _homeFeedPage,
        MeowsicRecommendationEngine.recentSongs,
        MeowsicRecommendationEngine.topArtists,
        MeowsicDownloadManager.downloadedSongs,
        filterRevision
    ) { page, recentSongs, topArtists, downloadedSongs, _ ->
        buildPersonalizedSections(
            page = page,
            engineRecents = recentSongs,
            topArtists = topArtists,
            downloadedSongs = downloadedSongs
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var refreshJob: Job? = null
    private var loadMoreJob: Job? = null
    private var collectionJob: Job? = null
    private var nextContinuation: String? = null
    private var isLoadingMore = false
    private var lastPersistedUpdatedAt = 0L

    init {
        MeowsicFeedQualityFilter.init(appContext)
        MeowsicRecommendationEngine.init(appContext)
        MeowsicDownloadManager.init(appContext)

        val cachedPage = loadCachedFeedPage()
        if (cachedPage != null && cachedPage.sections.isNotEmpty()) {
            _homeFeedPage.value = cachedPage
        }

        observeHomeFeed(
            forceRefresh = false,
            forceShowLoader = cachedPage == null || cachedPage.sections.isEmpty()
        )

        viewModelScope.launch {
            YouTubeAccountManager.accountState
                .map { it.isLoggedIn to it.cookie }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    observeHomeFeed(forceRefresh = true, forceShowLoader = false)
                }
        }
    }

    fun markNotInterested(songId: String, artistName: String?) {
        MeowsicFeedQualityFilter.markNotInterested(songId, artistName)
        filterRevision.value += 1L

        val transform: (HomeFeedPage) -> HomeFeedPage = { page ->
            val filteredHero = page.heroTracks.filterNot { track ->
                track.id == songId || !MeowsicFeedQualityFilter.isGenuineItem(track.id, track.title, track.subtitle)
            }
            val filteredSections = page.sections.mapNotNull { section ->
                val keptItems = section.items.filterNot { item ->
                    val browseId = if (item is HomeFeedItem.Collection || item is HomeFeedItem.Artist) item.id else null
                    item.id == songId || !MeowsicFeedQualityFilter.isGenuineItem(item.id, item.title, item.subtitle, browseId)
                }
                if (keptItems.isEmpty()) null else section.copy(items = keptItems)
            }
            page.copy(heroTracks = filteredHero, sections = filteredSections)
        }

        val updatedInCache = MeowsicQueryClient.setQueryData<HomeFeedPage>(MeowsicQueryKeys.HOME_FEED) { existing ->
            transform(existing ?: _homeFeedPage.value ?: HomeFeedPage(emptyList(), emptyList()))
        }
        val nextPage = updatedInCache ?: _homeFeedPage.value?.let(transform)
        if (nextPage != null) {
            _homeFeedPage.value = nextPage
        }
        MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.HOME_FEED)
    }

    fun refreshHomeFeed(forceShowLoader: Boolean = true) {
        observeHomeFeed(forceRefresh = forceShowLoader, forceShowLoader = forceShowLoader)
    }

    /**
     * Checks cache staleness on tab return and revalidates in the background (SWR) only if needed,
     * keeping already-visible cached shelves and any active collector undisturbed.
     */
    fun ensureHomeFeedFresh() {
        MeowsicQueryClient.observeQuery(
            key = MeowsicQueryKeys.HOME_FEED,
            options = HOME_QUERY_OPTIONS,
            forceRefresh = false
        ) {
            val fetched = MeowsicHomeFeedClient.fetchHomeFeed(initialContinuationPages = 5)
            if (fetched.sections.isEmpty()) {
                throw IllegalStateException("Empty home feed response")
            }
            fetched
        }
        if (refreshJob?.isActive != true) {
            observeHomeFeed(forceRefresh = false, forceShowLoader = false)
        }
    }

    private fun observeHomeFeed(forceRefresh: Boolean, forceShowLoader: Boolean) {
        refreshJob?.cancel()
        loadMoreJob?.cancel()
        isLoadingMore = false
        _isLoadingMoreState.value = false
        if (forceRefresh) {
            nextContinuation = null
        }
        _isRefreshing.value = forceShowLoader

        refreshJob = viewModelScope.launch {
            val refreshStartedAtMs = SystemClock.uptimeMillis()
            var refreshSettleJob: Job? = null
            val queryFlow = MeowsicQueryClient.observeQuery(
                key = MeowsicQueryKeys.HOME_FEED,
                options = HOME_QUERY_OPTIONS,
                forceRefresh = forceRefresh
            ) {
                val fetched = MeowsicHomeFeedClient.fetchHomeFeed(initialContinuationPages = 5)
                if (fetched.sections.isEmpty()) {
                    throw IllegalStateException("Empty home feed response")
                }
                fetched
            }

            queryFlow.collect { state ->
                val page = state.data
                if (page != null && page.sections.isNotEmpty()) {
                    _homeFeedPage.value = page
                    if (page.continuation != null || forceRefresh) {
                        nextContinuation = page.continuation
                    }
                    if (state.dataUpdatedAt > lastPersistedUpdatedAt) {
                        lastPersistedUpdatedAt = state.dataUpdatedAt
                        saveCachedFeedPage(page)
                    }
                }
                _isLoading.value = state.isLoading && _homeFeedPage.value == null
                if (forceShowLoader) {
                    if (state.isFetching) {
                        refreshSettleJob?.cancel()
                        _isRefreshing.value = true
                    } else if (_isRefreshing.value && refreshSettleJob?.isActive != true) {
                        val remainingMs = 300L - (SystemClock.uptimeMillis() - refreshStartedAtMs)
                        if (remainingMs > 0L) {
                            refreshSettleJob = launch {
                                delay(remainingMs)
                                _isRefreshing.value = false
                            }
                        } else {
                            _isRefreshing.value = false
                        }
                    }
                } else {
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun loadMoreHomeShelves() {
        val token = nextContinuation ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        _isLoadingMoreState.value = true
        loadMoreJob = viewModelScope.launch {
            try {
                val current = _homeFeedPage.value ?: return@launch
                val (moreSections, newToken) = MeowsicHomeFeedClient.fetchHomeContinuation(
                    continuation = token,
                    startIndex = current.sections.size
                )
                nextContinuation = newToken
                if (moreSections.isNotEmpty()) {
                    val existingKeys = current.sections
                        .map { "${it.title.lowercase()}_${it.items.firstOrNull()?.id}" }
                        .toSet()
                    val uniqueNew = moreSections.filter {
                        "${it.title.lowercase()}_${it.items.firstOrNull()?.id}" !in existingKeys
                    }
                    val updatedPage = current.copy(
                        sections = current.sections + uniqueNew,
                        continuation = newToken
                    )
                    MeowsicQueryClient.setQueryData<HomeFeedPage>(MeowsicQueryKeys.HOME_FEED) {
                        updatedPage
                    }
                    _homeFeedPage.value = updatedPage
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Keep existing shelves visible if continuation fails transiently
            } finally {
                isLoadingMore = false
                _isLoadingMoreState.value = false
            }
        }
    }

    /**
     * Loads the exact 1:1 tracks for any playlist/album collection.
     */
    fun openCollection(
        collection: HomeFeedItem.Collection,
        onLoaded: ((List<Song>) -> Unit)? = null
    ) {
        collectionJob?.cancel()
        if (onLoaded == null) {
            _activeCollection.value = collection
            _activeCollectionIsArtist.value = false
            _activeCollectionSongs.value = emptyList()
            _isCollectionLoading.value = true
        }

        val queryKey = if (collection.isAlbum) {
            MeowsicQueryKeys.albumDetail(collection.id)
        } else {
            MeowsicQueryKeys.playlistDetail(collection.id)
        }
        collectionJob = viewModelScope.launch {
            val songs = MeowsicQueryClient.fetchQuery(
                key = queryKey,
                options = COLLECTION_QUERY_OPTIONS
            ) {
                val fetched = MeowsicHomeFeedClient.fetchCollectionTracks(
                    browseId = collection.id,
                    fallbackCoverUrl = collection.thumbnailUrl
                )
                if (fetched.isEmpty()) {
                    throw IllegalStateException("Empty collection ${collection.id}")
                }
                fetched
            }.getOrDefault(emptyList())

            if (onLoaded != null) {
                onLoaded(songs)
            } else {
                _activeCollectionSongs.value = songs
                _isCollectionLoading.value = false
            }
        }
    }

    fun openArtist(artist: CircularArtistUi) {
        collectionJob?.cancel()
        _activeCollection.value = HomeFeedItem.Collection(
            id = artist.id,
            title = artist.name,
            subtitle = "Artist",
            thumbnailUrl = artist.avatarUrl,
            isAlbum = false
        )
        _activeCollectionIsArtist.value = true
        _activeCollectionSongs.value = emptyList()
        _isCollectionLoading.value = true

        val artistKey = MeowsicQueryKeys.artistDetail(
            artist.id.ifBlank { artist.name.trim().lowercase() }
        )
        collectionJob = viewModelScope.launch {
            val songs = MeowsicQueryClient.fetchQuery(
                key = artistKey,
                options = COLLECTION_QUERY_OPTIONS
            ) {
                val fetched = if (artist.id.startsWith("UC")) {
                    val browsed = MeowsicHomeFeedClient.fetchCollectionTracks(
                        browseId = artist.id,
                        fallbackCoverUrl = artist.avatarUrl
                    )
                    if (browsed.isNotEmpty()) browsed else searchArtistTopSongs(artist.name)
                } else {
                    searchArtistTopSongs(artist.name)
                }
                if (fetched.isEmpty()) {
                    throw IllegalStateException("Empty artist tracks ${artist.name}")
                }
                fetched
            }.getOrDefault(emptyList())

            _activeCollectionSongs.value = songs
            _isCollectionLoading.value = false
        }
    }

    fun closeCollectionSheet() {
        collectionJob?.cancel()
        _activeCollection.value = null
        _activeCollectionIsArtist.value = false
        _activeCollectionSongs.value = emptyList()
        _isCollectionLoading.value = false
    }

    private fun searchArtistTopSongs(artistName: String): List<Song> {
        val extractor = ServiceList.YouTube.getSearchExtractor(
            artistName,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            null
        )
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { item ->
                val url = item.url ?: return@mapNotNull null
                val videoId = Uri.parse(url).getQueryParameter("v") ?: return@mapNotNull null
                val title = item.name?.trim().orEmpty()
                val artist = item.uploaderName?.trim().orEmpty().ifBlank { artistName }
                if (!MeowsicFeedQualityFilter.isGenuineItem(videoId, title, artist)) return@mapNotNull null
                val rawThumb = item.thumbnails.lastOrNull()?.url ?: item.thumbnails.firstOrNull()?.url
                val thumb = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(
                    SearchViewModel.upgradeToHighResArtwork(rawThumb, videoId)
                )
                val dur = if (item.duration > 0L) {
                    String.format(java.util.Locale.US, "%d:%02d", item.duration / 60, item.duration % 60)
                } else ""
                Song(id = videoId, title = title, artist = artist, thumbnailUrl = thumb, duration = dur)
            }
            .distinctBy { it.id }
            .take(20)
    }

    private fun buildPersonalizedSections(
        page: HomeFeedPage?,
        engineRecents: List<Song>,
        topArtists: List<ArtistAffinity>,
        downloadedSongs: List<DownloadedSong>
    ): List<MeowsicHomeSection> {
        val downloadedIds = downloadedSongs.map { it.id }.toSet()

        // Build CompactRecents from recommendation history + persisted recent playback
        val recentTracks = (engineRecents + MeowsicCacheManager.getRecentlyPlayed(appContext))
            .distinctBy { it.id }
            .filter { MeowsicFeedQualityFilter.isGenuineItem(it.id, it.title, it.artist) }
            .take(12)
        val compactRecents = if (recentTracks.isNotEmpty()) {
            MeowsicHomeSection.CompactRecents(
                items = recentTracks.map { song ->
                    val isOffline = song.id in downloadedIds
                    RecentCardUi(
                        id = song.id,
                        title = song.title,
                        subtitle = if (isOffline) "Downloaded • ${song.artist}" else song.artist,
                        thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(song.thumbnailUrl),
                        showGreenCheck = isOffline,
                        song = song
                    )
                }
            )
        } else null

        if (page == null) {
            return listOfNotNull(compactRecents)
        }

        val allowedSections = page.sections.filter { MeowsicFeedQualityFilter.isAllowedShelf(it.title) }

        val allGenuineTracks = buildList {
            allowedSections.filter { it.layout == HomeShelfLayout.SONG_LIST }.forEach { shelf ->
                shelf.items.filterIsInstance<HomeFeedItem.Track>().forEach { add(it) }
            }
            page.heroTracks.forEach { add(it) }
            allowedSections.filter { it.layout != HomeShelfLayout.SONG_LIST }.forEach { shelf ->
                shelf.items.filterIsInstance<HomeFeedItem.Track>().forEach { add(it) }
            }
        }
            .distinctBy { it.id }
            .filter { MeowsicFeedQualityFilter.isGenuineItem(it.id, it.title, it.subtitle) }

        val rankedQuickStart = MeowsicRecommendationEngine.rankWithExploration(
            candidates = allGenuineTracks,
            idSelector = { it.id },
            titleSelector = { it.title },
            subtitleSelector = { it.subtitle }
        ).take(12)

        val quickStartSection = if (rankedQuickStart.isNotEmpty()) {
            MeowsicHomeSection.QuickStartPager(
                tracks = rankedQuickStart.map { it.toTrackRowUi() }
            )
        } else null

        val quickStartVisibleIds = rankedQuickStart.take(6).map { it.id }.toSet()
        val trendingRaw = allowedSections
            .filter {
                it.layout == HomeShelfLayout.SONG_LIST &&
                    (it.title.contains("trending", ignoreCase = true) ||
                        it.title.contains("rising", ignoreCase = true))
            }
            .flatMap { it.items.filterIsInstance<HomeFeedItem.Track>() }
            .filter { MeowsicFeedQualityFilter.isGenuineItem(it.id, it.title, it.subtitle) }
            .ifEmpty { allGenuineTracks.filterNot { it.id in quickStartVisibleIds } }
            .ifEmpty { allGenuineTracks.drop(3) }
            .distinctBy { it.id }

        val trendingSection = if (trendingRaw.isNotEmpty()) {
            val rankedTrending = MeowsicRecommendationEngine.rankWithExploration(
                candidates = trendingRaw,
                idSelector = { it.id },
                titleSelector = { it.title },
                subtitleSelector = { it.subtitle }
            ).take(3)
            MeowsicHomeSection.TrendingTracks(
                tracks = rankedTrending.map { it.toTrackRowUi() }
            )
        } else null

        val moreLikeSections = mutableListOf<MeowsicHomeSection.MoreLikeArtist>()
        val standardCarousels = mutableListOf<MeowsicHomeSection.StandardCarousel>()
        val artistCandidates = mutableListOf<HomeFeedItem.Artist>()

        allowedSections.forEach { shelf ->
            val artistsInShelf = shelf.items.filterIsInstance<HomeFeedItem.Artist>()
                .filter { MeowsicFeedQualityFilter.isGenuineItem(it.id, it.title, it.subtitle, it.id) }
            if (artistsInShelf.isNotEmpty()) {
                artistCandidates.addAll(artistsInShelf)
            }

            if (shelf.layout == HomeShelfLayout.SONG_LIST) return@forEach
            if (shelf.items.all { it is HomeFeedItem.Artist }) return@forEach

            val cards = shelf.items
                .mapNotNull { item -> item.toFeedCardUi() }
                .distinctBy { it.id }
            if (cards.isEmpty()) return@forEach

            val rankedCards = MeowsicRecommendationEngine.rankWithExploration(
                candidates = cards,
                idSelector = { it.id },
                titleSelector = { it.title },
                subtitleSelector = { it.subtitle }
            )

            val isMoreLike = shelf.strapline.equals("More like", ignoreCase = true) ||
                shelf.title.startsWith("More like ", ignoreCase = true) ||
                shelf.title.startsWith("Similar to ", ignoreCase = true)

            if (isMoreLike) {
                val artistName = shelf.title
                    .removePrefix("More like ")
                    .removePrefix("more like ")
                    .removePrefix("Similar to ")
                    .trim()
                    .ifBlank { shelf.title }
                val avatar = shelf.headerThumbnailUrl?.takeIf { it.isNotBlank() }
                    ?: topArtists.firstOrNull { it.artistName.equals(artistName, ignoreCase = true) }
                        ?.sampleThumbnailUrl?.takeIf { it.isNotBlank() }
                    ?: rankedCards.firstOrNull()?.thumbnailUrl.orEmpty()
                moreLikeSections.add(
                    MeowsicHomeSection.MoreLikeArtist(
                        key = "more_like_${shelf.key}",
                        artistName = artistName,
                        artistAvatarUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(avatar),
                        items = rankedCards
                    )
                )
            } else {
                standardCarousels.add(
                    MeowsicHomeSection.StandardCarousel(
                        key = shelf.key,
                        title = shelf.title,
                        items = rankedCards
                    )
                )
            }
        }

        // Synthesize a personalized "More like [Top Artist]" block if InnerTube didn't return one
        if (moreLikeSections.isEmpty() && topArtists.isNotEmpty()) {
            val top = topArtists.first()
            val matchedCards = standardCarousels
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filter { card ->
                    card.title.contains(top.artistName, ignoreCase = true) ||
                        card.subtitle.contains(top.artistName, ignoreCase = true)
                }
                .distinctBy { it.id }
                .toList()
            if (matchedCards.size >= 2) {
                moreLikeSections.add(
                    MeowsicHomeSection.MoreLikeArtist(
                        key = "more_like_affinity_${top.artistName.hashCode()}",
                        artistName = top.artistName,
                        artistAvatarUrl = top.sampleThumbnailUrl.ifBlank { matchedCards.first().thumbnailUrl },
                        items = matchedCards
                    )
                )
            }
        }

        val mergedArtists = buildList {
            val seenNames = mutableSetOf<String>()
            val rankedRemote = MeowsicRecommendationEngine.rankWithExploration(
                candidates = artistCandidates.distinctBy { it.id },
                idSelector = { it.id },
                titleSelector = { it.title },
                subtitleSelector = { it.subtitle }
            )
            rankedRemote.forEach { artist ->
                if (artist.thumbnailUrl.isNotBlank() && seenNames.add(artist.title.trim().lowercase())) {
                    add(
                        CircularArtistUi(
                            id = artist.id,
                            name = artist.title,
                            avatarUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(artist.thumbnailUrl)
                        )
                    )
                }
            }
            topArtists.forEach { affinity ->
                if (affinity.sampleThumbnailUrl.isNotBlank() &&
                    MeowsicFeedQualityFilter.isGenuineItem(affinity.artistName, affinity.artistName, affinity.artistName) &&
                    seenNames.add(affinity.artistName.trim().lowercase())
                ) {
                    add(
                        CircularArtistUi(
                            id = "affinity_${affinity.artistName.lowercase().hashCode()}",
                            name = affinity.artistName,
                            avatarUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(affinity.sampleThumbnailUrl)
                        )
                    )
                }
            }
        }
        val circularArtistsSection = if (mergedArtists.isNotEmpty()) {
            MeowsicHomeSection.CircularArtists(artists = mergedArtists)
        } else null

        return buildList {
            quickStartSection?.let(::add)
            compactRecents?.let(::add)
            standardCarousels.take(2).forEach(::add)
            trendingSection?.let(::add)
            moreLikeSections.forEach(::add)
            standardCarousels.drop(2).forEach(::add)
            circularArtistsSection?.let(::add)
        }
    }

    private fun HomeFeedItem.Track.toTrackRowUi(): TrackRowUi = TrackRowUi(
        id = id,
        title = title,
        artist = subtitle,
        thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(thumbnailUrl),
        isExplicit = isExplicit,
        duration = duration
    )

    private fun HomeFeedItem.toFeedCardUi(): FeedCardUi? {
        return when (this) {
            is HomeFeedItem.Collection -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(id, title, subtitle, id)) return null
                val (typeLabel, cleanSub) = splitTypeLabelAndSubtitle(subtitle)
                FeedCardUi(
                    id = id,
                    title = title,
                    subtitle = cleanSub,
                    thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(thumbnailUrl),
                    typeLabel = typeLabel,
                    showTitleBold = true,
                    isAlbum = isAlbum,
                    isTrack = false
                )
            }
            is HomeFeedItem.Track -> {
                if (!MeowsicFeedQualityFilter.isGenuineItem(id, title, subtitle)) return null
                FeedCardUi(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(thumbnailUrl),
                    typeLabel = "Song",
                    showTitleBold = true,
                    isAlbum = false,
                    isTrack = true
                )
            }
            is HomeFeedItem.Artist -> null
        }
    }

    private fun splitTypeLabelAndSubtitle(rawSubtitle: String): Pair<String?, String> {
        val parts = rawSubtitle.split("•").map { it.trim() }.filter { it.isNotBlank() }
        val first = parts.firstOrNull().orEmpty()
        return when {
            first.equals("Single", ignoreCase = true) ||
                first.equals("EP", ignoreCase = true) ||
                first.equals("Album", ignoreCase = true) ||
                first.equals("Playlist", ignoreCase = true) -> {
                first to parts.drop(1).joinToString(" • ").ifBlank { rawSubtitle }
            }
            else -> null to rawSubtitle
        }
    }

    private fun saveCachedFeedPage(page: HomeFeedPage) {
        runCatching {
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
            File(appContext.filesDir, CACHE_FILE_NAME).writeText(root.toString())
        }
    }

    private fun loadCachedFeedPage(): HomeFeedPage? {
        return runCatching {
            val file = File(appContext.filesDir, CACHE_FILE_NAME)
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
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

    companion object {
        private const val CACHE_FILE_NAME = "meowsic_home_feed_v2.json"
        private val HOME_QUERY_OPTIONS = QueryOptions(
            staleTimeMs = 10 * 60_000L,
            gcTimeMs = 60 * 60_000L,
            retryCount = 2
        )
        private val COLLECTION_QUERY_OPTIONS = QueryOptions(
            staleTimeMs = 5 * 60_000L,
            gcTimeMs = 30 * 60_000L,
            retryCount = 2
        )
    }
}
