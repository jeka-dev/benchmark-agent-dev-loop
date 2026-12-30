package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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
    fun addedCardIsListedAndCounted() {
        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithContentDescription("Question").assertTextContains("")
        compose.onNodeWithContentDescription("Answer").assertTextContains("")
    }

    @Test
    fun deletedCardIsRemoved() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun reviewWithEveryCardKnown() {
        addTwoCardsAndReview()

        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        compose.onNodeWithText("Known").performClick()

        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
        answer("Capital of Italy?", "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewWithCardMarkedAgain() {
        addTwoCardsAndReview()

        answer("Capital of France?", "Again")
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        answer("Capital of Italy?", "Known")
        compose.onNodeWithText("3 / 3").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        answer("Capital of France?", "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun sharedTextIsImported() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")

        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(compose.activity.packageName)
            .putExtra(Intent.EXTRA_TEXT, "My cards\ncapital of france?;Lyon\n Capital of Italy? ; Rome\nCapital of Spain?;Madrid")
        compose.activity.startActivity(share)

        waitForText("2 cards imported")
        waitForText("3 cards")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("capital of france?").assertDoesNotExist()
    }

    private fun addTwoCardsAndReview() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()
    }

    private fun answer(question: String, button: String) {
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText(button).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
