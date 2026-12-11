package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DeliveryStatus(val label: String) {
  PENDING("Pending"),
  SENT("Sent"),
  PARTIAL("Partial"),
  FAILED("Failed"),
  SKIPPED("Filtered")
}

enum class TargetType(val displayName: String, val shortLabel: String) {
  WEBHOOK("Custom Webhook", "Webhook"),
  TELEGRAM("Telegram Bot", "Telegram"),
  EMAIL_SMTP("Email (SMTP)", "Email"),
  DISCORD("Discord Webhook", "Discord"),
  SLACK("Slack Webhook", "Slack"),
  NTFY("ntfy Topic", "ntfy")
}

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark")
}

@Entity(
  tableName = "notification_logs",
  indices = [
    Index(value = ["capturedAt"]),
    Index(value = ["deliveryStatus"]),
    Index(value = ["contentHash"]),
    Index(value = ["packageName"])
  ]
)
data class NotificationLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val notificationKey: String,
  val packageName: String,
  val appName: String,
  val title: String,
  val text: String,
  val subText: String = "",
  val category: String = "",
  val channelId: String = "",
  val isOngoing: Boolean = false,
  val postedAt: Long,
  val capturedAt: Long = System.currentTimeMillis(),
  val deliveryStatus: DeliveryStatus = DeliveryStatus.PENDING,
  val deliverySummary: String = "Queued for delivery",
  val attemptCount: Int = 0,
  val lastAttemptAt: Long? = null,
  val contentHash: String = ""
)

@Entity(tableName = "forwarding_targets")
data class ForwardingTargetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val type: TargetType,
  val isEnabled: Boolean = true,
  val endpointUrl: String = "",
  val secretOrToken: String = "",
  val chatIdOrRecipient: String = "",
  val smtpHost: String = "",
  val smtpPort: Int = 587,
  val smtpUser: String = "",
  val smtpPassword: String = "",
  val smtpUseSsl: Boolean = false,
  val customHeadersRaw: String = "",
  val includePackagesCsv: String = "",
  val excludePackagesCsv: String = "",
  val keywordFilter: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val lastSuccessAt: Long? = null,
  val lastError: String? = null
)

@Entity(
  tableName = "delivery_attempts",
  foreignKeys = [
    ForeignKey(
      entity = NotificationLogEntity::class,
      parentColumns = ["id"],
      childColumns = ["logId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index(value = ["logId"])]
)
data class DeliveryAttemptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val logId: Long,
  val targetId: Long,
  val targetName: String,
  val targetType: TargetType,
  val success: Boolean,
  val responseCode: Int? = null,
  val message: String,
  val latencyMs: Long,
  val attemptedAt: Long = System.currentTimeMillis()
)

data class StatusCount(
  val deliveryStatus: DeliveryStatus,
  val count: Int
)

data class ObservedAppInfo(
  val packageName: String,
  val appName: String
)

data class HourlyVolumePoint(
  val hourLabel: String,
  val count: Int
)
