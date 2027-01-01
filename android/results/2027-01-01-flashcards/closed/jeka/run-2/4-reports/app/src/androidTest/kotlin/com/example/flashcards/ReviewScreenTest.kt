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
    fun review_whereEveryCardIsKnown() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", press = "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", press = "Known")

        assertShown("Finished: 2 known, 0 again")
        click("Back to the list")
        compose.waitForText("2 cards")
    }

    @Test
    fun review_whereACardIsMarkedAgain() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", press = "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", press = "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", press = "Known")

        assertShown("Finished: 2 known, 1 again")
    }

    @Test
    fun review_goesOnWhereItWas_whenTheDeviceIsTurned() {
        startReviewOfTwoCards()
        reviewCard("1 / 2", "Capital of France?", "Paris", press = "Known")
        click("Show answer")

        compose.withDeviceTurned(compose.activityRule.scenario) {
            assertShown("2 / 2")
            assertShown("Capital of Italy?")
            assertShown("Rome")
            click("Known")
            assertShown("Finished: 2 known, 0 again")
        }
    }

    private fun startReviewOfTwoCards() {
        compose.addCard("Capital of France?", "Paris")
        compose.waitForText("1 card")
        compose.addCard("Capital of Italy?", "Rome")
        compose.waitForText("2 cards")
        click("Review")
    }

    private fun reviewCard(position: String, question: String, answer: String, press: String) {
        assertShown(position)
        assertShown(question)
        assertNotShown(answer)
        assertNotShown("Known")
        assertNotShown("Again")

        click("Show answer")

        assertShown(answer)
        assertNotShown("Show answer")
        click(press)
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun assertShown(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun assertNotShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()
}
