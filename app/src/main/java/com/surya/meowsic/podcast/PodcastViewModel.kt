package com.surya.meowsic.podcast

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PodcastTab {
    DISCOVER,
    FAVOURITES,
}

data class PodcastUiState(
    val activeTab: PodcastTab = PodcastTab.DISCOVER,
    val isLoadingFeed: Boolean = true,
    val isRefreshingFeed: Boolean = false,
    val feedError: String? = null,
    val shelves: List<PodcastShelf> = emptyList(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSearching: Boolean = false,
    val searchResult: PodcastSearchResult = PodcastSearchResult(),
    val recentSearches: List<String> = emptyList(),
    val favouriteShows: List<PodcastShow> = emptyList(),
    val favouriteEpisodes: List<PodcastEpisode> = emptyList(),
    val selectedShowDetail: PodcastShowDetail? = null,
    val isLoadingShowDetail: Boolean = false,
)

class PodcastViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = PodcastStorage(application)

    private val _uiState = MutableStateFlow(
        PodcastUiState(
            recentSearches = storage.getRecentSearches(),
            favouriteShows = storage.getFavouriteShows(),
            favouriteEpisodes = storage.getFavouriteEpisodes(),
        ),
    )
    val uiState: StateFlow<PodcastUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var feedJob: Job? = null

    init {
        loadFeed()
    }

    fun selectTab(tab: PodcastTab) {
        _uiState.update { it.copy(activeTab = tab, isSearchActive = false) }
    }

    fun loadFeed(isRefresh: Boolean = false) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isLoadingFeed = !isRefresh && current.shelves.isEmpty(),
                    isRefreshingFeed = isRefresh,
                    feedError = if (current.shelves.isEmpty()) null else current.feedError,
                )
            }
            val shelves = PodcastRepository.fetchPodcastHomeFeed()
            _uiState.update { current ->
                current.copy(
                    isLoadingFeed = false,
                    isRefreshingFeed = false,
                    shelves = if (shelves.isNotEmpty()) shelves else current.shelves,
                    feedError = if (shelves.isEmpty() && current.shelves.isEmpty()) {
                        "Couldn't load podcasts right now. Pull to retry."
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun refreshFeed() {
        loadFeed(isRefresh = true)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query, isSearchActive = true) }
        searchJob?.cancel()

        if (query.isBlank()) {
            _uiState.update { it.copy(isSearching = false, searchResult = PodcastSearchResult()) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(350)
            executeSearch(query)
        }
    }

    fun submitSearch(query: String = _uiState.value.searchQuery) {
        val clean = query.trim()
        if (clean.isBlank()) return
        searchJob?.cancel()
        val updatedRecents = storage.addRecentSearch(clean)
        _uiState.update {
            it.copy(
                searchQuery = clean,
                isSearchActive = true,
                recentSearches = updatedRecents,
            )
        }
        searchJob = viewModelScope.launch {
            executeSearch(clean)
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                isSearchActive = false,
                isSearching = false,
                searchResult = PodcastSearchResult(),
            )
        }
    }

    fun removeRecentSearch(query: String) {
        val updated = storage.removeRecentSearch(query)
        _uiState.update { it.copy(recentSearches = updated) }
    }

    private suspend fun executeSearch(query: String) {
        _uiState.update { it.copy(isSearching = true) }
        val result = PodcastRepository.searchPodcasts(query)
        _uiState.update {
            it.copy(
                isSearching = false,
                searchResult = result,
            )
        }
    }

    fun openShow(show: PodcastShow) {
        _uiState.update {
            it.copy(
                selectedShowDetail = PodcastShowDetail(show = show),
                isLoadingShowDetail = true,
            )
        }
        viewModelScope.launch {
            val detail = PodcastRepository.fetchShowDetail(show)
            _uiState.update { current ->
                // Guard against stale async result overwriting a closed or switched show
                if (current.selectedShowDetail?.show?.browseId == show.browseId) {
                    current.copy(
                        selectedShowDetail = detail,
                        isLoadingShowDetail = false,
                    )
                } else {
                    current
                }
            }
        }
    }

    fun closeShowDetail() {
        _uiState.update { it.copy(selectedShowDetail = null, isLoadingShowDetail = false) }
    }

    fun toggleFavouriteShow(show: PodcastShow) {
        val current = _uiState.value.favouriteShows
        val exists = current.any { it.browseId == show.browseId }
        val updated = if (exists) {
            current.filterNot { it.browseId == show.browseId }
        } else {
            listOf(show) + current
        }
        storage.saveFavouriteShows(updated)
        _uiState.update { it.copy(favouriteShows = updated) }
    }

    fun toggleFavouriteEpisode(episode: PodcastEpisode) {
        val current = _uiState.value.favouriteEpisodes
        val exists = current.any { it.videoId == episode.videoId }
        val updated = if (exists) {
            current.filterNot { it.videoId == episode.videoId }
        } else {
            listOf(episode) + current
        }
        storage.saveFavouriteEpisodes(updated)
        _uiState.update { it.copy(favouriteEpisodes = updated) }
    }
}
