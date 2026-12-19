package com.surya.meowsic.data.recommendation

import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedItem.Artist
import com.surya.meowsic.data.home.HomeFeedItem.Collection
import com.surya.meowsic.data.home.HomeFeedItem.Track
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.home.HomeShelfLayout.*
import com.surya.meowsic.domain.Song
import java.time.Instant
import java.time.ZoneId

internal fun Song.homeTrack() = Track(id, title, artist, thumbnailUrl, duration = duration)

internal val HomeFeedItem.canonical: String get() = when (this) {
    is Artist -> "artist:$id"
    is Track -> "song:$id"
    is Collection -> "collection:" + id.removePrefix("VL")
}

private fun HomeFeedItem.credit() = when (this) {
    is Artist -> title
    is Track -> subtitle
    is Collection -> subtitle.split('•').map { it.trim() }.firstOrNull {
        it.isNotBlank() && it.lowercase() !in setOf("single", "ep", "album", "playlist", "mix", "radio") &&
            it.toIntOrNull() == null
    }.orEmpty()
}

internal fun MeowsicTasteProfile.allowed(item: HomeFeedItem): Boolean {
    if (item.id.isBlank() || item.title.isBlank() || item.id == "null") return false
    if (item is Track && !eligible(item.id)) return false
    if (item is Collection && (item.id == "VLLM" || item.id == "LM" ||
        item.title.equals("Liked Songs", true) || item.title.equals("Your Likes", true))) return false
    if (item is Collection && item.id.startsWith("home:") && item.queue.isEmpty()) return false
    if (item.subtitle.substringBefore('•').trim().lowercase() in setOf("podcast", "episode", "podcast episode")) return false
    return MeowsicFeedQualityFilter.isGenuineItem(item.id, item.title,
        if (item is Artist) item.title else item.subtitle, item.id.takeUnless { item is Track })
}

internal fun MeowsicTasteProfile.clean(item: HomeFeedItem): HomeFeedItem? {
    if (!allowed(item)) return null
    if (item !is Collection || item.queue.isEmpty()) return item
    val queue = item.queue.filter(::allowed).distinctBy { it.id }
    return item.copy(queue = queue).takeIf { queue.isNotEmpty() }
}

private data class Candidate(
    val media: HomeFeedItem, val shelf: HomeFeedSection, val artist: String,
    val score: Double, val adjacent: Boolean
) {
    val chart get() = shelf.key.startsWith("FEmusic_charts:") || chartTitle.containsMatchIn(shelf.title)
    val radio get() = shelf.key.startsWith("radio:")
}

private val chartTitle = Regex("trending|rising|charts|top songs|biggest hits|top 100", RegexOption.IGNORE_CASE)
private val artistMix = Regex("\\b(?:mix(?:es)?|supermix)\\b", RegexOption.IGNORE_CASE)
private val stationTitle = Regex("\\bradio\\b|\\bstation\\b", RegexOption.IGNORE_CASE)
private val popularTitle = Regex("popular|top albums|top singles|new releases", RegexOption.IGNORE_CASE)

internal fun normalizedScore(
    affinity: Double?, relatedness: Double?, momentum: Double?, context: Double?, freshness: Double
): Double {
    var weighted = .10 * freshness
    var total = .10
    fun include(value: Double?, weight: Double) {
        if (value != null) {
            weighted += value.coerceIn(0.0, 1.0) * weight
            total += weight
        }
    }
    include(affinity, .35)
    include(relatedness, .25)
    include(momentum, .15)
    include(context, .15)
    return weighted / total
}

