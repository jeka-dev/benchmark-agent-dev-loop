package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        compose.onNode(hasContentDescription("Amount") and hasSetTextAction()).performTextReplacement(amount)
        compose.onNode(hasContentDescription("People") and hasSetTextAction()).performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }

    @Test
    fun `shows what each person pays, or that the input is not valid`() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()

        split("12.50", "2")
        compose.onNodeWithText("Each pays 6.25 €").assertIsDisplayed()
        compose.onNodeWithText("Invalid").assertDoesNotExist()
    }

    private fun splitInFrench(amount: String, people: String) {
        compose.onNode(hasContentDescription("Montant") and hasSetTextAction()).performTextReplacement(amount)
        compose.onNode(hasContentDescription("Personnes") and hasSetTextAction()).performTextReplacement(people)
        compose.onNodeWithText("Partager").performClick()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French, and accepts a comma or a point`() {
        splitInFrench("10", "3")
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
        splitInFrench("12,50", "2")
        compose.onNodeWithText("Chacun paie 6,25 €").assertIsDisplayed()
        splitInFrench("12.50", "1")
        compose.onNodeWithText("Chacun paie 12,50 €").assertIsDisplayed()
        splitInFrench("10", "0")
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in another language, and accepts a comma`() {
        split("12,50", "2")
        compose.onNodeWithText("Each pays 6.25 €").assertIsDisplayed()
    }

    @Test
    fun `translates the result when the language changes`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("fr-rFR")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        splitInFrench("10", "0")
        RuntimeEnvironment.setQualifiers("en-rUS")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Invalid").assertIsDisplayed()
    }
}
