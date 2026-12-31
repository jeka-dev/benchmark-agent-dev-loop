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

/** Uses a database in memory, so each test starts empty and the cards of the device are left alone. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        CardDatabase::class.java,
    ).build()

    @Before
    fun showScreen() {
        val viewModel = CardsViewModel(database.cardDao())
        compose.setContent { FlashcardsApp(viewModel) }
        waitForText("0 cards")
    }

    @After
    fun closeDatabase() = database.close()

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
        addCard("Capital of Spain?", "Madrid")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Italy?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database works in the background: Compose does not know when it is done. */
    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
