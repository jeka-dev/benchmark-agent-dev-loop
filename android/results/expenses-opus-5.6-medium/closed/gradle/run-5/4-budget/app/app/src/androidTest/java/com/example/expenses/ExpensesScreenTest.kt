package com.example.expenses

import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {
    /** Starts in English, even on a device in another language, and before the activity exists. */
    @get:Rule(order = 0)
    val english = object : ExternalResource() {
        override fun before() {
            if (Build.VERSION.SDK_INT >= 33) {
                allowNotifications()
                setApplicationLanguage("en")
            }
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val book get() = (rule.activity.application as ExpensesApplication).book

    @Before
    fun deleteAll() = rule.runOnUiThread { rule.activity.deleteAllExpenses() }

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Label").performTextInput(label)
        rule.onNodeWithContentDescription("Amount").performTextInput(amount)
        rule.onNodeWithText("Add").performClick()
    }

    private fun assertField(name: String, expected: String) {
        val node = rule.onNodeWithContentDescription(name).fetchSemanticsNode()
        assertEquals(expected, node.config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    @Test
    fun addsAndDeletes() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        add(" Bread ", "12.5")
        assertField("Label", "")
        assertField("Amount", "")
        add("Milk", "7.80")
        rule.onNodeWithText("Bread").assertIsDisplayed()
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithText("Total: 20.30 €").assertIsDisplayed()

        rule.onNodeWithContentDescription("Delete Bread").performClick()
        rule.onNodeWithText("Bread").assertDoesNotExist()
        rule.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun keepsTheFieldsWhenTheInputIsNotValid() {
        add("Bread", "1.234")
        assertField("Label", "Bread")
        assertField("Amount", "1.234")
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun showsTheNewestExpenseOfALongList() {
        rule.runOnUiThread { repeat(29) { book.add("Item $it", "1") } }
        rule.onNodeWithText("Item 28").assertIsDisplayed()
        add("Item 29", "1")
        rule.onNodeWithText("Item 29").assertIsDisplayed()
        rule.onNodeWithText("Total: 30.00 €").assertIsDisplayed()
    }

    @Test
    fun survivesRecreation() {
        add("Bread", "2")
        rule.onNodeWithContentDescription("Label").performTextInput("Draft")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Bread").assertIsDisplayed()
        assertField("Label", "Draft")
    }
}
