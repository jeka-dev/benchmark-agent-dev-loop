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

    @Test
    fun `shows the share, then that the input is invalid`() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr")
    fun `is in French`() {
        split("10,00", "3", "Montant", "Personnes", "Partager")
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        split("10", "0", "Montant", "Personnes", "Partager")
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    fun `translates the result when the language changes`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("fr")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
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
