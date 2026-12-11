package com.example

import com.example.data.local.ForwardingTargetEntity
import com.example.data.local.NotificationLogEntity
import com.example.data.local.TargetType
import com.example.data.relay.RelayPayloadBuilder
import com.example.data.relay.TargetFilterMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayPayloadBuilderTest {

  private val sampleLog = NotificationLogEntity(
    id = 42L,
    notificationKey = "0|com.bank.app|1|null|1000",
    packageName = "com.bank.app",
    appName = "Acme Bank",
    title = "Payment <Alert> & Receipt",
    text = "Card charged $25.00 at Coffee Shop",
    subText = "Checking",
    category = "msg",
    channelId = "transactions",
    postedAt = 1_730_000_000_000L
  )

  @Test
  fun `telegram payload escapes html entities safely`() {
    val json = RelayPayloadBuilder.buildTelegramJson(sampleLog, "-100123456")
    assertTrue(json.contains("-100123456"))
    assertTrue(json.contains("Payment &lt;Alert&gt; &amp; Receipt"))
    assertTrue(json.contains("\"parse_mode\":\"HTML\""))
  }

  @Test
  fun `webhook payload includes structured metadata`() {
    val json = RelayPayloadBuilder.buildWebhookJson(sampleLog, "Pixel 9")
    assertTrue(json.contains("\"packageName\":\"com.bank.app\""))
    assertTrue(json.contains("\"appName\":\"Acme Bank\""))
    assertTrue(json.contains("\"device\":\"Pixel 9\""))
  }

  @Test
  fun `hmac sha256 signature matches expected deterministic hex`() {
    val sig1 = RelayPayloadBuilder.computeHmacSha256("secret", "{\"ok\":true}")
    val sig2 = RelayPayloadBuilder.computeHmacSha256("secret", "{\"ok\":true}")
    assertEquals(64, sig1.length)
    assertEquals(sig1, sig2)
  }

  @Test
  fun `parseCustomHeaders ignores Content-Type and parses key value pairs`() {
    val headers = RelayPayloadBuilder.parseCustomHeaders(
      """
      Authorization: Bearer abc123
      Content-Type: text/plain
      X-Source: android
      """.trimIndent()
    )
    assertEquals(2, headers.size)
    assertEquals("Bearer abc123", headers["Authorization"])
    assertEquals("android", headers["X-Source"])
  }

  @Test
  fun `target filter matcher respects include, exclude, and keyword rules`() {
    val includeOnlyBank = ForwardingTargetEntity(
      name = "Bank Webhook",
      type = TargetType.WEBHOOK,
      includePackagesCsv = "com.bank.app, com.wallet",
      keywordFilter = "charged, deposit"
    )
    assertTrue(TargetFilterMatcher.matches(includeOnlyBank, sampleLog))

    val wrongKeyword = includeOnlyBank.copy(keywordFilter = "otp, verification")
    assertFalse(TargetFilterMatcher.matches(wrongKeyword, sampleLog))

    val excludedBank = ForwardingTargetEntity(
      name = "All Except Bank",
      type = TargetType.TELEGRAM,
      excludePackagesCsv = "com.bank.app"
    )
    assertFalse(TargetFilterMatcher.matches(excludedBank, sampleLog))
  }
}
