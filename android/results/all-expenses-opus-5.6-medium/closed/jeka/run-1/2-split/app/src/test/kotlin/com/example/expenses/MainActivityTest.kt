package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w400dp-h800dp")
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds and deletes expenses`() {
        waitForText("Total: 0.00 €")

        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        assertFields("", "")
        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        assertTrue("The newest is first", top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        rule.onNodeWithText("Bread").assertDoesNotExist()
    }

    @Test
    fun `keeps the fields when they are not valid`() {
        add("Bread", "12.505")
        assertFields("Bread", "12.505")
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `shows the new expense when the list is longer than the screen`() {
        repeat(20) {
            add("Item $it", "1")
            waitForText("Total: ${it + 1}.00 €")
        }
        rule.onNodeWithText("Item 19").assertIsDisplayed()
    }

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextInput(label)
        rule.onNodeWithContentDescription("Amount").performTextInput(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun assertFields(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").assertTextContains(label)
        rule.onNodeWithContentDescription("Amount").assertTextContains(amount)
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top
}
