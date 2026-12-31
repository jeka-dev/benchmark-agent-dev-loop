package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val manager get() = compose.activity.getSystemService(NotificationManager::class.java)

    @Test
    fun `notifies once, until the total is back in the budget`() {
        add("A", "100", "Total: 100.00 €")
        assertNoNotification()

        add("B", "0.01", "Total: 100.01 €")
        assertNotification("Budget exceeded", "Total: 100.01 €")

        manager.cancelAll()
        add("C", "5", "Total: 105.01 €")
        assertNoNotification()

        // Still over the budget
        delete("C", "Total: 100.01 €")
        add("D", "5", "Total: 105.01 €")
        assertNoNotification()

        // Back to exactly the budget
        delete("D", "Total: 100.01 €")
        delete("B", "Total: 100.00 €")
        assertNoNotification()
        add("E", "20.3", "Total: 120.30 €")
        assertNotification("Budget exceeded", "Total: 120.30 €")
    }

    @Test
    @Config(qualifiers = "fr")
    fun `notifies in French`() {
        compose.onNodeWithContentDescription("Libellé").performTextReplacement("Pain")
        compose.onNodeWithContentDescription("Montant").performTextReplacement("120,3")
        compose.onNodeWithText("Ajouter").performClick()
        waitForText("Total : 120,30 €")
        assertNotification("Budget dépassé", "Total : 120,30 €")
    }

    @Test
    fun `pressing the notification opens the application`() {
        add("A", "101", "Total: 101.00 €")
        compose.waitUntil(10_000) { notifications().isNotEmpty() }
        val intent = shadowOf(notifications().single().contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun `asks for the permission when it starts`() {
        assertEquals(
            listOf(POST_NOTIFICATIONS),
            shadowOf(compose.activity).lastRequestedPermission?.requestedPermissions?.toList(),
        )
    }

    @Test
    @Config(sdk = [26])
    fun `needs no permission before Android 13`() {
        assertNull(shadowOf(compose.activity).lastRequestedPermission)
        add("A", "101", "Total: 101.00 €")
        assertNotification("Budget exceeded", "Total: 101.00 €")
    }

    private fun add(label: String, amount: String, expectedTotal: String) {
        compose.onNodeWithContentDescription("Label").performTextReplacement(label)
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithText("Add").performClick()
        waitForText(expectedTotal)
    }

    private fun delete(label: String, expectedTotal: String) {
        compose.onNodeWithContentDescription("Delete $label").performClick()
        waitForText(expectedTotal)
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun notifications(): List<Notification> {
        compose.waitForIdle()
        return shadowOf(manager).allNotifications
    }

    private fun assertNoNotification() = assertEquals(emptyList<Notification>(), notifications())

    private fun assertNotification(title: String, text: String) {
        // Sent just after the expense is written, when the screen may already show it.
        compose.waitUntil(10_000) { notifications().isNotEmpty() }
        val extras = notifications().single().extras
        assertEquals(title, extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, extras.getString(Notification.EXTRA_TEXT))
    }
}
