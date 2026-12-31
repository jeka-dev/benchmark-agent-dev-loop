package com.example.expenses

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** On the oldest version of Android too. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 36])
class BudgetNotificationTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `is in English`() = assertNotification("Budget exceeded", "Total: 120.30 €")

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French`() = assertNotification("Budget dépassé", "Total : 120,30 €")

    private fun assertNotification(title: String, text: String) {
        notifyBudgetExceeded(application, BigDecimal("120.30"))

        val manager = application.getSystemService(NotificationManager::class.java)
        val notification = shadowOf(manager).allNotifications.single()
        assertEquals(title, notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, notification.extras.getString(Notification.EXTRA_TEXT))
        val opened = shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, opened.component?.className)
    }
}
