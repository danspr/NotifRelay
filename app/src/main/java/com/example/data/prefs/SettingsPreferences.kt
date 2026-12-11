package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "notirelay_settings")

data class EngineSettings(
  val isForwardingEnabled: Boolean = true,
  val ignoreOngoing: Boolean = true,
  val ignoreGroupSummary: Boolean = true,
  val deduplicateWindowSec: Int = 10,
  val wifiOnlyForwarding: Boolean = false,
  val retentionDays: Int = 14,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val notifyOnFailure: Boolean = false,
  val onlySelectedApps: Boolean = false,
  val selectedAppPackages: Set<String> = emptySet()
)

class SettingsPreferences(private val context: Context) {

  private object Keys {
    val FORWARDING_ENABLED = booleanPreferencesKey("forwarding_enabled")
    val IGNORE_ONGOING = booleanPreferencesKey("ignore_ongoing")
    val IGNORE_GROUP_SUMMARY = booleanPreferencesKey("ignore_group_summary")
    val DEDUP_WINDOW_SEC = intPreferencesKey("dedup_window_sec")
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val RETENTION_DAYS = intPreferencesKey("retention_days")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val NOTIFY_ON_FAILURE = booleanPreferencesKey("notify_on_failure")
    val ONLY_SELECTED_APPS = booleanPreferencesKey("only_selected_apps")
    val SELECTED_APP_PACKAGES = stringSetPreferencesKey("selected_app_packages")
  }

  val settingsFlow: Flow<EngineSettings> = context.dataStore.data.map { prefs ->
    EngineSettings(
      isForwardingEnabled = prefs[Keys.FORWARDING_ENABLED] ?: true,
      ignoreOngoing = prefs[Keys.IGNORE_ONGOING] ?: true,
      ignoreGroupSummary = prefs[Keys.IGNORE_GROUP_SUMMARY] ?: true,
      deduplicateWindowSec = prefs[Keys.DEDUP_WINDOW_SEC] ?: 10,
      wifiOnlyForwarding = prefs[Keys.WIFI_ONLY] ?: false,
      retentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
      themeMode = runCatching {
        ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
      }.getOrDefault(ThemeMode.SYSTEM),
      notifyOnFailure = prefs[Keys.NOTIFY_ON_FAILURE] ?: false,
      onlySelectedApps = prefs[Keys.ONLY_SELECTED_APPS] ?: false,
      selectedAppPackages = prefs[Keys.SELECTED_APP_PACKAGES] ?: emptySet()
    )
  }

  suspend fun getCurrent(): EngineSettings = settingsFlow.first()

  suspend fun setForwardingEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.FORWARDING_ENABLED] = enabled }
  }

  suspend fun setIgnoreOngoing(ignore: Boolean) {
    context.edit { it[Keys.IGNORE_ONGOING] = ignore }
  }

  suspend fun setIgnoreGroupSummary(ignore: Boolean) {
    context.edit { it[Keys.IGNORE_GROUP_SUMMARY] = ignore }
  }

  suspend fun setDeduplicateWindowSec(seconds: Int) {
    context.edit { it[Keys.DEDUP_WINDOW_SEC] = seconds }
  }

  suspend fun setWifiOnlyForwarding(wifiOnly: Boolean) {
    context.edit { it[Keys.WIFI_ONLY] = wifiOnly }
  }

  suspend fun setRetentionDays(days: Int) {
    context.edit { it[Keys.RETENTION_DAYS] = days }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setNotifyOnFailure(notify: Boolean) {
    context.edit { it[Keys.NOTIFY_ON_FAILURE] = notify }
  }

  suspend fun setOnlySelectedApps(onlySelected: Boolean) {
    context.edit { it[Keys.ONLY_SELECTED_APPS] = onlySelected }
  }

  suspend fun setSelectedAppPackages(packages: Set<String>) {
    context.edit { it[Keys.SELECTED_APP_PACKAGES] = packages }
  }

  private suspend inline fun Context.edit(crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
    dataStore.edit { block(it) }
  }
}
