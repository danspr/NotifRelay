package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.ObservedAppInfo
import com.example.data.local.TargetType
import com.example.ui.components.AppSelectionDialog
import com.example.ui.components.targetTypeIcon
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusSentGreen
import com.example.ui.viewmodel.InstalledAppOption
import com.example.ui.viewmodel.TargetTestState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetEditorSheet(
  initialTarget: ForwardingTargetEntity,
  isNew: Boolean,
  installedApps: List<InstalledAppOption>,
  observedApps: List<ObservedAppInfo>,
  testState: TargetTestState,
  onTestDraft: (ForwardingTargetEntity) -> Unit,
  onSave: (ForwardingTargetEntity) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf(initialTarget.name) }
  var type by remember { mutableStateOf(initialTarget.type) }
  var endpointUrl by remember { mutableStateOf(initialTarget.endpointUrl) }
  var secretOrToken by remember { mutableStateOf(initialTarget.secretOrToken) }
  var chatIdOrRecipient by remember { mutableStateOf(initialTarget.chatIdOrRecipient) }
  var smtpHost by remember { mutableStateOf(initialTarget.smtpHost.ifBlank { "smtp.gmail.com" }) }
  var smtpPort by remember { mutableStateOf(initialTarget.smtpPort.toString()) }
  var smtpUser by remember { mutableStateOf(initialTarget.smtpUser) }
  var smtpPassword by remember { mutableStateOf(initialTarget.smtpPassword) }
  var smtpUseSsl by remember { mutableStateOf(initialTarget.smtpUseSsl) }
  var customHeadersRaw by remember { mutableStateOf(initialTarget.customHeadersRaw) }
  var includePackagesCsv by remember { mutableStateOf(initialTarget.includePackagesCsv) }
  var excludePackagesCsv by remember { mutableStateOf(initialTarget.excludePackagesCsv) }
  var keywordFilter by remember { mutableStateOf(initialTarget.keywordFilter) }

  var showSecret by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var appPickerTargetField by remember { mutableStateOf<String?>(null) }
  var filterScope by remember {
    mutableStateOf(
      when {
        initialTarget.includePackagesCsv.isNotBlank() -> "include"
        initialTarget.excludePackagesCsv.isNotBlank() -> "exclude"
        else -> "all"
      }
    )
  }

  val buildDraft: () -> ForwardingTargetEntity = {
    val resolvedName = name.trim().ifBlank { type.displayName }
    initialTarget.copy(
      name = resolvedName,
      type = type,
      endpointUrl = endpointUrl.trim(),
      secretOrToken = secretOrToken.trim(),
      chatIdOrRecipient = chatIdOrRecipient.trim(),
      smtpHost = smtpHost.trim(),
      smtpPort = smtpPort.toIntOrNull() ?: 587,
      smtpUser = smtpUser.trim(),
      smtpPassword = smtpPassword,
      smtpUseSsl = smtpUseSsl,
      customHeadersRaw = customHeadersRaw.trim(),
      includePackagesCsv = includePackagesCsv.trim(),
      excludePackagesCsv = excludePackagesCsv.trim(),
      keywordFilter = keywordFilter.trim()
    )
  }

  val validateDraft: (ForwardingTargetEntity) -> String? = { draft ->
    when (draft.type) {
      TargetType.TELEGRAM -> when {
        draft.secretOrToken.isBlank() -> "Telegram Bot Token is required"
        draft.chatIdOrRecipient.isBlank() -> "Telegram Chat ID is required"
        else -> null
      }
      TargetType.EMAIL_SMTP -> when {
        draft.smtpHost.isBlank() -> "SMTP Host is required"
        draft.smtpUser.isBlank() -> "SMTP Username / Sender Email is required"
        draft.smtpPassword.isBlank() -> "SMTP App Password is required"
        draft.chatIdOrRecipient.isBlank() -> "Recipient Email is required"
        else -> null
      }
      else -> when {
        !draft.endpointUrl.startsWith("http://", true) &&
          !draft.endpointUrl.startsWith("https://", true) -> "Enter a valid http:// or https:// URL"
        else -> null
      }
    }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp)
    ) {
      Text(
        text = if (isNew) "New Forwarding Destination" else "Edit Destination",
        style = MaterialTheme.typography.headlineSmall
      )
      Spacer(modifier = Modifier.height(12.dp))

      Text("Channel Type", style = MaterialTheme.typography.labelLarge)
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
      ) {
        TargetType.entries.forEach { entry ->
          FilterChip(
            selected = type == entry,
            onClick = {
              type = entry
              validationError = null
            },
            leadingIcon = {
              Icon(
                imageVector = targetTypeIcon(entry),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
            },
            label = { Text(entry.shortLabel) },
            modifier = Modifier.testTag("type_chip_${entry.name}")
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Destination Label") },
        placeholder = { Text("e.g. Ops Telegram / Personal Webhook") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("target_name_input")
      )

      Spacer(modifier = Modifier.height(10.dp))

      when (type) {
        TargetType.TELEGRAM -> {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Tip: Create a bot with @BotFather on Telegram to get your Bot Token, then message your bot and check @userinfobot for your numeric Chat ID.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(12.dp)
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedTextField(
            value = secretOrToken,
            onValueChange = { secretOrToken = it },
            label = { Text("Bot Token") },
            placeholder = { Text("123456789:ABCdef...") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = "Toggle token visibility"
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("telegram_token_input")
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedTextField(
            value = chatIdOrRecipient,
            onValueChange = { chatIdOrRecipient = it },
            label = { Text("Chat ID or @channel_username") },
            placeholder = { Text("e.g. 987654321 or -100...") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("telegram_chat_id_input")
          )
        }

        TargetType.EMAIL_SMTP -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = smtpHost == "smtp.gmail.com",
              onClick = {
                smtpHost = "smtp.gmail.com"
                smtpPort = "465"
                smtpUseSsl = true
              },
              label = { Text("Gmail (465)") }
            )
            FilterChip(
              selected = smtpHost == "smtp.office365.com",
              onClick = {
                smtpHost = "smtp.office365.com"
                smtpPort = "587"
                smtpUseSsl = false
              },
              label = { Text("Outlook (587)") }
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
              value = smtpHost,
              onValueChange = { smtpHost = it },
              label = { Text("SMTP Host") },
              singleLine = true,
              modifier = Modifier.weight(2f)
            )
            OutlinedTextField(
              value = smtpPort,
              onValueChange = { smtpPort = it.filter { ch -> ch.isDigit() } },
              label = { Text("Port") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Use Direct SSL (Port 465)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = smtpUseSsl, onCheckedChange = { smtpUseSsl = it })
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = smtpUser,
            onValueChange = { smtpUser = it },
            label = { Text("Sender Email / Username") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = smtpPassword,
            onValueChange = { smtpPassword = it },
            label = { Text("SMTP Password / App Password") },
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = "Toggle password visibility"
                )
              }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = chatIdOrRecipient,
            onValueChange = { chatIdOrRecipient = it },
            label = { Text("Forward To Email Address") },
            placeholder = { Text("alerts@example.com") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("email_recipient_input")
          )
        }

        else -> {
          OutlinedTextField(
            value = endpointUrl,
            onValueChange = { endpointUrl = it },
            label = {
              Text(
                when (type) {
                  TargetType.DISCORD -> "Discord Webhook URL"
                  TargetType.SLACK -> "Slack Incoming Webhook URL"
                  TargetType.NTFY -> "ntfy Topic URL"
                  else -> "Webhook Endpoint URL"
                }
              )
            },
            placeholder = {
              Text(
                when (type) {
                  TargetType.NTFY -> "https://ntfy.sh/my-notirelay-alerts"
                  else -> "https://example.com/webhooks/notifications"
                }
              )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("webhook_url_input")
          )

          if (type == TargetType.WEBHOOK || type == TargetType.NTFY) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = secretOrToken,
              onValueChange = { secretOrToken = it },
              label = {
                Text(
                  if (type == TargetType.NTFY) "Access Token (Optional)"
                  else "Signing Secret / Token (Optional)"
                )
              },
              placeholder = { Text("Adds X-NotiRelay-Signature HMAC header") },
              visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
              trailingIcon = {
                IconButton(onClick = { showSecret = !showSecret }) {
                  Icon(
                    imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = "Toggle secret visibility"
                  )
                }
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }

          if (type == TargetType.WEBHOOK) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = customHeadersRaw,
              onValueChange = { customHeadersRaw = it },
              label = { Text("Custom Headers (Optional)") },
              placeholder = { Text("Authorization: Bearer token\nX-Env: prod") },
              minLines = 2,
              maxLines = 4,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
      Text("App Routing & Filters", style = MaterialTheme.typography.titleSmall)
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
      ) {
        FilterChip(
          selected = filterScope == "all",
          onClick = {
            filterScope = "all"
            includePackagesCsv = ""
            excludePackagesCsv = ""
          },
          label = { Text("Push All Apps") }
        )
        FilterChip(
          selected = filterScope == "include",
          onClick = {
            filterScope = "include"
            excludePackagesCsv = ""
          },
          label = { Text("Selected Apps Only") }
        )
        FilterChip(
          selected = filterScope == "exclude",
          onClick = {
            filterScope = "exclude"
            includePackagesCsv = ""
          },
          label = { Text("Exclude Apps") }
        )
      }

      if (filterScope == "include") {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = includePackagesCsv,
          onValueChange = { includePackagesCsv = it },
          label = { Text("Selected App Packages") },
          placeholder = { Text("Tap app icon to choose apps") },
          trailingIcon = {
            IconButton(onClick = { appPickerTargetField = "include" }) {
              Icon(Icons.Filled.Apps, contentDescription = "Pick installed apps")
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
          onClick = { appPickerTargetField = "include" },
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Choose Selected Applications")
        }
      } else if (filterScope == "exclude") {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = excludePackagesCsv,
          onValueChange = { excludePackagesCsv = it },
          label = { Text("Excluded App Packages") },
          placeholder = { Text("e.g. com.android.systemui") },
          trailingIcon = {
            IconButton(onClick = { appPickerTargetField = "exclude" }) {
              Icon(Icons.Filled.Apps, contentDescription = "Pick installed apps")
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
          onClick = { appPickerTargetField = "exclude" },
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Choose Excluded Applications")
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      OutlinedTextField(
        value = keywordFilter,
        onValueChange = { keywordFilter = it },
        label = { Text("Keyword Match (comma-separated)") },
        placeholder = { Text("e.g. OTP, payment, urgent") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      validationError?.let { err ->
        Spacer(modifier = Modifier.height(10.dp))
        Text(err, style = MaterialTheme.typography.bodySmall, color = StatusFailedRed)
      }

      testState.result?.let { res ->
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          color = (if (res.success) StatusSentGreen else StatusFailedRed).copy(alpha = 0.14f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
          ) {
            Icon(
              imageVector = if (res.success) Icons.Filled.CheckCircle else Icons.Filled.Error,
              contentDescription = null,
              tint = if (res.success) StatusSentGreen else StatusFailedRed,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${res.message} (${res.latencyMs}ms)",
              style = MaterialTheme.typography.bodySmall,
              color = if (res.success) StatusSentGreen else StatusFailedRed
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = {
            val draft = buildDraft()
            val err = validateDraft(draft)
            if (err != null) {
              validationError = err
            } else {
              validationError = null
              onTestDraft(draft)
            }
          },
          enabled = !testState.isTesting,
          modifier = Modifier
            .weight(1f)
            .testTag("editor_test_button")
        ) {
          if (testState.isTesting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text("Test")
        }

        Button(
          onClick = {
            val draft = buildDraft()
            val err = validateDraft(draft)
            if (err != null) {
              validationError = err
            } else {
              onSave(draft)
            }
          },
          modifier = Modifier
            .weight(1.2f)
            .testTag("editor_save_button")
        ) {
          Text(if (isNew) "Save Destination" else "Update")
        }
      }
    }
  }

  appPickerTargetField?.let { field ->
    val currentCsv = if (field == "include") includePackagesCsv else excludePackagesCsv
    val initialSet = currentCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    AppSelectionDialog(
      title = if (field == "include") "Push Only Selected Apps" else "Exclude Selected Apps",
      installedApps = installedApps,
      observedApps = observedApps,
      initialSelection = initialSet,
      onApply = { chosen ->
        val joined = chosen.joinToString(", ")
        if (field == "include") includePackagesCsv = joined else excludePackagesCsv = joined
        appPickerTargetField = null
      },
      onDismiss = { appPickerTargetField = null }
    )
  }
}
