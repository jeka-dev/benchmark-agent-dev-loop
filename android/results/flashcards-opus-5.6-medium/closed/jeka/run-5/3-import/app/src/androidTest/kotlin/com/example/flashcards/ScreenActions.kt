package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput

typealias ScreenRule = AndroidComposeTestRule<*, MainActivity>

fun ScreenRule.deleteAllCards() {
    (activity.application as FlashcardsApplication).database.clearAllTables()
    waitForText("0 cards")
}

fun ScreenRule.addCard(question: String, answer: String) {
    onNodeWithContentDescription("Question").performTextInput(question)
    onNodeWithContentDescription("Answer").performTextInput(answer)
    press("Add")
}

fun ScreenRule.press(button: String) {
    onNodeWithText(button).performClick()
}

/** The database works in the background, so the screen changes a little after the click. */
@OptIn(ExperimentalTestApi::class)
fun ScreenRule.waitForText(text: String) =
    waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
