package com.example.expenses

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
class BudgetTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(NotificationManager::class.java)

    @Test
    fun notifiesEachTimeTheTotalGoesOverTheBudget() {
        allowNotifications()
        add("Rent", "100", total = "Total: 100.00 €")
        assertNoNotification()

        add("Bread", "0.01", total = "Total: 100.01 €")
        assertNotification("Budget exceeded", "Total: 100.01 €")

        add("Milk", "5", total = "Total: 105.01 €")
        assertNoNotification()

        delete("Milk", total = "Total: 100.01 €")
        add("Tea", "1", total = "Total: 101.01 €")
        assertNoNotification()

        delete("Tea", total = "Total: 100.01 €")
        delete("Bread", total = "Total: 100.00 €")
        assertNoNotification()
        add("Eggs", "3.5", total = "Total: 103.50 €")
        assertNotification("Budget exceeded", "Total: 103.50 €")
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun notifiesInFrench() {
        allowNotifications()
        add("Loyer", "120,3", "Libellé", "Montant", "Ajouter", total = "Total : 120,30 €")
        assertNotification("Budget dépassé", "Total : 120,30 €")
    }

    @Test
    fun pressingTheNotificationOpensTheApplication() {
        allowNotifications()
        add("Rent", "101", total = "Total: 101.00 €")
        val intent = shadowOf(takeNotification()!!.contentIntent)
        assertEquals(true, intent.isActivity)
        assertEquals(MainActivity::class.java.name, intent.savedIntent.component?.className)
    }

    @Test
    fun asksForThePermissionAndWorksWithoutIt() {
        assertEquals(
            listOf(Manifest.permission.POST_NOTIFICATIONS),
            shadowOf(rule.activity).lastRequestedPermission?.requestedPermissions?.toList(),
        )
        add("Rent", "101", total = "Total: 101.00 €")
        add("Bread", "1", total = "Total: 102.00 €")
    }

    @Test
    @Config(sdk = [26])
    fun notifiesWithoutAskingBeforeAndroid13() {
        assertNull(shadowOf(rule.activity).lastRequestedPermission)
        add("Rent", "101", total = "Total: 101.00 €")
        assertNotification("Budget exceeded", "Total: 101.00 €")
    }

    private fun allowNotifications() =
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun add(
        label: String,
        amount: String,
        labelField: String = "Label",
        amountField: String = "Amount",
        button: String = "Add",
        total: String,
    ) {
        rule.onNodeWithContentDescription(labelField).performTextInput(label)
        rule.onNodeWithContentDescription(amountField).performTextInput(amount)
        rule.onNodeWithText(button).performClick()
        waitForText(total)
    }

    private fun delete(label: String, total: String) {
        rule.onNodeWithContentDescription("Delete $label").performClick()
        waitForText(total)
    }

    private fun waitForText(text: String) {
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    /** The one sent since the last call, or null. */
    private fun takeNotification(): Notification? =
        shadowOf(manager).allNotifications.singleOrNull().also { manager.cancelAll() }

    private fun assertNotification(title: String, text: String) {
        // Sent just after the expense is recorded, maybe after the screen shows it
        rule.waitUntil(10_000) { shadowOf(manager).size() > 0 }
        val extras = takeNotification()!!.extras
        assertEquals(title, extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, extras.getString(Notification.EXTRA_TEXT))
    }

    private fun assertNoNotification() {
        // Leaves the time to an unwanted notification to come
        Thread.sleep(200)
        rule.waitForIdle()
        assertNull(takeNotification())
    }
}
