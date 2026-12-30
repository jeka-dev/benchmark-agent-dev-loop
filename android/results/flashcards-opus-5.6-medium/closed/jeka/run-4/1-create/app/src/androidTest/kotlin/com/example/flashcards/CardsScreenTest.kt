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

/** The tests run on the real database of the app: they delete the cards that are on the device. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() {
        CardDatabase.get(compose.activity).clearAllTables()
        waitForText("0 cards")
    }

    @Test
    fun addsACard() {
        addCard("Capital of Peru?", "Lima")

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Capital of Peru?").assertIsDisplayed()
        compose.onNodeWithText("Lima").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of Peru?", "Lima")
        waitForText("1 card")
        addCard("Capital of Chile?", "Santiago")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Peru?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Chile?").assertIsDisplayed()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database works in the background: Compose does not wait for it by itself. */
    private fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
