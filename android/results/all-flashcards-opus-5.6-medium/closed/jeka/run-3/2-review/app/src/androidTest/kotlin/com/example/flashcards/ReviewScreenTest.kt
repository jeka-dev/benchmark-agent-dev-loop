package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uses a database in memory, which contains two cards. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReviewScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        CardDatabase::class.java,
    ).build()

    @Before
    fun startReview() {
        runBlocking {
            database.cardDao().insert(Card("Italy", "Rome"))
            database.cardDao().insert(Card("Spain", "Madrid"))
        }
        val viewModel = CardsViewModel(database.cardDao())
        compose.setContent { FlashcardsApp(viewModel) }
        compose.waitUntilExactlyOneExists(hasText("2 cards"), 10_000)
        press("Review")
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun everyCardIsKnown() {
        answer("1 / 2", "Italy", "Rome", "Known")
        answer("2 / 2", "Spain", "Madrid", "Known")

        assertShown("Finished: 2 known, 0 again")
        press("Back to the list")
        assertShown("2 cards")
    }

    @Test
    fun aCardMarkedAgainComesBack() {
        answer("1 / 2", "Italy", "Rome", "Again")
        answer("2 / 3", "Spain", "Madrid", "Known")
        answer("3 / 3", "Italy", "Rome", "Known")

        assertShown("Finished: 2 known, 1 again")
    }

    /** Checks the card on screen, shows its answer, then presses [button]. */
    private fun answer(position: String, question: String, answer: String, button: String) {
        assertShown(position)
        assertShown(question)
        assertNotShown(answer)
        assertNotShown(button)
        press("Show answer")
        assertShown(answer)
        assertNotShown("Show answer")
        press(button)
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun assertShown(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun assertNotShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()
}
