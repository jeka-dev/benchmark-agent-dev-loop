package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardsAppTest {

    /** Removes the saved cards before the activity starts. */
    @get:Rule(order = 0)
    val emptyDeck = object : ExternalResource() {
        override fun before() =
            DeckStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
    }

    @get:Rule(order = 1)
    val phone = PhoneRotation()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addedCardIsListedAndCounted() {
        compose.onNodeWithText("0 cards").assertIsDisplayed()

        addCard("Capital of France?", "Paris")

        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun deletedCardLeavesTheList() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        compose.onNodeWithText("2 cards").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun reviewWhereEveryCardIsKnown() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")

        assertHiddenAnswer("1 / 2", "Capital of France?", "Paris")
        press("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        press("Known")

        assertHiddenAnswer("2 / 2", "Capital of Italy?", "Rome")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewWhereACardIsMarkedAgain() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")

        press("Show answer")
        press("Again")

        assertHiddenAnswer("2 / 3", "Capital of Italy?", "Rome")
        press("Show answer")
        press("Known")

        assertHiddenAnswer("3 / 3", "Capital of France?", "Paris")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun reviewStaysOnItsCardWhenThePhoneTurns() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")
        press("Show answer")
        press("Again")
        press("Show answer")

        phone.turnToLandscape()

        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()
        press("Known")
        press("Show answer")
        press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun textSharedToTheOpenApplicationAddsItsCards() {
        addCard("Capital of France?", "Paris")

        // Not sent to the activity by name, to go through the filter of the manifest.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(
                    Intent.EXTRA_TEXT,
                    "Capitals\nCapital of Italy?;Rome\ncapital of france?;Lyon\nCapital of Spain?;Madrid",
                ),
        )

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("capital of france?").assertDoesNotExist()
    }

    private fun assertHiddenAnswer(position: String, question: String, answer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()
    }

    private fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }
}
