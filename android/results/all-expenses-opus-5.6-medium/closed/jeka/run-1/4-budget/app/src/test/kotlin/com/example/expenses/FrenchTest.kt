package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w400dp-h800dp")
class FrenchTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the expenses recorded in French are right in the other languages`() {
        waitForText("Total : 0,00 €")
        add("Pain", "12,5")
        waitForText("Total : 12,50 €")
        add("Lait", "7.80")
        waitForText("Total : 20,30 €")
        rule.onNodeWithText("12,50 €").assertIsDisplayed()

        RuntimeEnvironment.setQualifiers("+de-rDE")
        rule.activityRule.scenario.recreate()
        waitForText("Total: 20.30 €")
        rule.onNodeWithText("12.50 €").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete Pain").assertIsDisplayed()

        RuntimeEnvironment.setQualifiers("+fr-rFR")
        rule.activityRule.scenario.recreate()
        waitForText("Total : 20,30 €")
        rule.onNodeWithContentDescription("Supprimer Pain").performClick()
        waitForText("Total : 7,80 €")
    }

    private fun add(label: String, amount: String) {
        rule.onNodeWithContentDescription("Libellé").performTextInput(label)
        rule.onNodeWithContentDescription("Montant").performTextInput(amount)
        rule.onNodeWithText("Ajouter").performClick()
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
