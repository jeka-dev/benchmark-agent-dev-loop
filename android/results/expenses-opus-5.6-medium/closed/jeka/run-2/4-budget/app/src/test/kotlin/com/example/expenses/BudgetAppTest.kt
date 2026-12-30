package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The warning about the budget, in the whole application, on the JVM. */
@RunWith(AndroidJUnit4::class)
class BudgetAppTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<ExpensesApplication>()
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun stop() {
        scenario?.close()
        app.database.close()
    }

    @Test
    fun `notifies once, until the total comes back to the budget`() = notifiesOnce()

    @Test
    @Config(sdk = [26])
    fun `notifies on the oldest supported Android`() = notifiesOnce()

    private fun notifiesOnce() {
        start()
        add("Rent", "60", "Total: 60.00 €")
        add("Food", "40", "Total: 100.00 €")
        assertNotified(null)

        add("Tea", "0.01", "Total: 100.01 €")
        assertNotified("Budget exceeded" to "Total: 100.01 €")

        notifications.cancelAll()
        add("Cake", "5", "Total: 105.01 €")
        assertNotified(null)

        // Still over the budget
        delete("Tea", "Total: 105.00 €")
        add("Milk", "1", "Total: 106.00 €")
        assertNotified(null)

        // Back to exactly the budget
        delete("Milk", "Total: 105.00 €")
        delete("Cake", "Total: 100.00 €")
        assertNotified(null)
        add("Jam", "2.50", "Total: 102.50 €")
        assertNotified("Budget exceeded" to "Total: 102.50 €")
    }

    @Test
    fun `does not notify again after a restart`() {
        start()
        add("Rent", "150", "Total: 150.00 €")
        notifications.cancelAll()
        scenario?.close()

        start("Total: 150.00 €")
        add("Tea", "1", "Total: 151.00 €")
        assertNotified(null)
    }

    @Test
    fun `notifies in French`() {
        RuntimeEnvironment.setQualifiers("fr")
        start("Total : 0,00 €")
        add("Loyer", "120,30", "Total : 120,30 €", "Libellé", "Montant", "Ajouter")
        assertNotified("Budget dépassé" to "Total : 120,30 €")
    }

    @Test
    fun `pressing the notification opens the application`() {
        start()
        add("Rent", "150", "Total: 150.00 €")
        val intent = shadowOf(posted()!!.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun `asks for the notifications at start`() {
        start()
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), requestedPermissions())
    }

    @Test
    fun `does not ask when the notifications are allowed`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        start()
        assertNull(requestedPermissions())
    }

    private fun requestedPermissions(): List<String>? {
        var permissions: List<String>? = null
        scenario!!.onActivity { permissions = shadowOf(it).lastRequestedPermission?.requestedPermissions?.toList() }
        return permissions
    }

    private fun start(total: String = "Total: 0.00 €") {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText(total)
    }

    private fun add(
        label: String,
        amount: String,
        total: String,
        labelField: String = "Label",
        amountField: String = "Amount",
        button: String = "Add",
    ) {
        compose.onNodeWithContentDescription(labelField).performTextReplacement(label)
        compose.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        compose.onNodeWithText(button).performClick()
        waitForText(total)
    }

    private fun delete(label: String, total: String) {
        compose.onNodeWithContentDescription("Delete $label").performClick()
        waitForText(total)
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun posted(): Notification? = shadowOf(notifications).allNotifications.singleOrNull()

    /** The notification comes from the same write as the total on screen, but maybe a little after it. */
    private fun assertNotified(expected: Pair<String, String>?) {
        if (expected == null) {
            Thread.sleep(200)
            compose.waitForIdle()
        } else {
            compose.waitUntil(10_000) { posted() != null }
        }
        val actual = posted()?.extras?.let {
            it.getCharSequence(Notification.EXTRA_TITLE).toString() to
                it.getCharSequence(Notification.EXTRA_TEXT).toString()
        }
        assertEquals(expected, actual)
    }
}
