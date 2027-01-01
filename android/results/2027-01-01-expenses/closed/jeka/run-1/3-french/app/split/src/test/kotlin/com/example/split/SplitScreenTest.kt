package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun showScreen() = compose.setContent { SplitScreen() }

    private fun split(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }

    @Test
    fun showsTheShareOrInvalid() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun isInFrench() {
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
    fun isInEnglishInAnyOtherLanguage() {
        split("10,00", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }
}
