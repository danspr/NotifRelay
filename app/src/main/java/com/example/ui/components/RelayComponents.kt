package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DeliveryStatus
import com.example.data.local.HourlyVolumePoint
import com.example.data.local.ObservedAppInfo
import com.example.data.local.TargetType
import com.example.ui.viewmodel.InstalledAppOption
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusPendingAmber
import com.example.ui.theme.StatusSentGreen
import com.example.ui.theme.StatusSkippedSlate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun DeliveryStatusBadge(status: DeliveryStatus, modifier: Modifier = Modifier) {
  val (bgColor, fgColor, icon) = when (status) {
    DeliveryStatus.SENT -> Triple(
      StatusSentGreen.copy(alpha = 0.16f),
      StatusSentGreen,
      Icons.Filled.CheckCircle
    )
    DeliveryStatus.PENDING -> Triple(
      StatusPendingAmber.copy(alpha = 0.16f),
      StatusPendingAmber,
      Icons.Filled.Schedule
    )
    DeliveryStatus.PARTIAL -> Triple(
      StatusPendingAmber.copy(alpha = 0.16f),
      StatusPendingAmber,
      Icons.Filled.Warning
    )
    DeliveryStatus.FAILED -> Triple(
      StatusFailedRed.copy(alpha = 0.16f),
      StatusFailedRed,
      Icons.Filled.Error
    )
    DeliveryStatus.SKIPPED -> Triple(
      StatusSkippedSlate.copy(alpha = 0.16f),
      StatusSkippedSlate,
      Icons.Filled.FilterAlt
    )
  }

  Surface(
    color = bgColor,
    shape = RoundedCornerShape(999.dp),
    modifier = modifier
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = status.label,
        tint = fgColor,
        modifier = Modifier.size(13.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelMedium,
        color = fgColor,
        fontWeight = FontWeight.SemiBold
      )
    }
  }
}

fun targetTypeIcon(type: TargetType): ImageVector = when (type) {
  TargetType.WEBHOOK -> Icons.Filled.Webhook
  TargetType.TELEGRAM -> Icons.Filled.Send
  TargetType.EMAIL_SMTP -> Icons.Filled.AlternateEmail
  TargetType.DISCORD -> Icons.Filled.Forum
  TargetType.SLACK -> Icons.Filled.Tag
  TargetType.NTFY -> Icons.Filled.NotificationsActive
}

@Composable
fun TargetTypeIconBox(type: TargetType, modifier: Modifier = Modifier) {
  val tint = when (type) {
    TargetType.WEBHOOK -> MaterialTheme.colorScheme.primary
    TargetType.TELEGRAM -> Color(0xFF38BDF8)
    TargetType.EMAIL_SMTP -> Color(0xFFF59E0B)
    TargetType.DISCORD -> Color(0xFF818CF8)
    TargetType.SLACK -> Color(0xFF34D399)
    TargetType.NTFY -> Color(0xFFFB7185)
  }
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(42.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(tint.copy(alpha = 0.15f))
  ) {
    Icon(
      imageVector = targetTypeIcon(type),
      contentDescription = type.displayName,
      tint = tint,
      modifier = Modifier.size(22.dp)
    )
  }
}

@Composable
fun AppAvatarBadge(appName: String, packageName: String, modifier: Modifier = Modifier) {
  val palette = listOf(
    Color(0xFF0D9488),
    Color(0xFF0284C7),
    Color(0xFF6366F1),
    Color(0xFFD97706),
    Color(0xFF059669),
    Color(0xFFE11D48)
  )
  val color = palette[abs(packageName.hashCode()) % palette.size]
  val initials = appName
    .split(" ")
    .filter { it.isNotBlank() }
    .take(2)
    .joinToString("") { it.first().uppercaseChar().toString() }
    .ifBlank { "N" }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(40.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(color.copy(alpha = 0.18f))
  ) {
    Text(
      text = initials,
      style = MaterialTheme.typography.titleSmall,
      color = color,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Clip
    )
  }
}

