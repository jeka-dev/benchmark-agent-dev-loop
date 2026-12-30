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
    val compose = createAndroidComposeRule<MainActivity>()

    private fun split(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }

    @Test
    fun `shows what each person pays, or that the input is not valid`() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French when the language is French`() {
        compose.onNodeWithContentDescription("Montant").performTextReplacement("10,00")
        compose.onNodeWithContentDescription("Personnes").performTextReplacement("3")
        compose.onNodeWithText("Partager").performClick()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        compose.onNodeWithContentDescription("Personnes").performTextReplacement("0")
        compose.onNodeWithText("Partager").performClick()
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in any other language, and accepts a comma`() {
        split("12,5", "1")
        compose.onNodeWithText("Each pays 12.50 €").assertIsDisplayed()
    }

    @Test
    fun `translates the result shown when the language changes`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("fr-rFR")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
    }
}
