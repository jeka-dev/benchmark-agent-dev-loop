package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class LanguageTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(qualifiers = "fr-rFR")
    fun frenchThenEnglish() {
        addInFrench("Pain", "12,5")
        waitForText("Total : 12,50 €")
        addInFrench("Lait", "7.80")
        waitForText("Total : 20,30 €")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Supprimer Pain").assertIsDisplayed()

        switchTo("en-rUS")
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithText("7.80 €").assertIsDisplayed()

        switchTo("fr-rCA")
        waitForText("Total : 20,30 €")
        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun otherLanguagesAreInEnglish() {
        rule.onNodeWithContentDescription("Label").performTextInput("Brot")
        rule.onNodeWithContentDescription("Amount").performTextInput("12,5")
        rule.onNodeWithText("Add").performClick()
        waitForText("Total: 12.50 €")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete Brot").assertIsDisplayed()
    }

    private fun addInFrench(label: String, amount: String) {
        rule.onNodeWithContentDescription("Libellé").performTextInput(label)
        rule.onNodeWithContentDescription("Montant").performTextInput(amount)
        rule.onNodeWithText("Ajouter").performClick()
    }

    private fun switchTo(language: String) {
        RuntimeEnvironment.setQualifiers("+$language")
        rule.activityRule.scenario.recreate()
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
