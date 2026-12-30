package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.After
import org.junit.Before
import org.junit.Rule

/** Starts each test on the list, without any card. */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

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

    protected fun addCard(question: String, answer: String) {
        rule.onNodeWithContentDescription("Question").performTextInput(question)
        rule.onNodeWithContentDescription("Answer").performTextInput(answer)
        rule.onNodeWithText("Add").performClick()
    }

    // The database answers asynchronously, which the Compose rule doesn't wait for by itself.
    protected fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
