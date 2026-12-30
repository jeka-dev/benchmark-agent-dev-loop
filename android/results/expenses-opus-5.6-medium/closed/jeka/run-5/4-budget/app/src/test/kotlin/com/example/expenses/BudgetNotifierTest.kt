package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class BudgetNotifierTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun notification(total: String): Notification {
        BudgetNotifier(context).notifyExceeded(BigDecimal(total))
        val manager = context.getSystemService(NotificationManager::class.java)
        return shadowOf(manager).allNotifications.single()
    }

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Test
    fun `notifies the total, and opens the application`() {
        val notification = notification("120.5")
        assertEquals("Budget exceeded", notification.text(Notification.EXTRA_TITLE))
        assertEquals("Total: 120.50 €", notification.text(Notification.EXTRA_TEXT))
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `notifies in French when the language is French`() {
        val notification = notification("120.5")
        assertEquals("Budget dépassé", notification.text(Notification.EXTRA_TITLE))
        assertEquals("Total : 120,50 €", notification.text(Notification.EXTRA_TEXT))
    }

    private fun permissionAskedAtStart(): String? {
        var asked: String? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { asked = shadowOf(it).lastRequestedPermission?.requestedPermissions?.single() }
        }
        return asked
    }

    @Test
    @Config(sdk = [33])
    fun `asks for the notifications from Android 13`() {
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, permissionAskedAtStart())
    }

    @Test
    @Config(sdk = [32])
    fun `asks for nothing before Android 13`() {
        assertNull(permissionAskedAtStart())
    }
}
