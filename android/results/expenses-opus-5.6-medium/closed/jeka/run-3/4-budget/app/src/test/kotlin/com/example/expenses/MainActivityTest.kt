package com.example.expenses

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextInput(label)
        rule.onNodeWithContentDescription("Amount").performTextInput(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) = rule.waitUntil("shows '$text'", 10_000) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun field(description: String): String? =
        rule.onNodeWithContentDescription(description).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun addsThenDeletesExpenses() {
        waitForText("Total: 0.00 €")
        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        assertEquals("", field("Label"))
        assertEquals("", field("Amount"))
        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithText("7.80 €").assertIsDisplayed()
        assertTrue(top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onNodeWithText("Bread").assertDoesNotExist()
        rule.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun invalidInputIsKeptAndAddsNothing() {
        waitForText("Total: 0.00 €")
        add("Bread", "12.345")
        rule.waitForIdle()
        assertEquals("Bread", field("Label"))
        assertEquals("12.345", field("Amount"))
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun showsTheNewestExpenseOfALongList() {
        waitForText("Total: 0.00 €")
        for (i in 1..20) {
            add("Item $i", "1")
            waitForText("Total: $i.00 €")
            rule.waitForIdle()
            rule.onNodeWithText("Item $i").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun isInFrench() {
        waitForText("Total : 0,00 €")
        addInFrench("Pain", "12,5")
        waitForText("Total : 12,50 €")
        addInFrench("Lait", "7.80")
        waitForText("Total : 20,30 €")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()

        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun isInEnglishInOtherLanguages() {
        waitForText("Total: 0.00 €")
        add("Brot", "12,5")
        waitForText("Total: 12.50 €")
    }

    @Test
    fun expensesAreRightInTheOtherLanguage() {
        waitForText("Total: 0.00 €")
        add("Bread", "12.5")
        waitForText("Total: 12.50 €")

        switchTo("fr")
        waitForText("Total : 12,50 €")
        addInFrench("Lait", "7,80")
        waitForText("Total : 20,30 €")

        switchTo("en")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("7.80 €").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
    }

    private fun addInFrench(label: String, amount: String) {
        rule.onNodeWithContentDescription("Libellé").performTextInput(label)
        rule.onNodeWithContentDescription("Montant").performTextInput(amount)
        rule.onNodeWithText("Ajouter").performClick()
    }

    private fun switchTo(language: String) {
        RuntimeEnvironment.setQualifiers("+$language")
        rule.activityRule.scenario.recreate()
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()

    // waitForIdle lets the main thread run, which waitUntil alone does not.
    private fun waitForNotification() = rule.waitUntil("notified", 10_000) {
        rule.waitForIdle()
        notifications().isNotEmpty()
    }

    private fun notifications() =
        shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map {
            it.extras.getString(Notification.EXTRA_TITLE) to it.extras.getString(Notification.EXTRA_TEXT)
        }

    @Test
    fun notifiesWhenTheBudgetIsExceeded() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        waitForText("Total: 0.00 €")
        add("Rent", "100")
        waitForText("Total: 100.00 €")
        assertEquals(emptyList<Any>(), notifications())
        add("Milk", "0.5")
        waitForNotification()
        assertEquals(listOf("Budget exceeded" to "Total: 100.50 €"), notifications())
        // Only one: the next expense does not update it.
        add("Tea", "1")
        waitForText("Total: 101.50 €")
        rule.waitForIdle()
        assertEquals(listOf("Budget exceeded" to "Total: 100.50 €"), notifications())
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun notifiesInFrench() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        waitForText("Total : 0,00 €")
        addInFrench("Loyer", "120,3")
        waitForNotification()
        assertEquals(listOf("Budget dépassé" to "Total : 120,30 €"), notifications())
    }
}
