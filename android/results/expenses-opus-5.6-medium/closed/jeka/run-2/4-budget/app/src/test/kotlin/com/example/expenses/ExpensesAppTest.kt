package com.example.expenses

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/** The whole application, with its database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class ExpensesAppTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun start() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Total: 0.00 €")
    }

    @After
    fun stop() {
        scenario.close()
        ApplicationProvider.getApplicationContext<ExpensesApplication>().database.close()
    }

    @Test
    fun `adds expenses, newest first, and empties the fields`() {
        add("  Bread ", "12.5")
        waitForText("Total: 12.50 €")
        assertFields("", "")
        add("Milk", "7.80")
        waitForText("Total: 20.30 €")

        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        assert(top("Milk") < top("Bread"))
    }

    @Test
    fun `does nothing when the input is not valid`() {
        add("  ", "12")
        assertFields("  ", "12")
        add("Bread", "12.505")
        assertFields("Bread", "12.505")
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
        compose.onAllNodesWithText("Bread").assertCountEquals(0)
        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `shows a new expense even when the list is scrolled down`() {
        for (i in 1..30) {
            add("Item $i", "1")
            waitForText("Total: $i.00 €")
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(29)
        add("Latest", "1")
        waitForText("Total: 31.00 €")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun `expenses are kept in the database file`() {
        add("Bread", "12.50")
        waitForText("Total: 12.50 €")
        scenario.close()
        val app = ApplicationProvider.getApplicationContext<ExpensesApplication>()
        app.database.close()

        val reopened = ExpenseDatabase.open(app)
        try {
            val saved = runBlocking { reopened.expenses().newestFirst().first() }
            assertEquals(listOf("Bread" to BigDecimal("12.50")), saved.map { it.label to it.amount })
        } finally {
            reopened.close()
        }
    }

    @Test
    fun `follows the language, with the expenses recorded in the other one`() {
        add("Bread", "12,5")
        waitForText("Total: 12.50 €")

        changeLanguage("fr")
        waitForText("Total : 12,50 €")
        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        add("Lait", "7.80", labelField = "Libellé", amountField = "Montant", button = "Ajouter")
        waitForText("Total : 20,30 €")
        add("Thé", "1,20", labelField = "Libellé", amountField = "Montant", button = "Ajouter")
        waitForText("Total : 21,50 €")
        compose.onNodeWithContentDescription("Supprimer Thé").performClick()
        waitForText("Total : 20,30 €")

        changeLanguage("de")
        waitForText("Total: 20.30 €")
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Lait").assertIsDisplayed()
    }

    private fun changeLanguage(language: String) {
        RuntimeEnvironment.setQualifiers(language)
        scenario.recreate()
    }

    private fun add(
        label: String,
        amount: String,
        labelField: String = "Label",
        amountField: String = "Amount",
        button: String = "Add",
    ) {
        compose.onNodeWithContentDescription(labelField).performTextReplacement(label)
        compose.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        compose.onNodeWithText(button).performClick()
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun assertFields(label: String, amount: String) {
        assertEquals(label, field("Label"))
        assertEquals(amount, field("Amount"))
    }

    private fun field(name: String) = compose.onNodeWithContentDescription(name)
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
}
