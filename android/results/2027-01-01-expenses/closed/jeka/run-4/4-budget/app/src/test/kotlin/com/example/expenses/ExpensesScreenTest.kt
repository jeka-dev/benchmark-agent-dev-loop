package com.example.expenses

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    @Before
    fun showScreen() {
        val expenses = mutableStateOf(emptyList<Expense>())
        var lastId = 0L
        compose.setContent {
            ExpensesScreen(
                expenses.value,
                onAdd = { label, amount ->
                    parseExpense(label, amount)
                        ?.also { expenses.value = listOf(Expense(++lastId, it.label, it.amount)) + expenses.value } != null
                },
                onDelete = { expenses.value -= it },
            )
        }
    }

    @Test
    fun `adds and deletes expenses`() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add(" Bread ", "2.3")
        add("Taxi", "18")

        compose.onNodeWithText("2.30 €").assertIsDisplayed()
        compose.onNodeWithText("18.00 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        assertTrue(top("Taxi") < top("Bread"))

        compose.onNodeWithContentDescription("Delete Bread").performClick()

        compose.onAllNodesWithText("Bread").assertCountEquals(0)
        compose.onNodeWithText("Total: 18.00 €").assertIsDisplayed()
    }

    @Test
    fun `empties the fields only when the expense is added`() {
        add("Bread", "2.345")
        compose.onNodeWithContentDescription("Label").assertTextContains("Bread")
        compose.onNodeWithContentDescription("Amount").assertTextContains("2.345")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `empties the fields once added`() {
        add("Bread", "2.30")
        compose.onNodeWithContentDescription("Label").assertTextContains("")
        compose.onNodeWithContentDescription("Amount").assertTextContains("")
    }

    @Test
    @Config(qualifiers = "fr")
    fun `is in French`() {
        compose.onNodeWithText("Total : 0,00 €").assertIsDisplayed()

        add("Pain", "2,3", "Libellé", "Montant", "Ajouter")
        add("Taxi", "18.00", "Libellé", "Montant", "Ajouter")

        compose.onNodeWithText("2,30 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()

        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        compose.onNodeWithText("Total : 18,00 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de")
    fun `is in English in any other language`() {
        add("Brot", "2,3")
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
        compose.onNodeWithText("Total: 2.30 €").assertIsDisplayed()
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun add(
        label: String,
        amount: String,
        labelField: String = "Label",
        amountField: String = "Amount",
        button: String = "Add",
    ) {
        compose.onNodeWithContentDescription(labelField).performTextInput(label)
        compose.onNodeWithContentDescription(amountField).performTextInput(amount)
        compose.onNodeWithText(button).performClick()
    }
}
