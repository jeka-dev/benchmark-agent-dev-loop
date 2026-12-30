package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardsScreenTest {

    @get:Rule(order = 0)
    val emptyStore = EmptyStoreRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addsACard() {
        compose.onNodeWithText("0 cards").assertIsDisplayed()

        addCard("Capital of France", "Paris")

        compose.onNodeWithText("Capital of France").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        compose.onNodeWithText("2 cards").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Capital of France").performClick()

        compose.onNodeWithText("Capital of France").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsThatAreAllKnown() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        press("Review")

        assertCardIsShown("1 / 2", "Capital of France", hiddenAnswer = "Paris")
        press("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        press("Known")

        assertCardIsShown("2 / 2", "Capital of Italy", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        press("Review")

        press("Show answer")
        press("Again")
        assertCardIsShown("2 / 3", "Capital of Italy", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")

        assertCardIsShown("3 / 3", "Capital of France", hiddenAnswer = "Paris")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun continuesTheReviewWhenThePhoneIsTurned() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        press("Review")
        press("Show answer")
        press("Again")
        press("Show answer")

        compose.activityRule.scenario.recreate()

        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()
        press("Known")
        press("Show answer")
        press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    /** The application is already open when the text is shared. */
    @Test
    fun importsASharedText() {
        addCard("Capital of France", "Paris")

        targetContext.startActivity(shareIntent("Capital of Italy ; Rome\ncapital of france;Lyon\nno card\nCapital of Spain;Madrid"))

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain").assertIsDisplayed()
    }

    private fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }

    private fun assertCardIsShown(position: String, question: String, hiddenAnswer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(hiddenAnswer).assertDoesNotExist()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }
}
