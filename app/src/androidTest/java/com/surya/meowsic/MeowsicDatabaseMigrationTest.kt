package com.surya.meowsic

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.local.entities.PlaylistEntity
import com.surya.meowsic.data.local.entities.SongEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.local.dao.ListeningDay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MeowsicDatabaseMigrationTest {

    private val testDbName = "meowsic_migration_test.db"
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun migrate1To3_preservesAllPlaylistsCoversLikedSongsAndPlaylistMemberships() = runBlocking {
        createVersion1DatabaseWithSampleData()

        val db = Room.databaseBuilder(context, MeowsicDatabase::class.java, testDbName)
            .addMigrations(MeowsicDatabase.MIGRATION_1_2, MeowsicDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val playlistA = db.playlistDao().getPlaylistById(1L)
            val playlistB = db.playlistDao().getPlaylistById(2L)
            assertEquals("Playlist A", playlistA?.name)
            assertEquals("/data/covers/cover_1.jpg", playlistA?.coverImagePath)
            assertEquals("Playlist B", playlistB?.name)

            val songsA = db.playlistDao().getPlaylistSongsDirect(1L)
            val songsB = db.playlistDao().getPlaylistSongsDirect(2L)
            assertEquals(listOf("song_1", "song_2"), songsA.map { it.songId })
            assertEquals(listOf("song_1"), songsB.map { it.songId })
            assertTrue(db.likedSongDao().isLikedDirect("song_1"))
        } finally {
            db.close()
        }
    }

    @Test
    fun likingAndAddingSameSongAcrossMultiplePlaylists_preservesAllMemberships() = runBlocking {
        var db = Room.databaseBuilder(context, MeowsicDatabase::class.java, testDbName)
            .addMigrations(MeowsicDatabase.MIGRATION_1_2, MeowsicDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val songX = SongEntity(
            songId = "yt_song_x",
            title = "Midnight Melody",
            artist = "Studio Artist",
            thumbnailUrl = "https://lh3.googleusercontent.com/sample=w544-h544-l90-rj",
            duration = "3:42",
            durationMs = 222_000L
        )

        val playlistAId: Long
        val playlistBId: Long
        try {
            playlistAId = db.playlistDao().insertPlaylist(PlaylistEntity(name = "Playlist A"))
            playlistBId = db.playlistDao().insertPlaylist(PlaylistEntity(name = "Playlist B"))

            // 1. Add Song X to Playlist A -> Like Song X -> Add Song X to Playlist B
            assertTrue(db.playlistDao().addSongToPlaylist(playlistAId, songX))
            db.likedSongDao().likeSong(songX.copy(duration = "", thumbnailUrl = ""))
            assertTrue(db.playlistDao().addSongToPlaylist(playlistBId, songX))

            assertTrue(db.playlistDao().isSongInPlaylistDirect(playlistAId, songX.songId))
            assertTrue(db.playlistDao().isSongInPlaylistDirect(playlistBId, songX.songId))
            assertTrue(db.likedSongDao().isLikedDirect(songX.songId))
        } finally {
            db.close()
        }

        // 2. Reopen database to verify persistence across restarts
        db = Room.databaseBuilder(context, MeowsicDatabase::class.java, testDbName)
            .addMigrations(MeowsicDatabase.MIGRATION_1_2, MeowsicDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            assertTrue(db.playlistDao().isSongInPlaylistDirect(playlistAId, songX.songId))
            assertTrue(db.playlistDao().isSongInPlaylistDirect(playlistBId, songX.songId))
            assertTrue(db.likedSongDao().isLikedDirect(songX.songId))
            assertEquals("3:42", db.songDao().getSongById(songX.songId)?.duration)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrate2To3_preservesMembersAndAggregatesPlayback() = runBlocking {
        createVersion1DatabaseWithSampleData()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) = error("Expected version 1 fixture")
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    MeowsicDatabase.MIGRATION_1_2.migrate(db)
                }
            }).build()
        FrameworkSQLiteOpenHelperFactory().create(configuration).use { it.writableDatabase }
        val db = Room.databaseBuilder(context, MeowsicDatabase::class.java, testDbName)
            .addMigrations(MeowsicDatabase.MIGRATION_1_2, MeowsicDatabase.MIGRATION_2_3)
            .allowMainThreadQueries().build()
        try {
            assertTrue(db.likedSongDao().isLikedDirect("song_1"))
            assertEquals(listOf("song_1", "song_2"), db.playlistDao().getPlaylistSongsDirect(1).map { it.songId })
            val dao = db.collectionDao()
            val entry = CollectionRecord("album:test", "My album")
            dao.remember(entry, saved = true)
            dao.remember(CollectionRecord(entry.key), played = true, pin = true)
            val stored = requireNotNull(dao.get(entry.key))
            assertEquals("My album", stored.title)
            assertTrue(stored.savedAt > 0 && stored.pinnedAt > 0 && stored.lastPlayed > 0)
            val listen = ListeningDay(10, "song_1", "One", "Artist", "", 5000, 1)
            dao.add(listen)
            dao.add(listen.copy(plays = 0))
            dao.add(listen.copy(day = 17))
            assertEquals(listen.copy(elapsed = 10000), dao.week(10).first().single())
        } finally {
            db.close()
        }
    }

    private fun createVersion1DatabaseWithSampleData() {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `songs` (`songId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `thumbnailUrl` TEXT NOT NULL, `duration` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, PRIMARY KEY(`songId`))"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `liked_songs` (`songId` TEXT NOT NULL, `likedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`), FOREIGN KEY(`songId`) REFERENCES `songs`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_liked_songs_songId` ON `liked_songs` (`songId`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `coverImagePath` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `playlist_songs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `songId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`songId`) REFERENCES `songs`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_songs_playlistId_songId` ON `playlist_songs` (`playlistId`, `songId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")

                    db.execSQL("INSERT INTO `songs` VALUES ('song_1', 'Track One', 'Artist One', 'https://example.com/1.jpg', '3:00', 180000)")
                    db.execSQL("INSERT INTO `songs` VALUES ('song_2', 'Track Two', 'Artist Two', 'https://example.com/2.jpg', '2:45', 165000)")
                    db.execSQL("INSERT INTO `liked_songs` VALUES ('song_1', 1000)")
                    db.execSQL("INSERT INTO `playlists` VALUES (1, 'Playlist A', '/data/covers/cover_1.jpg', 100, 200)")
                    db.execSQL("INSERT INTO `playlists` VALUES (2, 'Playlist B', NULL, 100, 200)")
                    db.execSQL("INSERT INTO `playlist_songs` VALUES (1, 1, 'song_1', 0, 100)")
                    db.execSQL("INSERT INTO `playlist_songs` VALUES (2, 1, 'song_2', 1, 101)")
                    db.execSQL("INSERT INTO `playlist_songs` VALUES (3, 2, 'song_1', 0, 102)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
            helper.writableDatabase
        }
    }
}
