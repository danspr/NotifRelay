package com.example.data.relay

import android.util.Base64
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class SmtpConfig(
  val host: String,
  val port: Int,
  val username: String,
  val password: String,
  val useDirectSsl: Boolean,
  val recipient: String
)

data class SmtpResult(
  val success: Boolean,
  val code: Int?,
  val message: String
)

/**
 * Lightweight, dependency-free SMTP client supporting SMTPS (port 465) and STARTTLS (port 587).
 */
class SmtpClient {
  fun sendEmail(config: SmtpConfig, subject: String, body: String): SmtpResult {
    val host = config.host.trim()
    val recipient = config.recipient.trim()
    val user = config.username.trim()
    if (host.isBlank() || recipient.isBlank() || user.isBlank() || config.password.isBlank()) {
      return SmtpResult(false, null, "Missing SMTP host, credentials, or recipient")
    }

    var socket: Socket? = null
    return try {
      val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
      socket = if (config.useDirectSsl || config.port == 465) {
        sslFactory.createSocket(host, config.port).apply {
          soTimeout = 15_000
          (this as SSLSocket).startHandshake()
        }
      } else {
        Socket().apply {
          connect(InetSocketAddress(host, config.port), 15_000)
          soTimeout = 15_000
        }
      }

      var reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
      var writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

      val greeting = readResponse(reader)
      if (!greeting.first.toString().startsWith("2")) {
        return SmtpResult(false, greeting.first, "SMTP greeting failed: ${greeting.second}")
      }

      sendLine(writer, "EHLO notirelay.local")
      var ehlo = readResponse(reader)
      if (!ehlo.first.toString().startsWith("2")) {
        return SmtpResult(false, ehlo.first, "EHLO failed: ${ehlo.second}")
      }

      if (!config.useDirectSsl && config.port != 465 && ehlo.second.contains("STARTTLS", ignoreCase = true)) {
        sendLine(writer, "STARTTLS")
        val startTlsResp = readResponse(reader)
        if (!startTlsResp.first.toString().startsWith("2")) {
          return SmtpResult(false, startTlsResp.first, "STARTTLS failed: ${startTlsResp.second}")
        }
        val tlsSocket = sslFactory.createSocket(socket, host, config.port, true) as SSLSocket
        tlsSocket.soTimeout = 15_000
        tlsSocket.startHandshake()
        socket = tlsSocket
        reader = BufferedReader(InputStreamReader(tlsSocket.getInputStream(), Charsets.UTF_8))
        writer = BufferedWriter(OutputStreamWriter(tlsSocket.getOutputStream(), Charsets.UTF_8))

        sendLine(writer, "EHLO notirelay.local")
        ehlo = readResponse(reader)
        if (!ehlo.first.toString().startsWith("2")) {
          return SmtpResult(false, ehlo.first, "Post-TLS EHLO failed: ${ehlo.second}")
        }
      }

      // Authenticate via AUTH LOGIN
      sendLine(writer, "AUTH LOGIN")
      val authChallenge = readResponse(reader)
      if (authChallenge.first != 334) {
        return SmtpResult(false, authChallenge.first, "AUTH LOGIN rejected: ${authChallenge.second}")
      }
      sendLine(writer, encodeBase64(user))
      val userResp = readResponse(reader)
      if (userResp.first != 334) {
        return SmtpResult(false, userResp.first, "SMTP username rejected: ${userResp.second}")
      }
      sendLine(writer, encodeBase64(config.password))
      val passResp = readResponse(reader)
      if (!passResp.first.toString().startsWith("2")) {
        return SmtpResult(false, passResp.first, "SMTP authentication failed: ${passResp.second}")
      }

      sendLine(writer, "MAIL FROM:<$user>")
      val mailFrom = readResponse(reader)
      if (!mailFrom.first.toString().startsWith("2")) {
        return SmtpResult(false, mailFrom.first, "MAIL FROM rejected: ${mailFrom.second}")
      }

      sendLine(writer, "RCPT TO:<$recipient>")
      val rcptTo = readResponse(reader)
      if (!rcptTo.first.toString().startsWith("2")) {
        return SmtpResult(false, rcptTo.first, "RCPT TO rejected: ${rcptTo.second}")
      }

      sendLine(writer, "DATA")
      val dataReady = readResponse(reader)
      if (dataReady.first != 354) {
        return SmtpResult(false, dataReady.first, "DATA rejected: ${dataReady.second}")
      }

      val rfcDate = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(Date())
      val message = buildString {
        append("From: NotifRelay <").append(user).append(">\r\n")
        append("To: <").append(recipient).append(">\r\n")
        append("Subject: ").append(subject).append("\r\n")
        append("Date: ").append(rfcDate).append("\r\n")
        append("MIME-Version: 1.0\r\n")
        append("Content-Type: text/plain; charset=UTF-8\r\n")
        append("\r\n")
        body.replace("\r\n", "\n").split('\n').forEach { line ->
          val escaped = if (line.startsWith(".")) ".$line" else line
          append(escaped).append("\r\n")
        }
        append(".")
      }
      sendLine(writer, message)
      val endData = readResponse(reader)
      if (!endData.first.toString().startsWith("2")) {
        return SmtpResult(false, endData.first, "Message send failed: ${endData.second}")
      }

      runCatching {
        sendLine(writer, "QUIT")
        readResponse(reader)
      }

      SmtpResult(true, endData.first, "Email delivered (${endData.first})")
    } catch (e: Exception) {
      SmtpResult(false, null, e.message ?: "SMTP connection error")
    } finally {
      runCatching { socket?.close() }
    }
  }

  private fun sendLine(writer: BufferedWriter, line: String) {
    writer.write(line)
    writer.write("\r\n")
    writer.flush()
  }

  private fun readResponse(reader: BufferedReader): Pair<Int, String> {
    val lines = mutableListOf<String>()
    var code = -1
    while (true) {
      val line = reader.readLine() ?: break
      lines.add(line)
      if (line.length >= 3) {
        code = line.substring(0, 3).toIntOrNull() ?: code
      }
      if (line.length < 4 || line[3] == ' ') {
        break
      }
    }
    return code to lines.joinToString(" | ")
  }

  private fun encodeBase64(value: String): String =
    Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}
