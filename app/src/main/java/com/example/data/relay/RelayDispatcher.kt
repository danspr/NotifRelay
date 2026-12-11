package com.example.data.relay

import android.os.Build
import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.NotificationLogEntity
import com.example.data.local.TargetType
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class DispatchResult(
  val success: Boolean,
  val statusCode: Int?,
  val message: String,
  val latencyMs: Long,
  val isRetryable: Boolean
)

class RelayDispatcher(
  private val httpClient: OkHttpClient = defaultOkHttpClient(),
  private val smtpClient: SmtpClient = SmtpClient()
) {
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val textMediaType = "text/plain; charset=utf-8".toMediaType()
  private val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

  suspend fun dispatch(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult =
    withContext(Dispatchers.IO) {
      val startMs = System.currentTimeMillis()
      val result = when (target.type) {
        TargetType.WEBHOOK -> sendWebhook(target, log)
        TargetType.TELEGRAM -> sendTelegram(target, log)
        TargetType.DISCORD -> sendDiscord(target, log)
        TargetType.SLACK -> sendSlack(target, log)
        TargetType.NTFY -> sendNtfy(target, log)
        TargetType.EMAIL_SMTP -> sendEmail(target, log)
      }
      val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      result.copy(latencyMs = elapsed)
    }

  suspend fun sendTest(target: ForwardingTargetEntity): DispatchResult {
    val testLog = NotificationLogEntity(
      id = 0L,
      notificationKey = "test|notirelay",
      packageName = "com.danspr.notifrelay",
      appName = "NotifRelay Test",
      title = "Relay Connection Verified",
      text = "This test notification confirms '${target.name}' is receiving events cleanly.",
      subText = "Diagnostic Ping",
      category = "status",
      channelId = "notirelay_diagnostics",
      isOngoing = false,
      postedAt = System.currentTimeMillis()
    )
    return dispatch(target, testLog)
  }

  private fun sendWebhook(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val url = target.endpointUrl.trim()
    if (!isValidHttpUrl(url)) {
      return DispatchResult(false, null, "Invalid webhook URL (must start with http:// or https://)", 0, false)
    }
    val payload = RelayPayloadBuilder.buildWebhookJson(log, deviceLabel)
    val builder = Request.Builder()
      .url(url)
      .post(payload.toRequestBody(jsonMediaType))
      .header("User-Agent", "NotifRelay/1.0")

    if (target.secretOrToken.isNotBlank()) {
      val sig = RelayPayloadBuilder.computeHmacSha256(target.secretOrToken.trim(), payload)
      builder.header("X-NotiRelay-Signature", "sha256=$sig")
      builder.header("X-Webhook-Secret", target.secretOrToken.trim())
    }

    RelayPayloadBuilder.parseCustomHeaders(target.customHeadersRaw).forEach { (k, v) ->
      runCatching { builder.header(k, v) }
    }

    return executeHttp(builder.build())
  }

  private fun sendTelegram(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val token = target.secretOrToken.trim()
    val chatId = target.chatIdOrRecipient.trim()
    if (token.isBlank() || chatId.isBlank()) {
      return DispatchResult(false, null, "Telegram Bot Token and Chat ID are required", 0, false)
    }
    val url = "https://api.telegram.org/bot$token/sendMessage"
    val payload = RelayPayloadBuilder.buildTelegramJson(log, chatId)
    val request = Request.Builder()
      .url(url)
      .post(payload.toRequestBody(jsonMediaType))
      .build()
    return executeHttp(request)
  }

  private fun sendDiscord(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val url = target.endpointUrl.trim()
    if (!isValidHttpUrl(url)) {
      return DispatchResult(false, null, "Invalid Discord webhook URL", 0, false)
    }
    val payload = RelayPayloadBuilder.buildDiscordJson(log)
    val request = Request.Builder()
      .url(url)
      .post(payload.toRequestBody(jsonMediaType))
      .build()
    return executeHttp(request)
  }

  private fun sendSlack(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val url = target.endpointUrl.trim()
    if (!isValidHttpUrl(url)) {
      return DispatchResult(false, null, "Invalid Slack webhook URL", 0, false)
    }
    val payload = RelayPayloadBuilder.buildSlackJson(log)
    val request = Request.Builder()
      .url(url)
      .post(payload.toRequestBody(jsonMediaType))
      .build()
    return executeHttp(request)
  }

  private fun sendNtfy(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val url = target.endpointUrl.trim()
    if (!isValidHttpUrl(url)) {
      return DispatchResult(false, null, "Invalid ntfy topic URL (e.g. https://ntfy.sh/my-topic)", 0, false)
    }
    val title = "${log.appName}: ${log.title}".trim(':', ' ')
    val body = log.text.ifBlank { "(No body text)" }
    val builder = Request.Builder()
      .url(url)
      .post(body.toRequestBody(textMediaType))
      .header("Title", title.take(120))
      .header("Tags", "bell,notirelay")

    if (target.secretOrToken.isNotBlank()) {
      builder.header("Authorization", "Bearer ${target.secretOrToken.trim()}")
    }
    return executeHttp(builder.build())
  }

  private fun sendEmail(target: ForwardingTargetEntity, log: NotificationLogEntity): DispatchResult {
    val result = smtpClient.sendEmail(
      config = SmtpConfig(
        host = target.smtpHost,
        port = target.smtpPort,
        username = target.smtpUser,
        password = target.smtpPassword,
        useDirectSsl = target.smtpUseSsl,
        recipient = target.chatIdOrRecipient
      ),
      subject = RelayPayloadBuilder.buildEmailSubject(log),
      body = RelayPayloadBuilder.buildEmailBody(log, deviceLabel)
    )
    val retryable = !result.success && (result.code == null || result.code in 400..499)
    return DispatchResult(
      success = result.success,
      statusCode = result.code,
      message = result.message,
      latencyMs = 0L,
      isRetryable = retryable
    )
  }

  private fun executeHttp(request: Request): DispatchResult {
    return try {
      httpClient.newCall(request).execute().use { response ->
        val code = response.code
        val ok = response.isSuccessful
        val detail = response.body?.string()?.take(180)?.trim().orEmpty()
        val msg = if (ok) {
          "HTTP $code OK"
        } else {
          "HTTP $code${if (detail.isNotBlank()) ": $detail" else ""}"
        }
        val retryable = !ok && (code == 408 || code == 429 || code >= 500)
        DispatchResult(ok, code, msg, 0L, retryable)
      }
    } catch (e: IOException) {
      DispatchResult(false, null, "Network error: ${e.message ?: "Connection failed"}", 0L, true)
    } catch (e: Exception) {
      DispatchResult(false, null, "Error: ${e.message ?: "Unexpected failure"}", 0L, false)
    }
  }

  private fun isValidHttpUrl(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

  companion object {
    fun defaultOkHttpClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
  }
}
