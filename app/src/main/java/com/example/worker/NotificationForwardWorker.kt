package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.NotiRelayApp
import java.util.concurrent.TimeUnit

class NotificationForwardWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? NotiRelayApp ?: return Result.failure()
    return try {
      val shouldRetry = app.container.repository.drainPendingQueue()
      if (shouldRetry && runAttemptCount < 5) {
        Result.retry()
      } else {
        Result.success()
      }
    } catch (e: Exception) {
      if (runAttemptCount < 5) Result.retry() else Result.failure()
    }
  }

  companion object {
    private const val UNIQUE_DRAIN_WORK = "notirelay_drain_queue"

    fun enqueueDrain(
      context: Context,
      wifiOnly: Boolean,
      expedited: Boolean = false
    ) {
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

      val builder = OneTimeWorkRequestBuilder<NotificationForwardWorker>()
        .setConstraints(constraints)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)

      if (expedited) {
        builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
      }

      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork(
          UNIQUE_DRAIN_WORK,
          ExistingWorkPolicy.APPEND_OR_REPLACE,
          builder.build()
        )
    }
  }
}
