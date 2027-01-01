package com.example.expenses

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val expenses = mutableStateListOf<Expense>()
    private var nextId = 1L

    private fun store(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        expenses.add(0, Expense(nextId++, input.label, input.amount))
        return true
    }

    @Before
    fun showScreen() {
        compose.setContent {
            ExpensesScreen(expenses.toList(), onAdd = ::store, onDelete = { expenses.remove(it) })
        }
    }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun addsThenDeletes() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add(" Bread ", "7.8")
        add("Book", "12.5") // would fail if the fields were not emptied

        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        assertTrue(
            compose.onNodeWithText("Book").getUnclippedBoundsInRoot().top <
                compose.onNodeWithText("Bread").getUnclippedBoundsInRoot().top,
        )

        compose.onNodeWithContentDescription("Delete Book").performClick()
        compose.onAllNodesWithText("Book").assertCountEquals(0)
        compose.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun invalidInputIsKeptAndNotAdded() {
        add("Bread", "1.234")

        compose.onNodeWithContentDescription("Label").assertTextContains("Bread")
        compose.onNodeWithContentDescription("Amount").assertTextContains("1.234")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun aNewExpenseIsVisibleEvenIfTheListWasScrolled() {
        compose.runOnIdle { repeat(50) { store("Item $it", "1") } }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)

        add("Bread", "1")

        compose.onNodeWithText("Bread").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun isInFrench() {
        store("Livre", "12.5") // recorded in another language
        compose.onNodeWithContentDescription("Libellé").performTextInput("Pain")
        compose.onNodeWithContentDescription("Montant").performTextInput("7,8")
        compose.onNodeWithText("Ajouter").performClick()

        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithText("7,80 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        compose.onNodeWithText("Total : 12,50 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun isInEnglishInAnyOtherLanguage() {
        add("Brot", "12,5")

        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }
}
