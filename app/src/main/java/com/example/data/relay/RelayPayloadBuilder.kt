package com.example.data.relay

import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.NotificationLogEntity
import com.example.data.local.TargetType
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object TargetFilterMatcher {
  fun matches(target: ForwardingTargetEntity, log: NotificationLogEntity): Boolean {
    val pkgLower = log.packageName.lowercase(Locale.ROOT)
    val appLower = log.appName.lowercase(Locale.ROOT)

    val includes = parseCsv(target.includePackagesCsv)
    if (includes.isNotEmpty()) {
      val matched = includes.any { token ->
        pkgLower == token || pkgLower.contains(token) || appLower == token
      }
      if (!matched) return false
    }

    val excludes = parseCsv(target.excludePackagesCsv)
    if (excludes.isNotEmpty()) {
      val excluded = excludes.any { token ->
        pkgLower == token || pkgLower.contains(token) || appLower == token
      }
      if (excluded) return false
    }

    val keywords = parseCsv(target.keywordFilter)
    if (keywords.isNotEmpty()) {
      val haystack = buildString {
        append(log.title).append(' ')
        append(log.text).append(' ')
        append(log.subText).append(' ')
        append(log.appName)
      }.lowercase(Locale.ROOT)
      val anyKeyword = keywords.any { haystack.contains(it) }
      if (!anyKeyword) return false
    }

    return true
  }

  fun parseCsv(raw: String): List<String> =
    raw.split(',', '\n')
      .map { it.trim().lowercase(Locale.ROOT) }
      .filter { it.isNotEmpty() }
}

object RelayPayloadBuilder {
  private val prettyJson = Json { prettyPrint = true }

