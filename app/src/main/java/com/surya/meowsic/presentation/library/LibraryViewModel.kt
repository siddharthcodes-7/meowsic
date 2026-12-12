package com.surya.meowsic.presentation.library

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.cache.MeowsicQueryKeys
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.local.model.PlaylistMembershipRow
import com.surya.meowsic.data.local.model.PlaylistWithCount
import com.surya.meowsic.data.recommendation.InteractionType
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.data.recommendation.MeowsicRecommendationEngine
import com.surya.meowsic.data.repository.LibraryRepository
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    init {
        MeowsicFeedQualityFilter.init(application)
        MeowsicRecommendationEngine.init(application)
    }

    private val db = MeowsicDatabase.getInstance(application)
    private val repo = LibraryRepository(db)

    val likedSongs: StateFlow<List<Song>> = repo.observeLikedSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedCount: StateFlow<Int> = repo.observeLikedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val playlistsWithCount: StateFlow<List<PlaylistWithCount>> = repo.observePlaylistsWithCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistThumbnails: StateFlow<Map<Long, List<String>>> = repo.observePlaylistThumbnails()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playlistIdsBySong: StateFlow<Map<String, Set<String>>> =
        repo.observeAllPlaylistMemberships()
            .map { rows -> buildPlaylistIdsBySong(rows) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val songIdsInAnyPlaylist: StateFlow<Set<String>> =
        playlistIdsBySong
            .map { it.keys }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val nowLiked = repo.toggleLike(song)
            if (nowLiked) {
                MeowsicRecommendationEngine.recordEvent(song, InteractionType.LIKED)
            }
        }
    }

    fun isLiked(songId: String): Flow<Boolean> = repo.isLiked(songId)

    suspend fun createPlaylist(name: String, coverImagePath: String? = null): Long =
        repo.createPlaylist(name, coverImagePath)

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            repo.renamePlaylist(playlistId, name)
            MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.playlistDetail(playlistId.toString()))
        }
    }

    fun updatePlaylistCover(playlistId: Long, path: String?) {
        viewModelScope.launch {
            repo.updatePlaylistCover(playlistId, path)
            MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.playlistDetail(playlistId.toString()))
        }
    }

    fun deletePlaylist(playlistId: Long, context: Context) {
        viewModelScope.launch {
            repo.deletePlaylist(playlistId, context)
            MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.playlistDetail(playlistId.toString()))
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repo.addSongToPlaylist(playlistId, song)
            if (result) {
                MeowsicRecommendationEngine.recordEvent(song, InteractionType.ADDED_TO_PLAYLIST)
                MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.playlistDetail(playlistId.toString()))
            }
            onResult(result)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            repo.removeSongFromPlaylist(playlistId, songId)
            MeowsicQueryClient.invalidateQueries(MeowsicQueryKeys.playlistDetail(playlistId.toString()))
        }
    }
}

internal fun buildPlaylistIdsBySong(rows: List<PlaylistMembershipRow>): Map<String, Set<String>> =
    rows.groupBy({ it.songId }, { it.playlistId.toString() })
        .mapValues { it.value.toSet() }
