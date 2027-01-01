package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val notifications =
        shadowOf(ApplicationProvider.getApplicationContext<Context>().getSystemService(NotificationManager::class.java))

    @Test
    fun `asks for the permission, and notifies with the total`() {
        assertEquals(
            listOf(Manifest.permission.POST_NOTIFICATIONS),
            shadowOf(compose.activity).lastRequestedPermission.requestedPermissions.toList(),
        )
        add("Label", "Amount", "Add", "120.3")
        assertNotification("Budget exceeded", "Total: 120.30 €")
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `notifies in French`() {
        add("Libellé", "Montant", "Ajouter", "120,3")
        assertNotification("Budget dépassé", "Total : 120,30 €")
    }

    @Test
    @Config(sdk = [26])
    fun `notifies without asking on the oldest Android version`() {
        assertNull(shadowOf(compose.activity).lastRequestedPermission)
        add("Label", "Amount", "Add", "100.01")
        assertNotification("Budget exceeded", "Total: 100.01 €")
    }

    private fun add(labelField: String, amountField: String, button: String, amount: String) {
        compose.onNodeWithContentDescription(labelField).performTextReplacement("Rent")
        compose.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        compose.onNodeWithText(button).performClick()
    }

    private fun assertNotification(title: String, text: String) {
        compose.waitUntil(5_000) {
            compose.waitForIdle() // runs what is posted on the main thread, which is the one of the test
            notifications.size() == 1
        }
        val notification = notifications.allNotifications.single()
        assertEquals(title, notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, notification.extras.getString(Notification.EXTRA_TEXT))
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }
}
