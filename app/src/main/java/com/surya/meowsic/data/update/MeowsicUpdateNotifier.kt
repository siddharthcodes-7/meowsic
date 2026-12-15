package com.surya.meowsic.data.update

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.surya.meowsic.MainActivity
import com.surya.meowsic.R

object MeowsicUpdateNotifier {

    const val CHANNEL_ID = "meowsic_updates"
    const val CHANNEL_NAME = "App Updates & Announcements"
    const val EXTRA_OPEN_UPDATE = "meowsic_extra_open_update"

    private const val PREFS_NAME = "meowsic_update_prefs"
    private const val KEY_LAST_NOTIFIED_VERSION_CODE = "last_notified_version_code"
    private const val KEY_LAST_NOTIFIED_VERSION_TAG = "last_notified_version_tag"
    private const val KEY_LAST_NOTIFIED_ANNOUNCEMENT_ID = "last_notified_announcement_id"

    private const val NOTIFICATION_ID_UPDATE = 4101
    private const val NOTIFICATION_ID_ANNOUNCEMENT = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new Meowsic release or announcement is available."
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showUpdateNotification(context: Context, updateInfo: MeowsicUpdateInfo) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastNotifiedCode = prefs.getInt(KEY_LAST_NOTIFIED_VERSION_CODE, 0)
        val lastNotifiedTag = prefs.getString(KEY_LAST_NOTIFIED_VERSION_TAG, null)

        if (updateInfo.versionCode > 0 && updateInfo.versionCode <= lastNotifiedCode) return
        if (updateInfo.versionCode <= 0 && lastNotifiedTag == updateInfo.versionName) return

        val title = "Meowsic v${updateInfo.versionName} is available"
        val body = updateInfo.changelog.firstOrNull { it.isNotBlank() }
            ?: "Tap to download and install the latest update."

        if (postAlertNotification(appContext, NOTIFICATION_ID_UPDATE, title, body)) {
            markVersionNotified(appContext, updateInfo.versionCode, updateInfo.versionName)
        }
    }

    fun showAnnouncementNotification(context: Context, announcement: MeowsicAnnouncement) {
        if (!announcement.enabled || announcement.id.isBlank()) return
        val appContext = context.applicationContext
        if (MeowsicUpdateManager.isAnnouncementDismissed(appContext, announcement.id)) return

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastNotifiedId = prefs.getString(KEY_LAST_NOTIFIED_ANNOUNCEMENT_ID, null)
        if (lastNotifiedId == announcement.id) return

        if (postAlertNotification(appContext, NOTIFICATION_ID_ANNOUNCEMENT, announcement.title, announcement.message)) {
            markAnnouncementNotified(appContext, announcement.id)
        }
    }

    fun markVersionNotified(context: Context, versionCode: Int, versionName: String = "") {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentCode = prefs.getInt(KEY_LAST_NOTIFIED_VERSION_CODE, 0)
        prefs.edit().apply {
            if (versionCode > currentCode) {
                putInt(KEY_LAST_NOTIFIED_VERSION_CODE, versionCode)
            }
            if (versionName.isNotBlank()) {
                putString(KEY_LAST_NOTIFIED_VERSION_TAG, versionName)
            }
        }.apply()
    }

    fun markAnnouncementNotified(context: Context, announcementId: String) {
        if (announcementId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_NOTIFIED_ANNOUNCEMENT_ID, announcementId)
            .apply()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun postAlertNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!canPostNotifications(context)) return false
        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIconRes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            R.drawable.ic_music_glass_monochrome
        } else {
            R.drawable.ic_music_glass_foreground
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }.isSuccess
    }
}
