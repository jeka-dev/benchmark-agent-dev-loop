package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun resetLanguage() = setAppLanguage("")

    @Test
    fun showsTheShareOrInvalid() {
        setAppLanguage("en")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            splitInEnglish("10", "3")
            compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

            splitInEnglish("10", "0")
            compose.onNodeWithText("Invalid").assertIsDisplayed()
            compose.onNodeWithText("Each pays", substring = true).assertDoesNotExist()

            splitInEnglish("10,00", "4")
            compose.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
            compose.onNodeWithText("Invalid").assertDoesNotExist()

            scenario.recreate()
            compose.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun isInFrenchAndFollowsTheLanguage() {
        setAppLanguage("fr-FR")
        ActivityScenario.launch(MainActivity::class.java).use {
            split("Montant", "10.00", "Personnes", "0", "Partager")
            compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()

            split("Montant", "10,00", "Personnes", "3", "Partager")
            compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

            // The result on the screen is translated too when the language changes.
            setAppLanguage("en")
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Each pays 3.34 €").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private fun splitInEnglish(amount: String, people: String) = split("Amount", amount, "People", people, "Split")

    private fun split(amountName: String, amount: String, peopleName: String, people: String, button: String) {
        compose.onNodeWithContentDescription(amountName).performTextReplacement(amount)
        compose.onNodeWithContentDescription(peopleName).performTextReplacement(people)
        compose.onNodeWithText(button).performClick()
    }
}
