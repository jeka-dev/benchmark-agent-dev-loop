package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The whole application, with its real database. */
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun add(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextReplacement(label)
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertFields(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").assertTextEquals(label)
        compose.onNodeWithContentDescription("Amount").assertTextEquals(amount)
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `adds and deletes expenses`() {
        waitForText("Total: 0.00 €")

        add(" Bread ", "12.5")
        assertFields("", "")
        waitForText("Total: 12.50 €")
        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        val milk = compose.onNodeWithText("Milk").getUnclippedBoundsInRoot()
        val bread = compose.onNodeWithText("Bread").getUnclippedBoundsInRoot()
        assertTrue("the newest is first", milk.bottom <= bread.top)

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the input is not valid`() {
        waitForText("Total: 0.00 €")
        for ((label, amount) in listOf("  " to "5", "Bread" to "1.234", "Bread" to "0")) {
            add(label, amount)
            assertFields(label, amount)
        }
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `shows the expense just added to a long list`() {
        waitForText("Total: 0.00 €")
        repeat(20) {
            add("Item $it", "1")
            waitForText("Total: ${it + 1}.00 €")
        }
        compose.onNodeWithText("Item 19").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr")
    fun `is in French`() {
        waitForText("Total : 0,00 €")
        compose.onNodeWithContentDescription("Libellé").performTextReplacement("Pain")
        compose.onNodeWithContentDescription("Montant").performTextReplacement("20,3")
        compose.onNodeWithText("Ajouter").performClick()

        waitForText("Total : 20,30 €")
        compose.onNodeWithText("20,30 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 0,00 €")
    }

    @Test
    @Config(qualifiers = "de")
    fun `is in English in any other language`() {
        waitForText("Total: 0.00 €")
        add("Brot", "12,5")
        waitForText("Total: 12.50 €")
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }

    @Test
    fun `expenses are right after a change of language`() {
        waitForText("Total: 0.00 €")
        add("Bread", "12.50")
        waitForText("Total: 12.50 €")

        RuntimeEnvironment.setQualifiers("+fr")
        compose.activityRule.scenario.recreate()

        waitForText("Total : 12,50 €")
        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Bread").assertIsDisplayed()
    }
}
