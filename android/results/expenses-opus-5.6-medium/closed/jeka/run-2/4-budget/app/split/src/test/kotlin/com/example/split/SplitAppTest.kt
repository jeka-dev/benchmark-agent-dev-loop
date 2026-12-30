package com.example.split

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/** The whole application, on the JVM. */
@RunWith(AndroidJUnit4::class)
class SplitAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows what each person pays, or Invalid`() {
        compose.onAllNodesWithText("Invalid").assertCountEquals(0)

        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onAllNodesWithText("Each pays 3.34 €").assertCountEquals(0)

        split("9", "2")
        compose.onNodeWithText("Each pays 4.50 €").assertIsDisplayed()

        split("abc", "2")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
    }

    @Test
    fun `follows the language, with the result already shown`() {
        split("10,00", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        changeLanguage("fr")
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
        split("12.5", "0", amountField = "Montant", peopleField = "Personnes", button = "Partager")
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()

        changeLanguage("de")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
    }

    private fun changeLanguage(language: String) {
        RuntimeEnvironment.setQualifiers(language)
        compose.activityRule.scenario.recreate()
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
