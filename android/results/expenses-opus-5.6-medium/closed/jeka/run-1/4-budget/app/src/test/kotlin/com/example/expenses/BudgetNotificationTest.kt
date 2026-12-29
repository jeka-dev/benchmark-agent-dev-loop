package com.example.expenses

import android.Manifest
import android.app.Application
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
import org.junit.Assert.assertArrayEquals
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
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val manager = application.getSystemService(NotificationManager::class.java)
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun start(allowed: Boolean = true) {
        if (allowed) shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun add(label: String, amount: String, total: String) {
        compose.onNodeWithContentDescription("Label").performTextReplacement(label)
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithText("Add").performClick()
        waitForText(total)
        compose.waitForIdle()
    }

    private fun notification(): Notification? =
        shadowOf(manager).allNotifications.also { assert(it.size <= 1) }.singleOrNull()

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun waitForNotification(): Notification {
        compose.waitUntil(5_000) {
            compose.waitForIdle() // runs what is pending on the main thread
            notification() != null
        }
        return notification()!!
    }

    @Test
    fun `notifies once, until the total comes back to the budget`() {
        start()
        add("Shoes", "100", "Total: 100.00 €")
        assertNull(notification())

        add("Gum", "0.01", "Total: 100.01 €")
        waitForNotification().let {
            assertEquals("Budget exceeded", it.title())
            assertEquals("Total: 100.01 €", it.text())
            val opened = shadowOf(it.contentIntent).savedIntent.component?.className
            assertEquals(MainActivity::class.java.name, opened)
        }

        manager.cancelAll()
        add("Bread", "3", "Total: 103.01 €")
        assertNull(notification())

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        compose.onNodeWithContentDescription("Delete Gum").performClick()
        waitForText("Total: 100.00 €")
        assertNull(notification())

        add("Milk", "2", "Total: 102.00 €")
        assertEquals("Total: 102.00 €", waitForNotification().text())
    }

    @Test
    @Config(qualifiers = "fr")
    fun `notifies in French`() {
        start()
        compose.onNodeWithContentDescription("Libellé").performTextReplacement("Vélo")
        compose.onNodeWithContentDescription("Montant").performTextReplacement("120,5")
        compose.onNodeWithText("Ajouter").performClick()

        val notification = waitForNotification()
        assertEquals("Budget dépassé", notification.title())
        assertEquals("Total : 120,50 €", notification.text())
    }

    @Test
    fun `asks for the permission at start`() {
        start(allowed = false)
        scenario!!.onActivity {
            assertArrayEquals(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                shadowOf(it).lastRequestedPermission.requestedPermissions,
            )
        }
    }
}
