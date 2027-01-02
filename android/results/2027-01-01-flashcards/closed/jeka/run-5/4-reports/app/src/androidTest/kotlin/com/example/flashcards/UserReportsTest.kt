package com.example.flashcards

import android.app.Activity
import android.app.UiAutomation
import android.content.Intent
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Problems reported by users. The application is opened by a shared text, as another application does it,
 * and the phone is really turned.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UserReportsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Before
    fun startWithoutCardInPortrait() {
        CardDatabase.get(context).clearAllTables()
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
    }

    @After
    fun closeApplication() {
        instrumentation.runOnMainSync {
            Stage.entries.filter { it != Stage.DESTROYED }
                .flatMap { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it) }
                .forEach { it.finishAndRemoveTask() }
        }
        // Releasing the rotation before the screen is back in portrait would leave it in landscape for the next tests
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        compose.waitUntil("the screen is back in portrait", timeoutMillis = 10_000) {
            display.rotation == Surface.ROTATION_0
        }
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    @Test
    fun turningThePhoneKeepsTheReviewInProgress() {
        shareText("Capital of France?;Paris\nCapital of Italy?;Rome\nCapital of Spain?;Madrid")
        waitForText("3 cards")
        compose.onNodeWithText("Review").performClick()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Again").performClick()
        compose.onNodeWithText("Show answer").performClick()

        turnToLandscape()

        waitForText("2 / 4")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()
    }

    /** Android does not give the second text to the activity by default, when a first one opened it. */
    @Test
    fun importsATextSharedWhileTheApplicationIsOpen() {
        shareText("Capital of France?;Paris")
        waitForText("1 card")

        shareText("Capital of Italy?;Rome\nCapital of Spain?;Madrid")

        waitForText("2 cards imported")
        waitForText("3 cards")
    }

    @Test
    fun turningThePhoneAfterAnImportDoesNotBringDeletedCardsBack() {
        shareText("Capital of France?;Paris\nCapital of Italy?;Rome")
        waitForText("2 cards")
        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
        waitForText("1 card")

        turnToLandscape()
        turnToPortrait()

        // This card is written after those of an unwanted import, which would then be in the list with it
        waitForText("1 card")
        compose.onNodeWithContentDescription("Question").performTextInput("Capital of Spain?")
        compose.onNodeWithContentDescription("Answer").performTextInput("Madrid")
        compose.onNodeWithText("Add").performClick()
        waitForText("Capital of Spain?")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    private fun shareText(text: String) {
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun turnToLandscape() = turnPhone(UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    private fun turnToPortrait() = turnPhone(UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    private fun turnPhone(rotation: Int, orientation: Int) {
        instrumentation.uiAutomation.setRotation(rotation)
        compose.waitUntil("the screen has turned", timeoutMillis = 10_000) {
            resumedActivity()?.resources?.configuration?.orientation == orientation
        }
    }

    private fun resumedActivity(): Activity? {
        var activity: Activity? = null
        instrumentation.runOnMainSync {
            activity = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).firstOrNull()
        }
        return activity
    }

    /** The database is read and written in the background. */
    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
