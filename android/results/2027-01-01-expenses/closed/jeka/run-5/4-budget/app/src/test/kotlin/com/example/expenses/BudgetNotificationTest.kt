package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val manager =
        ApplicationProvider.getApplicationContext<Application>().getSystemService(NotificationManager::class.java)

    private fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun add(label: String, amount: String, total: String) {
        rule.onNodeWithContentDescription("Label").performTextReplacement(label)
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithText("Add").performClick()
        waitForText(total)
        rule.waitForIdle()
    }

    private fun waitForNotification(): Notification {
        rule.waitUntil(10_000) {
            // Lets the main thread run: the notification is sent from it
            rule.waitForIdle()
            manager.activeNotifications.isNotEmpty()
        }
        return manager.activeNotifications.single().notification
    }

    private fun assertNotification(title: String, text: String) {
        val extras = waitForNotification().extras
        assertEquals(title, extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, extras.getString(Notification.EXTRA_TEXT))
    }

    private fun assertNoNotification() = assertEquals(0, manager.activeNotifications.size)

    @Test
    fun `notifies each time the total goes over the budget`() {
        add("Rent", "100", "Total: 100.00 €")
        assertNoNotification()
        add("Bread", "0.01", "Total: 100.01 €")
        assertNotification("Budget exceeded", "Total: 100.01 €")
        manager.cancelAll()

        add("Milk", "1", "Total: 101.01 €")
        assertNoNotification()

        // Still over the budget, then back to it
        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 101.00 €")
        add("Tea", "1", "Total: 102.00 €")
        assertNoNotification()
        rule.onNodeWithContentDescription("Delete Milk").performClick()
        waitForText("Total: 101.00 €")
        rule.onNodeWithContentDescription("Delete Tea").performClick()
        waitForText("Total: 100.00 €")
        assertNoNotification()

        add("Cake", "20.3", "Total: 120.30 €")
        assertNotification("Budget exceeded", "Total: 120.30 €")
    }

    @Test
    fun `pressing the notification opens the application`() {
        add("Rent", "150", "Total: 150.00 €")
        val intent = shadowOf(waitForNotification().contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun `notifies in French`() {
        RuntimeEnvironment.setQualifiers("+fr")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithContentDescription("Libellé").performTextReplacement("Loyer")
        rule.onNodeWithContentDescription("Montant").performTextReplacement("120,3")
        rule.onNodeWithText("Ajouter").performClick()
        assertNotification("Budget dépassé", "Total : 120,30 €")
    }

    @Test
    fun `asks for the permission when it starts`() {
        assertArrayEquals(
            arrayOf(POST_NOTIFICATIONS),
            shadowOf(rule.activity).lastRequestedPermission?.requestedPermissions,
        )
    }

    @Test
    @Config(sdk = [26])
    fun `notifies without asking before Android 13`() {
        assertNull(shadowOf(rule.activity).lastRequestedPermission)
        add("Rent", "150", "Total: 150.00 €")
        assertNotification("Budget exceeded", "Total: 150.00 €")
    }
}
