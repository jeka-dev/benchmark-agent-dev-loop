package com.example.flashcards

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.rules.ExternalResource

/** Starts the application without any card before each test. */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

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

    protected fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }

    protected fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }

    /** The cards are read and written in the background. */
    protected fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)

    /** Turns the phone to landscape, then back to portrait. */
    protected fun turnPhoneAndBack(scenario: ActivityScenario<MainActivity>) {
        turnPhone(scenario, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        turnPhone(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
    }

    private fun turnPhone(scenario: ActivityScenario<MainActivity>, request: Int, expected: Int) {
        scenario.onActivity { it.requestedOrientation = request }
        compose.waitUntil(timeoutMillis = 10_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }
}
