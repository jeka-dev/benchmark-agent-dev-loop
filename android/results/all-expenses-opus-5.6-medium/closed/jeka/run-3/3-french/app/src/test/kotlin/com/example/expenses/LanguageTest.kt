package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

@RunWith(AndroidJUnit4::class)
class LanguageTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun onScreen(language: String, block: () -> Unit) {
        RuntimeEnvironment.setQualifiers("+$language")
        ActivityScenario.launch(MainActivity::class.java).use { block() }
    }

    private fun assertText(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun addInFrench(label: String, amount: String) {
        compose.onNodeWithContentDescription("Libellé").performTextInput(label)
        compose.onNodeWithContentDescription("Montant").performTextInput(amount)
        compose.onNodeWithText("Ajouter").performClick()
    }

    private fun addInEnglish(label: String, amount: String) {
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput(amount)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun `is in French, also in Canada`() = listOf("fr-rFR", "fr-rCA").forEach { language ->
        onScreen(language) {
            assertText("Total : 0,00 €")
            addInFrench("Pain", "12,5")
            addInFrench("Lait", "7.80")
            assertText("12,50 €")
            assertText("Total : 20,30 €")
            compose.onNodeWithContentDescription("Supprimer Pain").performClick()
            assertText("Total : 7,80 €")
            compose.onNodeWithContentDescription("Supprimer Lait").performClick()
        }
    }

    @Test
    fun `is in English in any other language`() = onScreen("de-rDE") {
        addInEnglish("Bread", "12,5")
        assertText("12.50 €")
        assertText("Total: 12.50 €")
        compose.onNodeWithContentDescription("Delete Bread").assertIsDisplayed()
    }

    @Test
    fun `reads in a language what was recorded in the other one`() {
        onScreen("fr-rFR") { addInFrench("Pain", "12,5") }
        onScreen("en-rUS") {
            assertText("12.50 €")
            addInEnglish("Milk", "7.80")
            assertText("Total: 20.30 €")
        }
        onScreen("fr-rFR") {
            assertText("7,80 €")
            assertText("Total : 20,30 €")
        }
    }
}
