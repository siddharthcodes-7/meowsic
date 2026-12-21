package com.surya.meowsic.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.surya.meowsic.R
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.service.PlaybackCallbacks
import com.surya.meowsic.service.ServiceQueueSnapshot
import com.surya.meowsic.widget.MeowsicWidgetActions as Actions
import kotlinx.coroutines.runBlocking

internal fun ServiceQueueSnapshot.visibleQueue() =
    if (currentIndex !in queue.indices) IntRange.EMPTY else currentIndex..minOf(currentIndex + UPCOMING_LIMIT, queue.lastIndex)

internal suspend fun queueRow(context: Context, snapshot: ServiceQueueSnapshot, index: Int): RemoteViews {
    val song = snapshot.queue[index]
    return RemoteViews(context.packageName, R.layout.widget_meowsic_queue_item).apply {
        setTextViewText(R.id.track, song.title)
        setTextViewText(R.id.artist, song.artist)
        setViewVisibility(R.id.indicator, if (snapshot.currentIndex == index) View.VISIBLE else View.INVISIBLE)
        setContentDescription(R.id.art, null)
        MeowsicWidgetArtwork.load(context, song.thumbnailUrl, QUEUE_ART_PX, .18f)?.let { setImageViewBitmap(R.id.art, it.bitmap) }
        setOnClickFillInIntent(R.id.queue_row, Intent()
            .putExtra(Actions.EXTRA_QUEUE_INDEX, index)
            .putExtra(Actions.EXTRA_ITEM_ID, song.id)
            .putExtra(Actions.REVISION, snapshot.revision))
    }
}

@Suppress("DEPRECATION")
class MeowsicQueueWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
        private var snapshot = ServiceQueueSnapshot()
        override fun onCreate() = onDataSetChanged()
        override fun onDataSetChanged() {
            snapshot = PlaybackCallbacks.queueSnapshot.takeIf { it.current != null }
                ?: MeowsicCacheManager.restoredQueue(applicationContext)
        }
        override fun getCount() = snapshot.visibleQueue().count()
        override fun getViewAt(position: Int): RemoteViews? {
            val current = snapshot
            val index = current.currentIndex + position
            if (index !in current.visibleQueue()) return null
            return runBlocking { queueRow(applicationContext, current, index) }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
        override fun onDestroy() { snapshot = ServiceQueueSnapshot() }
    }
}
