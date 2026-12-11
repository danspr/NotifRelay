package com.example.data.repository

import android.content.Context
import com.example.data.local.DeliveryAttemptDao
import com.example.data.local.DeliveryAttemptEntity
import com.example.data.local.DeliveryStatus
import com.example.data.local.ForwardingTargetDao
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.NotificationLogDao
import com.example.data.local.NotificationLogEntity
import com.example.data.local.ObservedAppInfo
import com.example.data.local.StatusCount
import com.example.data.local.ThemeMode
import com.example.data.prefs.EngineSettings
import com.example.data.prefs.SettingsPreferences
import com.example.data.relay.DispatchResult
import com.example.data.relay.RelayDispatcher
import com.example.data.relay.RelayPayloadBuilder
import com.example.data.relay.TargetFilterMatcher
import com.example.worker.NotificationForwardWorker
import kotlinx.coroutines.flow.Flow

class NotiRelayRepository(
  private val appContext: Context,
  private val logDao: NotificationLogDao,
  private val targetDao: ForwardingTargetDao,
  private val attemptDao: DeliveryAttemptDao,
  val settingsPrefs: SettingsPreferences,
  val dispatcher: RelayDispatcher
) {
  val allLogsFlow: Flow<List<NotificationLogEntity>> = logDao.observeAllLogs()
  val recentLogsFlow: Flow<List<NotificationLogEntity>> = logDao.observeRecentLogs(6)
  val statusCountsFlow: Flow<List<StatusCount>> = logDao.observeStatusCounts()
  val observedAppsFlow: Flow<List<ObservedAppInfo>> = logDao.observeObservedApps()
  val allTargetsFlow: Flow<List<ForwardingTargetEntity>> = targetDao.observeAllTargets()
  val settingsFlow: Flow<EngineSettings> = settingsPrefs.settingsFlow

  fun observeLogsSince(sinceMillis: Long): Flow<List<NotificationLogEntity>> =
    logDao.observeLogsSince(sinceMillis)

  fun observeLogById(id: Long): Flow<NotificationLogEntity?> = logDao.observeLogById(id)

  fun observeAttemptsForLog(logId: Long): Flow<List<DeliveryAttemptEntity>> =
    attemptDao.observeAttemptsForLog(logId)

  suspend fun captureAndEnqueue(
    notificationKey: String,
    packageName: String,
    appName: String,
    title: String,
    text: String,
    subText: String,
    category: String,
    channelId: String,
    isOngoing: Boolean,
    isGroupSummary: Boolean,
    postedAt: Long
  ): Long? {
    val settings = settingsPrefs.getCurrent()
    if (isOngoing && settings.ignoreOngoing) return null
    if (isGroupSummary && settings.ignoreGroupSummary) return null

    val hash = RelayPayloadBuilder.computeContentHash(packageName, title, text)
    if (settings.deduplicateWindowSec > 0) {
      val since = System.currentTimeMillis() - (settings.deduplicateWindowSec * 1000L)
      if (logDao.findRecentByHash(hash, since) != null) {
        return null
      }
    }

    val blockedByAppSelection = settings.onlySelectedApps &&
      !settings.selectedAppPackages.contains(packageName)

    val initialStatus = when {
      !settings.isForwardingEnabled -> DeliveryStatus.SKIPPED
      blockedByAppSelection -> DeliveryStatus.SKIPPED
      else -> DeliveryStatus.PENDING
    }
    val initialSummary = when {
      !settings.isForwardingEnabled -> "Stored locally (forwarding paused)"
      blockedByAppSelection -> "Skipped (app not in selected apps)"
      else -> "Queued for background relay"
    }

    val insertedId = logDao.insertLog(
      NotificationLogEntity(
        notificationKey = notificationKey,
        packageName = packageName,
        appName = appName,
        title = title,
        text = text,
        subText = subText,
        category = category,
        channelId = channelId,
        isOngoing = isOngoing,
        postedAt = postedAt,
        capturedAt = System.currentTimeMillis(),
        deliveryStatus = initialStatus,
        deliverySummary = initialSummary,
        contentHash = hash
      )
    )

    if (initialStatus == DeliveryStatus.PENDING) {
      NotificationForwardWorker.enqueueDrain(appContext, settings.wifiOnlyForwarding)
    }
    return insertedId
  }

  /**
   * Processes pending notifications in batches. Returns true if any item failed with a retryable error.
   */
  suspend fun drainPendingQueue(): Boolean {
    val settings = settingsPrefs.getCurrent()
    if (!settings.isForwardingEnabled) return false

    val enabledTargets = targetDao.getEnabledTargets()
    var shouldRetry = false

    while (true) {
      val batch = logDao.getLogsByStatus(DeliveryStatus.PENDING, limit = 25)
      if (batch.isEmpty()) break

      for (log in batch) {
        if (enabledTargets.isEmpty()) {
          logDao.updateLog(
            log.copy(
              deliveryStatus = DeliveryStatus.SKIPPED,
              deliverySummary = "No active forwarding targets configured",
              lastAttemptAt = System.currentTimeMillis()
            )
          )
          continue
        }

        val matchingTargets = enabledTargets.filter { TargetFilterMatcher.matches(it, log) }
        if (matchingTargets.isEmpty()) {
          logDao.updateLog(
            log.copy(
              deliveryStatus = DeliveryStatus.SKIPPED,
              deliverySummary = "Filtered out by target rules",
              lastAttemptAt = System.currentTimeMillis()
            )
          )
          continue
        }

        var successCount = 0
        var retryableFailure = false
        val summaries = mutableListOf<String>()

        for (target in matchingTargets) {
          val res = dispatcher.dispatch(target, log)
          attemptDao.insertAttempt(
            DeliveryAttemptEntity(
              logId = log.id,
              targetId = target.id,
              targetName = target.name,
              targetType = target.type,
              success = res.success,
              responseCode = res.statusCode,
              message = res.message,
              latencyMs = res.latencyMs
            )
          )
          if (res.success) {
            successCount++
            targetDao.updateTarget(
              target.copy(lastSuccessAt = System.currentTimeMillis(), lastError = null)
            )
            summaries.add("${target.name}: OK (${res.latencyMs}ms)")
          } else {
            if (res.isRetryable) retryableFailure = true
            targetDao.updateTarget(target.copy(lastError = res.message))
            summaries.add("${target.name}: ${res.message}")
          }
        }

        val newStatus = when {
          successCount == matchingTargets.size -> DeliveryStatus.SENT
          successCount > 0 -> DeliveryStatus.PARTIAL
          else -> DeliveryStatus.FAILED
        }
        if (retryableFailure && newStatus != DeliveryStatus.SENT) {
          shouldRetry = true
        }

        logDao.updateLog(
          log.copy(
            deliveryStatus = newStatus,
            deliverySummary = "$successCount/${matchingTargets.size} sent • ${summaries.firstOrNull().orEmpty()}",
            attemptCount = log.attemptCount + 1,
            lastAttemptAt = System.currentTimeMillis()
          )
        )
      }
    }

    return shouldRetry
  }

  suspend fun triggerDrainNow() {
    val settings = settingsPrefs.getCurrent()
    NotificationForwardWorker.enqueueDrain(appContext, settings.wifiOnlyForwarding, expedited = true)
  }

  suspend fun retryFailedLogs() {
    val count = logDao.requeueFailedAndPartial()
    if (count > 0) {
      triggerDrainNow()
    }
  }

  suspend fun retrySingleLog(logId: Long) {
    logDao.requeueLog(logId)
    triggerDrainNow()
  }

  suspend fun pushLogs(logIds: List<Long>) {
    if (logIds.isEmpty()) return
    logIds.chunked(250).forEach { chunk ->
      logDao.requeueLogsByIds(chunk)
    }
    triggerDrainNow()
  }

  suspend fun pushAllStoredLogs(): Int {
    val count = logDao.requeueAllLogs()
    if (count > 0) {
      triggerDrainNow()
    }
    return count
  }

  suspend fun deleteLog(id: Long) = logDao.deleteById(id)

  suspend fun clearAllLogs() = logDao.clearAll()

  suspend fun pruneExpiredLogs(): Int {
    val days = settingsPrefs.getCurrent().retentionDays
    if (days <= 0) return 0
    val cutoff = System.currentTimeMillis() - (days * 24L * 60L * 60L * 1000L)
    return logDao.deleteOlderThan(cutoff)
  }

  suspend fun saveTarget(target: ForwardingTargetEntity): Long {
    return if (target.id == 0L) {
      targetDao.insertTarget(target)
    } else {
      targetDao.updateTarget(target)
      target.id
    }
  }

  suspend fun setTargetEnabled(id: Long, enabled: Boolean) = targetDao.setTargetEnabled(id, enabled)

  suspend fun deleteTarget(id: Long) = targetDao.deleteById(id)

  suspend fun testTarget(target: ForwardingTargetEntity): DispatchResult = dispatcher.sendTest(target)

  suspend fun setForwardingEnabled(enabled: Boolean) {
    settingsPrefs.setForwardingEnabled(enabled)
    if (enabled) triggerDrainNow()
  }

  suspend fun setIgnoreOngoing(ignore: Boolean) = settingsPrefs.setIgnoreOngoing(ignore)
  suspend fun setIgnoreGroupSummary(ignore: Boolean) = settingsPrefs.setIgnoreGroupSummary(ignore)
  suspend fun setDeduplicateWindowSec(seconds: Int) = settingsPrefs.setDeduplicateWindowSec(seconds)
  suspend fun setWifiOnlyForwarding(wifiOnly: Boolean) = settingsPrefs.setWifiOnlyForwarding(wifiOnly)
  suspend fun setRetentionDays(days: Int) = settingsPrefs.setRetentionDays(days)
  suspend fun setThemeMode(mode: ThemeMode) = settingsPrefs.setThemeMode(mode)
  suspend fun setNotifyOnFailure(notify: Boolean) = settingsPrefs.setNotifyOnFailure(notify)
  suspend fun setOnlySelectedApps(onlySelected: Boolean) = settingsPrefs.setOnlySelectedApps(onlySelected)
  suspend fun setSelectedAppPackages(packages: Set<String>) = settingsPrefs.setSelectedAppPackages(packages)
}
