package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DeliveryStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NotifRelay", appName)
  }

  @Test
  fun `application initializes container cleanly`() {
    val app = ApplicationProvider.getApplicationContext<NotiRelayApp>()
    assertNotNull(app.container.database)
    assertNotNull(app.container.repository)
  }

  @Test
  fun `selected apps filter skips unselected app and supports manual push`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<NotiRelayApp>()
    val repo = app.container.repository
    repo.clearAllLogs()
    repo.setForwardingEnabled(true)
    repo.setOnlySelectedApps(true)
    repo.setSelectedAppPackages(setOf("com.whatsapp"))

    val skippedId = repo.captureAndEnqueue(
      notificationKey = "k1",
      packageName = "com.twitter.android",
      appName = "X",
      title = "New Mention",
      text = "Hello",
      subText = "",
      category = "social",
      channelId = "mentions",
      isOngoing = false,
      isGroupSummary = false,
      postedAt = System.currentTimeMillis()
    )
    val queuedId = repo.captureAndEnqueue(
      notificationKey = "k2",
      packageName = "com.whatsapp",
      appName = "WhatsApp",
      title = "Alice",
      text = "Ping",
      subText = "",
      category = "msg",
      channelId = "chats",
      isOngoing = false,
      isGroupSummary = false,
      postedAt = System.currentTimeMillis()
    )

    val logs = repo.allLogsFlow.first()
    val skippedLog = logs.first { it.id == skippedId }
    val queuedLog = logs.first { it.id == queuedId }
    assertEquals(DeliveryStatus.SKIPPED, skippedLog.deliveryStatus)
    assertEquals(DeliveryStatus.PENDING, queuedLog.deliveryStatus)

    // Manual push of specific notification re-queues it
    repo.pushLogs(listOf(skippedLog.id))
    val updated = repo.allLogsFlow.first().first { it.id == skippedId }
    assertEquals(DeliveryStatus.PENDING, updated.deliveryStatus)
  }
}
