package com.surya.meowsic.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.surya.meowsic.ui.theme.LocalMeowsicMonochromeTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.surya.meowsic.data.recommendation.MeowsicFeedQualityFilter
import com.surya.meowsic.domain.Song
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme

object MeowsicFeedTokens {
    val Background: Color
        @Composable get() = MaterialTheme.colorScheme.background
    val CardPlaceholder: Color
        @Composable get() = Glass.flatFill(LocalMeowsicDarkTheme.current)
    val AccentGreen: Color
        @Composable get() = if (LocalMeowsicMonochromeTheme.current) {
            MaterialTheme.colorScheme.onSurface
        } else {
            Color(0xFF34D399)
        }
    val TextPrimary: Color
        @Composable get() = MaterialTheme.colorScheme.onBackground
    val TextSecondary: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val ExplicitBadgeBg: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
}

sealed interface MeowsicHomeSection {
    val key: String

    /** 1. Horizontally swipeable 3-row quick-start track columns ("Start listening") */
    data class QuickStartPager(
        override val key: String = "quick_start_pager",
        val eyebrow: String = "Jump into a session based on your tastes",
        val title: String = "Start listening",
        val tracks: List<TrackRowUi>
    ) : MeowsicHomeSection

    /** 2. 156dp square cards ("Artists you like", "Based on your recent listening", "Charts", "Throwback", etc.) */
    data class StandardCarousel(
        override val key: String,
        val title: String,
        val items: List<FeedCardUi>
    ) : MeowsicHomeSection

    /** 3. 114dp compact square cards ("Recents" + "Show all" + green checkmark badges) */
    data class CompactRecents(
        override val key: String = "compact_recents",
        val title: String = "Recents",
        val items: List<RecentCardUi>
    ) : MeowsicHomeSection

    /** 4. Vertical 3-row trending block ("Rising tracks we think you'll like" / "Trending songs for you") */
    data class TrendingTracks(
        override val key: String = "trending_tracks",
        val eyebrow: String = "Rising tracks we think you'll like",
        val title: String = "Trending songs for you",
        val tracks: List<TrackRowUi>
    ) : MeowsicHomeSection

    /** 5. 48dp circular artist avatar + "More like" + bold artist name + 156dp cards */
    data class MoreLikeArtist(
        override val key: String,
        val artistName: String,
        val artistAvatarUrl: String,
        val items: List<FeedCardUi>
    ) : MeowsicHomeSection

    /** 6. 148dp circular artist portraits with centered bold names ("Popular artists") */
    data class CircularArtists(
        override val key: String = "popular_artists",
        val title: String = "Popular artists",
        val artists: List<CircularArtistUi>
    ) : MeowsicHomeSection
}

data class FeedCardUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val typeLabel: String? = null,
    val showTitleBold: Boolean = true,
    val isAlbum: Boolean = false,
    val isTrack: Boolean = false,
    val onClick: () -> Unit = {}
)

data class RecentCardUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val showGreenCheck: Boolean = false,
    val song: Song? = null,
    val onClick: () -> Unit = {}
)

data class TrackRowUi(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val isExplicit: Boolean = false,
    val duration: String = "",
    val onClick: () -> Unit = {},
    val onMoreClick: () -> Unit = {}
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        duration = duration
    )
}

data class CircularArtistUi(
    val id: String,
    val name: String,
    val avatarUrl: String,
    val onClick: () -> Unit = {}
)

@Composable
fun MeowsicSmartCover(
    url: String,
    contentDescription: String,
    size: Dp,
    shape: Shape = RoundedCornerShape(6.dp),
    forceCrop: Boolean = false
) {
    val crispUrl = MeowsicFeedQualityFilter.crispSquareThumbnailUrl(url)
    val isSquareSource = forceCrop || MeowsicFeedQualityFilter.isOfficialSquareThumbnail(crispUrl)
    AsyncImage(
        model = crispUrl,
        contentDescription = contentDescription,
        contentScale = if (isSquareSource) ContentScale.Crop else ContentScale.Fit,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MeowsicFeedTokens.CardPlaceholder)
    )
}

@Composable
fun MeowsicHomeSectionRenderer(
    section: MeowsicHomeSection,
    onShowAllRecents: () -> Unit = {},
    onTrackClick: (TrackRowUi) -> Unit = { it.onClick() },
    onTrackMoreClick: (TrackRowUi) -> Unit = { it.onMoreClick() },
    onCardClick: (FeedCardUi) -> Unit = { it.onClick() },
    onRecentClick: (RecentCardUi) -> Unit = { it.onClick() },
    onArtistClick: (CircularArtistUi) -> Unit = { it.onClick() }
) {
    when (section) {
        is MeowsicHomeSection.QuickStartPager ->
            QuickStartPagerSection(section, onTrackClick, onTrackMoreClick)
        is MeowsicHomeSection.StandardCarousel ->
            StandardCarouselSection(section, onCardClick)
        is MeowsicHomeSection.CompactRecents ->
            CompactRecentsSection(section, onShowAllRecents, onRecentClick)
        is MeowsicHomeSection.TrendingTracks ->
            TrendingTracksSection(section, onTrackClick, onTrackMoreClick)
        is MeowsicHomeSection.MoreLikeArtist ->
            MoreLikeArtistSection(section, onCardClick)
        is MeowsicHomeSection.CircularArtists ->
            CircularArtistsSection(section, onArtistClick)
    }
}

