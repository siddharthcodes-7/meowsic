package com.surya.meowsic.data.local.database

import android.content.Context
import androidx.room.Database
import com.surya.meowsic.data.local.dao.CollectionDao
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.dao.ListeningDay
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.surya.meowsic.data.local.dao.LikedSongDao
import com.surya.meowsic.data.local.dao.PlaylistDao
import com.surya.meowsic.data.local.dao.SongDao
import com.surya.meowsic.data.local.entities.LikedSongEntity
import com.surya.meowsic.data.local.entities.PlaylistEntity
import com.surya.meowsic.data.local.entities.PlaylistSongEntity
import com.surya.meowsic.data.local.entities.SongEntity

@Database(
    entities = [
        SongEntity::class,
        LikedSongEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        CollectionRecord::class,
        ListeningDay::class
    ],
    version = 3,
    exportSchema = true
)
abstract class MeowsicDatabase : RoomDatabase() {

    abstract fun collectionDao(): CollectionDao
    abstract fun songDao(): SongDao
    abstract fun likedSongDao(): LikedSongDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        private const val DATABASE_NAME = "meowsic.db"

        /**
         * Non-destructive migration converting playlist_songs from a surrogate auto-generated primary
         * key to a true Many-to-Many composite primary key (playlistId, songId) while preserving 100%
         * of existing songs, liked_songs, playlists, custom cover paths, and playlist memberships.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_songs_new` (
                        `playlistId` INTEGER NOT NULL,
                        `songId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `songId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`songId`) REFERENCES `songs`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `playlist_songs_new` (`playlistId`, `songId`, `position`, `addedAt`)
                    SELECT ps.`playlistId`, ps.`songId`, ps.`position`, ps.`addedAt`
                    FROM `playlist_songs` ps
                    INNER JOIN `playlists` p ON p.`id` = ps.`playlistId`
                    INNER JOIN `songs` s ON s.`songId` = ps.`songId`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `playlist_songs`")
                db.execSQL("ALTER TABLE `playlist_songs_new` RENAME TO `playlist_songs`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE collections (
                        'key' TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL,
                        artwork TEXT NOT NULL, creator TEXT NOT NULL, savedAt INTEGER NOT NULL,
                        lastPlayed INTEGER NOT NULL, pinnedAt INTEGER NOT NULL, trackIds TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE listening (
                        day INTEGER NOT NULL, mediaId TEXT NOT NULL, title TEXT NOT NULL,
                        artist TEXT NOT NULL, artwork TEXT NOT NULL, elapsed INTEGER NOT NULL,
                        plays INTEGER NOT NULL, PRIMARY KEY(day, mediaId)
                    )
                """.trimIndent())
            }
        }

        @Volatile
        private var INSTANCE: MeowsicDatabase? = null

        fun getInstance(context: Context): MeowsicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): MeowsicDatabase {
            return Room.databaseBuilder(
                context,
                MeowsicDatabase::class.java,
                DATABASE_NAME
            )
            // No fallbackToDestructiveMigration - all schema changes use explicit non-destructive Migrations
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
        }
    }
}
