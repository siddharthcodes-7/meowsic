package com.surya.meowsic

import androidx.compose.ui.geometry.Offset
import com.surya.meowsic.presentation.library.clampMeowsicCropOffset
import com.surya.meowsic.presentation.library.computeMeowsicCropTransform
import com.surya.meowsic.presentation.library.MeowsicCropTransform
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverCropMathTest {

    private fun mapSourceX(t: MeowsicCropTransform, srcWidth: Int, sx: Float): Float =
        (sx - srcWidth / 2f) * t.scale + t.translateX

    private fun mapSourceY(t: MeowsicCropTransform, srcHeight: Int, sy: Float): Float =
        (sy - srcHeight / 2f) * t.scale + t.translateY

    @Test
    fun portraitPhotoAllowsFullTopAndBottomReachWithZeroGap() {
        val srcW = 1080
        val srcH = 2400
        val boxPx = 1000f

        // Extreme downward drag reveals very top edge (sy = 0 -> y = 0) with no horizontal drift
        val topClamped = clampMeowsicCropOffset(Offset(250f, 5000f), srcW, srcH, boxPx, scale = 1f)
        assertEquals(0f, topClamped.x, 0.01f)
        val topTransform = computeMeowsicCropTransform(srcW, srcH, boxPx, boxPx, 1f, topClamped)
        assertEquals(0f, mapSourceY(topTransform, srcH, 0f), 0.05f)
        assertEquals(0f, mapSourceX(topTransform, srcW, 0f), 0.05f)
        assertEquals(boxPx, mapSourceX(topTransform, srcW, srcW.toFloat()), 0.05f)

        // Extreme upward drag reveals very bottom edge (sy = srcH -> y = boxPx)
        val bottomClamped = clampMeowsicCropOffset(Offset(-250f, -5000f), srcW, srcH, boxPx, scale = 1f)
        assertEquals(0f, bottomClamped.x, 0.01f)
        val bottomTransform = computeMeowsicCropTransform(srcW, srcH, boxPx, boxPx, 1f, bottomClamped)
        assertEquals(boxPx, mapSourceY(bottomTransform, srcH, srcH.toFloat()), 0.05f)
    }

    @Test
    fun landscapePhotoAllowsFullLeftAndRightReachWithZeroGap() {
        val srcW = 2400
        val srcH = 1080
        val boxPx = 1000f

        val leftClamped = clampMeowsicCropOffset(Offset(5000f, 200f), srcW, srcH, boxPx, scale = 1f)
        assertEquals(0f, leftClamped.y, 0.01f)
        val leftTransform = computeMeowsicCropTransform(srcW, srcH, boxPx, boxPx, 1f, leftClamped)
        assertEquals(0f, mapSourceX(leftTransform, srcW, 0f), 0.05f)

        val rightClamped = clampMeowsicCropOffset(Offset(-5000f, -200f), srcW, srcH, boxPx, scale = 1f)
        assertEquals(0f, rightClamped.y, 0.01f)
        val rightTransform = computeMeowsicCropTransform(srcW, srcH, boxPx, boxPx, 1f, rightClamped)
        assertEquals(boxPx, mapSourceX(rightTransform, srcW, srcW.toFloat()), 0.05f)
    }

    @Test
    fun previewAndExportMaintainExactWysiwygParityWhenZoomed() {
        val srcW = 1080
        val srcH = 2400
        val previewBoxPx = 1000f
        val exportBoxPx = 800f
        val zoom = 2f

        val panned = clampMeowsicCropOffset(Offset(150f, -350f), srcW, srcH, previewBoxPx, zoom)
        val previewT = computeMeowsicCropTransform(srcW, srcH, previewBoxPx, previewBoxPx, zoom, panned)
        val exportT = computeMeowsicCropTransform(srcW, srcH, exportBoxPx, previewBoxPx, zoom, panned)

        val ratio = exportBoxPx / previewBoxPx
        val testPoints = listOf(Offset(0f, 0f), Offset(540f, 1200f), Offset(1080f, 2400f))
        for (pt in testPoints) {
            assertEquals(mapSourceX(previewT, srcW, pt.x) * ratio, mapSourceX(exportT, srcW, pt.x), 0.05f)
            assertEquals(mapSourceY(previewT, srcH, pt.y) * ratio, mapSourceY(exportT, srcH, pt.y), 0.05f)
        }
    }
}
