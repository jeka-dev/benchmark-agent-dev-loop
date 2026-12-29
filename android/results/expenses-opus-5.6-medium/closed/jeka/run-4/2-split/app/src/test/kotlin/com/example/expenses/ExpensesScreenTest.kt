package com.example.expenses

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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

/** The whole application, with its database. */
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun addsAndDeletes() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        assertFields("", "")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        assertTrue("newest first", top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onNodeWithText("Bread").assertDoesNotExist()
        rule.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun invalidInputIsKeptAndNotAdded() {
        add("Bread", "12.505")
        rule.waitForIdle()
        assertFields("Bread", "12.505")
        rule.onAllNodesWithContentDescription("Delete Bread").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun newestIsVisibleInALongList() {
        (1..15).forEach {
            add("Item $it", "1")
            waitForText("Total: $it.00 €")
            rule.waitForIdle()
            rule.onNodeWithText("Item $it").assertIsDisplayed()
        }
    }

    @Test
    fun screenSurvivesRecreation() {
        add("Bread", "1")
        waitForText("Total: 1.00 €")
        rule.onNodeWithContentDescription("Label").performTextInput("Mil")
        rule.activityRule.scenario.recreate()
        waitForText("Total: 1.00 €")
        assertFields("Mil", "")
    }

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextInput(label)
        rule.onNodeWithContentDescription("Amount").performTextInput(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun assertFields(label: String, amount: String) {
        assertEquals(label, fieldText("Label"))
        assertEquals(amount, fieldText("Amount"))
    }

    private fun fieldText(name: String) = rule.onNodeWithContentDescription(name).fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text
}