private fun candidates(rows: List<HomeFeedSection>, taste: MeowsicTasteProfile): List<Candidate> {
    val artistIds = rows.flatMap { it.items }.filterIsInstance<Artist>().associate { it.id to artistKey(it.title) }
    val result = mutableListOf<Candidate>()
    for (shelf in rows) {
        if (!MeowsicFeedQualityFilter.isAllowedShelf(shelf.title)) continue
        val groups = shelf.items.groupBy { it::class }
        for (items in groups.values) items.forEachIndexed { index, media ->
            if (!taste.allowed(media)) return@forEachIndexed
            val artist = (media as? Track)?.artistId?.let(artistIds::get) ?: artistKey(media.credit())
            val known = taste.affinity[artist] ?: 0.0
            val rank = 1.0 - index.toDouble() / items.size
            val related = when {
                shelf.seed.isNotBlank() -> .65 + rank * .35
                media.id in taste.saved -> 1.0
                else -> null
            }
            val last = taste.recent[media.id]
            val fatigue = when {
                last == null -> 0.0
                taste.now - last < 2 * 3_600_000 -> .48
                taste.now - last < DAY -> .15
                else -> 0.0
            }
            val fresh = last == null && media.id !in taste.saved
            val score = normalizedScore(known.takeIf { taste.affinity.isNotEmpty() }, related,
                rank, taste.context[artist], if (fresh) 1.0 else 0.0) - fatigue -
                if (artist in taste.cooled) .30 else 0.0
            val discovery = fresh && known == 0.0 && related != null && artist !in taste.cooled && score >= .42
            result.add(Candidate(media, shelf, artist, score, discovery))
        }
    }
    return result.sortedByDescending { it.score }
}

// Reserve strong discoveries after the first column. Don't pull from the bottom of the score list.
private fun select(pool: List<Candidate>, limit: Int, discoveries: Int, cap: Int): List<Candidate> {
    val unique = pool.distinctBy { it.media.canonical }
    val pickedIds = mutableSetOf<String>()
    val picks = mutableListOf<Candidate>()
    val counts = mutableMapOf<String, Int>()
    val explore = unique.filter { it.adjacent }.take(discoveries)
    fun accept(c: Candidate, max: Int): Boolean {
        if (picks.size >= limit || c.media.canonical in pickedIds) return false
        val key = c.artist.ifBlank { c.media.canonical }
        if (counts.getOrDefault(key, 0) >= max) return false
        counts[key] = counts.getOrDefault(key, 0) + 1
        pickedIds.add(c.media.canonical)
        picks.add(c)
        return true
    }
    val known = unique.filterNot { it.adjacent }
    val primary = if (known.size >= 3 && discoveries > 0) known else unique
    for (c in primary) {
        if (picks.size == 3) break
        accept(c, 1)
    }
    var e = 0
    for (c in primary) {
        if (picks.size >= limit) break
        if ((picks.size == 4 || picks.size == 9 || discoveries > 2 && picks.size == 7) && e < explore.size) accept(explore[e++], cap)
        accept(c, cap)
    }
    for (c in unique) accept(c, cap)
    if (picks.size < minOf(3, limit)) for (c in unique) accept(c, 3)
    return picks
}

