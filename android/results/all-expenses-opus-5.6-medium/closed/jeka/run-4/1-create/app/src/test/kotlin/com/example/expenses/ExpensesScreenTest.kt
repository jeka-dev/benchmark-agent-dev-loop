package com.example.expenses

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real activity and database, on the JVM thanks to Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `starts empty`() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `adds expenses, newest first, and empties the fields`() {
        add("  Bread ", "12.5")
        waitForText("12.50 €")
        assertEquals("", fieldText("Label"))
        assertEquals("", fieldText("Amount"))

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        assertTrue(topOf("Milk") < topOf("Bread"))
    }

    @Test
    fun `does nothing when the input is not valid`() {
        add("Bread", "12.345")
        assertEquals("Bread", fieldText("Label"))
        assertEquals("12.345", fieldText("Amount"))
        add("  ", "12")
        assertEquals("12", fieldText("Amount"))
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `deletes only the chosen expense`() {
        add("Bread", "1")
        waitForText("Total: 1.00 €")
        add("Milk", "2")
        waitForText("Total: 3.00 €")

        compose.onNodeWithContentDescription("Delete Bread").performClick()

        waitForText("Total: 2.00 €")
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `shows the added expense when the list is longer than the screen`() {
        repeat(20) {
            add("Item $it", "1")
            waitForText("Total: ${it + 1}.00 €")
            compose.onNodeWithText("Item $it").assertIsDisplayed()
        }
    }

    @Test
    fun `expenses are written to the disk`() {
        add("Bread", "12.5")
        waitForText("Total: 12.50 €")

        // As after a restart: another instance of the database, on the same file.
        val application = ApplicationProvider.getApplicationContext<ExpensesApplication>()
        application.database.close()
        val reopened = Room.databaseBuilder(application, ExpenseDatabase::class.java, "expenses.db").build()
        val expenses = runBlocking { reopened.expenseDao().observeNewestFirst().first() }
        reopened.close()
        assertEquals(listOf("Bread" to "12.50"), expenses.map { it.label to it.amount.toString() })
    }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextReplacement(label)
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun fieldText(description: String) = compose.onNodeWithContentDescription(description)
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun topOf(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top
}
