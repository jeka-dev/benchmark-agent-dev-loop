package com.example.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.intl.LocaleList
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ExpensesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var expenses by mutableStateOf(emptyList<Expense>())
    private var language by mutableStateOf("en")

    @Before
    fun showScreen() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                ExpensesScreen(
                    expenses = expenses,
                    onAdd = { new ->
                        val id = (expenses.firstOrNull()?.id ?: 0) + 1
                        expenses = listOf(Expense(id, new.label, new.amount)) + expenses
                    },
                    onDelete = { id -> expenses = expenses.filterNot { it.id == id } },
                )
            }
        }
    }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher("contains <$value>") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == value
            },
        )
    }

    @Test
    fun addsThenEmptiesTheFields() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        add("  Bread ", "12.5")
        add("Milk", "7.80")

        assertField("Label", "")
        assertField("Amount", "")
        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        val milk = compose.onNodeWithText("Milk").fetchSemanticsNode().positionInRoot.y
        val bread = compose.onNodeWithText("Bread").fetchSemanticsNode().positionInRoot.y
        assertTrue("The newest is first", milk < bread)
    }

    @Test
    fun doesNothingWhenNotValid() {
        add("Bread", "12.345")
        assertField("Label", "Bread")
        assertField("Amount", "12.345")
        assertEquals(emptyList<Expense>(), expenses)
    }

    @Test
    fun deletes() {
        add("Bread", "12.50")
        add("Milk", "7.80")
        compose.onNodeWithContentDescription("Delete Bread").performClick()
        compose.onAllNodesWithText("Bread").assertCountEquals(0)
        compose.onNodeWithText("Milk").assertIsDisplayed()
        compose.onNodeWithText("Total: 7.80 €").assertIsDisplayed()
    }

    @Test
    fun showsTheNewestWhenTheListIsLong() {
        expenses = List(29) { Expense(29L - it, "Item ${29 - it}", BigDecimal("1.00")) }
        compose.onNodeWithText("Item 29").assertIsDisplayed()
        add("Item 30", "1")
        compose.onNodeWithText("Item 30").assertIsDisplayed()
        compose.onNodeWithText("Total: 30.00 €").assertIsDisplayed()
    }

    @Test
    fun switchesToFrenchAndBack() {
        add("Bread", "12,5")
        compose.onNodeWithText("12.50 €").assertIsDisplayed()

        language = "fr-CA"
        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 12,50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Bread").assertIsDisplayed()
        compose.onNodeWithContentDescription("Libellé").performTextInput("Lait")
        compose.onNodeWithContentDescription("Montant").performTextInput("7.80")
        compose.onNodeWithText("Ajouter").performClick()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()

        language = "de"
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
    }
}
