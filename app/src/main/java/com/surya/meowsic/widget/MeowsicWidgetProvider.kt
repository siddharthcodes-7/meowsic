package com.surya.meowsic.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

open class MeowsicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)
    override fun onDisabled(context: Context) = refresh(context)

    private fun refresh(context: Context) {
        val pending = goAsync()
        MeowsicWidgetManager.refresh(context.applicationContext, pending::finish)
    }
}

class MeowsicSlimStripWidgetReceiver : MeowsicWidgetProvider()
class MeowsicModernFlowWidgetReceiver : MeowsicWidgetProvider()
class MeowsicCompactSquareWidgetReceiver : MeowsicWidgetProvider()
class MeowsicShowcaseWidgetReceiver : MeowsicWidgetProvider()
class MeowsicQuickMixWidgetReceiver : MeowsicWidgetProvider()
class MeowsicPlaylistsWidgetReceiver : MeowsicWidgetProvider()
class MeowsicAdaptiveQueueWidgetReceiver : MeowsicWidgetProvider()
class MeowsicVinylWidgetReceiver : MeowsicWidgetProvider()
class MeowsicVintageTurntableWidgetReceiver : MeowsicWidgetProvider()
class MeowsicInsightsWidgetReceiver : MeowsicWidgetProvider()
