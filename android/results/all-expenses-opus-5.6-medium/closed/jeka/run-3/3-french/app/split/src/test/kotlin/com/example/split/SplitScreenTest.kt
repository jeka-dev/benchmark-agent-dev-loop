package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

/** Drives the real activity, on the JVM. */
@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun onScreen(language: String, block: (ActivityScenario<MainActivity>) -> Unit) {
        RuntimeEnvironment.setQualifiers("+$language")
        ActivityScenario.launch(MainActivity::class.java).use(block)
    }

    private fun assertText(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun splitInEnglish(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }

    private fun splitInFrench(amount: String, people: String) {
        compose.onNodeWithContentDescription("Montant").performTextReplacement(amount)
        compose.onNodeWithContentDescription("Personnes").performTextReplacement(people)
        compose.onNodeWithText("Partager").performClick()
    }

    @Test
    fun `is in English, also in any language but French`() = listOf("en-rUS", "de-rDE").forEach { language ->
        onScreen(language) {
            splitInEnglish("10", "3")
            assertText("Each pays 3.34 €")
            splitInEnglish("10", "0")
            assertText("Invalid")
            compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
            splitInEnglish("12,5", "2")
            assertText("Each pays 6.25 €")
        }
    }

    @Test
    fun `is in French`() = onScreen("fr-rFR") {
        splitInFrench("10", "3")
        assertText("Chacun paie 3,34 €")
        splitInFrench("10", "0")
        assertText("Montant ou nombre invalide")
        splitInFrench("12,5", "2")
        assertText("Chacun paie 6,25 €")
        splitInFrench("12.5", "2")
        assertText("Chacun paie 6,25 €")
    }

    @Test
    fun `translates the result when the language changes`() = onScreen("en-rUS") { scenario ->
        splitInEnglish("10", "3")
        RuntimeEnvironment.setQualifiers("+fr-rFR")
        scenario.recreate()
        assertText("Chacun paie 3,34 €")
        splitInFrench("", "")
        RuntimeEnvironment.setQualifiers("+en-rUS")
        scenario.recreate()
        assertText("Invalid")
    }
}
