package com.example.expenses

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FrenchTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), 10_000)

    private fun switchTo(language: String) {
        RuntimeEnvironment.setQualifiers("+$language")
        rule.activityRule.scenario.recreate()
    }

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Libellé").performTextReplacement(label)
        rule.onNodeWithContentDescription("Montant").performTextReplacement(amount)
        rule.onNodeWithText("Ajouter").performClick()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French, and keeps the expenses in another language`() {
        rule.onNodeWithText("Total : 0,00 €").assertIsDisplayed()
        add("Pain", "12,5")
        waitForText("Total : 12,50 €")
        add("Lait", "7.80")
        waitForText("Total : 20,30 €")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()

        switchTo("en")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete Pain").assertIsDisplayed()

        switchTo("fr")
        waitForText("Total : 20,30 €")
        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in any other language`() {
        rule.onNodeWithText("Total: 0.00 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Label").performTextReplacement("Brot")
        rule.onNodeWithContentDescription("Amount").performTextReplacement("12,5")
        rule.onNodeWithText("Add").performClick()
        waitForText("Total: 12.50 €")
    }
}