@Composable
fun NotificationActivityChart(
  points: List<HourlyVolumePoint>,
  modifier: Modifier = Modifier
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val trackColor = MaterialTheme.colorScheme.surfaceVariant
  val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

  Column(modifier = modifier.fillMaxWidth()) {
    if (points.isEmpty()) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .height(96.dp)
      ) {
        Text(
          text = "Waiting for hourly telemetry...",
          style = MaterialTheme.typography.bodySmall,
          color = labelColor
        )
      }
      return
    }

    val maxCount = (points.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp)
    ) {
      val barCount = points.size
      val spacing = 8.dp.toPx()
      val totalSpacing = spacing * (barCount - 1)
      val barWidth = ((size.width - totalSpacing) / barCount).coerceAtLeast(4f)
      val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

      points.forEachIndexed { index, point ->
        val x = index * (barWidth + spacing)
        drawRoundRect(
          color = trackColor.copy(alpha = 0.55f),
          topLeft = Offset(x, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = corner
        )

        val ratio = point.count.toFloat() / maxCount.toFloat()
        val barHeight = if (point.count == 0) 4.dp.toPx() else (size.height * ratio).coerceAtLeast(10.dp.toPx())
        val y = size.height - barHeight
        val brush = Brush.verticalGradient(
          colors = if (point.count == 0) {
            listOf(trackColor, trackColor)
          } else {
            listOf(secondaryColor, primaryColor)
          },
          startY = y,
          endY = size.height
        )
        drawRoundRect(
          brush = brush,
          topLeft = Offset(x, y),
          size = Size(barWidth, barHeight),
          cornerRadius = corner
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth()
    ) {
      points.forEachIndexed { idx, point ->
        val showLabel = idx == 0 || idx == points.lastIndex || idx == points.size / 2
        Text(
          text = if (showLabel) "${point.hourLabel}h" else "",
          style = MaterialTheme.typography.labelSmall,
          color = labelColor
        )
      }
    }
  }
}

@Composable
fun LivePulseDot(active: Boolean, modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .size(10.dp)
      .clip(CircleShape)
      .background(if (active) StatusSentGreen else StatusPendingAmber)
  )
}

fun formatRelativeOrClock(epochMillis: Long): String {
  val diff = System.currentTimeMillis() - epochMillis
  return when {
    diff < 60_000L -> "Just now"
    diff < 3_600_000L -> "${diff / 60_000L}m ago"
    diff < 86_400_000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMillis))
    else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(epochMillis))
  }
}

fun maskSecretValue(value: String): String {
  val trimmed = value.trim()
  if (trimmed.length <= 8) return "••••"
  return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
}

@Composable
fun AppSelectionDialog(
  title: String,
  installedApps: List<InstalledAppOption>,
  observedApps: List<ObservedAppInfo>,
  initialSelection: Set<String>,
  onApply: (Set<String>) -> Unit,
  onDismiss: () -> Unit
) {
  val mergedApps = remember(installedApps, observedApps) {
    val map = linkedMapOf<String, String>()
    observedApps.forEach { map[it.packageName] = it.appName }
    installedApps.forEach { map.putIfAbsent(it.packageName, it.appName) }
    map.entries.map { InstalledAppOption(it.key, it.value) }
      .sortedBy { it.appName.lowercase(Locale.ROOT) }
  }
  var search by remember { mutableStateOf("") }
  var selected by remember(initialSelection) { mutableStateOf(initialSelection) }

  val filteredApps = remember(mergedApps, search) {
    val q = search.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) mergedApps
    else mergedApps.filter {
      it.appName.lowercase(Locale.ROOT).contains(q) ||
        it.packageName.lowercase(Locale.ROOT).contains(q)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = search,
          onValueChange = { search = it },
          placeholder = { Text("Search installed apps...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (filteredApps.isEmpty()) {
          Text(
            text = "No matching apps found.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        } else {
          LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
            items(filteredApps, key = { it.packageName }) { option ->
              val checked = option.packageName in selected
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    selected = if (checked) selected - option.packageName else selected + option.packageName
                  }
                  .padding(vertical = 4.dp)
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = {
                    selected = if (checked) selected - option.packageName else selected + option.packageName
                  }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = option.appName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = option.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onApply(selected) }) {
        Text("Apply (${selected.size})")
      }
    },
    dismissButton = {
      Row {
        if (selected.isNotEmpty()) {
          TextButton(onClick = { selected = emptySet() }) {
            Text("Clear")
          }
        }
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
      }
    }
  )
}

