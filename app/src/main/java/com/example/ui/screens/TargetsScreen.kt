package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.TargetType
import com.example.ui.components.TargetTypeIconBox
import com.example.ui.components.formatRelativeOrClock
import com.example.ui.components.maskSecretValue
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusSentGreen
import com.example.ui.viewmodel.NotiRelayViewModel

@Composable
fun TargetsScreen(viewModel: NotiRelayViewModel) {
  val targets by viewModel.targets.collectAsStateWithLifecycle()
  val testStates by viewModel.targetTestState.collectAsStateWithLifecycle()
  val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
  val observedApps by viewModel.observedApps.collectAsStateWithLifecycle()
  val editorTestState by viewModel.editorTestState.collectAsStateWithLifecycle()

  var editingTarget by remember { mutableStateOf<ForwardingTargetEntity?>(null) }
  var isCreatingNew by remember { mutableStateOf(false) }
  var targetToDelete by remember { mutableStateOf<ForwardingTargetEntity?>(null) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = {
          viewModel.resetEditorTestState()
          editingTarget = ForwardingTargetEntity(
            name = "",
            type = TargetType.WEBHOOK
          )
          isCreatingNew = true
        },
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text("Add Destination") },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_target_fab")
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 840.dp)
          .fillMaxSize()
          .padding(horizontal = 16.dp)
      ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("Webhooks & Destinations", style = MaterialTheme.typography.headlineMedium)
        Text(
          text = "Route notifications to HTTP webhooks, Telegram bots, Email (SMTP), Discord, Slack, or ntfy.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (targets.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(24.dp)
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.size(64.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Webhook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.height(14.dp))
              Text("No Destinations Configured", style = MaterialTheme.typography.titleLarge)
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Tap Add Destination to connect a webhook endpoint, Telegram Bot, or SMTP email address.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
          ) {
            items(targets, key = { it.id }) { target ->
              val tState = testStates[target.id]
              TargetCard(
                target = target,
                isTesting = tState?.isTesting == true,
                onToggleEnabled = { enabled -> viewModel.setTargetEnabled(target.id, enabled) },
                onTest = { viewModel.testTarget(target) },
                onEdit = {
                  viewModel.resetEditorTestState()
                  editingTarget = target
                  isCreatingNew = false
                },
                onDelete = { targetToDelete = target }
              )
            }
          }
        }
      }
    }
  }

  editingTarget?.let { draft ->
    TargetEditorSheet(
      initialTarget = draft,
      isNew = isCreatingNew,
      installedApps = installedApps,
      observedApps = observedApps,
      testState = editorTestState,
      onTestDraft = { viewModel.testEditorDraft(it) },
      onSave = { saved ->
        viewModel.saveTarget(saved)
        editingTarget = null
      },
      onDismiss = { editingTarget = null }
    )
  }

  targetToDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { targetToDelete = null },
      title = { Text("Remove '${target.name}'?") },
      text = { Text("Notifications will no longer be forwarded to this destination.") },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.deleteTarget(target.id)
            targetToDelete = null
          }
        ) {
          Text("Delete", color = StatusFailedRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { targetToDelete = null }) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun TargetCard(
  target: ForwardingTargetEntity,
  isTesting: Boolean,
  onToggleEnabled: (Boolean) -> Unit,
  onTest: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("target_card_${target.id}")
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        TargetTypeIconBox(type = target.type)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = target.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = targetEndpointSummary(target),
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Switch(
          checked = target.isEnabled,
          onCheckedChange = onToggleEnabled,
          modifier = Modifier.testTag("target_switch_${target.id}")
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      val filterLabel = buildString {
        if (target.includePackagesCsv.isNotBlank()) {
          append("Only: ${target.includePackagesCsv}")
        } else if (target.excludePackagesCsv.isNotBlank()) {
          append("Except: ${target.excludePackagesCsv}")
        } else {
          append("All apps")
        }
        if (target.keywordFilter.isNotBlank()) {
          append(" • Keywords: ${target.keywordFilter}")
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
      ) {
        Text(
          text = filterLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
      }

      if (target.lastError != null || target.lastSuccessAt != null) {
        Spacer(modifier = Modifier.height(8.dp))
        if (target.lastError != null) {
          Text(
            text = "Last error: ${target.lastError}",
            style = MaterialTheme.typography.bodySmall,
            color = StatusFailedRed,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        } else if (target.lastSuccessAt != null) {
          Text(
            text = "Last delivered: ${formatRelativeOrClock(target.lastSuccessAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = StatusSentGreen
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        FilledTonalButton(
          onClick = onTest,
          enabled = !isTesting,
          modifier = Modifier.testTag("target_test_${target.id}")
        ) {
          if (isTesting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isTesting) "Testing..." else "Send Test")
        }

        Spacer(modifier = Modifier.weight(1f))

        IconButton(onClick = onEdit, modifier = Modifier.testTag("target_edit_${target.id}")) {
          Icon(Icons.Filled.Edit, contentDescription = "Edit target")
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("target_delete_${target.id}")) {
          Icon(Icons.Filled.Delete, contentDescription = "Delete target", tint = StatusFailedRed)
        }
      }
    }
  }
}

private fun targetEndpointSummary(target: ForwardingTargetEntity): String = when (target.type) {
  TargetType.TELEGRAM -> "Telegram chat: ${target.chatIdOrRecipient} (${maskSecretValue(target.secretOrToken)})"
  TargetType.EMAIL_SMTP -> "${target.chatIdOrRecipient} via ${target.smtpHost}:${target.smtpPort}"
  else -> target.endpointUrl
}
