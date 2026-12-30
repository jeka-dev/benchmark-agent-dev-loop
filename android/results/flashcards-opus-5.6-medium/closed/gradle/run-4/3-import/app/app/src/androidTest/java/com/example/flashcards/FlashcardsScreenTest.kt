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
class FlashcardsScreenTest {

    /** Runs before the activity starts, so that each test begins without any card. */
    @get:Rule(order = 0)
    val noCards = object : ExternalResource() {
        override fun before() {
            InstrumentationRegistry.getInstrumentation().targetContext
                .deleteDatabase(FlashcardDatabase.NAME)
        }
    }

    @get:Rule(order = 1)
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
        compose.onNodeWithText("Review").performClick()

        answerCard("1 / 2", "Capital of France?", "Paris", "Known")
        answerCard("2 / 2", "Capital of Italy?", "Rome", "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        compose.onNodeWithText("Review").performClick()

        answerCard("1 / 2", "Capital of France?", "Paris", "Again")
        answerCard("2 / 3", "Capital of Italy?", "Rome", "Known")
        answerCard("3 / 3", "Capital of France?", "Paris", "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun cardsOfSharedTextAreImported() {
        addCard("Capital of France?", "Paris")

        shareText("capital of france?;Lyon\nCapital of Italy? ; Rome\nno card\nCapital of Spain?;Madrid")

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    /** Shares a text as another application does: Android finds the activity by itself. */
    private fun shareText(text: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Checks the current card of the review, then presses the [mark] button. */
    private fun answerCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText(answer).assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        compose.onNodeWithText(mark).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }
}
