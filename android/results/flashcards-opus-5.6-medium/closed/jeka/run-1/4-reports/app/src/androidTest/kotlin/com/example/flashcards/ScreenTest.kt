package com.example.flashcards

import android.app.UiAutomation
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
import org.junit.After
import org.junit.Before
import org.junit.Rule

/** Starts each test on the list, without any card. */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

    protected val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() {
        deleteAllCards()
        waitForText("0 cards")
    }

    @After
    fun deleteAllCards() {
        (instrumentation.targetContext.applicationContext as FlashcardsApplication).database.clearAllTables()
    }

    /** Turns the device, as the user does, and waits for the activity to follow. */
    protected fun turnToLandscape(scenario: ActivityScenario<MainActivity>) =
        turn(scenario, UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    protected fun turnToPortrait(scenario: ActivityScenario<MainActivity>) =
        turn(scenario, UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    private fun turn(scenario: ActivityScenario<MainActivity>, rotation: Int, expectedOrientation: Int) {
        instrumentation.uiAutomation.setRotation(rotation)
        rule.waitUntil(timeoutMillis = 10_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expectedOrientation
        }
    }

    @After
    fun restoreRotation() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    protected fun addCard(question: String, answer: String) {
        rule.onNodeWithContentDescription("Question").performTextInput(question)
        rule.onNodeWithContentDescription("Answer").performTextInput(answer)
        rule.onNodeWithText("Add").performClick()
    }

    // The database answers asynchronously, which the Compose rule doesn't wait for by itself.
    protected fun waitForText(text: String) = rule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
