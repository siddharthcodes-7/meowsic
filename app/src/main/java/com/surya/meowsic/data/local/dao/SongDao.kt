package com.surya.meowsic.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.surya.meowsic.data.local.entities.SongEntity

/**
 * Non-destructive song upsert contract shared across DAOs so existing `songs` rows are updated
 * in-place instead of deleted/replaced, preventing SQLite ON DELETE CASCADE wipes.
 */
interface SafeSongDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongIfMissing(song: SongEntity): Long

    @Update
    suspend fun updateSongInternal(song: SongEntity)

    @Query("SELECT * FROM songs WHERE songId = :songId")
    suspend fun getSongById(songId: String): SongEntity?

    suspend fun safeUpsertSong(song: SongEntity) {
        if (insertSongIfMissing(song) == -1L) {
            val existing = getSongById(song.songId) ?: return
            updateSongInternal(
                existing.copy(
                    title = song.title.ifBlank { existing.title },
                    artist = song.artist.ifBlank { existing.artist },
                    thumbnailUrl = song.thumbnailUrl.ifBlank { existing.thumbnailUrl },
                    duration = song.duration.ifBlank { existing.duration },
                    durationMs = if (song.durationMs > 0L) song.durationMs else existing.durationMs
                )
            )
        }
    }
}

@Dao
interface SongDao : SafeSongDao {

    @Transaction
    suspend fun upsertSong(song: SongEntity) {
        safeUpsertSong(song)
    }

    @Transaction
    suspend fun upsertSongs(songs: List<SongEntity>) {
        songs.forEach { safeUpsertSong(it) }
    }
}
