package com.surya.meowsic.presentation.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.surya.meowsic.data.model.MeowsicTrackInfoData
import com.surya.meowsic.data.player.MeowsicTrackInfoRepository
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.components.MeowsicFavouriteStarIcon
import com.surya.meowsic.ui.theme.Glass
import com.surya.meowsic.ui.theme.LocalMeowsicGlassVariant
import com.surya.meowsic.ui.theme.MeowsicGlassVariant
import com.surya.meowsic.ui.theme.rememberMeowsicGlassLuminance
import java.text.NumberFormat
import java.util.Locale

private val SpecularGlassRimBrush = Brush.linearGradient(
    0.0f to Color.White.copy(alpha = 0.42f),
    0.5f to Color.White.copy(alpha = 0.10f),
    1.0f to Color.White.copy(alpha = 0.22f)
)

private val ArtistOuterRimBrush = Brush.linearGradient(
    0.0f to Color.White.copy(alpha = 0.34f),
    0.5f to Color.White.copy(alpha = 0.10f),
    1.0f to Color.White.copy(alpha = 0.20f)
)

private val URL_REGEX = Regex("https?://\\S+")
private const val TAG_TIMESTAMP = "meowsic_timestamp"
private const val TAG_URL = "meowsic_url"

/**
 * Shared Now Playing glass card surface modifier honoring all 3 Meowsic glass states:
 * Pure Liquid Glass (16dp blur + gentle lens + luminance veil + specular rim + top sheen),
 * Frosted Glass (30dp satin blur + neutral veil + hairline border), and Off / API < 31 fallback.
 */
@Composable
fun Modifier.meowsicNowPlayingGlassCard(
    backdrop: Backdrop?,
    shape: CornerBasedShape,
    enabled: Boolean,
    frostedLayer: GraphicsLayer? = null,
    frostedLuminance: () -> Float = { 0.45f },
    useLensRefraction: Boolean = true,
    outerRimBrush: Brush = SpecularGlassRimBrush,
): Modifier {
    val isFrosted = LocalMeowsicGlassVariant.current == MeowsicGlassVariant.FROSTED
    return when {
        enabled && Glass.supportsBlur && backdrop != null && isFrosted -> {
            this
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        if (Glass.supportsShaders) {
                            vibrancy()
                            colorControls(brightness = 0.04f, contrast = 1f, saturation = 1.35f)
                        }
                        blur(30.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.40f) },
                    onDrawBackdrop = { drawBackdrop ->
                        drawBackdrop()
                        frostedLayer?.record { drawBackdrop() }
                    },
                    onDrawSurface = {
                        drawRect(Color(0xFF141418).copy(alpha = 0.48f))
                    }
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.24f), shape)
        }
        enabled && Glass.supportsBlur && backdrop != null -> {
            this
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        if (Glass.supportsShaders) vibrancy()
                        blur(16.dp.toPx())
                        if (useLensRefraction && Glass.supportsShaders) {
                            lens(
                                refractionHeight = 14.dp.toPx(),
                                refractionAmount = 22.dp.toPx(),
                                chromaticAberration = true
                            )
                        }
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.65f) },
                    onDrawBackdrop = { drawBackdrop ->
                        drawBackdrop()
                        frostedLayer?.record { drawBackdrop() }
                    },
                    onDrawSurface = {
                        val lum = frostedLuminance()
                        val veilAlpha = lerp(0.24f, 0.42f, ((lum - 0.3f) / 0.5f).coerceIn(0f, 1f))
                        drawRect(Color.Black.copy(alpha = veilAlpha))
                    }
                )
                .border(1.dp, outerRimBrush, shape)
                .drawWithContent {
                    drawContent()
                    // Subtle top horizontal specular sheen for tactile glass edge thickness
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(24.dp.toPx(), 1.dp.toPx()),
                        end = Offset((size.width - 24.dp.toPx()).coerceAtLeast(24.dp.toPx()), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
        }
        enabled -> {
            this
                .background(Color(0xB8141418), shape)
                .border(1.dp, outerRimBrush, shape)
        }
        else -> {
            this
                .background(Color(0xCC141418), shape)
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), shape)
        }
    }
}

