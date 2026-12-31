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
@Config(sdk = [36], qualifiers = "fr-rCA-w400dp-h800dp")
class FrenchTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the screen is in French`() {
        split("10", "3")
        rule.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
        split("10,50", "2")
        rule.onNodeWithText("Chacun paie 5,25 €").assertIsDisplayed()
        split("10.50", "0")
        rule.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    fun `the result follows the language, which is English when it is neither French nor English`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("+de-rDE")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
        rule.onNodeWithText("Split").assertIsDisplayed()
    }

    private fun split(amount: String, people: String) {
        rule.onNodeWithContentDescription("Montant").performTextReplacement(amount)
        rule.onNodeWithContentDescription("Personnes").performTextReplacement(people)
        rule.onNodeWithText("Partager").performClick()
    }
}
