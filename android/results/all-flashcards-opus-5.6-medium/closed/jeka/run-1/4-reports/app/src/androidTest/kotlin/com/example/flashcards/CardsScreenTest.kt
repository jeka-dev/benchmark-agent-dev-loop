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

    @get:Rule
    val phone = PhoneRotation()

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
        waitForText("1 card")
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Italy?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsAllKnown() {
        addTwoCardsAndReview()

        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        click("Show answer")
        compose.onNodeWithText("Rome").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        click("Known")

        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithText("Madrid").assertDoesNotExist()
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        click("Back to the list")
        waitForText("2 cards")
    }

    @Test
    fun reviewsACardMarkedAgain() {
        addTwoCardsAndReview()

        click("Show answer")
        click("Again")
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("3 / 3").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneKeepsTheReviewWhereItIs() {
        addTwoCardsAndReview()
        click("Show answer")
        click("Again")
        click("Show answer")

        phone.turnToLandscape(compose.activityRule.scenario)

        waitForText("2 / 3")
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("Madrid").assertIsDisplayed()
        click("Known")
        waitForText("3 / 3")

        phone.turnToPortrait(compose.activityRule.scenario)

        waitForText("3 / 3")
        click("Show answer")
        click("Known")
        waitForText("Finished: 2 known, 1 again")
    }

    private fun addTwoCardsAndReview() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")
        click("Review")
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The cards come from the database asynchronously. */
    private fun waitForText(text: String) {
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
    }
}
