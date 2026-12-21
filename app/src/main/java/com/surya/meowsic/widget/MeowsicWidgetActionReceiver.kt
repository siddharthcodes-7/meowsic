package com.surya.meowsic.widget

import android.content.*
import android.util.Log
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.surya.meowsic.service.MusicService
import com.surya.meowsic.service.PlaybackCallbacks
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

class MeowsicWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                PlaybackCallbacks.widgetAction?.let { action ->
                    val job = action(intent)
                    withTimeoutOrNull(8000) { job?.join() }
                    return@launch
                }
                // Binding a controller also creates the session after process death.
                val token = SessionToken(app, ComponentName(app, MusicService::class.java))
                val future = MediaController.Builder(app, token).buildAsync()
                try {
                    withContext(Dispatchers.IO) { future.get(4, TimeUnit.SECONDS) }
                    val action = PlaybackCallbacks.widgetAction?.invoke(intent)
                    withTimeoutOrNull(4500) { action?.join() }
                } finally {
                    MediaController.releaseFuture(future)
                }
            } catch (e: Exception) {
                Log.w("MeowsicWidget", "Could not connect to playback", e)
            } finally {
                pending.finish()
            }
        }
    }
}
