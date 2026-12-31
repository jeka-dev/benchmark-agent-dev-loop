package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith

/** Drives the real activity, on the JVM. */
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun onScreen(block: () -> Unit) = ActivityScenario.launch(MainActivity::class.java).use { block() }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertField(description: String, content: String) {
        compose.onNodeWithContentDescription(description).assertTextContains(content)
    }

    @Test
    fun `adds, empties the fields, and deletes`() = onScreen {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        add(" Bread ", "12.5")
        assertField("Label", "")
        assertField("Amount", "")
        add("Milk", "7.80")
        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the amount is not valid`() = onScreen {
        add("Bread", "1.234")
        assertField("Label", "Bread")
        assertField("Amount", "1.234")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `shows the newest expense when the list is longer than the screen`() = onScreen {
        repeat(30) {
            add("Item $it", "1")
            compose.onNodeWithText("Item $it").assertIsDisplayed()
        }
    }

    @Test
    fun `keeps the expenses when started again`() {
        onScreen { add("Bread", "12.5") }
        onScreen {
            compose.onNodeWithText("Bread").assertIsDisplayed()
            compose.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
        }
    }
}
