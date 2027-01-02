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

    /** Runs before the activity starts, so that each test begins without any card. */
    @get:Rule(order = 0)
    val noCards = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            CardDatabase.get(context).clearAllTables()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addedCard_isListedAndCounted() {
        waitForText("0 cards")

        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCard_isRemovedFromTheList() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database is read and written in the background: the screen changes a bit later. */
    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 5_000)
}
