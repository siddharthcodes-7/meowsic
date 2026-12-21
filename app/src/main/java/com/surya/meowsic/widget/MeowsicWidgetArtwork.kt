package com.surya.meowsic.widget

import android.content.Context
import android.graphics.*
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import java.io.File

internal data class Artwork(val bitmap: Bitmap, val tint: Int, val accent: Int)

internal fun mixRibbon(rgb: Int): Int = ColorUtils.blendARGB(rgb, Color.WHITE, .56f)

internal fun textSurface(rgb: Int, quick: Boolean = false): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    hsl[1] = hsl[1].coerceAtMost(if (quick) .36f else .55f)
    hsl[2] = if (quick) .48f else hsl[2].coerceIn(.18f, .34f)
    while (true) {
        val background = ColorUtils.HSLToColor(hsl)
        val text = ColorUtils.compositeColors(0xD9FFFFFF.toInt(), background)
        if (ColorUtils.calculateContrast(text, background) >= 4.5) return background
        hsl[2] -= .01f
    }
}

internal object MeowsicWidgetArtwork {
    private val cache = LruCache<String, Artwork>(12)

    fun idleDisc(context: Context): Artwork {
        cache.get("idle-disc")?.let { return it }
        val source = requireNotNull(context.getDrawable(com.surya.meowsic.R.drawable.ic_meowsic_brand_badge))
            .toBitmap(144, 144)
        return Artwork(createVinylDiscBitmap(source, 256), 0xFF141418.toInt(), 0xFFDC2039.toInt())
            .also { cache.put("idle-disc", it) }
    }

    suspend fun load(context: Context, url: String?, size: Int, radius: Float, quick: Boolean = false): Artwork? {
        if (url.isNullOrBlank()) return null
        val file = if (url.startsWith('/')) File(url) else null
        val key = "$url:${file?.lastModified()}:$size:$radius:$quick"
        cache.get(key)?.let { return it }
        val request = ImageRequest.Builder(context).data(file ?: url).allowHardware(false)
            .size(size).precision(Precision.EXACT).build()
        val source = kotlinx.coroutines.withTimeoutOrNull(2500) {
            context.imageLoader.execute(request).drawable?.toBitmap()
        } ?: return null
        val palette = Palette.from(source).generate()
        val swatch = if (quick) palette.mutedSwatch ?: palette.dominantSwatch
            else palette.darkMutedSwatch ?: palette.mutedSwatch ?: palette.darkVibrantSwatch
        val result = Artwork(if (radius < 0) createVinylDiscBitmap(source, size)
            else createRoundedBitmap(source, size * radius, size),
            swatch?.let { textSurface(it.rgb, quick) } ?: 0xFF141418.toInt(),
            mixRibbon(palette.getVibrantColor(palette.getDominantColor(0xFFDC2039.toInt()))))
        cache.put(key, result)
        return result
    }
}

internal fun createRoundedBitmap(source: Bitmap, radiusPx: Float, targetPx: Int): Bitmap {
    val output = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
    val scale = targetPx.toFloat() / minOf(source.width, source.height)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(scale, scale)
                postTranslate((targetPx - source.width * scale) / 2, (targetPx - source.height * scale) / 2)
            })
        }
    }
    Canvas(output).drawRoundRect(0f, 0f, targetPx.toFloat(), targetPx.toFloat(), radiusPx, radiusPx, paint)
    return output
}

private fun createVinylDiscBitmap(source: Bitmap, sizePx: Int): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = sizePx / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    with(Canvas(output)) {
        paint.shader = SweepGradient(c, c, intArrayOf(0xff111113.toInt(), 0xff49494e.toInt(),
            0xff161617.toInt(), 0xff09090a.toInt(), 0xff48484c.toInt(), 0xff111113.toInt()), null)
        drawCircle(c, c, c, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = 0x33ffffff
        for (r in (c * .47f).toInt() until c.toInt() step 4) drawCircle(c, c, r.toFloat(), paint)
        val label = createRoundedBitmap(source, c, (sizePx * .43f).toInt())
        drawBitmap(label, c - label.width / 2, c - label.height / 2, null)
        paint.style = Paint.Style.FILL
        paint.color = Color.LTGRAY
        drawCircle(c, c, 6f, paint)
        paint.color = Color.BLACK
        drawCircle(c, c, 3f, paint)
    }
    return output
}
