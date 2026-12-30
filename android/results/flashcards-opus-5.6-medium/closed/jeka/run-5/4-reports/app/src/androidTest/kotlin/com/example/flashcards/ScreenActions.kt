package com.example.flashcards

import android.app.UiAutomation
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry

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

/** Without the name of the activity, so Android has to find it as it does for another application. */
fun shareIntent(text: String): Intent = Intent(Intent.ACTION_SEND)
    .setType("text/plain")
    .setPackage("com.example.flashcards")
    .putExtra(Intent.EXTRA_TEXT, text)

/** Really turns the device, and waits for Android to have created the activity again. */
fun ScreenRule.turnToLandscape() {
    val before = activity
    check(before.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
    setRotation(UiAutomation.ROTATION_FREEZE_90)
    waitUntil(timeoutMillis = 10_000) {
        activity !== before && activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }
    waitForIdle()
}

fun turnToPortrait() = setRotation(UiAutomation.ROTATION_FREEZE_0)

private fun setRotation(rotation: Int) {
    check(InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(rotation))
}
