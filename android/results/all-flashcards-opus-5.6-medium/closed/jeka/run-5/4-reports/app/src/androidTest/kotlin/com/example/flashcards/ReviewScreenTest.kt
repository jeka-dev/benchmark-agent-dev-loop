package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewScreenTest : ScreenTest() {

    @Test
    fun reviewWhereEveryCardIsKnown() {
        startReviewOfTwoCards()

        checkCard("1 / 2", "Capital of Italy?", "Rome")
        press("Known")
        checkCard("2 / 2", "Capital of Spain?", "Madrid")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        startReviewOfTwoCards()

        checkCard("1 / 2", "Capital of Italy?", "Rome")
        press("Again")
        checkCard("2 / 3", "Capital of Spain?", "Madrid")
        press("Known")
        checkCard("3 / 3", "Capital of Italy?", "Rome")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneKeepsTheReviewInProgress() {
        startReviewOfTwoCards()
        checkCard("1 / 2", "Capital of Italy?", "Rome")
        press("Again")

        turnPhoneAndBack(compose.activityRule.scenario)

        checkCard("2 / 3", "Capital of Spain?", "Madrid")
    }

    private fun startReviewOfTwoCards() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")
        press("Review")
    }

    /** Checks the current card, whose answer is hidden at first, and leaves its answer shown. */
    private fun checkCard(position: String, question: String, answer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()

        press("Show answer")

        compose.onNodeWithText(answer).assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
    }
}
