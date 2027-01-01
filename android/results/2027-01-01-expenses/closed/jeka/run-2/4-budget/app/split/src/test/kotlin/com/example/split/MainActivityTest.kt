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
class MainActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows what each person pays, or that the input is invalid`() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()

        split("12.50", "1")
        compose.onNodeWithText("Each pays 12.50 €").assertIsDisplayed()
        compose.onNodeWithText("Invalid").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French, and the result follows a change of language`() {
        split("10,00", "0", amountField = "Montant", peopleField = "Personnes", button = "Partager")
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
        split("10,00", "3", amountField = "Montant", peopleField = "Personnes", button = "Partager")
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        RuntimeEnvironment.setQualifiers("+en-rUS")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `is in English in any other language`() {
        split("10,00", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }

    private fun split(
        amount: String,
        people: String,
        amountField: String = "Amount",
        peopleField: String = "People",
        button: String = "Split",
    ) {
        compose.onNodeWithContentDescription(amountField).performTextReplacement(amount)
        compose.onNodeWithContentDescription(peopleField).performTextReplacement(people)
        compose.onNodeWithText(button).performClick()
    }
}
