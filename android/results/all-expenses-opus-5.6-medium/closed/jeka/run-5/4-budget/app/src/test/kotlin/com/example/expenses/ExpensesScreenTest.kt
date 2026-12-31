package com.example.expenses

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun field(name: String) = compose.onNode(hasContentDescription(name) and hasSetTextAction())

    private fun add(label: String, amount: String) {
        field("Label").performTextInput(label)
        field("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun assertField(name: String, text: String) {
        field(name).assertTextContains(text)
    }

    @Test
    fun `adds then deletes expenses`() {
        waitForText("Total: 0.00 €")

        add(" Bread ", "12.5")
        waitForText("Total: 12.50 €")
        assertField("Label", "")
        assertField("Amount", "")
        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()

        add("Milk", "7.80")
        waitForText("Total: 20.30 €")
        val milk = compose.onNodeWithText("Milk").getUnclippedBoundsInRoot()
        val bread = compose.onNodeWithText("Bread").getUnclippedBoundsInRoot()
        assertTrue("The newest is first", milk.bottom <= bread.top)

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        waitForText("Total: 7.80 €")
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the input is not valid`() {
        waitForText("Total: 0.00 €")
        add("Bread", "1.234")
        assertField("Label", "Bread")
        assertField("Amount", "1.234")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Bread").assertDoesNotExist()
    }

    @Test
    fun `shows a new expense when the list is longer than the screen`() {
        waitForText("Total: 0.00 €")
        for (i in 1..20) {
            add("Expense $i", "1")
            waitForText("Total: $i.00 €")
            compose.waitForIdle()
            compose.onNodeWithText("Expense $i").assertIsDisplayed()
        }
    }

    private fun addInFrench(label: String, amount: String) {
        field("Libellé").performTextInput(label)
        field("Montant").performTextInput(amount)
        compose.onNodeWithText("Ajouter").performClick()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French, and accepts a comma or a point`() {
        waitForText("Total : 0,00 €")
        addInFrench("Pain", "12,5")
        waitForText("Total : 12,50 €")
        addInFrench("Lait", "7.80")
        waitForText("Total : 20,30 €")
        compose.onNodeWithText("12,50 €").assertIsDisplayed()

        compose.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
        compose.onNodeWithText("Pain").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in another language, and accepts a comma`() {
        waitForText("Total: 0.00 €")
        add("Brot", "12,5")
        waitForText("Total: 12.50 €")
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }

    @Test
    fun `keeps the expenses right when the language changes`() {
        waitForText("Total: 0.00 €")
        add("Bread", "12.5")
        waitForText("Total: 12.50 €")

        RuntimeEnvironment.setQualifiers("fr-rFR")
        compose.activityRule.scenario.recreate()
        waitForText("Total : 12,50 €")
        addInFrench("Lait", "7,80")
        waitForText("Total : 20,30 €")

        RuntimeEnvironment.setQualifiers("en-rUS")
        compose.activityRule.scenario.recreate()
        waitForText("Total: 20.30 €")
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithText("7.80 €").assertIsDisplayed()
    }
}
