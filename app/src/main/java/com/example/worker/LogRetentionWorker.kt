package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.NotiRelayApp
import java.util.concurrent.TimeUnit

class LogRetentionWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? NotiRelayApp ?: return Result.success()
    return runCatching {
      app.container.repository.pruneExpiredLogs()
      Result.success()
    }.getOrDefault(Result.success())
  }

  companion object {
    private const val UNIQUE_CLEANUP_WORK = "notirelay_log_retention"

    fun schedulePeriodicCleanup(context: Context) {
      val constraints = Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .build()

      val request = PeriodicWorkRequestBuilder<LogRetentionWorker>(24, TimeUnit.HOURS)
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(context.applicationContext)
        .enqueueUniquePeriodicWork(
          UNIQUE_CLEANUP_WORK,
          ExistingPeriodicWorkPolicy.KEEP,
          request
        )
    }
  }
}