  fun formatIsoTimestamp(epochMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(epochMillis))
  }

  fun formatReadableTimestamp(epochMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(epochMillis))
  }

  fun buildWebhookJson(log: NotificationLogEntity, deviceLabel: String, pretty: Boolean = false): String {
    val obj: JsonObject = buildJsonObject {
      put("event", "notification.received")
      put("id", log.id)
      put("appName", log.appName)
      put("packageName", log.packageName)
      put("title", log.title)
      put("text", log.text)
      if (log.subText.isNotBlank()) put("subText", log.subText)
      if (log.category.isNotBlank()) put("category", log.category)
      if (log.channelId.isNotBlank()) put("channelId", log.channelId)
      put("isOngoing", log.isOngoing)
      put("postedAtMs", log.postedAt)
      put("postedAtIso", formatIsoTimestamp(log.postedAt))
      put("device", deviceLabel)
    }
    return if (pretty) prettyJson.encodeToString(JsonObject.serializer(), obj) else obj.toString()
  }

  fun buildTelegramJson(log: NotificationLogEntity, chatId: String): String {
    val messageText = buildString {
      append("<b>").append(escapeHtml(log.appName)).append("</b>")
      if (log.title.isNotBlank()) {
        append("\n<b>").append(escapeHtml(log.title)).append("</b>")
      }
      if (log.text.isNotBlank()) {
        append("\n").append(escapeHtml(log.text))
      }
      if (log.subText.isNotBlank()) {
        append("\n<i>").append(escapeHtml(log.subText)).append("</i>")
      }
      append("\n<code>").append(escapeHtml(log.packageName)).append(" · ")
      append(formatReadableTimestamp(log.postedAt)).append("</code>")
    }
    val obj = buildJsonObject {
      put("chat_id", chatId.trim())
      put("text", messageText)
      put("parse_mode", "HTML")
      put("disable_web_page_preview", true)
    }
    return obj.toString()
  }

  fun buildDiscordJson(log: NotificationLogEntity): String {
    val embed = buildJsonObject {
      put("title", log.title.ifBlank { log.appName }.take(256))
      put("description", log.text.ifBlank { "(No body text)" }.take(4000))
      put("color", 0x2DD4BF)
      put("timestamp", formatIsoTimestamp(log.postedAt))
      put(
        "footer",
        buildJsonObject {
          put("text", "${log.appName} (${log.packageName})")
        }
      )
    }
    val obj = buildJsonObject {
      put("username", "NotifRelay")
      put("embeds", buildJsonArray { add(embed) })
    }
    return obj.toString()
  }

  fun buildSlackJson(log: NotificationLogEntity): String {
    val fallback = "[${log.appName}] ${log.title}: ${log.text}".trim()
    val blocks: JsonArray = buildJsonArray {
      add(
        buildJsonObject {
          put("type", "section")
          put(
            "text",
            buildJsonObject {
              put("type", "mrkdwn")
              put(
                "text",
                buildString {
                  append("*").append(log.appName).append("*")
                  if (log.title.isNotBlank()) append(" — *").append(log.title).append("*")
                  if (log.text.isNotBlank()) append("\n").append(log.text)
                }
              )
            }
          )
        }
      )
      add(
        buildJsonObject {
          put("type", "context")
          put(
            "elements",
            buildJsonArray {
              add(
                buildJsonObject {
                  put("type", "mrkdwn")
                  put("text", "`${log.packageName}` · ${formatReadableTimestamp(log.postedAt)}")
                }
              )
            }
          )
        }
      )
    }
    val obj = buildJsonObject {
      put("text", fallback)
      put("blocks", blocks)
    }
    return obj.toString()
  }

  fun buildEmailSubject(log: NotificationLogEntity): String {
    val head = log.title.ifBlank { "New Notification" }
    return "[NotifRelay] ${log.appName}: $head".replace("\r", " ").replace("\n", " ").take(180)
  }

  fun buildEmailBody(log: NotificationLogEntity, deviceLabel: String): String = buildString {
    appendLine("Notification forwarded by NotifRelay")
    appendLine("======================================")
    appendLine("App:      ${log.appName} (${log.packageName})")
    if (log.title.isNotBlank()) appendLine("Title:    ${log.title}")
    if (log.text.isNotBlank()) appendLine("Message:  ${log.text}")
    if (log.subText.isNotBlank()) appendLine("Details:  ${log.subText}")
    if (log.channelId.isNotBlank()) appendLine("Channel:  ${log.channelId}")
    appendLine("Time:     ${formatReadableTimestamp(log.postedAt)} (${formatIsoTimestamp(log.postedAt)})")
    appendLine("Device:   $deviceLabel")
  }

  fun buildShareText(log: NotificationLogEntity): String = buildString {
    append("[").append(log.appName).append("] ")
    if (log.title.isNotBlank()) append(log.title).append("\n")
    if (log.text.isNotBlank()) append(log.text).append("\n")
    append("\nSource: ").append(log.packageName)
    append("\nTime: ").append(formatReadableTimestamp(log.postedAt))
  }

  fun computeHmacSha256(secret: String, payload: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun computeContentHash(packageName: String, title: String, text: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = md.digest("$packageName|$title|$text".toByteArray(Charsets.UTF_8))
    return bytes.take(16).joinToString("") { "%02x".format(it) }
  }

  fun parseCustomHeaders(raw: String): Map<String, String> {
    if (raw.isBlank()) return emptyMap()
    val result = linkedMapOf<String, String>()
    raw.lines().forEach { line ->
      val idx = line.indexOf(':')
      if (idx > 0) {
        val key = line.substring(0, idx).trim()
        val value = line.substring(idx + 1).trim()
        if (key.isNotEmpty() && !key.equals("Content-Type", ignoreCase = true)) {
          result[key] = value
        }
      }
    }
    return result
  }

  fun previewPayloadForTarget(target: ForwardingTargetEntity, log: NotificationLogEntity, deviceLabel: String): String {
    return when (target.type) {
      TargetType.WEBHOOK -> buildWebhookJson(log, deviceLabel, pretty = true)
      TargetType.TELEGRAM -> buildTelegramJson(log, target.chatIdOrRecipient.ifBlank { "<chat_id>" })
      TargetType.DISCORD -> buildDiscordJson(log)
      TargetType.SLACK -> buildSlackJson(log)
      TargetType.NTFY -> "${log.title.ifBlank { log.appName }}\n\n${log.text}"
      TargetType.EMAIL_SMTP -> "Subject: ${buildEmailSubject(log)}\n\n${buildEmailBody(log, deviceLabel)}"
    }
  }

  private fun escapeHtml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
}
