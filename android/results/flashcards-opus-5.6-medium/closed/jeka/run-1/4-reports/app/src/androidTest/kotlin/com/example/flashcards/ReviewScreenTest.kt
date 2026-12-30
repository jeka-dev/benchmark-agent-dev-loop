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
    fun reviewWithEveryCardKnown() {
        addTwoCards()
        tap("Review")

        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", mark = "Known")

        rule.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        tap("Back to the list")
        rule.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewWithCardMarkedAgain() {
        addTwoCards()
        tap("Review")

        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", mark = "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", mark = "Known")

        rule.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    /** Report: "When I turn my phone during a review, it starts again from the first card." */
    @Test
    fun reviewGoesOnWhenThePhoneIsTurned() {
        addTwoCards()
        tap("Review")
        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Again")
        tap("Show answer")

        turnToLandscape(rule.activityRule.scenario)

        waitForText("2 / 3")
        rule.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        rule.onNodeWithText("Rome").assertIsDisplayed()
        tap("Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", mark = "Known")
        rule.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    private fun addTwoCards() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        rule.onNodeWithText(position).assertIsDisplayed()
        rule.onNodeWithText(question).assertIsDisplayed()
        rule.onNodeWithText(answer).assertDoesNotExist()
        rule.onNodeWithText(mark).assertDoesNotExist()
        tap("Show answer")
        rule.onNodeWithText(answer).assertIsDisplayed()
        rule.onNodeWithText("Show answer").assertDoesNotExist()
        tap(mark)
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
    }
}