@Composable
fun QuickStartPagerSection(
    section: MeowsicHomeSection.QuickStartPager,
    onTrackClick: (TrackRowUi) -> Unit = { it.onClick() },
    onTrackMoreClick: (TrackRowUi) -> Unit = { it.onMoreClick() }
) {
    if (section.tracks.isEmpty()) return
    val columns = section.tracks.chunked(3)
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = section.eyebrow,
                color = MeowsicFeedTokens.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = section.title,
                color = MeowsicFeedTokens.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = columns,
                key = { col -> col.firstOrNull()?.id ?: col.hashCode() },
                contentType = { "quick_picks_column" }
            ) { columnTracks ->
                Column(
                    modifier = Modifier.width(312.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    columnTracks.forEach { track ->
                        CompactTrackRow(
                            track = track,
                            horizontalPadding = 0.dp,
                            onClick = { onTrackClick(track) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StandardCarouselSection(
    section: MeowsicHomeSection.StandardCarousel,
    onCardClick: (FeedCardUi) -> Unit = { it.onClick() }
) {
    if (section.items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = section.title,
            color = MeowsicFeedTokens.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = section.items,
                key = { it.id },
                contentType = { "carousel_card" }
            ) { card ->
                StandardFeedCard(card = card, onClick = { onCardClick(card) })
            }
        }
    }
}

@Composable
private fun StandardFeedCard(
    card: FeedCardUi,
    onClick: () -> Unit = card.onClick
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick)
    ) {
        MeowsicSmartCover(
            url = card.thumbnailUrl,
            contentDescription = card.title,
            size = 156.dp,
            shape = RoundedCornerShape(6.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (!card.typeLabel.isNullOrBlank()) {
            Text(
                text = card.typeLabel,
                color = MeowsicFeedTokens.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        if (card.showTitleBold && card.title.isNotBlank()) {
            Text(
                text = card.title,
                color = MeowsicFeedTokens.TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (card.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.subtitle,
                    color = MeowsicFeedTokens.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = card.subtitle.ifBlank { card.title },
                color = MeowsicFeedTokens.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CompactRecentsSection(
    section: MeowsicHomeSection.CompactRecents,
    onShowAllClick: () -> Unit,
    onRecentClick: (RecentCardUi) -> Unit = { it.onClick() }
) {
    if (section.items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = section.title,
                color = MeowsicFeedTokens.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
            Text(
                text = "Show all",
                color = MeowsicFeedTokens.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onShowAllClick)
                    .padding(vertical = 2.dp, horizontal = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = section.items,
                key = { it.id },
                contentType = { "recent_track_tile" }
            ) { item ->
                Column(
                    modifier = Modifier
                        .width(114.dp)
                        .clickable { onRecentClick(item) }
                ) {
                    MeowsicSmartCover(
                        url = item.thumbnailUrl,
                        contentDescription = item.title,
                        size = 114.dp,
                        shape = RoundedCornerShape(6.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = MeowsicFeedTokens.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.showGreenCheck) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MeowsicFeedTokens.AccentGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = item.subtitle,
                            color = MeowsicFeedTokens.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrendingTracksSection(
    section: MeowsicHomeSection.TrendingTracks,
    onTrackClick: (TrackRowUi) -> Unit = { it.onClick() },
    onTrackMoreClick: (TrackRowUi) -> Unit = { it.onMoreClick() }
) {
    if (section.tracks.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = section.eyebrow,
                color = MeowsicFeedTokens.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = section.title,
                color = MeowsicFeedTokens.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            section.tracks.take(3).forEach { track ->
                CompactTrackRow(
                    track = track,
                    horizontalPadding = 16.dp,
                    onClick = { onTrackClick(track) },
                    onMoreClick = { onTrackMoreClick(track) }
                )
            }
        }
    }
}

@Composable
private fun CompactTrackRow(
    track: TrackRowUi,
    horizontalPadding: Dp,
    onClick: () -> Unit = track.onClick,
    onMoreClick: () -> Unit = track.onMoreClick
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = horizontalPadding, end = if (horizontalPadding > 0.dp) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MeowsicSmartCover(
            url = track.thumbnailUrl,
            contentDescription = track.title,
            size = 48.dp,
            shape = RoundedCornerShape(4.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = MeowsicFeedTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.isExplicit) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MeowsicFeedTokens.ExplicitBadgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "E",
                            color = MaterialTheme.colorScheme.surface,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = track.artist,
                    color = MeowsicFeedTokens.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = MeowsicFeedTokens.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun MoreLikeArtistSection(
    section: MeowsicHomeSection.MoreLikeArtist,
    onCardClick: (FeedCardUi) -> Unit = { it.onClick() }
) {
    if (section.items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MeowsicSmartCover(
                url = section.artistAvatarUrl,
                contentDescription = section.artistName,
                size = 48.dp,
                shape = CircleShape,
                forceCrop = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = "More like", color = MeowsicFeedTokens.TextSecondary, fontSize = 12.sp)
                Text(
                    text = section.artistName,
                    color = MeowsicFeedTokens.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = section.items,
                key = { it.id },
                contentType = { "carousel_card" }
            ) { card ->
                StandardFeedCard(card = card, onClick = { onCardClick(card) })
            }
        }
    }
}

@Composable
fun CircularArtistsSection(
    section: MeowsicHomeSection.CircularArtists,
    onArtistClick: (CircularArtistUi) -> Unit = { it.onClick() }
) {
    if (section.artists.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = section.title,
            color = MeowsicFeedTokens.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(
                items = section.artists,
                key = { it.id },
                contentType = { "circular_artist_tile" }
            ) { artist ->
                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .clickable { onArtistClick(artist) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MeowsicSmartCover(
                        url = artist.avatarUrl,
                        contentDescription = artist.name,
                        size = 148.dp,
                        shape = CircleShape,
                        forceCrop = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = artist.name,
                        color = MeowsicFeedTokens.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
