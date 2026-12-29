package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
private val manager
    get() = instrumentation.targetContext.getSystemService(NotificationManager::class.java)

/** Otherwise the question of the application covers its screen. */
fun allowNotifications() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        instrumentation.uiAutomation
            .grantRuntimePermission(instrumentation.targetContext.packageName, POST_NOTIFICATIONS)
    }
}

private fun shown(): List<Notification> = manager.activeNotifications.map { it.notification }

private fun waitForCount(count: Int) {
    val deadline = SystemClock.uptimeMillis() + 10_000
    while (shown().size != count && SystemClock.uptimeMillis() < deadline) Thread.sleep(50)
    assertEquals(count, shown().size)
}

fun clearNotifications() {
    manager.cancelAll()
    waitForCount(0)
}

fun assertNoNotification() {
    // Leaves it the time to come.
    Thread.sleep(1_000)
    assertEquals(0, shown().size)
}

fun assertNotification(title: String, text: String) {
    waitForCount(1)
    val extras = shown().single().extras
    assertEquals(title, extras.getString(Notification.EXTRA_TITLE))
    assertEquals(text, extras.getString(Notification.EXTRA_TEXT))
}
