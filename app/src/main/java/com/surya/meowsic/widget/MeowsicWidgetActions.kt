package com.surya.meowsic.widget

import android.app.PendingIntent
import android.content.*
import android.net.Uri
import com.surya.meowsic.MainActivity

object MeowsicWidgetActions {
    private const val PREFIX = "com.surya.meowsic.widget.ACTION_"
    const val ACTION_PLAY_PAUSE = PREFIX + "PLAY_PAUSE"
    const val ACTION_NEXT = PREFIX + "NEXT"
    const val ACTION_PREV = PREFIX + "PREV"
    const val ACTION_TOGGLE_FAVOURITE = PREFIX + "TOGGLE_FAVOURITE"
    const val ACTION_PLAY_QUICK_MIX = PREFIX + "PLAY_QUICK_MIX"
    const val ACTION_PLAY_QUEUE_ITEM = PREFIX + "PLAY_QUEUE_ITEM"
    const val ACTION_OPEN_APP = PREFIX + "OPEN_APP"
    const val EXTRA_ITEM_ID = "item"
    const val EXTRA_IS_FAVOURITE_SONGS = "favourites"
    const val EXTRA_QUEUE_INDEX = "index"
    const val REVISION = "revision"

    fun open(context: Context, destination: String): PendingIntent = PendingIntent.getActivity(
        context, destination.hashCode(), Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_APP).putExtra("destination", destination)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun command(context: Context, action: String, id: String = ""): PendingIntent {
        val queue = action == ACTION_PLAY_QUEUE_ITEM
        val intent = Intent(context, MeowsicWidgetActionReceiver::class.java)
            .setAction(action).setData(Uri.Builder().scheme("meowsic").authority("widget").appendPath(id).build())
        if (!queue) intent.putExtra(EXTRA_ITEM_ID, id).putExtra(EXTRA_IS_FAVOURITE_SONGS, id == "favourites")
        return PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or if (queue) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE)
    }
}
