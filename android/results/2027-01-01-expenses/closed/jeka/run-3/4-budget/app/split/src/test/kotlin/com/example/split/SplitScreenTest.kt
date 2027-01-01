package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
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

@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun split(
        amount: String,
        people: String,
        amountField: String = "Amount",
        peopleField: String = "People",
        button: String = "Split",
    ) {
        rule.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        rule.onNodeWithContentDescription(peopleField).performTextReplacement(people)
        rule.onNodeWithText(button).performClick()
    }

    @Test
    fun `shows what each one pays, or that the input is not valid`() {
        rule.onNodeWithText("Invalid").assertDoesNotExist()
        split("10", "3")
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
        split("10", "0")
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
        split("9", "2")
        rule.onNodeWithText("Each pays 4.50 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-rCA")
    fun `is in French when the language is French`() {
        split("10,00", "3", "Montant", "Personnes", "Partager")
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
        split("10.00", "0", "Montant", "Personnes", "Partager")
        rule.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de")
    fun `is in English in any other language, and accepts a comma`() {
        split("10,5", "2")
        rule.onNodeWithText("Each pays 5.25 €").assertIsDisplayed()
    }

    @Test
    fun `the result follows the language`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("fr")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
    }
}
