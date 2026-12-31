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

/** The real activity, on the JVM thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows what each person pays, or that the input is invalid`() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()

        split("10.001", "3")
        compose.onNodeWithText("Invalid").assertIsDisplayed()

        split("10", "4")
        compose.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
        compose.onNodeWithText("Invalid").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `is in French`() {
        split("10,00", "3", FRENCH)
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()

        split("10", "0", FRENCH)
        compose.onNodeWithText("Montant ou nombre invalide").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de")
    fun `is in English in the other languages`() {
        split("10,00", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()
    }

    @Test
    fun `the result follows a change of language`() {
        split("10", "3")
        RuntimeEnvironment.setQualifiers("+fr")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Chacun paie 3,34 €").assertIsDisplayed()
    }

    private class Names(val amount: String, val people: String, val split: String)

    private fun split(amount: String, people: String, names: Names = ENGLISH) {
        compose.onNodeWithContentDescription(names.amount).performTextReplacement(amount)
        compose.onNodeWithContentDescription(names.people).performTextReplacement(people)
        compose.onNodeWithText(names.split).performClick()
    }

    private companion object {
        val ENGLISH = Names("Amount", "People", "Split")
        val FRENCH = Names("Montant", "Personnes", "Partager")
    }
}
