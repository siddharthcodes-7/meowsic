package com.surya.meowsic.presentation.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Built-In Pinch-to-Zoom & Pan Square Photo Cropper:
 * Full-screen dark Material 3 dialog for framing playlist covers.
 * Uses ImageDecoder on API 28+ (with software bitmap allocation and automatic EXIF orientation)
 * with robust stream-safe BitmapFactory fallback.
 */
@Composable
fun MeowsicCoverCropDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (savedFileUri: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loadedBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSizePx by remember { mutableFloatStateOf(0f) }

    // 1. Guaranteed photo decoding on IO dispatcher with ImageDecoder + fresh fallback streams
    LaunchedEffect(sourceUri) {
        isLoading = true
        loadError = null
        scale = 1f
        offset = Offset.Zero
        val bmp = withContext(Dispatchers.IO) {
            decodeCoverBitmap(context, sourceUri)
        }
        if (bmp != null) {
            loadedBitmap = bmp
        } else {
            loadError = "Could not load selected photo. Try another image."
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isSaving,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E0E11)),
            color = Color(0xFF0E0E11)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header Row: Leading Icon + Title/Subtitle (weighted) + Circular Reset Icon
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Crop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Edit Playlist Cover",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Pinch to zoom and drag to position",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.10f),
                        enabled = !isSaving && !isLoading && loadedBitmap != null,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset zoom and position",
                                tint = if (loadedBitmap != null) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 2. Interactive 1:1 Crop Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF141418)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(42.dp)
                        )
                    } else if (loadError != null) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = loadError ?: "Could not load selected photo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.75f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = "Close",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (loadedBitmap != null) {
                        val bmp = loadedBitmap!!
                        val bmpW = bmp.width.toFloat()
                        val bmpH = bmp.height.toFloat()

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(bmpW, bmpH) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (isSaving) return@detectTransformGestures
                                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                                        scale = newScale

                                        // Dynamic clamp bounds so no black gaps can appear
                                        val baseScale = max(viewportSizePx / bmpW, viewportSizePx / bmpH)
                                        val totalW = bmpW * baseScale * newScale
                                        val totalH = bmpH * baseScale * newScale
                                        val maxOffsetX = max(0f, (totalW - viewportSizePx) / 2f)
                                        val maxOffsetY = max(0f, (totalH - viewportSizePx) / 2f)

                                        offset = Offset(
                                            x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                            y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        )
                                    }
                                }
                        ) {
                            val density = LocalDensity.current
                            val sizePx = with(density) { maxWidth.toPx() }
                            viewportSizePx = sizePx

                            // Render image inside square viewport
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Cover Crop Target",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = offset.x
                                        translationY = offset.y
                                    }
                            )

                            // Subtle 3x3 Rule-of-Thirds Grid Overlay + Border
                            androidx.compose.foundation.Canvas(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val strokeColor = Color.White.copy(alpha = 0.22f)
                                val strokeWidth = 1.dp.toPx()
                                val w = size.width
                                val h = size.height

                                // Vertical grid lines
                                drawLine(strokeColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth)
                                drawLine(strokeColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth)

                                // Horizontal grid lines
                                drawLine(strokeColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth)
                                drawLine(strokeColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth)

                                // Rounded Viewport Border
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.45f),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                    cornerRadius = CornerRadius(24.dp.toPx())
                                )
                            }
                        }
                    }
                }

                // 3. Zoom Slider & Action Row
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Zoom Slider Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Zoom",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                        Slider(
                            value = scale,
                            onValueChange = { newScale ->
                                scale = newScale
                                loadedBitmap?.let { bmp ->
                                    val baseScale = max(viewportSizePx / bmp.width, viewportSizePx / bmp.height)
                                    val totalW = bmp.width * baseScale * newScale
                                    val totalH = bmp.height * baseScale * newScale
                                    val maxOffsetX = max(0f, (totalW - viewportSizePx) / 2f)
                                    val maxOffsetY = max(0f, (totalH - viewportSizePx) / 2f)
                                    offset = Offset(
                                        x = offset.x.coerceIn(-maxOffsetX, maxOffsetX),
                                        y = offset.y.coerceIn(-maxOffsetY, maxOffsetY)
                                    )
                                }
                            },
                            valueRange = 1f..5f,
                            enabled = !isSaving && !isLoading && loadedBitmap != null,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", scale),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    // Action Buttons (Cancel / Save Cover)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = {
                                val bmp = loadedBitmap ?: return@Button
                                isSaving = true
                                scope.launch {
                                    val savedPath = withContext(Dispatchers.IO) {
                                        cropAndSaveSquare(context, bmp, viewportSizePx, scale, offset)
                                    }
                                    isSaving = false
                                    if (savedPath != null) {
                                        onCropped(savedPath)
                                    } else {
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = !isSaving && !isLoading && loadedBitmap != null,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "Save Cover",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Robust photo decoder for all Android versions and Photo Picker URIs.
 * Uses ImageDecoder on API 28+ (allocating software bitmaps and auto-applying EXIF orientation),
 * with reliable stream-safe fallback.
 */
private fun decodeCoverBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
    // 1. Primary path (API 28+): handles Photo Picker URIs, HEIC/WEBP, and EXIF rotation automatically
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val decoded = runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (largest > maxDim) {
                    val ratio = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        }.getOrNull()
        if (decoded != null) return decoded
    }

    // 2. Fallback path: always open fresh streams (never reuse a consumed InputStream)
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return null

        while (largest / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        // EXIF orientation for fallback path
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                val exif = ExifInterface(stream)
                exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated != decoded) decoded.recycle()
            rotated
        } else {
            decoded
        }
    }.getOrNull()
}

/**
 * Crops the exact framed square into an 800x800 JPEG in app internal storage.
 */
private fun cropAndSaveSquare(
    context: Context,
    srcBitmap: Bitmap,
    viewportSizePx: Float,
    scale: Float,
    offset: Offset
): String? {
    return runCatching {
        val vSize = if (viewportSizePx > 0f) viewportSizePx else 800f
        val bmpW = srcBitmap.width.toFloat()
        val bmpH = srcBitmap.height.toFloat()

        val baseScale = max(vSize / bmpW, vSize / bmpH)
        val totalScale = baseScale * scale

        // Map viewport corners back into bitmap coordinates
        val centerX = vSize / 2f + offset.x
        val centerY = vSize / 2f + offset.y

        val srcLeft = ((0f - centerX) / totalScale + bmpW / 2f).coerceIn(0f, bmpW)
        val srcTop = ((0f - centerY) / totalScale + bmpH / 2f).coerceIn(0f, bmpH)
        val srcSize = (vSize / totalScale).coerceAtMost(minOf(bmpW - srcLeft, bmpH - srcTop))

        val srcRect = Rect(
            srcLeft.toInt(),
            srcTop.toInt(),
            (srcLeft + srcSize).toInt(),
            (srcTop + srcSize).toInt()
        )

        val outputSize = 800
        val cropped = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cropped)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val dstRect = Rect(0, 0, outputSize, outputSize)

        canvas.drawBitmap(srcBitmap, srcRect, dstRect, paint)

        // Save into internal storage
        val coversDir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
        val savedFile = File(coversDir, "cover_${System.currentTimeMillis()}.jpg")

        FileOutputStream(savedFile).use { fos ->
            cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        cropped.recycle()

        savedFile.absolutePath
    }.getOrNull()
}
