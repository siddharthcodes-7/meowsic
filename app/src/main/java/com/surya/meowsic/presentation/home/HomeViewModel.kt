package com.surya.meowsic.presentation.home

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.cache.MeowsicHomeDiskCache
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.cache.QueryOptions
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedPage
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.home.MeowsicHomeFeedClient
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import com.surya.meowsic.data.cache.HomeSnapshot
import com.surya.meowsic.data.home.expandHome
import com.surya.meowsic.data.home.optionalHomeSource
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.local.mapper.toDomain
import com.surya.meowsic.data.repository.LibraryRepository
import com.surya.meowsic.data.recommendation.allowed
import com.surya.meowsic.data.recommendation.rankHome
import com.surya.meowsic.data.recommendation.buildTaste
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem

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

    private val db = MeowsicDatabase.getInstance(application)
    private val repository = LibraryRepository(db)
    private val collections = db.collectionDao()
    private val library = combine(repository.observeLikedSongs(), collections.playlistMusicForHome(),
        repository.observePlaylistsWithCount(), repository.observePlaylistThumbnails(), collections.observe()
    ) { likes, music, playlists, images, rows ->
        HomeLibrary(likes, music.map { it.toDomain() }, playlists, images, rows)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val sessions = MutableStateFlow<List<HomeFeedItem.Collection>>(emptyList())
    private val feed = MutableStateFlow<HomeSnapshot?>(null)
    private val _sections = MutableStateFlow<List<HomeFeedSection>>(emptyList())
    val personalizedSections = _sections.asStateFlow()
    private val _recents = MutableStateFlow<List<HomeFeedItem.Collection>>(emptyList())
    val recents = _recents.asStateFlow()
    private val freeze = MutableStateFlow(false)
    private val profileTime = MutableStateFlow(System.currentTimeMillis())
    private var refreshJob: Job? = null
    private var collectionJob: Job? = null
    private var scope = ""
    private var initialized = false

    private fun accountScope() = YouTubeAccountManager.accountState.value.homeScope()

    init {
        MeowsicFeedQualityFilter.init(appContext)
        MeowsicRecommendationEngine.init(appContext)
        YouTubeAccountManager.init(appContext)
        viewModelScope.launch {
            MeowsicFeedQualityFilter.loaded.await()
            MeowsicRecommendationEngine.loaded.await()
            YouTubeAccountManager.accountState.map { it.homeScope() }.distinctUntilChanged().collectLatest { user ->
                initialized = false
                _isRefreshing.value = false
                refreshJob?.cancel()
                if (scope.isNotEmpty()) closeCollectionSheet()
                scope = user
                feed.value = null
                sessions.value = emptyList()
                _sections.value = emptyList()
                _recents.value = emptyList()
                _isLoading.value = true
                val cached = MeowsicHomeDiskCache.loadSnapshot(appContext, user)
                if (cached != null) {
                    _sections.value = withContext(Dispatchers.Default) {
                        val taste = buildTaste(MeowsicRecommendationEngine.events.value, emptyList(), emptyList(), System.currentTimeMillis())
                        cached.ranked.mapNotNull { it.cleaned(taste) }
                    }
                }
                sessions.value = MeowsicHomeDiskCache.loadSessions(appContext, user)
                feed.value = cached ?: HomeSnapshot(user, 0, emptyList(), emptyList())
                initialized = true
                if (cached?.fresh(System.currentTimeMillis()) == true) _isLoading.value = false
                else refreshHomeFeed(forceShowLoader = false)
            }
        }
        viewModelScope.launch {
            val input = combine(library.filterNotNull(), MeowsicRecommendationEngine.events, profileTime) { lib, events, time ->
                lib to lib.profile(events, maxOf(time, System.currentTimeMillis()))
            }.flowOn(Dispatchers.Default)
            combine(input, feed, sessions, freeze) { (lib, taste), snapshot, generated, held ->
                if (snapshot == null) return@combine null
                val history = lib.recent(generated, YouTubeAccountManager.accountState.value, taste)
                val ranked = rankHome(snapshot.raw, taste, lib.localTracks)
                val rows = if (held) appendWhileBrowsing(_sections.value, ranked, taste) else ranked
                Triple(snapshot.scope, history, withRecents(rows, history))
            }.flowOn(Dispatchers.Default).filterNotNull().collect { (user, history, rows) ->
                if (scope == user && user == accountScope()) {
                    _recents.value = history
                    _sections.value = rows
                }
            }
        }
    }

    fun keepScrollPosition(held: Boolean) { freeze.value = held }

    fun markNotInterested(songId: String, artistName: String?) {
        MeowsicFeedQualityFilter.markNotInterested(songId, artistName)
        profileTime.value = System.currentTimeMillis()
    }

    fun ensureHomeFeedFresh() {
        if (!initialized || scope != accountScope()) return
        profileTime.value = System.currentTimeMillis()
        if (refreshJob?.isActive != true && feed.value?.fresh(profileTime.value) != true) {
            refreshHomeFeed(forceShowLoader = false)
        }
    }

    fun refreshHomeFeed(forceShowLoader: Boolean = true) {
        if (!initialized || scope != accountScope()) return
        refreshJob?.cancel()
        val user = scope
        _isRefreshing.value = forceShowLoader
        _isLoading.value = _sections.value.isEmpty()
        refreshJob = viewModelScope.launch {
            try {
                val first = optionalHomeSource { MeowsicHomeFeedClient.fetchHomeFeed() }
                    ?: HomeFeedPage(emptyList())
                if (user != accountScope()) return@launch
                val previous = feed.value?.raw.orEmpty()
                if (first.sections.isNotEmpty() && previous.isEmpty()) {
                    feed.value = HomeSnapshot(user, 0, first.sections, emptyList())
                }
                val lib = library.filterNotNull().first()
                val taste = withContext(Dispatchers.Default) {
                    lib.profile(MeowsicRecommendationEngine.events.value, System.currentTimeMillis())
                }
                val full = expandHome(first, taste)
                if (user != accountScope()) return@launch
                if (full.sections.isEmpty()) return@launch
                val raw = if (first.sections.isEmpty()) (previous + full.sections).distinctBy { it.key }
                    else full.sections
                val ranked = withContext(Dispatchers.Default) { rankHome(raw, taste, lib.localTracks) }
                if (ranked.isEmpty() || user != accountScope()) return@launch
                val snapshot = HomeSnapshot(user, System.currentTimeMillis(), raw, ranked)
                feed.value = snapshot
                MeowsicHomeDiskCache.saveSnapshot(appContext, snapshot)
            } finally {
                if (isActive && scope == user) {
                    _isRefreshing.value = false
                    _isLoading.value = false
                }
            }
        }
    }

    suspend fun session(item: HomeFeedItem.Collection): Pair<List<Song>, String>? {
        val user = scope
        if (user != accountScope()) return null
        val lib = library.filterNotNull().first()
        val key = item.source
        val songs = when {
            key == "favourites" -> lib.likes
            key.startsWith("local:") -> repository.observePlaylistSongs(key.substringAfter(':').toLongOrNull() ?: return null).first()
            item.queue.isNotEmpty() -> {
                withContext(Dispatchers.Default) {
                    val taste = lib.profile(MeowsicRecommendationEngine.events.value, System.currentTimeMillis())
                    item.queue.filter { taste.allowed(it) }.map { it.toSong() }
                }
            }
            else -> return null
        }
        if (songs.isEmpty() || user != accountScope()) return null
        if (item.queue.isEmpty()) return songs to key
        val source = "home:$user:${item.id.removePrefix("home:")}"
        val saved = MeowsicHomeDiskCache.rememberSession(appContext, user, item.copy(source = source))
        if (user != accountScope()) return null
        sessions.value = saved
        return songs to source
    }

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
                key = "home:${accountScope()}:$queryKey",
                options = COLLECTION_QUERY_OPTIONS
            ) {
                val fetched = if (collection.id.startsWith("VLRDAMVM")) {
                    val seed = Song(collection.id.removePrefix("VLRDAMVM"), collection.title,
                        collection.subtitle, collection.thumbnailUrl)
                    val lib = library.filterNotNull().first()
                    val profile = lib.profile(MeowsicRecommendationEngine.events.value, System.currentTimeMillis())
                    MeowsicHomeFeedClient.radio(seed).filter { profile.allowed(it) }.map { it.toSong() }
                } else MeowsicHomeFeedClient.collectionItems(collection.id, collection.thumbnailUrl).map { it.toSong() }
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
                key = "home:${accountScope()}:$artistKey",
                options = COLLECTION_QUERY_OPTIONS
            ) {
                val fetched = if (artist.id.startsWith("UC")) {
                    val browsed = MeowsicHomeFeedClient.collectionItems(artist.id, artist.avatarUrl).map { it.toSong() }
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

    companion object {
        private val COLLECTION_QUERY_OPTIONS = QueryOptions(
            staleTimeMs = 5 * 60_000L,
            gcTimeMs = 30 * 60_000L,
            retryCount = 2
        )
    }
}
