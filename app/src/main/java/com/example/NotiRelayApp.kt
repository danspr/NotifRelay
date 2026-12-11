package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.Configuration
import com.example.data.local.NotiRelayDatabase
import com.example.data.prefs.SettingsPreferences
import com.example.data.relay.RelayDispatcher
import com.example.data.repository.NotiRelayRepository
import com.example.worker.LogRetentionWorker

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  val database: NotiRelayDatabase by lazy { NotiRelayDatabase.getInstance(appContext) }
  val settingsPrefs: SettingsPreferences by lazy { SettingsPreferences(appContext) }
  val dispatcher: RelayDispatcher by lazy { RelayDispatcher() }
  val repository: NotiRelayRepository by lazy {
    NotiRelayRepository(
      appContext = appContext,
      logDao = database.notificationLogDao(),
      targetDao = database.forwardingTargetDao(),
      attemptDao = database.deliveryAttemptDao(),
      settingsPrefs = settingsPrefs,
      dispatcher = dispatcher
    )
  }
}

class NotiRelayApp : Application(), Configuration.Provider {
  lateinit var container: AppContainer
    private set

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder()
      .setMinimumLoggingLevel(Log.INFO)
      .build()

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    createDiagnosticChannel()
    runCatching {
      LogRetentionWorker.schedulePeriodicCleanup(this)
    }
  }

  private fun createDiagnosticChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val channel = NotificationChannel(
        CHANNEL_DIAGNOSTICS,
        "Diagnostics & Test Alerts",
        NotificationManager.IMPORTANCE_DEFAULT
      ).apply {
        description = "Local test notifications and optional relay diagnostic alerts."
      }
      manager.createNotificationChannel(channel)
    }
  }

  companion object {
    const val CHANNEL_DIAGNOSTICS = "notirelay_diagnostics"
  }
}
