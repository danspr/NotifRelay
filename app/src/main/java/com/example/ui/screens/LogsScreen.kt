package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DeliveryAttemptEntity
import com.example.data.local.DeliveryStatus
import com.example.data.local.NotificationLogEntity
import com.example.data.relay.RelayPayloadBuilder
import com.example.ui.components.AppAvatarBadge
import com.example.ui.components.DeliveryStatusBadge
import com.example.ui.components.formatRelativeOrClock
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusSentGreen
import com.example.ui.viewmodel.NotiRelayViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(viewModel: NotiRelayViewModel) {
  val context = LocalContext.current
  val logs by viewModel.filteredLogs.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
  val packageFilter by viewModel.packageFilter.collectAsStateWithLifecycle()
  val observedApps by viewModel.observedApps.collectAsStateWithLifecycle()
  val selectedLog by viewModel.selectedLog.collectAsStateWithLifecycle()
  val selectedAttempts by viewModel.selectedLogAttempts.collectAsStateWithLifecycle()

  var showAppMenu by remember { mutableStateOf(false) }
  var showClearDialog by remember { mutableStateOf(false) }
  var showPushAllDialog by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 840.dp)
        .fillMaxSize()
        .padding(horizontal = 16.dp)
    ) {
      Spacer(modifier = Modifier.height(16.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Notification Logs", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = "${logs.size} stored events",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          if (logs.isNotEmpty()) {
            FilledTonalButton(
              onClick = {
                if (logs.size > 5) {
                  showPushAllDialog = true
                } else {
                  viewModel.pushFilteredLogs(logs)
                }
              },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("push_all_logs_button")
            ) {
              Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (packageFilter != null) "Push App (${logs.size})" else "Push All")
            }
          }
          IconButton(
            onClick = { viewModel.retryFailedLogs() },
            modifier = Modifier.testTag("retry_all_failed_button")
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = "Retry failed logs")
          }
          IconButton(
            onClick = { showClearDialog = true },
            modifier = Modifier.testTag("clear_logs_button")
          ) {
            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all logs")
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { viewModel.setSearchQuery(it) },
        placeholder = { Text("Search title, message, or app...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { viewModel.setSearchQuery("") }) {
              Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("logs_search_input")
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
      ) {
        FilterChip(
          selected = statusFilter == null,
          onClick = { viewModel.setStatusFilter(null) },
          label = { Text("All") }
        )
        listOf(
          DeliveryStatus.SENT,
          DeliveryStatus.PENDING,
          DeliveryStatus.FAILED,
          DeliveryStatus.SKIPPED
        ).forEach { status ->
          FilterChip(
            selected = statusFilter == status,
            onClick = { viewModel.setStatusFilter(if (statusFilter == status) null else status) },
            label = { Text(status.label) }
          )
        }

        if (observedApps.isNotEmpty()) {
          Box {
            FilterChip(
              selected = packageFilter != null,
              onClick = { showAppMenu = true },
              leadingIcon = {
                Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              label = {
                val activeName = observedApps.firstOrNull { it.packageName == packageFilter }?.appName
                Text(activeName ?: "App Filter")
              }
            )
            DropdownMenu(
              expanded = showAppMenu,
              onDismissRequest = { showAppMenu = false }
            ) {
              DropdownMenuItem(
                text = { Text("All Apps") },
                onClick = {
                  viewModel.setPackageFilter(null)
                  showAppMenu = false
                }
              )
              observedApps.forEach { app ->
                DropdownMenuItem(
                  text = { Text(app.appName) },
                  onClick = {
                    viewModel.setPackageFilter(app.packageName)
                    showAppMenu = false
                  }
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (logs.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Filled.Inbox,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("No matching notification logs", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Captured notifications and their forwarding status will appear here.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          items(logs, key = { it.id }) { log ->
            LogItemCard(
              log = log,
              onPushNow = { viewModel.pushSingleLog(log.id) },
              onClick = { viewModel.selectLog(log.id) }
            )
          }
        }
      }
    }
  }

  selectedLog?.let { log ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { viewModel.selectLog(null) },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface
    ) {
      LogDetailSheetContent(
        log = log,
        attempts = selectedAttempts,
        onRetry = { viewModel.pushSingleLog(log.id) },
        onShare = {
          val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "[${log.appName}] ${log.title}")
            putExtra(Intent.EXTRA_TEXT, RelayPayloadBuilder.buildShareText(log))
          }
          context.startActivity(Intent.createChooser(shareIntent, "Forward notification to app"))
        },
        onDelete = { viewModel.deleteLog(log.id) }
      )
    }
  }

  if (showPushAllDialog) {
    val activeAppName = observedApps.firstOrNull { it.packageName == packageFilter }?.appName
    AlertDialog(
      onDismissRequest = { showPushAllDialog = false },
      title = {
        Text(
          if (activeAppName != null) "Push all from $activeAppName?"
          else "Push all ${logs.size} notifications?"
        )
      },
      text = {
        Text("This will forward all ${logs.size} matching notification(s) to your active webhook, Telegram, or email targets.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.pushFilteredLogs(logs)
            showPushAllDialog = false
          }
        ) {
          Text("Push All (${logs.size})")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPushAllDialog = false }) {
          Text("Cancel")
        }
      }
    )
  }

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      title = { Text("Clear all stored logs?") },
      text = { Text("This removes all captured notification history from local storage. Your webhook targets will remain intact.") },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.clearAllLogs()
            showClearDialog = false
          }
        ) {
          Text("Clear All", color = StatusFailedRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDialog = false }) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun LogItemCard(
  log: NotificationLogEntity,
  onPushNow: () -> Unit,
  onClick: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onClick() }
      .testTag("log_card_${log.id}")
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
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
        }
      }

      if (log.text.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = log.text,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = log.deliverySummary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        DeliveryStatusBadge(status = log.deliveryStatus)
        IconButton(
          onClick = onPushNow,
          modifier = Modifier.testTag("push_log_button_${log.id}")
        ) {
          Icon(
            imageVector = Icons.Filled.Send,
            contentDescription = "Push notification",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun LogDetailSheetContent(
  log: NotificationLogEntity,
  attempts: List<DeliveryAttemptEntity>,
  onRetry: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp)
      .padding(bottom = 28.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        AppAvatarBadge(appName = log.appName, packageName = log.packageName)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(log.appName, style = MaterialTheme.typography.titleMedium)
          Text(
            text = log.packageName,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      DeliveryStatusBadge(status = log.deliveryStatus)
    }

    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = log.title.ifBlank { "(No Title)" },
      style = MaterialTheme.typography.titleLarge
    )
    if (log.text.isNotBlank()) {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = log.text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface
      )
    }
    if (log.subText.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = log.subText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(16.dp))
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        Text(
          text = "Captured: ${RelayPayloadBuilder.formatReadableTimestamp(log.capturedAt)}",
          style = MonoCodeStyle
        )
        if (log.channelId.isNotBlank()) {
          Text(text = "Channel:  ${log.channelId}", style = MonoCodeStyle)
        }
        if (log.category.isNotBlank()) {
          Text(text = "Category: ${log.category}", style = MonoCodeStyle)
        }
        Text(text = "Summary:  ${log.deliverySummary}", style = MonoCodeStyle)
      }
    }

    if (attempts.isNotEmpty()) {
      Spacer(modifier = Modifier.height(16.dp))
      Text("Delivery Attempts", style = MaterialTheme.typography.titleSmall)
      Spacer(modifier = Modifier.height(8.dp))
      attempts.forEach { attempt ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
        ) {
          Icon(
            imageVector = if (attempt.success) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (attempt.success) StatusSentGreen else StatusFailedRed,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${attempt.targetName} (${attempt.targetType.shortLabel})",
              style = MaterialTheme.typography.labelLarge
            )
            Text(
              text = "${attempt.message} • ${attempt.latencyMs}ms",
              style = MonoCodeStyle,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      }
    }

    Spacer(modifier = Modifier.height(18.dp))
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Button(
        onClick = onRetry,
        modifier = Modifier
          .weight(1f)
          .testTag("detail_retry_button")
      ) {
        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          if (log.deliveryStatus == DeliveryStatus.FAILED || log.deliveryStatus == DeliveryStatus.PARTIAL) {
            "Retry Push"
          } else {
            "Push Now"
          }
        )
      }
      OutlinedButton(
        onClick = onShare,
        modifier = Modifier
          .weight(1f)
          .testTag("detail_share_button")
      ) {
        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Share App")
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("detail_delete_button")
      ) {
        Icon(Icons.Filled.Delete, contentDescription = "Delete log", tint = StatusFailedRed)
      }
    }
  }
}
