package com.surya.meowsic

import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.roundToInt
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.surya.meowsic.widget.textSurface
import com.surya.meowsic.widget.mixRibbon
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetLayoutTest {
    @Test fun allLayoutsInflateWithTheRemoteViewsClassFilter() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val layouts = listOf(
            R.layout.widget_meowsic_slim, R.layout.widget_meowsic_modern, R.layout.widget_meowsic_compact,
            R.layout.widget_meowsic_showcase, R.layout.widget_meowsic_quick, R.layout.widget_meowsic_playlists,
            R.layout.widget_meowsic_adaptive_compact, R.layout.widget_meowsic_adaptive,
            R.layout.widget_meowsic_vinyl, R.layout.widget_meowsic_turntable, R.layout.widget_meowsic_insights,
            R.layout.widget_meowsic_queue_item
        )
        instrumentation.runOnMainSync {
            val parent = FrameLayout(context)
            layouts.forEach { layout ->
                val views = RemoteViews(context.packageName, layout)
                if (layout != R.layout.widget_meowsic_queue_item) {
                    views.setInt(R.id.surface, "setColorFilter", Color.DKGRAY)
                }
                assertNotNull(views.apply(context, parent))
            }
        }
    }

    @Test fun quickMixesKeepsControlsAndAllFiveTilesInsideTheSmallestCard() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val card = RemoteViews(context.packageName, R.layout.widget_meowsic_quick)
                .apply(context, FrameLayout(context)) as ViewGroup
            val density = context.resources.displayMetrics.density
            fun dp(n: Int) = (n * density).roundToInt()
            fun exact(n: Int) = View.MeasureSpec.makeMeasureSpec(dp(n), View.MeasureSpec.EXACTLY)
            fun bounds(id: Int): Rect {
                val child = card.findViewById<View>(id)
                return Rect().also {
                    child.getDrawingRect(it)
                    card.offsetDescendantRectToMyCoords(child, it)
                }
            }
            card.findViewById<TextView>(R.id.track).apply {
                text = "Very long song title ".repeat(5)
                textSize = 32f
            }
            card.measure(exact(288), exact(158))
            card.layout(0, 0, dp(288), dp(158))
            val strip = bounds(R.id.mixes)
            for (id in listOf(R.id.prev, R.id.play, R.id.next)) {
                val button = bounds(id)
                assertTrue(button.height() >= dp(48) && button.width() >= dp(48))
                assertTrue(button.bottom <= strip.top)
            }
            for (id in listOf(R.id.tile0, R.id.tile1, R.id.tile2, R.id.tile3, R.id.tile4)) {
                val tile = bounds(id)
                assertTrue(strip.contains(tile) && tile.width() == tile.height())
            }
        }
    }

    @Test fun dynamicTextAndPillColoursHaveEnoughContrast() {
        for (hue in 0 until 360 step 15) {
            val color = Color.HSVToColor(floatArrayOf(hue.toFloat(), 1f, 1f))
            assertTrue(ColorUtils.calculateContrast(Color.BLACK, mixRibbon(color)) >= 4.5)
            for (quick in listOf(true, false)) {
                val surface = textSurface(color, quick)
                val subtitle = ColorUtils.compositeColors(0xD9FFFFFF.toInt(), surface)
                assertTrue(ColorUtils.calculateContrast(subtitle, surface) >= 4.5)
            }
        }
        assertTrue(ColorUtils.calculateContrast(Color.BLACK, mixRibbon(Color.BLACK)) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(Color.WHITE, 0xFFDC2039.toInt()) >= 4.5)
    }
}
