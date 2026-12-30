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
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardListScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() {
        deleteAllCards()
        waitForText("0 cards")
    }

    @After
    fun deleteAllCards() {
        (rule.activity.application as FlashcardsApplication).database.clearAllTables()
    }

    @Test
    fun addedCardIsInTheList() {
        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        rule.onNodeWithText("Capital of France?").assertIsDisplayed()
        rule.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCardIsNoLongerInTheList() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        rule.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        rule.onNodeWithText("Capital of France?").assertDoesNotExist()
        rule.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    private fun addCard(question: String, answer: String) {
        rule.onNodeWithContentDescription("Question").performTextInput(question)
        rule.onNodeWithContentDescription("Answer").performTextInput(answer)
        rule.onNodeWithText("Add").performClick()
    }

    // The database answers asynchronously, which the Compose rule doesn't wait for by itself.
    private fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
