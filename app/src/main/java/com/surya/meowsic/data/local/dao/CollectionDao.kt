package com.surya.meowsic.data.local.dao

import androidx.room.*
import com.surya.meowsic.data.local.entities.SongEntity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "collections")
data class CollectionRecord(
    @PrimaryKey val key: String,
    val title: String = "",
    val artwork: String = "",
    val creator: String = "",
    val savedAt: Long = 0,
    val lastPlayed: Long = 0,
    val pinnedAt: Long = 0,
    val trackIds: String = ""
) {
    val kind get() = key.substringBefore(':')
    val id get() = key.substringAfterLast(':')
    val ids get() = trackIds.split(',').filter(String::isNotEmpty)
}

@Entity(tableName = "listening", primaryKeys = ["day", "mediaId"])
data class ListeningDay(
    val day: Long,
    val mediaId: String,
    val title: String,
    val artist: String,
    val artwork: String,
    val elapsed: Long,
    val plays: Int
)

@Dao
abstract class CollectionDao {
    @Query("""SELECT s.* FROM songs s
        JOIN playlist_songs p ON p.songId = s.songId
        GROUP BY s.songId ORDER BY MAX(p.addedAt) DESC""")
    abstract fun playlistMusicForHome(): Flow<List<SongEntity>>

    @Query("SELECT * FROM collections")
    abstract fun observe(): Flow<List<CollectionRecord>>

    @Query("SELECT * FROM collections WHERE `key` = :key")
    abstract suspend fun get(key: String): CollectionRecord?

    @Upsert
    abstract suspend fun store(row: CollectionRecord)

    @Query("DELETE FROM collections WHERE `key` = :key")
    abstract suspend fun delete(key: String)

    @Transaction
    open suspend fun remember(
        item: CollectionRecord,
        saved: Boolean? = null,
        played: Boolean = false,
        pin: Boolean? = null
    ) {
        val existing = get(item.key)
        val old = existing ?: item
        val now = System.currentTimeMillis()
        val updated = item.copy(
            title = item.title.ifBlank { old.title },
            artwork = item.artwork.ifBlank { old.artwork },
            creator = item.creator.ifBlank { old.creator },
            trackIds = item.trackIds.ifBlank { old.trackIds },
            savedAt = when (saved) {
                true -> old.savedAt.takeIf { it > 0 } ?: now
                false -> 0
                null -> old.savedAt
            },
            lastPlayed = if (played) now else old.lastPlayed,
            pinnedAt = when {
                pin == true -> now
                pin == false || saved == false -> 0
                else -> old.pinnedAt
            }
        )
        if (existing != updated) store(updated)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(row: ListeningDay): Long

    @Query("UPDATE listening SET elapsed = elapsed + :elapsed, plays = plays + :plays WHERE day = :day AND mediaId = :id")
    abstract suspend fun increment(day: Long, id: String, elapsed: Long, plays: Int)

    @Transaction
    open suspend fun add(row: ListeningDay) {
        if (insert(row) == -1L) increment(row.day, row.mediaId, row.elapsed, row.plays)
    }

    @Query("SELECT * FROM listening WHERE day >= :monday AND day < :monday + 7")
    abstract fun week(monday: Long): Flow<List<ListeningDay>>
}
