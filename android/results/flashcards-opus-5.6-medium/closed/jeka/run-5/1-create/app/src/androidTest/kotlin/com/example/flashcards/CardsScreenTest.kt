package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() {
        (compose.activity.application as FlashcardsApplication).database.clearAllTables()
        waitForText("0 cards")
    }

    @Test
    fun addsACard() {
        addCard("Capital of Italy?", "Rome")

        waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of Italy?", "Rome")
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Italy?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database works in the background, so the screen changes a little after the click. */
    private fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
