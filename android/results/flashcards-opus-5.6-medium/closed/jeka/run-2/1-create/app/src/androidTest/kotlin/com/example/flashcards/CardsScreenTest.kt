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

/** Runs on a database in memory, so that the tests neither see nor change the cards of the device. */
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
    fun openScreen() {
        val viewModel = CardsViewModel(database.cardDao())
        compose.setContent { CardsScreen(viewModel) }
        waitForText("0 cards")
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun addsACard() {
        add("Capital of Peru?", "Lima")

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertIsDisplayed()
        compose.onNodeWithText("Lima").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        add("Capital of Peru?", "Lima")
        waitForText("1 card")
        add("Capital of Chile?", "Santiago")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Peru?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Chile?").assertIsDisplayed()
    }

    private fun add(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 5_000)
}
