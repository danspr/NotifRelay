package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.R
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.NotificationLogEntity
import com.example.ui.components.AppAvatarBadge
import com.example.ui.components.AppSelectionDialog
import com.example.ui.components.DeliveryStatusBadge
import com.example.ui.components.LivePulseDot
import com.example.ui.components.NotificationActivityChart
import com.example.ui.components.TargetTypeIconBox
import com.example.ui.components.formatRelativeOrClock
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusPendingAmber
import com.example.ui.theme.StatusSentGreen
import com.example.ui.viewmodel.NotiRelayViewModel

@Composable
fun DashboardScreen(
  viewModel: NotiRelayViewModel,
  onOpenLogs: () -> Unit,
  onOpenTargets: () -> Unit,
  onOpenSettings: () -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val targets by viewModel.targets.collectAsStateWithLifecycle()
  val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
  val hourlyActivity by viewModel.hourlyActivity.collectAsStateWithLifecycle()
  val accessGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()
  val serviceBound by viewModel.isServiceBound.collectAsStateWithLifecycle()
  val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
  val observedApps by viewModel.observedApps.collectAsStateWithLifecycle()
  var showAppPicker by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatuses()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    viewModel.sendDiagnosticTestNotification(postToSystemTray = granted)
  }

  val onTriggerSample = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val hasPostPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (hasPostPerm) {
        viewModel.sendDiagnosticTestNotification(postToSystemTray = true)
      } else {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      viewModel.sendDiagnosticTestNotification(postToSystemTray = true)
    }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .widthIn(max = 840.dp)
        .fillMaxSize()
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column {
            Text(
              text = "NotifRelay",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = "Background Notification Router",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable { onOpenSettings() }
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
              LivePulseDot(active = accessGranted && settings.isForwardingEnabled)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = when {
                  !accessGranted -> "Access Needed"
                  !settings.isForwardingEnabled -> "Paused"
                  serviceBound -> "Listening"
                  else -> "Ready"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }
        }
      }

      // Hero Relay Status Card with generated artwork
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1420)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            Image(
              painter = painterResource(id = R.drawable.img_relay_banner),
              contentDescription = "NotifRelay telemetry routing artwork",
              contentScale = ContentScale.Crop,
              alpha = 0.45f,
              modifier = Modifier.matchParentSize()
            )
            Box(
              modifier = Modifier
                .matchParentSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      Color(0xCC081018),
                      Color(0xEE081018)
                    )
                  )
                )
            )

            Column(modifier = Modifier.padding(20.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (accessGranted) {
                      if (settings.isForwardingEnabled) "Relay Engine Active" else "Relay Forwarding Paused"
                    } else {
                      "Grant Notification Access"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = if (accessGranted) {
                      if (settings.wifiOnlyForwarding) {
                        "WorkManager active • Wi-Fi only mode"
                      } else {
                        "WorkManager active • Instant network delivery"
                      }
                    } else {
                      "Android requires Notification Access to capture incoming alerts in the background."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                  )
                }

                if (accessGranted) {
                  Switch(
                    checked = settings.isForwardingEnabled,
                    onCheckedChange = { viewModel.setForwardingEnabled(it) },
                    modifier = Modifier.testTag("master_forwarding_switch")
                  )
                }
              }

              Spacer(modifier = Modifier.height(16.dp))

              if (!accessGranted) {
                Button(
                  onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                  },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2DD4BF),
                    contentColor = Color(0xFF042F2E)
                  ),
                  modifier = Modifier.testTag("grant_listener_access_button")
                ) {
                  Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Open Notification Access Settings")
                }
              } else {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  FilledTonalButton(
                    onClick = onTriggerSample,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("simulate_notification_button")
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Bolt,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Capture", maxLines = 1)
                  }

                  OutlinedButton(
                    onClick = {
                      if (metrics.failedCount > 0) viewModel.retryFailedLogs() else viewModel.triggerDrainNow()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF99F6E4)),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("drain_queue_button")
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Sync,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (metrics.failedCount > 0) "Retry (${metrics.failedCount})" else "Flush Queue",
                      maxLines = 1
                    )
                  }
                }
              }
            }
          }
        }
      }

      // KPI Bento Row
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          MetricTile(
            label = "Captured",
            value = metrics.totalCount.toString(),
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
          )
          MetricTile(
            label = "Delivered",
            value = metrics.sentCount.toString(),
            accent = StatusSentGreen,
            modifier = Modifier.weight(1f)
          )
          MetricTile(
            label = if (metrics.failedCount > 0) "Failed" else "Queued",
            value = if (metrics.failedCount > 0) metrics.failedCount.toString() else metrics.pendingCount.toString(),
            accent = if (metrics.failedCount > 0) StatusFailedRed else StatusPendingAmber,
            modifier = Modifier.weight(1f)
          )
        }
      }

      // App Push Scope Card (Push All vs Selected Apps Only)
      item {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "App Push Scope",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = if (settings.onlySelectedApps) {
                    if (settings.selectedAppPackages.isEmpty()) {
                      "Selected apps mode active (no apps chosen yet)"
                    } else {
                      "Forwarding only from ${settings.selectedAppPackages.size} selected app(s)"
                    }
                  } else {
                    "Forwarding notifications from all installed apps"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              FilterChip(
                selected = !settings.onlySelectedApps,
                onClick = { viewModel.setOnlySelectedApps(false) },
                label = { Text("Push All Apps") },
                modifier = Modifier.testTag("scope_push_all_chip")
              )
              FilterChip(
                selected = settings.onlySelectedApps,
                onClick = { viewModel.setOnlySelectedApps(true) },
                label = {
                  val count = settings.selectedAppPackages.size
                  Text(if (count > 0) "Selected ($count)" else "Selected Apps")
                },
                modifier = Modifier.testTag("scope_selected_apps_chip")
              )
              Spacer(modifier = Modifier.weight(1f))
              if (settings.onlySelectedApps) {
                FilledTonalButton(
                  onClick = { showAppPicker = true },
                  modifier = Modifier.testTag("dashboard_pick_apps_button")
                ) {
                  Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Choose")
                }
              }
            }
          }
        }
      }

      // 12-Hour Activity Chart
      item {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              Column {
                Text(
                  text = "12-Hour Relay Volume",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = "Delivery success rate: ${metrics.successRatePercent}%",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(999.dp)
              ) {
                Text(
                  text = "${targets.count { it.isEnabled }} active targets",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }
            Spacer(modifier = Modifier.height(14.dp))
            NotificationActivityChart(points = hourlyActivity)
          }
        }
      }

      // Destinations Strip
      item {
        SectionHeader(
          title = "Forwarding Destinations",
          actionLabel = "Configure",
          onAction = onOpenTargets
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (targets.isEmpty()) {
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenTargets() }
              .testTag("empty_targets_cta")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(16.dp)
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add destination",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Add a Webhook, Telegram, or Email", style = MaterialTheme.typography.titleSmall)
                Text(
                  "No destinations configured yet. Tap to set up automatic forwarding.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(targets, key = { it.id }) { target ->
              TargetMiniCard(target = target, onClick = onOpenTargets)
            }
          }
        }
      }

      // Recent Logs Stream
      item {
        SectionHeader(
          title = "Recent Captured Logs",
          actionLabel = "View All",
          onAction = onOpenLogs
        )
      }

      if (recentLogs.isEmpty()) {
        item {
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "No notifications captured yet",
                style = MaterialTheme.typography.titleSmall
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Incoming device alerts will appear here automatically once Notification Access is enabled, or tap Test Capture above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      } else {
        items(recentLogs, key = { it.id }) { log ->
          RecentLogRowCard(log = log, onClick = onOpenLogs)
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
private fun MetricTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium,
        color = accent,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
private fun SectionHeader(
  title: String,
  actionLabel: String,
  onAction: () -> Unit
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth()
  ) {
    Text(text = title, style = MaterialTheme.typography.titleMedium)
    TextButton(onClick = onAction) {
      Text(actionLabel)
      Spacer(modifier = Modifier.width(4.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = null,
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

@Composable
private fun TargetMiniCard(
  target: ForwardingTargetEntity,
  onClick: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .width(210.dp)
      .clickable { onClick() }
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(12.dp)
    ) {
      TargetTypeIconBox(type = target.type)
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = target.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = if (target.isEnabled) "${target.type.shortLabel} • Active" else "${target.type.shortLabel} • Paused",
          style = MaterialTheme.typography.bodySmall,
          color = if (target.isEnabled) StatusSentGreen else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun RecentLogRowCard(
  log: NotificationLogEntity,
  onClick: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onClick() }
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(14.dp)
    ) {
      AppAvatarBadge(appName = log.appName, packageName = log.packageName)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = log.appName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = formatRelativeOrClock(log.capturedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = log.title.ifBlank { "(No Title)" },
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (log.text.isNotBlank()) {
          Text(
            text = log.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      DeliveryStatusBadge(status = log.deliveryStatus)
    }
  }
}
