package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsTheShareThenInvalid() {
        rule.onNodeWithContentDescription("Amount").performTextInput("10")
        rule.onNodeWithContentDescription("People").performTextInput("3")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        rule.onNodeWithContentDescription("People").performTextReplacement("0")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun isInFrench() {
        rule.onNodeWithContentDescription("Montant").performTextInput("10,00")
        rule.onNodeWithContentDescription("Personnes").performTextInput("3")
        rule.onNodeWithText("Partager").performClick()
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        rule.onNodeWithContentDescription("Personnes").performTextReplacement("0")
        rule.onNodeWithText("Partager").performClick()
        rule.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun isInEnglishInOtherLanguages() {
        rule.onNodeWithContentDescription("Amount").performTextInput("10,00")
        rule.onNodeWithContentDescription("People").performTextInput("3")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }

    @Test
    fun theResultFollowsTheLanguage() {
        rule.onNodeWithContentDescription("Amount").performTextInput("10")
        rule.onNodeWithContentDescription("People").performTextInput("3")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        RuntimeEnvironment.setQualifiers("+fr")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
    }
}
