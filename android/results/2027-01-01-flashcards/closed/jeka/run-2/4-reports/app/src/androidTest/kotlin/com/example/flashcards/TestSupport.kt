package com.example.flashcards

import android.app.UiAutomation
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** To run before the activity starts, so that each test begins without any card. */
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

/** The database is read and written in the background: the screen changes a bit later. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.waitForText(text: String) = waitUntilExactlyOneExists(hasText(text), 5_000)

/** Turns the device to landscape, runs the block, then lets the device choose again. */
fun ComposeTestRule.withDeviceTurned(scenario: ActivityScenario<MainActivity>, block: () -> Unit) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
    try {
        waitUntil(10_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        block()
    } finally {
        automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }
}
