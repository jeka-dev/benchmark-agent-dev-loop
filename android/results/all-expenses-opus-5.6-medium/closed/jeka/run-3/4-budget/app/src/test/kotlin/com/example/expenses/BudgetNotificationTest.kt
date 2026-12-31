package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val manager = application.getSystemService(NotificationManager::class.java)

    private fun onScreen(block: (ActivityScenario<MainActivity>) -> Unit) =
        ActivityScenario.launch(MainActivity::class.java).use(block)

    private fun add(label: String, amount: String, fields: List<String> = listOf("Label", "Amount", "Add")) {
        compose.onNodeWithContentDescription(fields[0]).performTextInput(label)
        compose.onNodeWithContentDescription(fields[1]).performTextInput(amount)
        compose.onNodeWithText(fields[2]).performClick()
        compose.waitForIdle()
    }

    /** Title and text of the notification, which is then removed. */
    private fun takeNotification(): Pair<String, String>? {
        val extras = manager.activeNotifications.singleOrNull()?.notification?.extras ?: return null
        manager.cancelAll()
        return extras.getString(Notification.EXTRA_TITLE)!! to extras.getString(Notification.EXTRA_TEXT)!!
    }

    @Test
    fun `notifies once, then again after a return to the budget`() {
        onScreen {
            add("A", "100")
            assertNull(takeNotification())
            add("B", "0.5")
            assertEquals("Budget exceeded" to "Total: 100.50 €", takeNotification())
            compose.onNodeWithText("Total: 100.50 €").assertIsDisplayed()
        }
        // The application is started again, still over the budget
        onScreen {
            add("C", "1")
            assertNull(takeNotification())
            compose.onNodeWithContentDescription("Delete C").performClick()
            compose.onNodeWithContentDescription("Delete B").performClick()
            add("D", "20")
            assertEquals("Budget exceeded" to "Total: 120.00 €", takeNotification())
        }
    }

    @Test
    fun `notifies in French`() {
        RuntimeEnvironment.setQualifiers("+fr-rFR")
        onScreen {
            add("A", "100,5", listOf("Libellé", "Montant", "Ajouter"))
            assertEquals("Budget dépassé" to "Total : 100,50 €", takeNotification())
        }
    }

    @Test
    fun `opens the application when pressed`() = onScreen {
        add("A", "101")
        val intent = shadowOf(manager.activeNotifications.single().notification.contentIntent)
        assertEquals(MainActivity::class.java.name, intent.savedIntent.component?.className)
    }

    @Test
    fun `asks for the permission when it starts, not when it is created again`() = onScreen { scenario ->
        scenario.onActivity {
            assertEquals(listOf(POST_NOTIFICATIONS), shadowOf(it).lastRequestedPermission.requestedPermissions.toList())
        }
        scenario.recreate()
        scenario.onActivity { assertNull(shadowOf(it).lastRequestedPermission) }
    }

    @Test
    fun `does not ask for the permission when it is granted`() {
        shadowOf(application).grantPermissions(POST_NOTIFICATIONS)
        onScreen { scenario -> scenario.onActivity { assertNull(shadowOf(it).lastRequestedPermission) } }
    }

    @Test
    @Config(sdk = [26])
    fun `notifies without asking before Android 13`() = onScreen { scenario ->
        scenario.onActivity { assertNull(shadowOf(it).lastRequestedPermission) }
        add("A", "101")
        assertEquals("Budget exceeded" to "Total: 101.00 €", takeNotification())
    }
}
