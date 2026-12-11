package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.ui.components.AppSelectionDialog
import com.example.ui.theme.StatusPendingAmber
import com.example.ui.theme.StatusSentGreen
import com.example.ui.viewmodel.NotiRelayViewModel

@Composable
fun SettingsScreen(viewModel: NotiRelayViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val accessGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()
  val batteryUnrestricted by viewModel.isBatteryOptimizedIgnored.collectAsStateWithLifecycle()
  val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
  val observedApps by viewModel.observedApps.collectAsStateWithLifecycle()
  var showAppPicker by remember { mutableStateOf(false) }

  var hasPostPermission by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    )
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatuses()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val postPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasPostPermission = granted
  }

  val exportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
          stream.write(viewModel.buildExportJson().toByteArray(Charsets.UTF_8))
        }
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .widthIn(max = 840.dp)
        .fillMaxSize()
    ) {
      item {
        Text("Engine & Preferences", style = MaterialTheme.typography.headlineMedium)
        Text(
          text = "Tune background WorkManager efficiency, noise filters, and system permissions.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      // System Permissions & Background Reliability
      item {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("System Access & Background Health", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))

            PermissionRow(
              icon = Icons.Filled.Security,
              title = "Notification Listener Access",
              statusText = if (accessGranted) "Granted & Bound" else "Required to read notifications",
              isHealthy = accessGranted,
              actionLabel = if (accessGranted) "Manage" else "Grant",
              onAction = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
              },
              testTag = "settings_listener_access_button"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            PermissionRow(
              icon = Icons.Filled.BatteryChargingFull,
              title = "Battery Optimization",
              statusText = if (batteryUnrestricted) {
                "Unrestricted (fastest delivery)"
              } else {
                "Standard Doze (WorkManager batched)"
              },
              isHealthy = batteryUnrestricted,
              actionLabel = "Settings",
              onAction = {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
              },
              testTag = "settings_battery_button"
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
              PermissionRow(
                icon = Icons.Filled.NotificationsActive,
                title = "Post Notifications (Tests)",
                statusText = if (hasPostPermission) "Granted" else "Optional for local test pings",
                isHealthy = hasPostPermission,
                actionLabel = if (hasPostPermission) "Allowed" else "Allow",
                onAction = {
                  if (!hasPostPermission) {
                    postPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                },
                testTag = "settings_post_notifications_button"
              )
            }
          }
        }
      }

      // Relay Engine Rules
      item {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Relay & Noise Filtering", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            ToggleRow(
              title = "Master Background Forwarding",
              subtitle = "Store incoming notifications and dispatch to active targets",
              checked = settings.isForwardingEnabled,
              onCheckedChange = { viewModel.setForwardingEnabled(it) },
              testTag = "settings_master_switch"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text("App Push Scope", style = MaterialTheme.typography.titleSmall)
            Text(
              text = if (settings.onlySelectedApps) {
                "Only forwarding notifications from ${settings.selectedAppPackages.size} selected app(s)."
              } else {
                "Forwarding notifications from all installed applications."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              FilterChip(
                selected = !settings.onlySelectedApps,
                onClick = { viewModel.setOnlySelectedApps(false) },
                label = { Text("Push All Apps") }
              )
              FilterChip(
                selected = settings.onlySelectedApps,
                onClick = { viewModel.setOnlySelectedApps(true) },
                label = { Text("Selected Apps (${settings.selectedAppPackages.size})") }
              )
              if (settings.onlySelectedApps) {
                OutlinedButton(
                  onClick = { showAppPicker = true },
                  modifier = Modifier.testTag("settings_choose_apps_button")
                ) {
                  Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Pick Apps")
                }
              }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            ToggleRow(
              title = "Wi-Fi Only Forwarding",
              subtitle = "Defer background network requests until connected to unmetered Wi-Fi",
              checked = settings.wifiOnlyForwarding,
              onCheckedChange = { viewModel.setWifiOnlyForwarding(it) },
              testTag = "settings_wifi_only_switch"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            ToggleRow(
              title = "Ignore Ongoing Notifications",
              subtitle = "Skip persistent progress bars, timers, and media playback controls",
              checked = settings.ignoreOngoing,
              onCheckedChange = { viewModel.setIgnoreOngoing(it) },
              testTag = "settings_ignore_ongoing_switch"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            ToggleRow(
              title = "Ignore Group Summaries",
              subtitle = "Prevent duplicate summary notifications when threaded messages arrive",
              checked = settings.ignoreGroupSummary,
              onCheckedChange = { viewModel.setIgnoreGroupSummary(it) },
              testTag = "settings_ignore_summary_switch"
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("Deduplication Window", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Drop identical title/body updates arriving within this interval.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
              listOf(0 to "Off", 5 to "5s", 10 to "10s", 30 to "30s", 60 to "60s").forEach { (sec, label) ->
                FilterChip(
                  selected = settings.deduplicateWindowSec == sec,
                  onClick = { viewModel.setDeduplicateWindowSec(sec) },
                  label = { Text(label) }
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Local Log Retention", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Automatically prune older stored logs in the background.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
              listOf(7 to "7 days", 14 to "14 days", 30 to "30 days", 0 to "Keep All").forEach { (days, label) ->
                FilterChip(
                  selected = settings.retentionDays == days,
                  onClick = { viewModel.setRetentionDays(days) },
                  label = { Text(label) }
                )
              }
            }
          }
        }
      }

      // Appearance & Data Export
      item {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Appearance & Data", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Text("Theme", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ThemeMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.themeMode == mode,
                  onClick = { viewModel.setThemeMode(mode) },
                  label = { Text(mode.label) }
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
              onClick = {
                exportLauncher.launch("notirelay_logs_${System.currentTimeMillis()}.json")
              },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("export_json_button")
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Export Stored Logs as JSON")
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }
    }
  }

  if (showAppPicker) {
    AppSelectionDialog(
      title = "Select Apps to Forward",
      installedApps = installedApps,
      observedApps = observedApps,
      initialSelection = settings.selectedAppPackages,
      onApply = { chosen ->
        viewModel.setSelectedAppPackages(chosen)
        viewModel.setOnlySelectedApps(true)
        showAppPicker = false
      },
      onDismiss = { showAppPicker = false }
    )
  }
}

@Composable
private fun PermissionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  statusText: String,
  isHealthy: Boolean,
  actionLabel: String,
  onAction: () -> Unit,
  testTag: String
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth()
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (isHealthy) StatusSentGreen else StatusPendingAmber,
      modifier = Modifier.size(24.dp)
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = if (isHealthy) StatusSentGreen else MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    OutlinedButton(
      onClick = onAction,
      modifier = Modifier.testTag(testTag)
    ) {
      Text(actionLabel)
    }
  }
}

@Composable
private fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag)
    )
  }
}
