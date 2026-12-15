package com.surya.meowsic.data.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class MeowsicUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val result = runCatching {
            MeowsicUpdateManager.fetchRemoteOrThrow(applicationContext, isManualCheck = false)
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
        }

        val update = result.update
        val announcement = result.announcement
        if (update != null) {
            MeowsicUpdateNotifier.showUpdateNotification(applicationContext, update)
        } else if (announcement != null) {
            MeowsicUpdateNotifier.showAnnouncementNotification(applicationContext, announcement)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "meowsic_ota_update_check"
        private const val MAX_RETRY_ATTEMPTS = 3

        fun schedulePeriodicCheck(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<MeowsicUpdateCheckWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
