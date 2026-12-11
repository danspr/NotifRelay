package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.NotiRelayApp
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object ListenerStatusTracker {
  private val _isConnected = MutableStateFlow(false)
  val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

  internal fun setConnected(connected: Boolean) {
    _isConnected.value = connected
  }

  fun isNotificationAccessGranted(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context)
      .contains(context.packageName)
  }

  fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun requestRebindIfPermitted(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isNotificationAccessGranted(context)) {
      runCatching {
        NotificationListenerService.requestRebind(
          ComponentName(context, NotiRelayListenerService::class.java)
        )
      }
    }
  }
}

class NotiRelayListenerService : NotificationListenerService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val appNameCache = ConcurrentHashMap<String, String>()

  override fun onListenerConnected() {
    super.onListenerConnected()
    ListenerStatusTracker.setConnected(true)
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    ListenerStatusTracker.setConnected(false)
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn == null) return
    val notification = sbn.notification ?: return
    val extras = notification.extras

    val isSimulation = extras?.getBoolean(EXTRA_SIMULATION, false) == true
    if (sbn.packageName == packageName && !isSimulation) {
      return
    }

    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
    val normalText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    val text = bigText.ifBlank { normalText }
    val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

    if (title.isBlank() && text.isBlank()) {
      return
    }

    val isOngoing = sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
    val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
    val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      notification.channelId.orEmpty()
    } else {
      ""
    }
    val category = notification.category.orEmpty()
    val resolvedAppName = if (isSimulation) {
      "NotifRelay Simulator"
    } else {
      resolveAppName(sbn.packageName)
    }

    val app = applicationContext as? NotiRelayApp ?: return
    val key = sbn.key ?: "${sbn.packageName}|${sbn.id}"
    val postedAt = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

    serviceScope.launch {
      app.container.repository.captureAndEnqueue(
        notificationKey = key,
        packageName = sbn.packageName,
        appName = resolvedAppName,
        title = title,
        text = text,
        subText = subText,
        category = category,
        channelId = channelId,
        isOngoing = isOngoing,
        isGroupSummary = isGroupSummary,
        postedAt = postedAt
      )
    }
  }

  override fun onDestroy() {
    ListenerStatusTracker.setConnected(false)
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun resolveAppName(pkg: String): String {
    appNameCache[pkg]?.let { return it }
    val name = try {
      val info = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
      packageManager.getApplicationLabel(info).toString()
    } catch (_: Throwable) {
      try {
        @Suppress("DEPRECATION")
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
      } catch (_: Throwable) {
        pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
      }
    }
    appNameCache[pkg] = name
    return name
  }

  companion object {
    const val EXTRA_SIMULATION = "notirelay_extra_simulation"
  }
}
