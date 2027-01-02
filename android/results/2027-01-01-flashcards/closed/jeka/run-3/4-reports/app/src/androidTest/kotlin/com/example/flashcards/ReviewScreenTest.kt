package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewScreenTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun reviewWhereEveryCardIsKnown() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", "Known")

        assertDisplayed("Finished: 2 known, 0 again")
        click("Back to the list")
        compose.waitForText("2 cards")
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", "Known")

        assertDisplayed("Finished: 2 known, 1 again")
    }

    @Test
    fun turningThePhoneKeepsTheReviewWhereItIs() {
        startReviewOfTwoCards()
        reviewCard("1 / 2", "Capital of France?", "Paris", "Again")
        click("Show answer")

        // What Android does when the phone is turned
        compose.activityRule.scenario.recreate()

        assertDisplayed("2 / 3")
        assertDisplayed("Capital of Italy?")
        assertDisplayed("Rome")
        click("Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", "Known")
        assertDisplayed("Finished: 2 known, 1 again")
    }

    private fun startReviewOfTwoCards() {
        compose.addCard("Capital of France?", "Paris")
        compose.addCard("Capital of Italy?", "Rome")
        compose.waitForText("2 cards")
        click("Review")
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        assertDisplayed(position)
        assertDisplayed(question)
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText(mark).assertDoesNotExist()

        click("Show answer")

        assertDisplayed(answer)
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        click(mark)
    }

    private fun assertDisplayed(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }
}
