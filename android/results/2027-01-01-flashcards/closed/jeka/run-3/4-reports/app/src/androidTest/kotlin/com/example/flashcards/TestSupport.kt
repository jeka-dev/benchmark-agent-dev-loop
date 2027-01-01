package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Removes the cards of the former test. To apply before the rule that starts the activity. */
class NoCardsRule : ExternalResource() {
    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        CardDatabase.get(context).clearAllTables()
    }
}

fun ComposeTestRule.addCard(question: String, answer: String) {
    onNodeWithContentDescription("Question").performTextInput(question)
    onNodeWithContentDescription("Answer").performTextInput(answer)
    onNodeWithText("Add").performClick()
}

/** The database answers in the background: Compose does not know that it has to wait for it. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.waitForText(text: String) {
    waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
