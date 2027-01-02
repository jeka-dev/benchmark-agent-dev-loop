package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewScreenTest : ScreenTest() {

    @Test
    fun reviewsCardsThatAreAllKnown() {
        startReviewOfTwoCards()

        assertHiddenThenShowAnswer("Capital of Italy?", "Rome", position = "1 / 2")
        click("Known")
        assertHiddenThenShowAnswer("Capital of Spain?", "Madrid", position = "2 / 2")
        click("Known")

        assertShown("Finished: 2 known, 0 again")
        click("Back to the list")
        assertShown("2 cards")
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        startReviewOfTwoCards()

        assertHiddenThenShowAnswer("Capital of Italy?", "Rome", position = "1 / 2")
        click("Again")
        assertHiddenThenShowAnswer("Capital of Spain?", "Madrid", position = "2 / 3")
        click("Known")
        assertHiddenThenShowAnswer("Capital of Italy?", "Rome", position = "3 / 3")
        click("Known")

        assertShown("Finished: 2 known, 1 again")
    }

    @Test
    fun turningThePhoneKeepsTheReview() {
        startReviewOfTwoCards()
        click("Show answer")
        click("Again")
        click("Show answer")

        turnPhone()

        assertShown("2 / 3")
        assertShown("Capital of Spain?")
        assertShown("Madrid")
        click("Known")
        assertHiddenThenShowAnswer("Capital of Italy?", "Rome", position = "3 / 3")
        click("Known")
        assertShown("Finished: 2 known, 1 again")
    }

    private fun startReviewOfTwoCards() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")
        click("Review")
    }

    private fun assertHiddenThenShowAnswer(question: String, answer: String, position: String) {
        assertShown(question)
        assertShown(position)
        assertNotShown(answer)
        assertNotShown("Known")
        assertNotShown("Again")

        click("Show answer")

        assertShown(answer)
        assertNotShown("Show answer")
    }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun assertShown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun assertNotShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()
}
