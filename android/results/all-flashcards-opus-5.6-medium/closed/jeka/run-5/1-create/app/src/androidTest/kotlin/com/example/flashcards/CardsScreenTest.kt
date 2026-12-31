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
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    /** Runs before the activity starts, so that each test opens on an empty list. */
    @get:Rule(order = 0)
    val noCards = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            (context.applicationContext as FlashcardsApplication).database.clearAllTables()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addedCardIsListedAndCounted() {
        waitForText("0 cards")

        addCard("Capital of Italy?", "Rome")

        waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
    }

    @Test
    fun deletedCardIsNoLongerListed() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")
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

    /** The cards are read and written in the background. */
    private fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
