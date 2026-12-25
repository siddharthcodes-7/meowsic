package com.surya.meowsic

import com.surya.meowsic.data.auth.YouTubeAccountInfo
import com.surya.meowsic.data.cache.HomeSnapshot
import com.surya.meowsic.data.cache.MeowsicHomeDiskCache
import com.surya.meowsic.data.home.*
import com.surya.meowsic.data.home.HomeFeedItem.Track
import com.surya.meowsic.data.home.HomeFeedItem.Collection
import com.surya.meowsic.data.home.HomeShelfLayout.*
import com.surya.meowsic.data.local.dao.CollectionRecord
import com.surya.meowsic.data.recommendation.*
import com.surya.meowsic.data.recommendation.InteractionType.*
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.home.*
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class HomeRankingTest {
    private val now = Instant.parse("2026-12-22T02:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun track(i: Int, name: String = "Artist $i") = Track("id$i", "Song $i", name, "cover$i")
    private fun event(song: Track, type: InteractionType, ago: Long = 0, chosen: Boolean = false) =
        TrackInteraction(song.id, song.title, song.subtitle, song.thumbnailUrl, type, 100, now - ago,
            120000L, "local:5", chosen, "MANUAL", timeBucket(now - ago, zone))
    private fun taste(vararg events: TrackInteraction) = buildTaste(events.toList(), emptyList(), emptyList(), now, zone)
    private fun row(key: String, items: List<HomeFeedItem>, seed: String = "") =
        HomeFeedSection(key, key, layout = SONG_LIST, items = items, seed = seed)

    @After fun cleanup() {
        MeowsicFeedQualityFilter.clearInMemoryForTest()
        MeowsicRecommendationEngine.clearInMemoryForTest()
    }

    @Test fun thresholdsUseBothSkipConditionsAndOneListeningOutcome() {
        assertEquals(SKIPPED_EARLY, outcome(14_999, 120_000, Transition.MANUAL))
        assertEquals(PLAYED, outcome(15_000, 120_000, Transition.MANUAL))
        assertEquals(PLAYED, outcome(10_000, 50_000, Transition.MANUAL))
        assertEquals(SHORT_UNKNOWN, outcome(10_000, 0, Transition.MANUAL))
        assertEquals(PLAYED, outcome(5_000, 120_000, Transition.AUTOMATIC))
        assertEquals(PARTIAL, outcome(30_000, 120_000, Transition.MANUAL))
        assertEquals(STRONG, outcome(90_000, 360_000, Transition.MANUAL))
        assertEquals(COMPLETED, outcome(90_000, 120_000, Transition.MANUAL))
        assertEquals(.5, decay(14 * DAY), 1e-8)
        assertEquals(.25, decay(28 * DAY), 1e-8)
        assertEquals(1.0, decay(-1), 1e-8)
    }

    @Test fun seekAndPausedWallTimeNeverCountAsListeningAndCallbacksDoNotDoubleCount() {
        val rows = mutableListOf<TrackInteraction>()
        val session = MusicSession(rows::add)
        fun tick(ms: Long, playing: Boolean, ended: Boolean = false) =
            session.sample(track(1).toSong(), playing, 180_000, "local:5", ms, now + ms, ended)
        tick(0, true)
        tick(4_000, false)
        tick(90_000, false)
        tick(120_000, true)
        tick(124_000, false, ended = true)
        tick(124_000, false, ended = true)
        assertEquals(8, rows.single().listenDurationSec)
        assertEquals(PLAYED, rows.single().type)
        assertEquals("local:5", rows.single().source)
    }

    @Test fun failedSwitchAndPodcastTransitionsNeverProduceSkips() {
        val rows = mutableListOf<TrackInteraction>()
        val session = MusicSession(rows::add)
        session.sample(track(1).toSong(), true, 90_000, null, 0, now)
        session.sample(track(1).toSong(), false, 90_000, null, 3_000, now + 3000, error = true)
        session.requestedNext()
        session.sample(track(2).toSong(), true, 90_000, null, 6_000, now + 6000)
        session.sample(null, true, 0, null, 8_000, now + 8000)
        session.sample(null, true, 0, null, 30_000, now + 30000)
        assertEquals(listOf(PLAYED, PLAYED), rows.map { it.type })
        assertEquals(3, rows.first().listenDurationSec)
    }

    @Test fun manualNextAndCheckpointsPersistOncePerPlay() {
        val engine = MeowsicRecommendationEngine
        val session = engine.playback
        session.sample(track(1).toSong(), true, 120_000, null, 0, now)
        session.requestedNext()
        session.sample(track(2).toSong(), true, 120_000, null, 5_000, now + 5000)
        session.sample(track(2).toSong(), true, 120_000, null, 36_000, now + 36000)
        session.sample(track(2).toSong(), true, 120_000, null, 100_000, now + 100000)
        session.sample(null, false, 0, null, 105_000, now + 105000, stop = true)
        val rows = engine.events.value
        assertEquals(listOf(COMPLETED, SKIPPED_EARLY), rows.map { it.type })
        assertEquals(rows, engine.decode(engine.encode(rows)))
        val old = """[{"id":"a","t":"A","a":"Artist","ts":100,"ty":"SKIPPED_EARLY"}]"""
        assertEquals(SHORT_UNKNOWN, engine.decode(old).single().type)
    }

    @Test fun skipExpiresAndAnExplicitSaveBeatsAShortSwitch() {
        val song = track(3)
        assertFalse(taste(event(song, SKIPPED_EARLY, 7 * DAY - 1)).eligible(song.id))
        assertTrue(taste(event(song, SKIPPED_EARLY, 7 * DAY)).eligible(song.id))
        assertTrue(taste(event(song, SKIPPED_EARLY, 2 * DAY)).cooled.isEmpty())
        val events = listOf(event(song, SKIPPED_EARLY), event(song, LIKED, 2000))
        val profile = buildTaste(events, listOf(song.toSong(), song.toSong()), emptyList(), now)
        assertTrue(profile.eligible(song.id))
        assertTrue(profile.recent.isEmpty())
        assertFalse(taste(*events.toTypedArray()).eligible(song.id))
    }

    @Test fun repeatedSessionsBuildDistinctGroupsAndTimeContext() {
        val a = track(1, "இசை")
        val b = track(2, "సంగీతం")
        val c = track(3, "Solo")
        val profile = taste(event(a, COMPLETED, DAY), event(b, COMPLETED, DAY - 10_000),
            event(c, COMPLETED, DAY / 2), event(a, COMPLETED, 1000), event(b, COMPLETED))
        assertFalse(profile.cold)
        assertTrue(profile.groups.any { "இசை" in it && "సంగీతం" in it && "solo" !in it })
        assertEquals(2, profile.seeds.size)
        assertTrue("இசை" in profile.context)
        assertFalse("solo" in profile.context)
        assertEquals(3, timeBucket(Instant.parse("2026-12-21T18:31:00Z").toEpochMilli(), zone))
        assertEquals(0, timeBucket(now, zone))
    }

    @Test fun replayBonusIsIntentionalAndCappedAcrossMidnight() {
        val a = track(1)
        val b = track(2)
        val past = listOf(event(a, PARTIAL, 7 * 3600000L), event(a, PARTIAL, 5000, true),
            event(b, COMPLETED, 2000), event(b, COMPLETED, 1000))
        fun score(chosen: Boolean) = taste(*(past + event(a, PARTIAL, chosen = chosen)).toTypedArray()).affinity
        assertEquals(score(false), score(true))
        val auto = taste(event(a, PARTIAL, 5000), event(b, COMPLETED), event(a, PARTIAL))
        val manual = taste(event(a, PARTIAL, 5000), event(b, COMPLETED), event(a, PARTIAL, chosen = true))
        assertTrue(manual.affinity.getValue("artist 1") > auto.affinity.getValue("artist 1"))
        assertEquals(1.0, normalizedScore(null, null, null, null, 1.0), 1e-8)
    }

    @Test fun oldExplorationCouldReinsertTheOnlySkippedTrackEvenOnShortLists() {
        val inputs = (1..5).map { track(it) }
        val profile = taste(event(inputs.last(), SKIPPED_EARLY))
        // On this fixture the old bottom fifth has only one item, so shuffling cannot change the result.
        val previous = inputs.take(4) + inputs.takeLast(1)
        val proposed = rankHome(listOf(row("quick", inputs)), profile).first().items
        assertEquals(1, previous.count { !profile.eligible(it.id) })
        assertEquals(0, proposed.count { !profile.eligible(it.id) })
        assertTrue(rankHome(listOf(row("short", inputs.takeLast(1))), profile).isEmpty())
    }

    @Test fun pageIsStableAndDeduplicatesSongsAndBrowseIdAliasesAcrossSources() {
        val songs = (1..25).map { track(it, "Artist ${it % 8}") }
        val album = Collection("VLPL1", "Collection A", "Playlist", "")
        val rows = listOf(row("Home", songs + album), row("Trending songs", songs.reversed()),
            row("Continuation", listOf(album.copy(id = "PL1"))))
        val feed = rankHome(rows, taste())
        assertEquals(feed, rankHome(rows, taste()))
        val ids = feed.flatMap { it.items }.map { it.canonical }
        assertEquals(ids.distinct(), ids)
        assertEquals(1, ids.count { it == "collection:PL1" })
        assertTrue(feed.any { it.key == "trending" })
        for (shelf in feed.filter { it.layout == SONG_LIST }) {
            assertTrue(shelf.items.groupingBy { it.subtitle }.eachCount().values.all { it <= 2 })
            assertEquals(3, shelf.items.take(3).distinctBy { it.subtitle }.size)
        }
    }

    @Test fun tenKnownAndTwoRelevantDiscoveriesKeepFirstColumnFamiliar() {
        val familiar = (1..12).map { track(it) }
        val profile = buildTaste(emptyList(), familiar.map { it.toSong() }, emptyList(), now)
        val related = (20..28).map { track(it) }
        val feed = rankHome(listOf(row("library", familiar), row("radio:1", related, "Artist 1")), profile)
        val start = feed.first().items
        assertEquals(12, start.size)
        assertEquals(2, start.count { it in related })
        assertTrue(start.take(3).all { it in familiar })
        assertEquals(12, start.map { it.subtitle }.distinct().size)
    }

    @Test fun offlineLibraryAndRealRecentsHaveIndependentOrder() {
        val saved = track(1).toSong()
        val account = YouTubeAccountInfo(isLoggedIn = true, libraryId = "alice")
        val lib = HomeLibrary(listOf(saved), emptyList(), emptyList(), emptyMap(), listOf(
            CollectionRecord("favourites", lastPlayed = 5),
            CollectionRecord("album:a", "Real album", lastPlayed = 10),
            CollectionRecord("synced:bob:list", "Someone else's", lastPlayed = 15),
            CollectionRecord("local:999", "Deleted", lastPlayed = 50),
            CollectionRecord("album:b", "Never played", savedAt = 99)))
        val profile = lib.profile(emptyList(), now)
        val history = lib.recent(emptyList(), account, profile)
        assertEquals(listOf("Real album", "Favourite Songs"), history.map { it.title })
        assertEquals("1 song", history.last().subtitle)
        assertEquals(listOf("start", "recents"), withRecents(rankHome(emptyList(), profile, lib.localTracks), history).map { it.key })
        assertTrue(rankHome(emptyList(), taste()).isEmpty())
    }

    @Test fun cacheRoundTripsPlayTargetsAndRejectsOtherAccountsAndBlockedTracks() {
        val a = YouTubeAccountInfo(isLoggedIn = true, libraryId = "one")
        val tracks = (1..4).map { track(it).copy(isExplicit = true) }
        val mix = Collection("home:mix:a", "A Mix", "a", "cover", queue = tracks, portraits = listOf("a", "b", "c"))
        val ranked = listOf(row("mixes", listOf(mix)).copy(layout = MIX))
        val snapshot = HomeSnapshot(a.homeScope(), now, listOf(row("feed", tracks, "seed")), ranked)
        val text = MeowsicHomeDiskCache.encode(snapshot)
        assertTrue(snapshot.fresh(now + 29 * 60_000))
        assertFalse(snapshot.fresh(now + 30 * 60_000))
        assertEquals(snapshot, MeowsicHomeDiskCache.decode(text, a.homeScope()))
        assertNull(MeowsicHomeDiskCache.decode(text, a.copy(libraryId = "two").homeScope()))
        assertNull(MeowsicHomeDiskCache.decode(text, "guest"))
        MeowsicFeedQualityFilter.markNotInterested("id2")
        val cleaned = ranked.first().cleaned(taste(event(track(1), SKIPPED_EARLY)))
        assertEquals(listOf("id3", "id4"), (cleaned!!.items.single() as Collection).queue.map { it.id })
    }

    @Test fun retrievalFailureIsLocalButCancellationStillPropagates() = runBlocking {
        val good = async { optionalHomeSource { listOf("song") } }
        val failed = async { optionalHomeSource<String> { error("bad response") } }
        assertEquals(listOf("song"), good.await())
        assertNull(failed.await())
        val job = launch { optionalHomeSource { awaitCancellation() } }
        yield()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
    }

    @Test fun parserRejectsEpisodesAndUnavailableTracksAndKeepsAlbumAndArtistIds() {
        val client = MeowsicHomeFeedClient
        assertFalse(client.playableMusic(JSONObject("""{"isPlayable":false}""")))
        assertFalse(client.playableMusic(JSONObject("""{"videoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}""")))
        val data = JSONObject("""{"contents":[{"musicShelfRenderer":{
          "title":{"runs":[{"text":"Songs"}]},"contents":[{"musicResponsiveListItemRenderer":{
            "playlistItemData":{"videoId":"v"},"flexColumns":[
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}},
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[
                {"text":"Singer","navigationEndpoint":{"browseEndpoint":{"browseId":"UCa"}}},
                {"text":" • "},{"text":"Record","navigationEndpoint":{"browseEndpoint":{"browseId":"MPREb_b"}}}
              ]}}}
            ]
          }}]}}]}""")
        val track = client.parseShelvesFromSectionList(data, 0).single().items.single() as Track
        assertEquals("UCa", track.artistId)
        assertEquals("MPREb_b", track.albumId)
        val profile = buildTaste(emptyList(), listOf(track.toSong()), emptyList(), now)
        val feed = rankHome(listOf(row("music", listOf(track))), profile)
        assertEquals("Record", feed.single { it.key == "albums" }.items.single().title)
    }

    @Test fun failedNextDoesNotPenalizeThePreviousSongAndASeekIsNotASkip() {
        val rows = mutableListOf<TrackInteraction>()
        val session = MusicSession(rows::add)
        session.sample(track(1).toSong(), true, 120_000, null, 0, now)
        session.requestedNext()
        session.sample(track(2).toSong(), false, 0, null, 3000, now + 3000, error = true)
        session.sample(track(3).toSong(), true, 120_000, null, 5000, now + 5000)
        session.seek()
        session.requestedNext()
        session.sample(track(4).toSong(), true, 120_000, null, 8000, now + 8000)
        assertEquals(listOf("id1", "id3"), rows.map { it.songId })
        assertTrue(rows.all { it.type == PLAYED })
    }

    @Test fun aDeliberateSameTrackRestartCreatesAnotherPlayWithoutCountingARetry() {
        val rows = mutableListOf<TrackInteraction>()
        val session = MusicSession(rows::add)
        val song = track(1).toSong()
        session.sample(song, true, 80_000, null, 0, now)
        session.transition(song.id)
        session.sample(song, true, 80_000, null, 20_000, now + 20_000)
        session.requested(song.id)
        session.transition(song.id)
        session.sample(song, true, 80_000, null, 40_000, now + 40_000)
        session.sample(null, false, 0, null, 80_000, now + 80_000, stop = true)
        assertEquals(listOf(40, 40), rows.map { it.listenDurationSec })
        assertTrue(rows.last().chosen)
    }

    @Test fun chartPlaylistExpansionOnlyRunsForARealChartWithoutSongRows() {
        val top = Collection("VLPL1", "Top Songs India", "Playlist", "art")
        val rows = listOf(row("charts", listOf(top)))
        assertEquals(top, chartPlaylist(rows))
        assertNull(chartPlaylist(rows + row("track", listOf(track(1)))))
        assertNull(chartPlaylist(listOf(row("charts", listOf(top.copy(title = "Other"))))))
        assertTrue(rankHome(listOf(row("general", listOf(track(1), track(2)))), taste())
            .none { it.key == "trending" })
    }

    @Test fun generatedMixAndRadioHaveDifferentQueuesAndSurviveCacheWithActualPlaybackOrder() {
        val anchor = track(1, "Seed")
        val profile = buildTaste(emptyList(), listOf(anchor.toSong()), emptyList(), now)
        val tracks = (1..16).map { if (it <= 3) track(it, "Seed") else track(it) }
        val input = listOf(row("radio:1", tracks, "Seed"), row("home", tracks.take(3)))
        val ranked = rankHome(input, profile)
        val card = ranked.first { it.key == "mixes" }.items.single() as Collection
        val station = ranked.first { it.key == "stations" }.items.single() as Collection
        assertTrue(card.queue.size >= 3)
        assertTrue(station.queue.size >= 3)
        assertTrue(card.queue.intersect(station.queue.toSet()).isEmpty())
        val snapshot = HomeSnapshot("guest", now, input, ranked)
        val restored = MeowsicHomeDiskCache.decode(MeowsicHomeDiskCache.encode(snapshot), "guest")!!
        assertEquals(ranked, restored.ranked)
        val history = HomeLibrary(emptyList(), emptyList(), emptyList(), emptyMap(),
            listOf(CollectionRecord("home:guest:mix:seed", lastPlayed = now)))
            .recent(listOf(card.copy(source = "home:guest:mix:seed")), YouTubeAccountInfo(), profile)
        assertEquals(card.queue.map { it.id }, history.single().queue.map { it.id })
    }

    @Test fun actualAlbumMembershipWorksOfflineAndEmptyQueuesDoNotReplacePlayback() {
        val saved = track(8)
        val lib = HomeLibrary(listOf(saved.toSong()), emptyList(), emptyList(), emptyMap(),
            listOf(CollectionRecord("album:MPREb_a", "Real record", trackIds = "id8,id9")))
        val app = rankHome(emptyList(), lib.profile(emptyList(), now), lib.localTracks)
        assertEquals("Real record", app.single { it.key == "albums" }.items.single().title)
        val hidden = taste(event(saved, SKIPPED_EARLY))
        val empty = Collection("home:mix:t", "A Mix", "Artist", "art", queue = listOf(saved))
        assertNull(hidden.clean(empty))
        assertNull(hidden.clean(empty.copy(queue = emptyList())))
    }

    @Test fun artistDiversityImprovesAgainstLegacyFourPlusOneOrderingOnTheSameTracks() {
        val tracks = (1..24).map { track(it, if (it <= 12) "Seed" else "Artist $it") }
        val fixture = listOf(row("Home", tracks))
        val profile = buildTaste(emptyList(), listOf(track(99, "Seed").toSong()), emptyList(), now)
        val proposed = rankHome(fixture, profile).first().items.map { it.subtitle }
        // The old policy took four top affinity songs, then one shuffled tail song.
        val ordered = tracks.sortedByDescending { it.subtitle == "Seed" }
        val split = (ordered.size * .8).toInt()
        val tail = ordered.drop(split).shuffled(kotlin.random.Random(42))
        val previous = ordered.take(split).chunked(4).flatMapIndexed { i, four ->
            four + listOfNotNull(tail.getOrNull(i))
        }.take(12).map { it.subtitle }
        assertEquals(3, previous.distinct().size)
        assertEquals(12, proposed.size)
        assertTrue(proposed.distinct().size >= 11)
        assertTrue(proposed.count { it == "Seed" } <= 2)
    }

    @Test fun backgroundRefreshAppendsNewShelvesWithoutMovingTheVisibleOnes() {
        val current = listOf(row("start", listOf(track(2), track(1), track(5))))
        val fresh = listOf(row("trending", listOf(track(2), track(4))), row("start", listOf(track(3))))
        val result = appendWhileBrowsing(current, fresh, taste(event(track(5), SKIPPED_EARLY)))
        assertEquals(listOf("start", "trending"), result.map { it.key })
        assertEquals(listOf("id2", "id1", "id4"), result.flatMap { it.items }.map { it.id })
    }

    @Test fun albumTypeAndEraRequireEvidenceAndTheLayoutOrderIsStable() {
        val items = listOf(
            Collection("MPREb_1", "Then", "Album • A • 2000", "", isAlbum = true, year = 2000),
            Collection("MPREb_2", "Old classics", "Album • B", "", isAlbum = true),
            Collection("VLmix", "Chill Mix", "Playlist • A", ""),
            Collection("VLhits", "Today's chart", "Playlist • B", ""),
            Collection("VLLM", "Account songs", "", ""))
        val feed = rankHome(listOf(row("music", items.take(3) + items.last()),
            row("FEmusic_charts:hits", listOf(items[3]))), taste())
        assertEquals(listOf("mixes", "today", "throwback", "hits"), feed.map { it.key })
        assertEquals("Then", feed.single { it.key == "throwback" }.items.single().title)
        assertTrue(feed.none { it.items.any { card -> card.id == "VLLM" } })
    }
}
