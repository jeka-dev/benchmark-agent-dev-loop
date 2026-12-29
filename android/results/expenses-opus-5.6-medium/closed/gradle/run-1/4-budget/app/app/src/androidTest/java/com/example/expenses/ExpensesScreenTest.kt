package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.Money
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real activity, with its real database, which is emptied around each test. */
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val notifications = instrumentation.targetContext.getSystemService(NotificationManager::class.java)
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun start() {
        setAppLanguage("en")
        // Otherwise the application asks for it, and the dialog hides the screen.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        clear()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        scenario.close()
        clear()
        setAppLanguage("")
    }

    @Test
    fun addsAndDeletes() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add("  Bread ", "12.5")
        assertFields("", "")
        add("Milk", "7.80")

        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        assertTrue(top("Milk") < top("Bread"))

        compose.onNodeWithContentDescription("Delete Bread").performClick()

        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun keepsTheFieldsWhenTheInputIsNotValid() {
        add("Bread", "1.234")
        assertFields("Bread", "1.234")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun keepsTheInputWhenTheActivityIsRecreated() {
        compose.onNodeWithContentDescription("Label").performTextInput("Bread")
        scenario.recreate()
        assertFields("Bread", "")
    }

    @Test
    fun keepsTheExpensesWhenStartedAgain() {
        add("Bread", "12.50")
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)

        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
    }

    @Test
    fun showsTheNewExpenseEvenWhenTheListIsScrolled() {
        scenario.close()
        SqliteExpenseStore(instrumentation.targetContext).use { store ->
            repeat(30) { store.insert("Item $it", Money.parse("1")!!) }
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)

        for (label in listOf("Bread", "Milk")) {
            add(label, "1")
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(31)
        compose.onNodeWithText("Milk").assertDoesNotExist()

        add("Eggs", "1")

        compose.onNodeWithText("Eggs").assertIsDisplayed()
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun showsTheSameExpensesInEachLanguage() {
        add("Bread", "12,5")
        compose.onNodeWithText("12.50 €").assertIsDisplayed()

        restartIn("fr-FR")
        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Libellé").performTextInput("Lait")
        compose.onNodeWithContentDescription("Montant").performTextInput("7.80")
        compose.onNodeWithText("Ajouter").performClick()
        compose.onNodeWithText("7,80 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Bread").assertIsDisplayed()

        restartIn("de-DE")
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Lait").performClick()
        compose.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun notifiesInTheLanguageOfTheApplication() {
        add("Rent", "100")
        add("Bread", "20.30")
        assertNotification("Budget exceeded", "Total: 120.30 €")

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        restartIn("fr-FR")
        compose.onNodeWithContentDescription("Libellé").performTextInput("Pain")
        compose.onNodeWithContentDescription("Montant").performTextInput("0,5")
        compose.onNodeWithText("Ajouter").performClick()
        assertNotification("Budget dépassé", "Total : 100,50 €")
    }

    private fun assertNotification(title: String, text: String) {
        // The system posts it a little later.
        compose.waitUntil(10_000) {
            notifications.activeNotifications.any {
                val extras = it.notification.extras
                extras.getString(Notification.EXTRA_TITLE) == title && extras.getString(Notification.EXTRA_TEXT) == text
            }
        }
    }

    private fun restartIn(language: String) {
        scenario.close()
        setAppLanguage(language)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertFields(label: String, amount: String) {
        assertEquals(label, field("Label"))
        assertEquals(amount, field("Amount"))
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun clear() {
        instrumentation.targetContext.deleteDatabase("expenses.db")
        notifications.cancelAll()
    }
}
