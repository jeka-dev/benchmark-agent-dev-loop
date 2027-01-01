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
class ExpensesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextInput(label)
        rule.onNodeWithContentDescription("Amount").performTextInput(amount)
        rule.onNodeWithText("Add").performClick()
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
}
