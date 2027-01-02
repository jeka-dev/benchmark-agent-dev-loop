package com.example.expenses

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds then deletes expenses`() {
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()

        add("  Bread ", "12.5")
        compose.waitUntilAtLeastOneExists(hasText("Total: 12.50 €"), TIMEOUT)
        assertFields("", "")
        compose.onNodeWithText("Bread").assertIsDisplayed()
        compose.onNodeWithText("12.50 €").assertIsDisplayed()

        add("Milk", "7.80")
        compose.waitUntilAtLeastOneExists(hasText("Total: 20.30 €"), TIMEOUT)
        assertTrue(top("Milk") < top("Bread"))

        compose.onNodeWithContentDescription("Delete Bread").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Total: 7.80 €"), TIMEOUT)
        compose.onNodeWithText("Bread").assertDoesNotExist()
        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun `invalid input is left in the fields`() {
        add("Bread", "12.345")
        assertFields("Bread", "12.345")
        add("  ", "12")
        assertFields("  ", "12")
        compose.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
    }

    @Test
    fun `a new expense is visible when the list is longer than the screen`() {
        for (i in 1..20) {
            add("Item $i", "1")
            compose.waitUntilAtLeastOneExists(hasText("Total: $i.00 €"), TIMEOUT)
            compose.waitUntilAtLeastOneExists(hasContentDescription("Delete Item $i"), TIMEOUT)
            compose.onNodeWithText("Item $i").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French, and keeps the expenses when the language changes`() {
        compose.onNodeWithText("Total : 0,00 €").assertIsDisplayed()
        add("Pain", "12,5", labelField = "Libellé", amountField = "Montant", button = "Ajouter")
        compose.waitUntilAtLeastOneExists(hasText("Total : 12,50 €"), TIMEOUT)
        add("Lait", "7.80", labelField = "Libellé", amountField = "Montant", button = "Ajouter")
        compose.waitUntilAtLeastOneExists(hasText("Total : 20,30 €"), TIMEOUT)
        compose.onNodeWithText("12,50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Supprimer Pain").assertIsDisplayed()

        switchTo("en-rUS")
        compose.waitUntilAtLeastOneExists(hasText("Total: 20.30 €"), TIMEOUT)
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        add("Tea", "1,05")
        compose.waitUntilAtLeastOneExists(hasText("Total: 21.35 €"), TIMEOUT)

        switchTo("fr-rFR")
        compose.waitUntilAtLeastOneExists(hasText("Total : 21,35 €"), TIMEOUT)
        compose.onNodeWithText("1,05 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in any other language`() {
        add("Brot", "12,50")
        compose.waitUntilAtLeastOneExists(hasText("Total: 12.50 €"), TIMEOUT)
        compose.onNodeWithText("12.50 €").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }

    private fun switchTo(language: String) {
        RuntimeEnvironment.setQualifiers("+$language")
        compose.activityRule.scenario.recreate()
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

    private fun assertFields(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").assertTextContains(label)
        compose.onNodeWithContentDescription("Amount").assertTextContains(amount)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
