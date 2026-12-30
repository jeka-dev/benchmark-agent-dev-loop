package com.example.expenses

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    private val compose = createComposeRule()

    /** The activity hosting the screen must be known before it starts, and is not in the manifest of the app. */
    private val declareActivity = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            shadowOf(context.packageManager)
                .addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(declareActivity).around(compose)

    private val expenses = mutableStateListOf<Expense>()

    @Before
    fun show() = compose.setContent {
        ExpensesScreen(
            expenses.toList(),
            onAdd = { label, amount ->
                parseExpense(label, amount)
                    ?.let { expenses.add(0, Expense(expenses.size + 1L, it.label, it.amount)) } != null
            },
            onDelete = { expenses.remove(it) },
        )
    }

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextReplacement(label)
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertFields(label: String, amount: String) {
        listOf("Label" to label, "Amount" to amount).forEach { (field, expected) ->
            val node = compose.onNodeWithContentDescription(field).fetchSemanticsNode()
            assertEquals(field, expected, node.config.getOrNull(SemanticsProperties.EditableText)?.text)
        }
    }

    @Test
    fun `adds expenses, the newest first, and empties the fields`() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        add(" Bread ", "2.5")
        assertFields("", "")
        add("Taxi", "17.80")

        compose.onNodeWithText("2.50 €").assertIsDisplayed()
        compose.onNodeWithText("17.80 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 20.30 €").assertIsDisplayed()
        val taxi = compose.onNodeWithText("Taxi").getUnclippedBoundsInRoot()
        val bread = compose.onNodeWithText("Bread").getUnclippedBoundsInRoot()
        assertTrue(taxi.top < bread.top)
    }

    @Test
    fun `does nothing when the input is not valid`() {
        add("  ", "12")
        assertFields("  ", "12")
        add("Bread", "1.234")
        assertFields("Bread", "1.234")
        assertTrue(expenses.isEmpty())
    }

    @Test
    fun `deletes an expense`() {
        add("Bread", "2.50")
        add("Taxi", "17.80")
        compose.onNodeWithContentDescription("Delete Bread").performClick()

        compose.onAllNodesWithText("Bread").assertCountEquals(0)
        compose.onNodeWithText("Total: 17.80 €").assertIsDisplayed()
    }

    @Test
    fun `shows a new expense when the list is longer than the screen`() {
        repeat(30) { add("Expense $it", "1") }
        compose.onNodeWithText("Expense 29").assertIsDisplayed()
        compose.onNodeWithText("Total: 30.00 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French when the language is French`() {
        compose.onNodeWithText("Total : 0,00 €").assertIsDisplayed()
        listOf("Pain" to "2,5", "Taxi" to "17.80").forEach { (label, amount) ->
            compose.onNodeWithContentDescription("Libellé").performTextReplacement(label)
            compose.onNodeWithContentDescription("Montant").performTextReplacement(amount)
            compose.onNodeWithText("Ajouter").performClick()
        }
        compose.onNodeWithText("2,50 €").assertIsDisplayed()
        compose.onNodeWithText("Total : 20,30 €").assertIsDisplayed()

        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        compose.onNodeWithText("Total : 17,80 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in any other language, and accepts a comma`() {
        add("Brot", "12,5")
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Total: 12.50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }
}
