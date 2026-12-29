package com.example.expenses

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
}
