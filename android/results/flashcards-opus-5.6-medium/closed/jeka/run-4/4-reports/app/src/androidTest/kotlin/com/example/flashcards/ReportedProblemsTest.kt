package com.example.flashcards

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One test for each problem reported by the users.
 * They run on the real database of the app: they delete the cards that are on the device.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReportedProblemsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val database = CardDatabase.get(context)
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startWithoutCards() {
        database.clearAllTables()
    }

    @After
    fun close() {
        try {
            turnToPortrait() // Otherwise the next tests start in landscape
        } finally {
            instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            scenario.close()
        }
    }

    @Test
    fun turningThePhoneKeepsThePositionInTheReview() {
        runBlocking { database.cardDao().importText("Peru;Lima\nChile;Santiago\nCuba;Havana") }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        turnToPortrait()
        waitForText("3 cards")
        compose.onNodeWithText("Review").performClick()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Again").performClick()
        compose.onNodeWithText("Show answer").performClick()

        for (turn in listOf(::turnToLandscape, ::turnToPortrait)) {
            turn()
            waitForText("2 / 4")
            compose.onNodeWithText("Chile").assertIsDisplayed()
            compose.onNodeWithText("Santiago").assertIsDisplayed()
        }
    }

    @Test
    fun aTextSharedWhileTheApplicationIsOpenIsImported() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("0 cards")

        // From another process, as another application does
        val output = instrumentation.uiAutomation.executeShellCommand(
            "am start -a ${Intent.ACTION_SEND} -t text/plain -p ${context.packageName} " +
                "--es ${Intent.EXTRA_TEXT} Peru;Lima"
        )
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }

        waitForText("1 card imported")
        waitForText("1 card")
        compose.onNodeWithText("Peru").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneAfterAnImportDoesNotBringBackDeletedCards() {
        // The application is opened by the shared text: Android gives this text again when the phone is turned
        scenario = ActivityScenario.launch(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Peru;Lima\nChile;Santiago")
        )
        turnToPortrait()
        waitForText("2 cards imported")
        compose.onNodeWithContentDescription("Delete Peru").performClick()
        waitForText("1 card")

        turnToLandscape()
        turnToPortrait()

        // Written after what the rotations may have imported: no need to wait for something that must not happen
        compose.onNodeWithContentDescription("Question").performTextInput("Cuba")
        compose.onNodeWithContentDescription("Answer").performTextInput("Havana")
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilExactlyOneExists(hasText("Cuba"), timeoutMillis = 10_000)
        assertEquals(listOf("Chile", "Cuba"), runBlocking { database.cardDao().questions() })
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    private fun turnToLandscape() = turn(UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    private fun turnToPortrait() = turn(UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    /**
     * Turns the device, and waits for the new activity that Android creates then.
     * To call only when the application is open: the home screen has its own orientation, and Android restores the
     * former one when it is left.
     */
    private fun turn(rotation: Int, orientation: Int) {
        val before = currentActivity()
        val alreadyTurned = before.resources.configuration.orientation == orientation
        instrumentation.uiAutomation.setRotation(rotation)
        compose.waitUntil(timeoutMillis = 10_000) {
            val now = currentActivity()
            (alreadyTurned || now !== before) && now.resources.configuration.orientation == orientation
        }
    }

    private fun currentActivity(): MainActivity {
        lateinit var activity: MainActivity
        scenario.onActivity { activity = it }
        return activity
    }

    /** The database works in the background: Compose does not wait for it by itself. */
    private fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
