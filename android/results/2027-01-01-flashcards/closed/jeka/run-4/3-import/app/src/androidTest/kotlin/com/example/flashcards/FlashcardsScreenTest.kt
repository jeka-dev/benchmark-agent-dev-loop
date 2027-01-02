package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uses a database in memory, to start empty and leave the cards of the device untouched. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FlashcardsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var database: FlashcardDatabase

    @Before
    fun showScreen() {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            FlashcardDatabase::class.java,
        ).build()
        val viewModel = FlashcardsViewModel(database.flashcardDao())
        compose.setContent { FlashcardsApp(viewModel) }
        waitForText("0 cards")
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun addedCardIsInTheList() {
        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCardIsNoLongerInTheList() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun reviewWithEveryCardKnown() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        waitForText("2 cards")
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        startReviewOfTwoCards()

        reviewCard("1 / 2", "Capital of France?", "Paris", "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    private fun startReviewOfTwoCards() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()
    }

    /** Checks the card shown, before and after its answer, then presses [mark]. */
    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText(mark).assertDoesNotExist()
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

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