internal fun rankHome(
    raw: List<HomeFeedSection>, taste: MeowsicTasteProfile, local: List<Track> = emptyList()
): List<HomeFeedSection> {
    val library = HomeFeedSection("local", "Saved music", layout = SONG_LIST,
        items = local.take(60))
    val ranked = candidates(raw + library, taste)
    val songs = ranked.filter { it.media is Track }
    val albums = ranked.filter { (it.media as? Collection)?.isAlbum == true }
    val playlists = ranked.filter { (it.media as? Collection)?.isAlbum == false }
    val artists = ranked.filter { it.media is Artist && it.media.thumbnailUrl.isNotBlank() }
    val portraits = artists.associate { it.artist to it.media.thumbnailUrl }
    val shown = mutableSetOf<String>()
    val sections = mutableMapOf<String, HomeFeedSection>()
    fun add(key: String, title: String, layout: HomeShelfLayout, items: List<HomeFeedItem>,
            eyebrow: String? = null, art: String? = null) {
        val fresh = items.filter { shown.add(it.canonical) }
        if (fresh.isNotEmpty()) sections[key] = HomeFeedSection(key, title, eyebrow, art, layout = layout, items = fresh)
    }
    fun shelf(key: String, title: String, layout: HomeShelfLayout, pool: List<Candidate>,
              limit: Int = 10, explore: Int = 0, eyebrow: String? = null, art: String? = null) {
        val available = pool.filter { it.media.canonical !in shown }
        val picked = select(available, limit, explore, if (layout == SEED) limit else 2)
        add(key, title, layout, picked.map { it.media }, eyebrow, art)
    }

    val likedAlbums = songs.mapNotNull { candidate ->
        val track = candidate.media as Track
        if (track.id !in taste.saved || track.albumId.isBlank()) return@mapNotNull null
        val album = albums.firstOrNull { it.media.id == track.albumId }?.media
            ?: Collection(track.albumId, track.albumName, track.subtitle, track.thumbnailUrl, true)
        if (taste.allowed(album)) candidate.copy(media = album) else null
    }
    shelf("albums", "Albums featuring songs you like", CAROUSEL_PLAYLIST, likedAlbums)
    val trending = songs.filter { it.chart }
    val trackCount = songs.distinctBy { it.media.id }.size
    if (trackCount >= 6) shelf("trending", "Trending songs for you", SONG_LIST, trending,
        minOf(12, trackCount / 2), 3, "Rising tracks we think you'll like")
    shelf("start", "Start listening", SONG_LIST, songs, 12, 2, "Jump into a session based on your tastes")

    val mixQueues = mutableListOf<Set<String>>()
    fun session(label: String, name: String, pool: List<Candidate>, radio: Boolean): Collection? {
        val queue = pool.map { it.media as Track }.distinctBy { it.id }.take(24)
        if (queue.size < 3) return null
        val ids = queue.mapTo(mutableSetOf()) { it.id }
        if (mixQueues.any { it.intersect(ids).size > .6 * minOf(ids.size, it.size) }) return null
        mixQueues.add(ids)
        val credits = queue.map { it.subtitle.substringBefore(", ") }.distinctBy(::artistKey)
        val hero = portraits[artistKey(name)]
        val faces = if (hero == null) emptyList() else
            (listOf(hero) + credits.mapNotNull { portraits[artistKey(it)] }).distinct().take(3)
        val id = "home:" + (if (radio) "radio:" else "mix:") + artistKey(name)
        return Collection(id, label, credits.take(3).joinToString(", "),
            portraits[artistKey(name)] ?: queue.first().thumbnailUrl, queue = queue,
            portraits = faces, source = id)
    }
    val mixes = mutableListOf<Collection>()
    val stations = mutableListOf<Collection>()
    for (seed in taste.seeds.take(5)) {
        val name = seed.artist.substringBefore(", ")
        val key = artistKey(name)
        val neighbors = songs.filter { it.radio && artistKey(it.shelf.seed) == key }
        val group = taste.groups.firstOrNull { key in it }.orEmpty()
        val familiar = songs.filter { it.artist in group && !it.radio }
        val anchor = songs.filter { it.artist == key }.take(2)
        if (anchor.isNotEmpty()) {
            session("$name Mix", name, anchor + familiar + neighbors.take(3), false)?.let(mixes::add)
        }
        // Exclude the mix's first few tracks so the station opens with a different queue.
        val used = mixes.lastOrNull { it.id == "home:mix:$key" }?.queue?.map { it.id }.orEmpty()
        val distinct = neighbors.filterNot { it.media.id in used }
        session(name, name, if (distinct.size >= 3) distinct else neighbors, true)?.let(stations::add)
    }
    add("mixes", "To get you started", MIX, mixes)
    add("stations", "Recommended Stations", RADIO, stations)

    val year = Instant.ofEpochMilli(taste.now).atZone(ZoneId.systemDefault()).year
    shelf("throwback", "Throwback", EDITORIAL, (albums + playlists).filter {
        val released = (it.media as Collection).year
        released != null && released <= year - 10
    })
    val radioCards = playlists.filter { stationTitle.containsMatchIn(it.media.title) || stationTitle.containsMatchIn(it.shelf.title) }
    fun List<Candidate>.withFaces() = map { c ->
        val card = c.media as Collection
        val faces = card.subtitle.split(',', '•').mapNotNull { portraits[artistKey(it)] }.distinct().take(3)
        c.copy(media = card.copy(portraits = faces))
    }
    shelf("popular_radio", "Popular radio", RADIO,
        radioCards.filter { it.chart || popularTitle.containsMatchIn(it.shelf.title) }.withFaces())
    if (stations.isEmpty()) shelf("stations", "Recommended Stations", RADIO, radioCards.withFaces())
    if ("popular_radio" !in sections) {
        val chartStations = trending.distinctBy { it.artist }.mapNotNull { seed ->
            if (seed.artist.isBlank() || seed.artist in taste.cooled) return@mapNotNull null
            val pool = trending.filter { it.artist == seed.artist } +
                songs.filter { it.artist == seed.artist || artistKey(it.shelf.seed) == seed.artist }
            session(seed.media.credit(), seed.media.credit(), pool, true)
        }.take(6)
        add("popular_radio", "Popular radio", RADIO, chartStations)
    }
    val namedMixes = playlists.filter { artistMix.containsMatchIn(it.media.title) }
    if (mixes.isEmpty()) shelf("mixes", "To get you started", MIX, namedMixes, 3)
    shelf("topmix", "Your top mixes", MIX, namedMixes)
    shelf("hits", "Today's biggest hits", EDITORIAL, playlists.filter { it.chart })
    shelf("popular", "Popular albums and singles", TYPED, albums.filter {
        it.chart || popularTitle.containsMatchIn(it.shelf.title)
    }, 8)
    val artistSeeds = (taste.seeds.map { it.artist.substringBefore(", ") } + raw.mapNotNull {
        when {
            it.strapline.equals("More like", true) -> it.title
            it.title.startsWith("More like ", true) -> it.title.drop(10)
            else -> null
        }
    }).distinctBy(::artistKey)
    var slot = 0
    for (seed in artistSeeds) {
        if (slot == 3) break
        val name = artistKey(seed)
        val related = ranked.filter {
            it.media !is Track && (artistKey(it.shelf.seed) == name || it.artist == name ||
                it.shelf.title.equals("More like $seed", true) ||
                it.shelf.strapline.equals("More like", true) && it.shelf.title.equals(seed, true))
        }.filterNot { it.media is Artist && it.artist == name }
        val avatar = portraits[name] ?: related.firstNotNullOfOrNull { it.shelf.headerThumbnailUrl }
        shelf("seed$slot", seed, SEED, related, 8, art = avatar)
        if ("seed$slot" in sections) slot++
    }

    val feature = raw.firstOrNull { section ->
        artistKey(section.title) in taste.affinity && section.seed.isBlank() &&
            section.strapline.isNullOrBlank() && section.items.any { it is Collection }
    }
    if (feature != null && artistKey(feature.title) !in artistSeeds.map(::artistKey)) {
        shelf("feature", feature.title, TYPED, ranked.filter { it.shelf.key == feature.key }, 6)
    }
    val popularArtists = artists.filter { it.chart || popularTitle.containsMatchIn(it.shelf.title) }
    shelf("artists", "Popular artists", ARTISTS, popularArtists, 12)
    shelf("suggested", "Suggested artists", ARTISTS, artists, 12, 3)
    val special = (namedMixes + radioCards).mapTo(hashSetOf()) { it.media.canonical }
    val editorial = playlists.filterNot { it.media.canonical in special }
    shelf("recent", "Based on your recent listening", EDITORIAL, editorial.filter {
        it.shelf.title.contains("recent", true) || it.shelf.seed.isNotBlank()
    })
    shelf("different", "Try something else", EDITORIAL, editorial.filter {
        it.artist !in taste.affinity && it.artist !in taste.cooled &&
            (it.shelf.title.contains("discover", true) || it.shelf.title.contains("try", true))
    }, 8, 3)
    shelf("today", "Recommended for today", TYPED, ranked.filter { it.media is Collection }, 8)
    shelf("more", "More of what you like", EDITORIAL, editorial)
    if ("different" !in sections) shelf("different", "Try something else", TYPED,
        ranked.filter { it.media is Collection && it.artist !in taste.cooled }, 8, 3)
    return listOf("start", "albums", "mixes", "trending", "today", "stations", "popular",
        "seed0", "topmix", "more", "seed1", "feature", "throwback", "seed2", "artists", "popular_radio",
        "recent", "suggested", "hits", "different").mapNotNull(sections::get)
}
