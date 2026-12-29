package com.example.expenses

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun start() {
        allowNotifications()
        clearNotifications()
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase("expenses.db")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() = scenario.close()

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextReplacement(label)
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun assertFields(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").assertTextEquals(label)
        rule.onNodeWithContentDescription("Amount").assertTextEquals(amount)
    }

    private fun top(text: String) =
        rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun addsAndDeletesExpenses() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        add("  Bread ", "12.5")
        assertFields("", "")
        add("Milk", "7.80")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithText("7.80 €").assertIsDisplayed()
        rule.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        assertTrue(top("Milk") < top("Bread"))

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        rule.onAllNodesWithText("Bread").assertCountEquals(0)
        rule.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun doesNothingWhenNotValid() {
        add("Bread", "1.234")
        assertFields("Bread", "1.234")
        add("  ", "1")
        assertFields("  ", "1")
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun expensesAreStillThereAfterRestart() {
        add("Bread", "12.5")
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
    }

    @Test
    fun showsTheNewestExpenseOfALongList() {
        repeat(20) {
            add("Item $it", "1")
            rule.onNodeWithText("Item $it").assertIsDisplayed()
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        rule.onNodeWithText("Item 0").assertIsDisplayed()
        add("Last", "1")
        rule.onNodeWithText("Last").assertIsDisplayed()
        rule.onNodeWithText("Total: 21.00 €").assertIsDisplayed()
    }

    @Test
    fun notifiesWhenTheTotalGoesOverTheBudget() {
        add("Rent", "100")
        assertNoNotification()
        add("Bread", "0.01")
        assertNotification("Budget exceeded", "Total: 100.01 €")

        clearNotifications()
        add("Milk", "1")
        assertNoNotification()

        rule.onNodeWithContentDescription("Delete Rent").performClick()
        add("Rent", "120")
        assertNotification("Budget exceeded", "Total: 121.01 €")
    }
}
