package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** From the screen to the notification. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun add(label: String, amount: String, labelName: String, amountName: String, button: String) {
        compose.onNode(hasContentDescription(labelName) and hasSetTextAction()).performTextInput(label)
        compose.onNode(hasContentDescription(amountName) and hasSetTextAction()).performTextInput(amount)
        compose.onNodeWithText(button).performClick()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun notifications() =
        shadowOf(compose.activity.getSystemService(NotificationManager::class.java)).allNotifications

    private fun assertNotification(title: String, text: String) {
        compose.waitUntil(10_000) { notifications().isNotEmpty() }
        val notification = notifications().single()
        assertEquals(title, notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, notification.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(
            MainActivity::class.java.name,
            shadowOf(notification.contentIntent).savedIntent.component?.className,
        )
    }

    @Test
    fun `asks for the permission, then notifies in English`() {
        val request = shadowOf(compose.activity).lastRequestedPermission
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), request.requestedPermissions.toList())

        add("Rent", "100", "Label", "Amount", "Add")
        waitForText("Total: 100.00 €")
        assertEquals(emptyList<Notification>(), notifications())
        add("Bread", "2.5", "Label", "Amount", "Add")
        waitForText("Total: 102.50 €")
        assertNotification("Budget exceeded", "Total: 102.50 €")
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `notifies in French`() {
        add("Loyer", "102,5", "Libellé", "Montant", "Ajouter")
        assertNotification("Budget dépassé", "Total : 102,50 €")
    }

    @Test
    @Config(sdk = [26])
    fun `notifies without asking on the oldest supported Android`() {
        assertNull(shadowOf(compose.activity).lastRequestedPermission)
        add("Rent", "102.5", "Label", "Amount", "Add")
        assertNotification("Budget exceeded", "Total: 102.50 €")
    }
}
