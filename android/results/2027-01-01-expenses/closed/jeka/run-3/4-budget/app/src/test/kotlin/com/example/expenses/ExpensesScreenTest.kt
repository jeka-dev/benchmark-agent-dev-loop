package com.example.expenses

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
class ExpensesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun add(
        label: String,
        amount: String,
        labelField: String = "Label",
        amountField: String = "Amount",
        button: String = "Add",
    ) {
        rule.onNodeWithContentDescription(labelField).performTextInput(label)
        rule.onNodeWithContentDescription(amountField).performTextInput(amount)
        rule.onNodeWithText(button).performClick()
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun fieldText(field: String) = rule.onNodeWithContentDescription(field)
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    @Test
    fun `adds then deletes expenses`() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        assertEquals("", fieldText("Label"))
        assertEquals("", fieldText("Amount"))

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        assertTrue("newest first", top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onNodeWithText("Bread").assertDoesNotExist()
        rule.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `add does nothing when the input is not valid`() {
        add("Bread", "1.234")
        rule.waitForIdle()
        assertEquals("Bread", fieldText("Label"))
        assertEquals("1.234", fieldText("Amount"))
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete Bread").assertDoesNotExist()
    }

    private fun switchTo(language: String) {
        RuntimeEnvironment.setQualifiers(language)
        rule.activityRule.scenario.recreate()
    }

    @Test
    @Config(qualifiers = "fr-rCA")
    fun `is in French when the language is French`() {
        rule.onNodeWithText("Total : 0,00 €").assertIsDisplayed()
        add("Pain", "12,5", "Libellé", "Montant", "Ajouter")
        waitForText("Total : 12,50 €")
        add("Lait", "7.80", "Libellé", "Montant", "Ajouter")
        waitForText("Total : 20,30 €")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
    }

    @Test
    @Config(qualifiers = "de")
    fun `is in English in any other language, and accepts a comma`() {
        add("Brot", "12,5")
        waitForText("Total: 12.50 €")
        rule.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }

    @Test
    fun `expenses are right when the language changes`() {
        add("Bread", "12.5")
        waitForText("Total: 12.50 €")
        switchTo("fr")
        waitForText("Total : 12,50 €")
        add("Lait", "7,80", "Libellé", "Montant", "Ajouter")
        waitForText("Total : 20,30 €")
        switchTo("en")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("7.80 €").assertIsDisplayed()
    }

    private val notifications
        get() = shadowOf(rule.activity.getSystemService(NotificationManager::class.java))

    private fun assertNotified(title: String, text: String) {
        rule.waitUntil(10_000) { notifications.size() == 1 }
        val notification = notifications.allNotifications.single()
        assertEquals(title, notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, notification.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(
            MainActivity::class.java.name,
            shadowOf(notification.contentIntent).savedIntent.component?.className,
        )
        rule.activity.getSystemService(NotificationManager::class.java).cancelAll()
    }

    @Test
    fun `notifies once when the total goes over the budget`() {
        add("Rent", "100")
        waitForText("Total: 100.00 €")
        rule.waitForIdle()
        assertEquals(0, notifications.size())

        add("Gum", "0.01")
        assertNotified("Budget exceeded", "Total: 100.01 €")

        add("Milk", "2")
        waitForText("Total: 102.01 €")
        rule.waitForIdle()
        assertEquals(0, notifications.size())

        rule.onNodeWithContentDescription("Delete Rent").performClick()
        waitForText("Total: 2.01 €")
        switchTo("fr")
        add("Loyer", "120", "Libellé", "Montant", "Ajouter")
        assertNotified("Budget dépassé", "Total : 122,01 €")
    }
}
