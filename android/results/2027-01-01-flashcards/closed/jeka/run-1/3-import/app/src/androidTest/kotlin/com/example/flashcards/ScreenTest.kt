package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.rules.ExternalResource

/** What the tests of all the screens share: the application starts without any card. */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

    /** Runs before the activity starts. */
    @get:Rule(order = 0)
    val noCards = object : ExternalResource() {
        override fun before() {
            ApplicationProvider.getApplicationContext<FlashcardsApplication>().database.clearAllTables()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    protected fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database answers in the background. */
    protected fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
