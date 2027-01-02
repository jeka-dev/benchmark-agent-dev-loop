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

@RunWith(AndroidJUnit4::class)
class BudgetNotifierTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `notifies with the total, and opens the app`() {
        val notification = notifyExceeded()
        assertEquals("Budget exceeded", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Total: 120.30 €", notification.extras.getString(Notification.EXTRA_TEXT))

        notification.contentIntent.send()
        assertEquals(MainActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }

    @Test
    @Config(qualifiers = "fr")
    fun `notifies in French`() {
        val notification = notifyExceeded()
        assertEquals("Budget dépassé", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Total : 120,30 €", notification.extras.getString(Notification.EXTRA_TEXT))
    }

    private fun notifyExceeded(): Notification {
        BudgetNotifier(app).notifyExceeded(BigDecimal("120.30"))
        return shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
    }
}
