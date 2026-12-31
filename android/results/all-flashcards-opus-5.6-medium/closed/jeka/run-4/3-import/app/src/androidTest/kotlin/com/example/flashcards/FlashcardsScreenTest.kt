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

/** Uses a database in memory: each test starts empty, and the cards of the device are left untouched. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FlashcardsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var database: CardDatabase

    @Before
    fun showScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CardDatabase::class.java).build()
        val viewModel = FlashcardsViewModel(database.cardDao())
        compose.setContent { FlashcardsApp(viewModel) }
        waitForText("0 cards")
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun addedCard_isInTheList() {
        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCard_isNoLongerInTheList() {
        addTwoCards()

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun review_whereEveryCardIsKnown() {
        addTwoCards()

        compose.onNodeWithText("Review").performClick()
        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        waitForText("2 cards")
    }

    @Test
    fun review_whereACardIsMarkedAgain() {
        addTwoCards()

        compose.onNodeWithText("Review").performClick()
        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", mark = "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    private fun addTwoCards() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()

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

    /** The database works in the background: Compose doesn't wait for it. */
    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
