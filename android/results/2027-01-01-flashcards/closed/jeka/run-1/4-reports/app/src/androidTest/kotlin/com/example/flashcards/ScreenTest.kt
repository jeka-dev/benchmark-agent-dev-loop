package com.example.flashcards

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.rules.ExternalResource

/** What the tests of all the screens share: the application starts without any card. */
abstract class ScreenTest {

    protected val context: Context get() = ApplicationProvider.getApplicationContext()

    /** What opens the application. */
    protected open fun launchIntent() = Intent(context, MainActivity::class.java)

    protected lateinit var scenario: ActivityScenario<MainActivity>

    @get:Rule(order = 0)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 1)
    val application = object : ExternalResource() {
        override fun before() {
            (context as FlashcardsApplication).database.clearAllTables()
            scenario = ActivityScenario.launch(launchIntent())
            turnPhoneUpright()
        }

        override fun after() {
            scenario.use { turnPhoneUpright() }
        }
    }

    protected fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database answers in the background, and there may be no screen while an activity replaces another. */
    protected fun waitForText(text: String) = compose.waitUntil("\"$text\" is shown", 10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }

    /** Turns the phone on its side as the user does: Android creates the activity again. */
    protected fun turnPhone() =
        turnPhone(UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    private fun turnPhoneUpright() =
        turnPhone(UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    /** Only when the application is in front: Android reverts a rotation made on the home screen. */
    private fun turnPhone(rotation: Int, orientation: Int) {
        InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(rotation)
        compose.waitUntil("the phone is turned", 10_000) {
            var current = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { current = it.resources.configuration.orientation }
            current == orientation
        }
    }

    /** What another application sends: Android finds the activity from the manifest. */
    protected fun sharedText(text: String): Intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(context.packageName)
        .putExtra(Intent.EXTRA_TEXT, text)
}
