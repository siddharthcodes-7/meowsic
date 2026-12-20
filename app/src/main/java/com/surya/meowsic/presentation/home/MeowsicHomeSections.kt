package com.surya.meowsic.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import coil.request.ImageRequest
import com.surya.meowsic.R
import com.surya.meowsic.presentation.components.MeowsicIcons
import com.surya.meowsic.data.home.HomeFeedItem
import com.surya.meowsic.data.home.HomeFeedItem.Track
import com.surya.meowsic.data.home.HomeFeedItem.Collection
import com.surya.meowsic.data.home.HomeFeedItem.Artist
import com.surya.meowsic.data.home.HomeFeedSection
import com.surya.meowsic.data.home.HomeShelfLayout
import com.surya.meowsic.data.home.HomeShelfLayout.*
import com.surya.meowsic.data.recommendation.canonical
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme

object MeowsicFeedTokens {
    val Background: Color
        @Composable get() = MaterialTheme.colorScheme.background
    val CardPlaceholder: Color
        @Composable get() = Glass.flatFill(LocalMeowsicDarkTheme.current)
    val TextPrimary: Color
        @Composable get() = MaterialTheme.colorScheme.onBackground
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
private fun muted() = if (LocalMeowsicDarkTheme.current) Color(0xFFA8A8B3) else Color(0xFF595961)

private val pastels = listOf(Color(0xFF98F5C4), Color(0xFFFFD86B), Color(0xFFFF9B71),
    Color(0xFFD8B4FE), Color(0xFF8BEADD), Color(0xFFFFA2B3), Color(0xFFA4C8FF))
private val ink = Color(0xFF111111)
private val coverShape = RoundedCornerShape(8.dp)

@Composable
private fun Artwork(url: String, modifier: Modifier, shape: Shape = coverShape) {
    val context = LocalContext.current
    val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
    val model = remember(context, url, motion) {
        ImageRequest.Builder(context).data(MeowsicFeedQualityFilter.crispSquareThumbnailUrl(url))
            .crossfade(if (motion) 300 else 0).error(R.drawable.ic_meowsic_brand_badge)
            .fallback(R.drawable.ic_meowsic_brand_badge).build()
    }
    AsyncImage(model, null, modifier.clip(shape).background(MeowsicFeedTokens.CardPlaceholder),
        contentScale = ContentScale.Crop)
}

@Composable
internal fun MeowsicHomeSectionRenderer(
    section: HomeFeedSection,
    onShowAllRecents: () -> Unit, onTrack: (List<Track>, Int) -> Unit,
    onTrackMore: (Track) -> Unit, onCard: (HomeFeedItem) -> Unit
) {
    val isRecent = section.layout == RECENTS
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (section.layout == SEED && !section.headerThumbnailUrl.isNullOrBlank()) {
                Artwork(section.headerThumbnailUrl, Modifier.size(44.dp), CircleShape)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                val eyebrow = if (section.layout == SEED) "More like" else section.strapline
                if (!eyebrow.isNullOrBlank()) {
                    Text(eyebrow, color = muted(), fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                }
                Text(section.title, color = MeowsicFeedTokens.TextPrimary, fontSize = 22.sp,
                    lineHeight = 26.sp, letterSpacing = (-.4).sp, fontWeight = FontWeight.ExtraBold)
            }
            if (isRecent) Text("Show all", Modifier.clickable(role = Role.Button, onClick = onShowAllRecents)
                .padding(start = 12.dp, top = 14.dp, bottom = 14.dp), color = muted(), fontSize = 13.sp,
                lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(if (isRecent) 2.dp else 12.dp))
        if (section.layout == SONG_LIST) {
            val tracks = remember(section.items) { section.items.filterIsInstance<Track>() }
            val columns = remember(tracks) { tracks.chunked(3) }
            val state = rememberLazyListState()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columnWidth = maxWidth * .84f
                LazyRow(state = state, contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start)) {
                    itemsIndexed(columns, key = { _, column -> column.first().id },
                        contentType = { _, _ -> "songs" }) { index, column ->
                        Column(Modifier.width(columnWidth), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            column.forEachIndexed { offset, track ->
                                key(track.id) {
                                    SongLine(track, { onTrack(tracks, index * 3 + offset) }, { onTrackMore(track) })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isRecent) 12.dp else 14.dp)) {
                items(section.items, key = { it.canonical },
                    contentType = { if (it is Artist) "artist" else section.layout.name }) { item ->
                    HomeCard(item, section.layout) { onCard(item) }
                }
            }
        }
    }
}

@Composable
private fun SongLine(track: Track, play: () -> Unit, more: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Play", onClick = play),
        verticalAlignment = Alignment.CenterVertically) {
        Artwork(track.thumbnailUrl, Modifier.size(52.dp), RoundedCornerShape(6.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(track.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, lineHeight = 20.sp, color = MeowsicFeedTokens.TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.isExplicit) {
                    Text("E", Modifier.clearAndSetSemantics { contentDescription = "Explicit" }
                        .background(muted(), RoundedCornerShape(2.dp)).padding(horizontal = 3.dp),
                        fontSize = 10.sp, color = MeowsicFeedTokens.Background, lineHeight = 14.sp,
                        fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(4.dp))
                }
                Text(track.subtitle, color = muted(), fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(more, Modifier.size(48.dp)) {
            Icon(Icons.Rounded.MoreVert, "Options for ${track.title}", tint = muted())
        }
    }
}

private fun Collection.typeLabel() = when {
    subtitle.substringBefore('•').trim().equals("Single", true) -> "Single"
    isAlbum -> "Album"
    else -> "Playlist"
}

private fun Collection.details() = subtitle.split('•').map { it.trim() }
    .filterNot { it.lowercase() in setOf("album", "ep", "single", "playlist") }.joinToString(" · ")

private fun Collection.recentCaption() = when {
    source == "favourites" || source.startsWith("local:") -> subtitle
    queue.isNotEmpty() -> if (id.startsWith("home:radio:")) "Radio" else "Mix"
    else -> listOf(typeLabel(), details()).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun HomeCard(item: HomeFeedItem, layout: HomeShelfLayout, click: () -> Unit) {
    val width = when {
        item is Artist -> 148.dp
        layout == RECENTS -> 124.dp
        else -> 156.dp
    }
    Column(Modifier.width(width).clickable(role = Role.Button, onClick = click)) {
        if (item is Artist) {
            Artwork(item.thumbnailUrl, Modifier.size(width), CircleShape)
            Spacer(Modifier.height(10.dp))
            Text(item.title, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MeowsicFeedTokens.TextPrimary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            val collection = item as? Collection
            val ribbon = layout == MIX || layout == RADIO
            val typed = layout == TYPED || layout == SEED
            val recent = layout == RECENTS
            val accent = pastels[Math.floorMod(item.id.hashCode(), pastels.size)]
            Box(Modifier.size(width).clip(coverShape)) {
                when {
                    collection?.source == "favourites" -> FavouriteCover()
                    collection != null && (layout == RADIO || collection.id.startsWith("home:radio:")) ->
                        StationCover(collection, accent)
                    else -> {
                        Artwork(item.thumbnailUrl, Modifier.fillMaxSize())
                        if (layout == MIX || item.id.startsWith("home:mix:")) MixLabel(item.title, accent)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (typed) Text(collection?.typeLabel() ?: "Song", fontSize = 11.sp,
                color = muted(), lineHeight = 15.sp)
            if (!ribbon) Text(item.title, color = MeowsicFeedTokens.TextPrimary, fontSize = if (recent) 13.sp else 14.sp,
                fontWeight = FontWeight.Bold, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = if (recent) collection?.recentCaption() else collection?.details() ?: item.subtitle
            if (!detail.isNullOrBlank()) Text(detail, color = muted(), fontSize = 12.sp, lineHeight = 16.sp,
                maxLines = if (ribbon || layout == EDITORIAL) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FavouriteCover() {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFA243C),
        Color(0xFF9B1FE8), Color(0xFF3B2667)))), contentAlignment = Alignment.Center) {
        Icon(MeowsicIcons.StarFilled, null, Modifier.fillMaxSize(.44f), tint = Color.White)
    }
}

@Composable
private fun BoxScope.MixLabel(title: String, accent: Color) {
    Icon(painterResource(R.drawable.ic_meowsic_brand_badge), null,
        Modifier.padding(8.dp).size(18.dp).background(Color.Black.copy(.48f), CircleShape).padding(2.dp),
        tint = Color.White)
    Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = 10.dp)
        .height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Spacer(Modifier.width(5.dp).fillMaxHeight().background(accent))
        Box(Modifier.weight(1f).background(accent).heightIn(min = 26.dp).padding(horizontal = 5.dp),
            contentAlignment = Alignment.CenterStart) {
            Text(title, color = ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StationCover(item: Collection, accent: Color) {
    Column(Modifier.fillMaxSize().background(accent).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_meowsic_brand_badge), null, Modifier.size(16.dp), tint = ink)
            Spacer(Modifier.weight(1f))
            Text("RADIO", fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.ExtraBold,
                color = ink, lineHeight = 13.sp)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val diameter = minOf(72.dp, maxHeight)
            if (item.portraits.size >= 3) {
                Artwork(item.portraits[1], Modifier.size(44.dp).offset(x = (-52).dp), CircleShape)
                Artwork(item.portraits[2], Modifier.size(44.dp).offset(x = 52.dp), CircleShape)
            }
            Artwork(item.portraits.firstOrNull() ?: item.thumbnailUrl,
                Modifier.size(diameter).border(2.dp, accent, CircleShape), CircleShape)
        }
        Text(item.title, Modifier.padding(horizontal = 8.dp), color = ink, fontSize = 17.sp,
            letterSpacing = (-.4).sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeHistory(history: List<Collection>, dismiss: () -> Unit, open: (Collection) -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text("Recents", Modifier.padding(horizontal = 16.dp).semantics { heading() },
            fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
            items(history, key = { it.canonical }, contentType = { "history" }) { item ->
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { dismiss(); open(item) }
                    .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(coverShape)) {
                        if (item.source == "favourites") FavouriteCover() else Artwork(item.thumbnailUrl, Modifier.fillMaxSize())
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(item.recentCaption(), color = muted(), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
