package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithTwoCards() {
        compose.deleteAllCards()
        compose.addCard("Capital of Italy?", "Rome")
        compose.addCard("Capital of Spain?", "Madrid")
        compose.waitForText("2 cards")
    }

    @Test
    fun reviewsCardsThatAreAllKnown() {
        compose.press("Review")
        reviewCard("1 / 2", "Capital of Italy?", "Rome", mark = "Known")
        reviewCard("2 / 2", "Capital of Spain?", "Madrid", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        compose.press("Review")
        reviewCard("1 / 2", "Capital of Italy?", "Rome", mark = "Again")
        reviewCard("2 / 3", "Capital of Spain?", "Madrid", mark = "Known")
        reviewCard("3 / 3", "Capital of Italy?", "Rome", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText(mark).assertDoesNotExist()

        compose.press("Show answer")

        compose.onNodeWithText(answer).assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        compose.press(mark)
    }
}
