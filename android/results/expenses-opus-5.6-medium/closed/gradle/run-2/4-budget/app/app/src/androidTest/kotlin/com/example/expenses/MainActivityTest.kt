package com.example.expenses

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule(order = 0)
    val permission = allowNotifications()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun field(name: String) =
        rule.onNode(hasSetTextAction() and hasContentDescriptionExactly(name))

    private fun waitForText(text: String) = rule.waitUntil(5_000) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun add(label: String, amount: String) {
        field("Label").performTextReplacement(label)
        field("Amount").performTextReplacement(amount)
        rule.onNodeWithText("Add").performClick()
    }

    @Before
    fun deleteEverything() {
        val repository = (rule.activity.application as ExpensesApplication).repository
        rule.waitUntil(5_000) { repository.expenses.value != null }
        repository.expenses.value!!.forEach { repository.delete(it.id) }
        waitForText("Total: 0.00 €")
    }

    @Test
    fun addsThenDeletes() {
        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()

        // The fields are empty: only the new text is left.
        field("Label").performTextInput("Milk")
        field("Label").assertTextContains("Milk")
        field("Amount").performTextInput("7.80")
        rule.onNodeWithText("Add").performClick()
        waitForText("Total: 20.30 €")
        assertTrue(
            rule.onNodeWithText("Milk").getUnclippedBoundsInRoot().top <
                rule.onNodeWithText("Bread").getUnclippedBoundsInRoot().top,
        )

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onAllNodesWithText("Bread").assertCountEquals(0)
    }

    @Test
    fun keepsTheFieldsWhenTheAmountIsNotValid() {
        add("Bread", "12.345")
        rule.waitForIdle()
        field("Label").assertTextContains("Bread")
        field("Amount").assertTextContains("12.345")
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun showsANewExpenseOnTopOfALongList() {
        val repository = (rule.activity.application as ExpensesApplication).repository
        repeat(29) { repository.add("Item $it", "1") }
        waitForText("Total: 29.00 €")
        add("Item 29", "1")
        waitForText("Total: 30.00 €")
        rule.onNodeWithText("Item 29").assertIsDisplayed()
    }

    @Test
    fun keepsTheTypedTextAndTheListWhenRecreated() {
        add("Bread", "1")
        waitForText("Total: 1.00 €")
        field("Label").performTextInput("Mil")
        rule.activityRule.scenario.recreate()
        waitForText("Total: 1.00 €")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        field("Label").assertTextContains("Mil")
    }
}
