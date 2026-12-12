package com.surya.meowsic.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom crisp vector icons and animated favourite toggle for Meowsic player and library controls.
 */
object MeowsicIcons {
    val AddToPlaylistCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicAddToPlaylistCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Outer crisp circle ring
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 12f, 21.5f)
                arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 12f, 2.5f)
                close()
            }
            // Vertical bar of '+'
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 7.6f)
                lineTo(12f, 16.4f)
            }
            // Horizontal bar of '+'
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(7.6f, 12f)
                lineTo(16.4f, 12f)
            }
        }.build()
    }

    /**
     * Solid pure-white circle with a crisp cut-out rounded checkmark (EvenOdd fill),
     * shown wherever a song is already saved in at least one user playlist.
     */
    val AddedToPlaylistCheckCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicAddedToPlaylistCheckCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd
            ) {
                // Outer solid circle
                moveTo(12f, 2f)
                arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = false, 12f, 22f)
                arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = false, 12f, 2f)
                close()
                // Crisp inner checkmark cutout
                moveTo(10.45f, 16.25f)
                curveTo(10.12f, 16.58f, 9.58f, 16.58f, 9.25f, 16.25f)
                lineTo(6.65f, 13.65f)
                curveTo(6.32f, 13.32f, 6.32f, 12.78f, 6.65f, 12.45f)
                curveTo(6.98f, 12.12f, 7.52f, 12.12f, 7.85f, 12.45f)
                lineTo(9.85f, 14.45f)
                lineTo(16.15f, 8.15f)
                curveTo(16.48f, 7.82f, 17.02f, 7.82f, 17.35f, 8.15f)
                curveTo(17.68f, 8.48f, 17.68f, 9.02f, 17.35f, 9.35f)
                close()
            }
        }.build()
    }

    /** Clean, minimal pure-white downward arrow into rounded tray for Library Downloads tile & pills. */
    val CleanDownload: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicCleanDownload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Vertical arrow shaft
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                lineTo(12f, 14.5f)
            }
            // Arrow head
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7.8f, 10.6f)
                lineTo(12f, 14.8f)
                lineTo(16.2f, 10.6f)
            }
            // Clean rounded bottom tray
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 16.5f)
                verticalLineTo(18f)
                curveTo(5f, 19.1f, 5.9f, 20f, 7f, 20f)
                horizontalLineTo(17f)
                curveTo(18.1f, 20f, 19f, 19.1f, 19f, 18f)
                verticalLineTo(16.5f)
            }
        }.build()
    }

    /** Soft-cornered solid white Play triangle matching the sleek pill MiniPlayer. */
    val RoundedPlay: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicRoundedPlay",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(6.8f, 4.95f)
                curveTo(6.8f, 3.85f, 7.98f, 3.16f, 8.94f, 3.7f)
                lineTo(19.65f, 10.75f)
                curveTo(20.57f, 11.35f, 20.57f, 12.65f, 19.65f, 13.25f)
                lineTo(8.94f, 20.3f)
                curveTo(7.98f, 20.84f, 6.8f, 20.15f, 6.8f, 19.05f)
                close()
            }
        }.build()
    }

    /** Crisp twin rounded vertical bars for Pause. */
    val RoundedPause: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicRoundedPause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Left bar
            path(fill = SolidColor(Color.White)) {
                moveTo(6.8f, 4.5f)
                curveTo(6.8f, 3.95f, 7.25f, 3.5f, 7.8f, 3.5f)
                horizontalLineTo(9.8f)
                curveTo(10.35f, 3.5f, 10.8f, 3.95f, 10.8f, 4.5f)
                verticalLineTo(19.5f)
                curveTo(10.8f, 20.05f, 10.35f, 20.5f, 9.8f, 20.5f)
                horizontalLineTo(7.8f)
                curveTo(7.25f, 20.5f, 6.8f, 20.05f, 6.8f, 19.5f)
                close()
            }
            // Right bar
            path(fill = SolidColor(Color.White)) {
                moveTo(13.2f, 4.5f)
                curveTo(13.2f, 3.95f, 13.65f, 3.5f, 14.2f, 3.5f)
                horizontalLineTo(16.2f)
                curveTo(16.75f, 3.5f, 17.2f, 3.95f, 17.2f, 4.5f)
                verticalLineTo(19.5f)
                curveTo(17.2f, 20.05f, 16.75f, 20.5f, 16.2f, 20.5f)
                horizontalLineTo(14.2f)
                curveTo(13.65f, 20.5f, 13.2f, 20.05f, 13.2f, 19.5f)
                close()
            }
        }.build()
    }

    /** Connected double-triangle Forward icon (▶▶) with soft corners. */
    val ConnectedForward: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicConnectedForward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Left triangle touching the right triangle at x = 12.2f
            path(fill = SolidColor(Color.White)) {
                moveTo(2.6f, 6.6f)
                curveTo(2.6f, 5.75f, 3.54f, 5.23f, 4.26f, 5.68f)
                lineTo(12.2f, 11.08f)
                curveTo(12.84f, 11.51f, 12.84f, 12.49f, 12.2f, 12.92f)
                lineTo(4.26f, 18.32f)
                curveTo(3.54f, 18.77f, 2.6f, 18.25f, 2.6f, 17.4f)
                close()
            }
            // Right triangle connected flush
            path(fill = SolidColor(Color.White)) {
                moveTo(12.2f, 6.6f)
                curveTo(12.2f, 5.75f, 13.14f, 5.23f, 13.86f, 5.68f)
                lineTo(21.45f, 11.08f)
                curveTo(22.09f, 11.51f, 22.09f, 12.49f, 21.45f, 12.92f)
                lineTo(13.86f, 18.32f)
                curveTo(13.14f, 18.77f, 12.2f, 18.25f, 12.2f, 17.4f)
                close()
            }
        }.build()
    }

    /** Clean 5-point rounded white outline star (Not in Favourites). */
    val StarOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicStarOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.0f, 2.75f)
                lineTo(14.85f, 8.53f)
                lineTo(21.22f, 9.46f)
                lineTo(16.61f, 13.95f)
                lineTo(17.70f, 20.30f)
                lineTo(12.0f, 17.30f)
                lineTo(6.30f, 20.30f)
                lineTo(7.39f, 13.95f)
                lineTo(2.78f, 9.46f)
                lineTo(9.15f, 8.53f)
                close()
            }
        }.build()
    }

    /** Clean 5-point rounded full solid white star (Added to Favourites). */
    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeowsicStarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.White),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.0f, 2.75f)
                lineTo(14.85f, 8.53f)
                lineTo(21.22f, 9.46f)
                lineTo(16.61f, 13.95f)
                lineTo(17.70f, 20.30f)
                lineTo(12.0f, 17.30f)
                lineTo(6.30f, 20.30f)
                lineTo(7.39f, 13.95f)
                lineTo(2.78f, 9.46f)
                lineTo(9.15f, 8.53f)
                close()
            }
        }.build()
    }
}

@Composable
fun MeowsicFavouriteStarIcon(
    isFavourite: Boolean,
    size: Dp = 22.dp,
    tint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isFavourite) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "favourite_star_scale"
    )
    Icon(
        imageVector = if (isFavourite) MeowsicIcons.StarFilled else MeowsicIcons.StarOutline,
        contentDescription = if (isFavourite) "Remove from Favourites" else "Add to Favourites",
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer(scaleX = scale, scaleY = scale)
    )
}
