package com.surya.meowsic.presentation.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

internal data class MeowsicCropTransform(
    val scale: Float,
    val translateX: Float,
    val translateY: Float
)

/**
 * Pure geometry transform shared by BOTH the live Canvas preview and the 800x800 JPEG exporter.
 * Fits the shorter image side edge-to-edge at `scale = 1.0f` and centers the full uncropped bitmap.
 */
internal fun computeMeowsicCropTransform(
    srcWidth: Int,
    srcHeight: Int,
    targetBoxPx: Float,
    previewBoxPx: Float,
    scale: Float,
    offset: Offset
): MeowsicCropTransform {
    val safeSrcW = srcWidth.coerceAtLeast(1)
    val safeSrcH = srcHeight.coerceAtLeast(1)
    val safePreviewPx = previewBoxPx.coerceAtLeast(1f)
    val baseScalePreview = max(safePreviewPx / safeSrcW.toFloat(), safePreviewPx / safeSrcH.toFloat())
    val ratioToTarget = targetBoxPx / safePreviewPx
    val totalScale = baseScalePreview * scale * ratioToTarget
    return MeowsicCropTransform(
        scale = totalScale,
        translateX = targetBoxPx / 2f + offset.x * ratioToTarget,
        translateY = targetBoxPx / 2f + offset.y * ratioToTarget
    )
}

/**
 * Shared transform matrix used by BOTH the live Canvas preview and the 800x800 JPEG exporter.
 * Draws the FULL uncropped source bitmap (never pre-clipped by Compose Image).
 */
private fun buildMeowsicCropMatrix(
    srcWidth: Int,
    srcHeight: Int,
    targetBoxPx: Float,
    previewBoxPx: Float,
    scale: Float,
    offset: Offset
): Matrix {
    val transform = computeMeowsicCropTransform(
        srcWidth = srcWidth,
        srcHeight = srcHeight,
        targetBoxPx = targetBoxPx,
        previewBoxPx = previewBoxPx,
        scale = scale,
        offset = offset
    )
    return Matrix().apply {
        postTranslate(-srcWidth / 2f, -srcHeight / 2f)
        postScale(transform.scale, transform.scale)
        postTranslate(transform.translateX, transform.translateY)
    }
}

internal fun clampMeowsicCropOffset(
    raw: Offset,
    srcWidth: Int,
    srcHeight: Int,
    boxPx: Float,
    scale: Float
): Offset {
    if (boxPx <= 0f || srcWidth <= 0 || srcHeight <= 0) return Offset.Zero
    val baseScale = max(boxPx / srcWidth.toFloat(), boxPx / srcHeight.toFloat())
    val renderedW = srcWidth * baseScale * scale
    val renderedH = srcHeight * baseScale * scale
    val maxX = ((renderedW - boxPx) / 2f).coerceAtLeast(0f)
    val maxY = ((renderedH - boxPx) / 2f).coerceAtLeast(0f)
    return Offset(
        x = raw.x.coerceIn(-maxX, maxX),
        y = raw.y.coerceIn(-maxY, maxY)
    )
}

/**
 * Centered 1:1 WYSIWYG Playlist Cover Cropper drawing the FULL uncropped Bitmap via Matrix
 * in an unclipped Compose Canvas (zero half-cut / zero dark void), with API 28+ software
 * ImageDecoder + API 26-27 BitmapFactory/EXIF fallback and exact 800x800 JPEG export.
 */
