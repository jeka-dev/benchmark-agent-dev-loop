package com.example.expenses

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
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
class ExpenseScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val expenses = mutableStateOf(emptyList<Expense>())

    private val language = mutableStateOf("en")

    private fun showScreen(initialLanguage: String) {
        language.value = initialLanguage
        compose.setContent {
            WithLanguage(language.value) {
                ExpenseScreen(
                    expenses = expenses.value,
                    onAdd = { label, amount ->
                        val input = parseExpense(label, amount)
                        if (input != null) {
                            val id = (expenses.value.maxOfOrNull { it.id } ?: 0) + 1
                            expenses.value = listOf(Expense(id, input.label, input.amount)) + expenses.value
                        }
                        input != null
                    },
                    onDelete = { expenses.value -= it },
                )
            }
        }
    }

    private fun type(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertField(description: String, text: String) {
        val config = compose.onNodeWithContentDescription(description).fetchSemanticsNode().config
        assertEquals(text, config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    @Test
    fun addsTotalsAndDeletes() {
        showScreen("en")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        type(" Bread ", "12.5")
        assertField("Label", "")
        assertField("Amount", "")
        type("Milk", "7.80")

        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        val milkTop = compose.onNodeWithText("Milk").getUnclippedBoundsInRoot().top
        val breadTop = compose.onNodeWithText("Bread").getUnclippedBoundsInRoot().top
        assertTrue("newest first", milkTop < breadTop)

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun doesNothingWhenInputIsNotValid() {
        showScreen("en")
        type("Bread", "1.234")
        assertField("Label", "Bread")
        assertField("Amount", "1.234")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun isInFrench() {
        showScreen("fr-CA")
        compose.onNodeWithContentDescription("Libellé").performTextInput("Pain")
        compose.onNodeWithContentDescription("Montant").performTextInput("12,5")
        compose.onNodeWithText("Ajouter").performClick()
        compose.onNodeWithContentDescription("Libellé").performTextInput("Lait")
        compose.onNodeWithContentDescription("Montant").performTextInput("7.80")
        compose.onNodeWithText("Ajouter").performClick()

        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()

        language.value = "de"
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()

        language.value = "fr"
        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        compose.onNodeWithText("Total : 7,80 €").assertIsDisplayed()
    }
}
