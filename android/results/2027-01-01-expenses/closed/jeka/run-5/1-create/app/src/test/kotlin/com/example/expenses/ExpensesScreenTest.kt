package com.example.expenses

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextReplacement(label)
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun assertField(name: String, value: String) {
        rule.onNodeWithContentDescription(name).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value)),
        )
    }

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `adds and deletes expenses`() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        assertField("Label", "")
        assertField("Amount", "")

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        assertTrue(top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onNodeWithText("Bread").assertDoesNotExist()
        rule.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the input is not valid`() {
        add("Bread", "1.234")
        assertField("Label", "Bread")
        assertField("Amount", "1.234")

        add("  ", "3")
        assertField("Label", "  ")
        assertField("Amount", "3")

        // Writes are ordered: a wrongly added expense would be in this total
        add("Milk", "1")
        waitForText("Total: 1.00 €")
    }

    @Test
    fun `shows the expense just added to a long list`() {
        repeat(30) { add("Item $it", "1") }
        waitForText("Total: 30.00 €")
        rule.waitUntilExactlyOneExists(hasContentDescription("Delete Item 29"), 10_000)
        rule.onNodeWithText("Item 29").assertIsDisplayed()
    }
}
