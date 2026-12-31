package com.example.flashcards

import android.content.Intent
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
        add("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        add("Capital of France?", "Paris")
        add("Capital of Italy?", "Rome")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsThatAreAllKnown() {
        add("Capital of France?", "Paris")
        add("Capital of Italy?", "Rome")
        waitForText("2 cards")
        press("Review")

        assertQuestion("1 / 2", "Capital of France?", hiddenAnswer = "Paris")
        press("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        press("Known")

        assertQuestion("2 / 2", "Capital of Italy?", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        add("Capital of France?", "Paris")
        add("Capital of Italy?", "Rome")
        waitForText("2 cards")
        press("Review")

        press("Show answer")
        press("Again")
        assertQuestion("2 / 3", "Capital of Italy?", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")
        assertQuestion("3 / 3", "Capital of France?", hiddenAnswer = "Paris")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        add("Capital of France?", "Paris")
        waitForText("1 card")

        share("Capital of Italy?;Rome\ncapital of france?;Paris\nCapital of Spain?;Madrid")

        waitForText("2 cards imported")
        waitForText("3 cards")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    @Test
    fun keepsTheReviewWhenThePhoneIsTurned() {
        add("Capital of France?", "Paris")
        add("Capital of Italy?", "Rome")
        waitForText("2 cards")
        press("Review")
        press("Show answer")
        press("Again")
        press("Show answer")

        // What Android does when the phone is turned
        compose.activityRule.scenario.recreate()

        waitForText("2 / 3")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()
        press("Known")
        assertQuestion("3 / 3", "Capital of France?", hiddenAnswer = "Paris")
        press("Show answer")
        press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsEachTextSharedWhileTheApplicationIsOpen() {
        share("Capital of France?;Paris")
        waitForText("1 card imported")
        waitForText("1 card")
        press("Review")
        compose.onNodeWithText("1 / 1").assertIsDisplayed()

        share("Capital of Italy?;Rome\nCapital of Spain?;Madrid")

        waitForText("2 cards imported")
        waitForText("3 cards")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    /** Does not name the activity, to check that the application is proposed for a plain text. */
    private fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setPackage(compose.activity.packageName)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
        compose.activity.startActivity(intent)
    }

    private fun assertQuestion(position: String, question: String, hiddenAnswer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(hiddenAnswer).assertDoesNotExist()
    }

    private fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }

    private fun add(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }

    /** The cards come from the database in the background, which Compose does not wait for. */
    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
