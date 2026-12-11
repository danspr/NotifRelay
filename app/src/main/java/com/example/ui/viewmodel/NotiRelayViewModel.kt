package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.NotiRelayApp
import com.example.R
import com.example.data.local.DeliveryAttemptEntity
import com.example.data.local.DeliveryStatus
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.HourlyVolumePoint
import com.example.data.local.NotificationLogEntity
import com.example.data.local.ObservedAppInfo
import com.example.data.local.ThemeMode
import com.example.data.prefs.EngineSettings
import com.example.data.relay.DispatchResult
import com.example.data.relay.RelayPayloadBuilder
import com.example.service.ListenerStatusTracker
import com.example.service.NotiRelayListenerService
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardMetrics(
  val totalCount: Int = 0,
  val sentCount: Int = 0,
  val pendingCount: Int = 0,
  val failedCount: Int = 0,
  val skippedCount: Int = 0,
  val successRatePercent: Int = 100
)

data class InstalledAppOption(
  val packageName: String,
  val appName: String
)

data class TargetTestState(
  val isTesting: Boolean = false,
  val result: DispatchResult? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotiRelayViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as NotiRelayApp
  private val repository = app.container.repository

  val settings: StateFlow<EngineSettings> = repository.settingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EngineSettings())

  val targets: StateFlow<List<ForwardingTargetEntity>> = repository.allTargetsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val recentLogs: StateFlow<List<NotificationLogEntity>> = repository.recentLogsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val allLogs: StateFlow<List<NotificationLogEntity>> = repository.allLogsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val observedApps: StateFlow<List<ObservedAppInfo>> = repository.observedAppsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val isServiceBound: StateFlow<Boolean> = ListenerStatusTracker.isConnected

  private val _isNotificationAccessGranted = MutableStateFlow(
    ListenerStatusTracker.isNotificationAccessGranted(application)
  )
  val isNotificationAccessGranted: StateFlow<Boolean> = _isNotificationAccessGranted.asStateFlow()

  private val _isBatteryOptimizedIgnored = MutableStateFlow(
    ListenerStatusTracker.isBatteryOptimizationIgnored(application)
  )
  val isBatteryOptimizedIgnored: StateFlow<Boolean> = _isBatteryOptimizedIgnored.asStateFlow()

  val dashboardMetrics: StateFlow<DashboardMetrics> = repository.statusCountsFlow
    .map { counts ->
      val map = counts.associate { it.deliveryStatus to it.count }
      val sent = map[DeliveryStatus.SENT] ?: 0
      val partial = map[DeliveryStatus.PARTIAL] ?: 0
      val pending = map[DeliveryStatus.PENDING] ?: 0
      val failed = map[DeliveryStatus.FAILED] ?: 0
      val skipped = map[DeliveryStatus.SKIPPED] ?: 0
      val total = sent + partial + pending + failed + skipped
      val attempted = sent + partial + failed
      val rate = if (attempted == 0) 100 else ((sent + partial) * 100) / attempted
      DashboardMetrics(
        totalCount = total,
        sentCount = sent + partial,
        pendingCount = pending,
        failedCount = failed,
        skippedCount = skipped,
        successRatePercent = rate
      )
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMetrics())

  val hourlyActivity: StateFlow<List<HourlyVolumePoint>> = repository
    .observeLogsSince(System.currentTimeMillis() - 12L * 60L * 60L * 1000L)
    .map { logs -> computeHourlySeries(logs) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  // Logs filter state
  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _statusFilter = MutableStateFlow<DeliveryStatus?>(null)
  val statusFilter: StateFlow<DeliveryStatus?> = _statusFilter.asStateFlow()

  private val _packageFilter = MutableStateFlow<String?>(null)
  val packageFilter: StateFlow<String?> = _packageFilter.asStateFlow()

  val filteredLogs: StateFlow<List<NotificationLogEntity>> = combine(
    allLogs,
    _searchQuery,
    _statusFilter,
    _packageFilter
  ) { logs, query, status, pkg ->
    val q = query.trim().lowercase(Locale.ROOT)
    logs.filter { log ->
      val statusOk = status == null || log.deliveryStatus == status
      val pkgOk = pkg == null || log.packageName == pkg
      val queryOk = q.isEmpty() ||
        log.title.lowercase(Locale.ROOT).contains(q) ||
        log.text.lowercase(Locale.ROOT).contains(q) ||
        log.appName.lowercase(Locale.ROOT).contains(q) ||
        log.packageName.lowercase(Locale.ROOT).contains(q)
      statusOk && pkgOk && queryOk
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  // Selected log detail
  private val _selectedLogId = MutableStateFlow<Long?>(null)
  val selectedLog: StateFlow<NotificationLogEntity?> = _selectedLogId
    .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeLogById(id) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val selectedLogAttempts: StateFlow<List<DeliveryAttemptEntity>> = _selectedLogId
    .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeAttemptsForLog(id) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  // Target test & installed apps
  private val _targetTestState = MutableStateFlow<Map<Long, TargetTestState>>(emptyMap())
  val targetTestState: StateFlow<Map<Long, TargetTestState>> = _targetTestState.asStateFlow()

  private val _editorTestState = MutableStateFlow(TargetTestState())
  val editorTestState: StateFlow<TargetTestState> = _editorTestState.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppOption>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppOption>> = _installedApps.asStateFlow()

  private val _uiMessage = MutableStateFlow<String?>(null)
  val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

  init {
    refreshSystemStatuses()
    loadInstalledLauncherApps()
  }

  fun refreshSystemStatuses() {
    val granted = ListenerStatusTracker.isNotificationAccessGranted(app)
    _isNotificationAccessGranted.value = granted
    _isBatteryOptimizedIgnored.value = ListenerStatusTracker.isBatteryOptimizationIgnored(app)
    if (granted) {
      ListenerStatusTracker.requestRebindIfPermitted(app)
    }
  }

  private fun loadInstalledLauncherApps() {
    viewModelScope.launch {
      val list = withContext(Dispatchers.IO) {
        val pm = app.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = try {
          pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } catch (_: Throwable) {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(intent, 0)
        }
        activities
          .mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == app.packageName) return@mapNotNull null
            val label = info.loadLabel(pm).toString().ifBlank { pkg }
            InstalledAppOption(pkg, label)
          }
          .distinctBy { it.packageName }
          .sortedBy { it.appName.lowercase(Locale.ROOT) }
      }
      _installedApps.value = list
    }
  }

  fun setSearchQuery(q: String) {
    _searchQuery.value = q
  }

  fun setStatusFilter(status: DeliveryStatus?) {
    _statusFilter.value = status
  }

  fun setPackageFilter(pkg: String?) {
    _packageFilter.value = pkg
  }

  fun selectLog(logId: Long?) {
    _selectedLogId.value = logId
  }

  fun clearMessage() {
    _uiMessage.value = null
  }

  fun triggerDrainNow() {
    viewModelScope.launch {
      repository.triggerDrainNow()
      _uiMessage.value = "Background relay worker triggered"
    }
  }

  fun retryFailedLogs() {
    viewModelScope.launch {
      repository.retryFailedLogs()
      _uiMessage.value = "Failed notifications re-queued"
    }
  }

  fun retrySingleLog(logId: Long) {
    viewModelScope.launch {
      repository.retrySingleLog(logId)
      _uiMessage.value = "Re-queued for delivery"
    }
  }

  fun pushSingleLog(logId: Long) {
    viewModelScope.launch {
      repository.pushLogs(listOf(logId))
      _uiMessage.value = "Notification queued for push"
    }
  }

  fun pushFilteredLogs(logs: List<NotificationLogEntity>) {
    if (logs.isEmpty()) return
    viewModelScope.launch {
      repository.pushLogs(logs.map { it.id })
      _uiMessage.value = "Queued ${logs.size} notification(s) for push"
    }
  }

  fun pushAllLogs() {
    viewModelScope.launch {
      val count = repository.pushAllStoredLogs()
      _uiMessage.value = if (count > 0) {
        "Queued all $count stored notification(s) for push"
      } else {
        "No stored notifications to push"
      }
    }
  }

  fun deleteLog(logId: Long) {
    viewModelScope.launch {
      repository.deleteLog(logId)
      if (_selectedLogId.value == logId) _selectedLogId.value = null
    }
  }

  fun clearAllLogs() {
    viewModelScope.launch {
      repository.clearAllLogs()
      _selectedLogId.value = null
      _uiMessage.value = "All stored logs cleared"
    }
  }

  fun saveTarget(target: ForwardingTargetEntity) {
    viewModelScope.launch {
      repository.saveTarget(target)
      _uiMessage.value = "Saved '${target.name}'"
    }
  }

  fun setTargetEnabled(id: Long, enabled: Boolean) {
    viewModelScope.launch {
      repository.setTargetEnabled(id, enabled)
    }
  }

  fun deleteTarget(id: Long) {
    viewModelScope.launch {
      repository.deleteTarget(id)
      _uiMessage.value = "Destination removed"
    }
  }

  fun testTarget(target: ForwardingTargetEntity) {
    viewModelScope.launch {
      _targetTestState.value = _targetTestState.value + (target.id to TargetTestState(isTesting = true))
      val result = repository.testTarget(target)
      _targetTestState.value = _targetTestState.value + (target.id to TargetTestState(isTesting = false, result = result))
      _uiMessage.value = if (result.success) {
        "${target.name}: Test succeeded (${result.latencyMs}ms)"
      } else {
        "${target.name}: ${result.message}"
      }
    }
  }

  fun testEditorDraft(target: ForwardingTargetEntity) {
    viewModelScope.launch {
      _editorTestState.value = TargetTestState(isTesting = true)
      val result = repository.testTarget(target)
      _editorTestState.value = TargetTestState(isTesting = false, result = result)
    }
  }

  fun resetEditorTestState() {
    _editorTestState.value = TargetTestState()
  }

  /**
   * Simulates a notification either via the Android OS NotificationManager (when Notification Access
   * & POST_NOTIFICATIONS are granted) or directly through the capture pipeline if testing locally.
   */
  fun sendDiagnosticTestNotification(postToSystemTray: Boolean) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      if (postToSystemTray && isNotificationAccessGranted.value) {
        try {
          val notification = NotificationCompat.Builder(app, NotiRelayApp.CHANNEL_DIAGNOSTICS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Order #4829 Shipped")
            .setContentText("Your package is out for delivery. Tap to view tracking telemetry.")
            .setSubText("NotifRelay Diagnostic")
            .setAutoCancel(true)
            .apply {
              extras.putBoolean(NotiRelayListenerService.EXTRA_SIMULATION, true)
            }
            .build()
          NotificationManagerCompat.from(app).notify((now % 100_000).toInt(), notification)
          _uiMessage.value = "System notification posted to tray for listener capture"
          return@launch
        } catch (_: SecurityException) {
          // Fallback to direct pipeline simulation below
        }
      }

      repository.captureAndEnqueue(
        notificationKey = "sim|${now}",
        packageName = "com.example.demo.alerts",
        appName = "Sample Alerts",
        title = "Server CPU Alert (88%)",
        text = "Production node us-east-2 crossed threshold at ${RelayPayloadBuilder.formatReadableTimestamp(now)}.",
        subText = "Simulated Event",
        category = "status",
        channelId = "alerts_high",
        isOngoing = false,
        isGroupSummary = false,
        postedAt = now
      )
      _uiMessage.value = "Sample notification logged & queued for forwarding"
    }
  }

  fun buildExportJson(): String {
    val logs = allLogs.value
    val builder = StringBuilder()
    builder.append("[\n")
    logs.forEachIndexed { idx, log ->
      builder.append("  ").append(RelayPayloadBuilder.buildWebhookJson(log, "Android Device", pretty = false))
      if (idx < logs.lastIndex) builder.append(',')
      builder.append('\n')
    }
    builder.append("]")
    return builder.toString()
  }

  fun setForwardingEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setForwardingEnabled(enabled) }
  }

  fun setIgnoreOngoing(ignore: Boolean) {
    viewModelScope.launch { repository.setIgnoreOngoing(ignore) }
  }

  fun setIgnoreGroupSummary(ignore: Boolean) {
    viewModelScope.launch { repository.setIgnoreGroupSummary(ignore) }
  }

  fun setDeduplicateWindowSec(seconds: Int) {
    viewModelScope.launch { repository.setDeduplicateWindowSec(seconds) }
  }

  fun setWifiOnlyForwarding(wifiOnly: Boolean) {
    viewModelScope.launch { repository.setWifiOnlyForwarding(wifiOnly) }
  }

  fun setRetentionDays(days: Int) {
    viewModelScope.launch { repository.setRetentionDays(days) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  fun setNotifyOnFailure(notify: Boolean) {
    viewModelScope.launch { repository.setNotifyOnFailure(notify) }
  }

  fun setOnlySelectedApps(onlySelected: Boolean) {
    viewModelScope.launch { repository.setOnlySelectedApps(onlySelected) }
  }

  fun setSelectedAppPackages(packages: Set<String>) {
    viewModelScope.launch { repository.setSelectedAppPackages(packages) }
  }

  fun toggleSelectedApp(packageName: String) {
    viewModelScope.launch {
      val current = settings.value.selectedAppPackages
      val next = if (packageName in current) current - packageName else current + packageName
      repository.setSelectedAppPackages(next)
    }
  }

  private fun computeHourlySeries(logs: List<NotificationLogEntity>): List<HourlyVolumePoint> {
    val cal = Calendar.getInstance()
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val currentHourStart = cal.timeInMillis
    val labelFmt = SimpleDateFormat("HH", Locale.getDefault())

    val buckets = (11 downTo 0).map { offset ->
      val start = currentHourStart - offset * 3_600_000L
      val end = start + 3_600_000L
      val count = logs.count { it.capturedAt in start until end }
      HourlyVolumePoint(labelFmt.format(start), count)
    }
    return buckets
  }

  companion object {
    fun factory(application: Application): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
          return NotiRelayViewModel(application) as T
        }
      }
  }
}
