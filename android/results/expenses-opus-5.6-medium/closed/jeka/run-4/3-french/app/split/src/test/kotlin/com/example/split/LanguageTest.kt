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
class LanguageTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(qualifiers = "fr-rFR")
    fun french() {
        rule.onNodeWithContentDescription("Montant").performTextReplacement("10,00")
        rule.onNodeWithContentDescription("Personnes").performTextReplacement("0")
        rule.onNodeWithText("Partager").performClick()
        rule.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()

        rule.onNodeWithContentDescription("Personnes").performTextReplacement("3")
        rule.onNodeWithText("Partager").performClick()
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        // The result already shown follows the language
        RuntimeEnvironment.setQualifiers("+en-rUS")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun otherLanguagesAreInEnglish() {
        rule.onNodeWithContentDescription("Amount").performTextReplacement("10,00")
        rule.onNodeWithContentDescription("People").performTextReplacement("3")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }
}