@Composable
fun MeowsicNowPlayingArtistCard(
    info: MeowsicTrackInfoData,
    backdrop: Backdrop?,
    liquidGlassEnabled: Boolean,
    onOpenArtist: (name: String, channelId: String?, thumbnailUrl: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(24.dp)
    val footerLayer = rememberGraphicsLayer()
    val footerLuminance = rememberMeowsicGlassLuminance(
        source = footerLayer,
        enabled = liquidGlassEnabled && Glass.supportsBlur && backdrop != null
    )
    var imageFailed by remember(info.authorThumbnailUrl) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(cardShape)
            .border(1.dp, ArtistOuterRimBrush, cardShape)
            .clickable {
                onOpenArtist(info.authorName, info.authorChannelId, info.authorThumbnailUrl)
            }
    ) {
        // Top Hero Artist Portrait (250.dp) with dark readability scrim + "Artists" label
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(Color(0xFF15151B))
        ) {
            if (!info.authorThumbnailUrl.isNullOrBlank() && !imageFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(info.authorThumbnailUrl)
                        .crossfade(450)
                        .build(),
                    contentDescription = info.authorName,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.62f),
                            0.42f to Color.Transparent
                        )
                    )
            )

            Text(
                text = "Artists",
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.45f),
                        offset = Offset(0f, 1f),
                        blurRadius = 6f
                    )
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            )
        }

        // Flush Liquid Glass footer panel beneath the portrait
        HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.10f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .meowsicNowPlayingGlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                    enabled = liquidGlassEnabled,
                    frostedLayer = footerLayer,
                    frostedLuminance = { footerLuminance.value },
                    useLensRefraction = false,
                    outerRimBrush = Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.authorName,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!info.subscribersText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = info.subscribersText,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open artist",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun MeowsicNowPlayingStatsCard(
    info: MeowsicTrackInfoData,
    durationMs: Long,
    backdrop: Backdrop?,
    liquidGlassEnabled: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(24.dp)
    val glassLayer = rememberGraphicsLayer()
    val glassLuminance = rememberMeowsicGlassLuminance(
        source = glassLayer,
        enabled = liquidGlassEnabled && Glass.supportsBlur && backdrop != null
    )
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }
    var isExpanded by remember(info.videoId) { mutableStateOf(false) }
    var hasOverflow by remember(info.videoId, info.description) { mutableStateOf(false) }

    val hasAnyTopStat = !info.uploadDateFormatted.isNullOrBlank() ||
        info.viewCount != null ||
        info.likeCount != null
    val hasDescription = !info.description.isNullOrBlank()
    if (!hasAnyTopStat && !hasDescription) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(cardShape)
            .meowsicNowPlayingGlassCard(
                backdrop = backdrop,
                shape = cardShape,
                enabled = liquidGlassEnabled,
                frostedLayer = glassLayer,
                frostedLuminance = { glassLuminance.value }
            )
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(18.dp)
    ) {
        if (!info.uploadDateFormatted.isNullOrBlank()) {
            Text(
                text = "Published on ${info.uploadDateFormatted}",
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (info.viewCount != null) {
            Text(
                text = "${numberFmt.format(info.viewCount)} views",
                style = TextStyle(
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (info.likeCount != null) {
            val votesText = if (info.dislikeCount != null) {
                "${numberFmt.format(info.likeCount)} like(s), ${numberFmt.format(info.dislikeCount)} dislike(s)"
            } else {
                "${numberFmt.format(info.likeCount)} like(s)"
            }
            Text(
                text = votesText,
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        if (hasAnyTopStat && hasDescription) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(thickness = 0.6.dp, color = Color.White.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (hasDescription) {
            val descText = info.description.orEmpty().trim()
            Text(
                text = "Description",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            MeowsicDescriptionText(
                description = descText,
                durationMs = durationMs,
                maxLines = if (isExpanded) Int.MAX_VALUE else 4,
                onSeekTo = onSeekTo,
                onTextLayout = { result ->
                    if (!isExpanded) {
                        hasOverflow = result.hasVisualOverflow
                    }
                }
            )

            if (hasOverflow || isExpanded) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isExpanded = !isExpanded }
                        .padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = if (isExpanded) "Less" else "More",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MeowsicDescriptionText(
    description: String,
    durationMs: Long,
    maxLines: Int,
    onSeekTo: (Long) -> Unit,
    onTextLayout: (TextLayoutResult) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    var layoutResult by remember(description, maxLines) { mutableStateOf<TextLayoutResult?>(null) }

    val annotated = remember(description) {
        val timestamps = MeowsicTrackInfoRepository.parseTrackTimestamps(description)
        val urls = URL_REGEX.findAll(description).toList()

        buildAnnotatedString {
            append(description)
            timestamps.forEach { span ->
                addStyle(
                    style = SpanStyle(
                        color = Color(0xFFFF5E7E),
                        fontWeight = FontWeight.Bold
                    ),
                    start = span.start,
                    end = span.end
                )
                addStringAnnotation(
                    tag = TAG_TIMESTAMP,
                    annotation = span.timeMs.toString(),
                    start = span.start,
                    end = span.end
                )
            }
            urls.forEach { match ->
                val cleanUrl = match.value.trimEnd('.', ',', ')', ';')
                val end = match.range.first + cleanUrl.length
                if (end > match.range.first) {
                    addStyle(
                        style = SpanStyle(
                            color = Color(0xFF93C5FD),
                            textDecoration = TextDecoration.Underline
                        ),
                        start = match.range.first,
                        end = end
                    )
                    addStringAnnotation(
                        tag = TAG_URL,
                        annotation = cleanUrl,
                        start = match.range.first,
                        end = end
                    )
                }
            }
        }
    }

    Text(
        text = annotated,
        style = TextStyle(
            color = Color.White.copy(alpha = 0.84f),
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            layoutResult = result
            onTextLayout(result)
        },
        modifier = Modifier.pointerInput(annotated) {
            detectTapGestures { tapOffset ->
                val result = layoutResult ?: return@detectTapGestures
                val charIndex = result.getOffsetForPosition(tapOffset)
                val ts = annotated.getStringAnnotations(TAG_TIMESTAMP, charIndex, charIndex)
                    .firstOrNull()?.item?.toLongOrNull()
                if (ts != null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val target = if (durationMs > 0L) ts.coerceIn(0L, durationMs) else ts.coerceAtLeast(0L)
                    onSeekTo(target)
                    return@detectTapGestures
                }
                val url = annotated.getStringAnnotations(TAG_URL, charIndex, charIndex)
                    .firstOrNull()?.item
                if (!url.isNullOrBlank()) {
                    runCatching { uriHandler.openUri(url) }
                }
            }
        }
    )
}

@Composable
fun MeowsicNowPlayingStickyHeader(
    visible: Boolean,
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    backdrop: Backdrop?,
    liquidGlassEnabled: Boolean,
    onFavoriteToggle: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(22.dp)
    val glassLayer = rememberGraphicsLayer()
    val glassLuminance = rememberMeowsicGlassLuminance(
        source = glassLayer,
        enabled = visible && liquidGlassEnabled && Glass.supportsBlur && backdrop != null
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(58.dp)
                .clip(shape)
                .meowsicNowPlayingGlassCard(
                    backdrop = backdrop,
                    shape = shape,
                    enabled = liquidGlassEnabled,
                    frostedLayer = glassLayer,
                    frostedLuminance = { glassLuminance.value }
                )
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFavoriteToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                MeowsicFavouriteStarIcon(
                    isFavourite = isFavorite,
                    size = 22.dp,
                    tint = if (isFavorite) Color(0xFFFA243C) else Color.White.copy(alpha = 0.90f)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
