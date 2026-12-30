package com.example.split

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.intl.LocaleList
import org.junit.Rule
import org.junit.Test

class SplitScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun ScreenIn(language: String) =
        DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) { SplitScreen() }

    private fun split(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }

    @Test
    fun showsTheShareOrInvalid() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { ScreenIn("en") }
        compose.onAllNodesWithText("Invalid").assertCountEquals(0)

        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onAllNodesWithText("Each pays", substring = true).assertCountEquals(0)

        split("12.5", "1")
        compose.onNodeWithText("Each pays 12.50 €").assertIsDisplayed()
    }

    @Test
    fun switchesToFrenchAndBack() {
        var language by mutableStateOf("fr")
        compose.setContent { ScreenIn(language) }

        compose.onNodeWithContentDescription("Montant").performTextReplacement("10,00")
        compose.onNodeWithContentDescription("Personnes").performTextReplacement("3")
        compose.onNodeWithText("Partager").performClick()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
        language = "de"
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        language = "fr"
        compose.onNodeWithContentDescription("Personnes").performTextReplacement("0")
        compose.onNodeWithText("Partager").performClick()
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }
}