@Composable
fun MeowsicCoverCropDialog(
    sourceUri: Uri,
    playlistId: String = "cover",
    onDismiss: () -> Unit,
    onCropped: (savedFileUri: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var scale by remember(sourceUri) { mutableFloatStateOf(1f) }
    var offset by remember(sourceUri) { mutableStateOf(Offset.Zero) }
    var cropBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var isSaving by remember { mutableStateOf(false) }

    val currentBoxPx by rememberUpdatedState(cropBoxSize.width.toFloat())
    val currentIsSaving by rememberUpdatedState(isSaving)
    val drawPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }

    LaunchedEffect(sourceUri) {
        isLoading = true
        loadError = null
        scale = 1f
        offset = Offset.Zero
        val bmp = withContext(Dispatchers.IO) {
            decodeCoverBitmap(context, sourceUri)
        }
        if (bmp != null) {
            sourceBitmap = bmp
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0C))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A4B8C)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Crop, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Edit Playlist Cover", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Pinch to zoom and drag to position", color = Color(0xFF9E9E9E), fontSize = 13.sp)
                }
                IconButton(
                    enabled = !isSaving && sourceBitmap != null,
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1E))
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Square Crop Window — Draws FULL uncropped Bitmap via Matrix (Zero Half-Cut / Zero Void)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF141416))
                    .onSizeChanged { newSize ->
                        cropBoxSize = newSize
                        val bmp = sourceBitmap
                        if (bmp != null && newSize.width > 0) {
                            offset = clampMeowsicCropOffset(
                                raw = offset,
                                srcWidth = bmp.width,
                                srcHeight = bmp.height,
                                boxPx = newSize.width.toFloat(),
                                scale = scale
                            )
                        }
                    }
                    .pointerInput(sourceBitmap) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val bmp = sourceBitmap ?: return@detectTransformGestures
                            if (currentIsSaving || currentBoxPx <= 0f) return@detectTransformGestures
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = clampMeowsicCropOffset(
                                raw = offset + pan,
                                srcWidth = bmp.width,
                                srcHeight = bmp.height,
                                boxPx = currentBoxPx,
                                scale = newScale
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmp = sourceBitmap
                when {
                    isLoading -> {
                        CircularProgressIndicator(color = Color.White)
                    }
                    loadError != null -> {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = loadError.orEmpty(),
                                color = Color.White.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(onClick = onDismiss) {
                                Text("Close", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    bmp != null && !bmp.isRecycled -> {
                        ComposeCanvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                        ) {
                            val boxPx = size.width
                            if (boxPx > 0f) {
                                val matrix = buildMeowsicCropMatrix(
                                    srcWidth = bmp.width,
                                    srcHeight = bmp.height,
                                    targetBoxPx = boxPx,
                                    previewBoxPx = boxPx,
                                    scale = scale,
                                    offset = offset
                                )
                                drawIntoCanvas { canvas ->
                                    canvas.nativeCanvas.drawBitmap(bmp, matrix, drawPaint)
                                }
                            }
                        }
                    }
                }

                // Rule-of-thirds overlay grid
                ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 1.dp.toPx()
                    val gridColor = Color.White.copy(alpha = 0.24f)
                    drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
                    drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke)
                    drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
                    drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke)
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Zoom Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = scale,
                    enabled = !isSaving && sourceBitmap != null,
                    onValueChange = { newScale ->
                        scale = newScale
                        val bmp = sourceBitmap
                        if (bmp != null) {
                            offset = clampMeowsicCropOffset(
                                raw = offset,
                                srcWidth = bmp.width,
                                srcHeight = bmp.height,
                                boxPx = cropBoxSize.width.toFloat(),
                                scale = newScale
                            )
                        }
                    },
                    valueRange = 1f..4f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = String.format(Locale.US, "%.1fx", scale),
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp,
                    modifier = Modifier.width(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text("Cancel", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        val bmp = sourceBitmap ?: return@Button
                        val boxPx = cropBoxSize.width.toFloat().coerceAtLeast(1f)
                        isSaving = true
                        scope.launch {
                            val savedPath = withContext(Dispatchers.IO) {
                                saveCroppedSquareCover(context, bmp, playlistId, boxPx, scale, offset)
                            }
                            isSaving = false
                            if (savedPath != null) onCropped(savedPath) else onDismiss()
                        }
                    },
                    enabled = sourceBitmap != null && cropBoxSize.width > 0 && !isSaving,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text(if (isSaving) "Saving..." else "Save Cover", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun decodeCoverBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val decoded = runCatching {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val largest = max(info.size.width, info.size.height)
                if (largest > maxDim) {
                    val ratio = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).toInt().coerceAtLeast(1),
                        (info.size.height * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        }.getOrNull()
        if (decoded != null) return decoded
    }

    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val largest = max(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return null

        var sampleSize = 1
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

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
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

/** Exact 1:1 WYSIWYG 800x800 export using the same shared matrix transform as Canvas preview. */
private fun saveCroppedSquareCover(
    context: Context,
    source: Bitmap,
    playlistId: String,
    previewBoxPx: Float,
    scale: Float,
    offset: Offset
): String? = runCatching {
    val outSize = 800
    val output = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    val matrix = buildMeowsicCropMatrix(
        srcWidth = source.width,
        srcHeight = source.height,
        targetBoxPx = outSize.toFloat(),
        previewBoxPx = previewBoxPx,
        scale = scale,
        offset = offset
    )

    canvas.drawBitmap(source, matrix, paint)

    val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
    val safeId = playlistId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "cover" }
    val outFile = File(dir, "cover_${safeId}_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        output.compress(Bitmap.CompressFormat.JPEG, 92, fos)
    }
    output.recycle()
    outFile.absolutePath
}.getOrNull()
