package com.example.flashcards

import android.app.UiAutomation
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Problems reported by users. Each test starts the application from a shared text, and really turns the device. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UserReportsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startWithoutCards() {
        turn(UiAutomation.ROTATION_FREEZE_0)
        (context.applicationContext as FlashcardsApplication).database.clearAllTables()
    }

    @After
    fun close() {
        if (::scenario.isInitialized) scenario.close()
        turn(UiAutomation.ROTATION_FREEZE_0)
        turn(UiAutomation.ROTATION_UNFREEZE)
    }

    @Test
    fun turningThePhoneKeepsTheReviewWhereItIs() {
        startBySharing("France;Paris\nItaly;Rome")
        waitForText("2 cards imported")
        compose.onNodeWithText("Review").performClick()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Again").performClick()
        compose.onNodeWithText("Show answer").performClick()

        turnToLandscape()
        waitForText("2 / 3")
        compose.onNodeWithText("Italy").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()

        turnToPortrait()
        waitForText("2 / 3")
        compose.onNodeWithText("Known").performClick()
        compose.onNodeWithText("3 / 3").assertIsDisplayed()
        compose.onNodeWithText("France").assertIsDisplayed()
        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Known").performClick()
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun textSharedToTheOpenApplicationIsImported() {
        startBySharing("France;Paris")
        waitForText("1 card imported")

        shareToOpenApplication("Italy;Rome\nSpain;Madrid")
        waitForText("2 cards imported")
        waitForText("3 cards")

        compose.onNodeWithText("Review").performClick()
        compose.onNodeWithText("1 / 3").assertIsDisplayed()
        shareToOpenApplication("Greece;Athens")
        waitForText("1 card imported")
        waitForText("4 cards")
        compose.onNodeWithText("Greece").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneAfterAnImportDoesNotBringDeletedCardsBack() {
        startBySharing("France;Paris\nItaly;Rome")
        waitForText("2 cards imported")
        compose.onNodeWithContentDescription("Delete France").performClick()
        waitForText("1 card")

        turnToLandscape()
        turnToPortrait()

        // Imports are done one after the other: once this one is visible, a former one would be too
        shareToOpenApplication("Spain;Madrid")
        waitForText("Spain")
        compose.onNodeWithText("France").assertDoesNotExist()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    private fun startBySharing(text: String) {
        scenario = ActivityScenario.launch(shareIntent(text).setClass(context, MainActivity::class.java))
    }

    private fun shareToOpenApplication(text: String) {
        val intent = shareIntent(text).setPackage(context.packageName)
        scenario.onActivity { it.startActivity(intent) }
    }

    private fun shareIntent(text: String) =
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    private fun turnToLandscape() = turn(UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)

    private fun turnToPortrait() = turn(UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)

    /** Returns once Android has recreated the activity in this orientation. */
    private fun turn(rotation: Int, orientation: Int) {
        var before: MainActivity? = null
        scenario.onActivity { before = it }
        turn(rotation)
        compose.waitUntil(timeoutMillis = 10_000) {
            var done = false
            scenario.onActivity { done = it !== before && it.resources.configuration.orientation == orientation }
            done
        }
    }

    private fun turn(rotation: Int) {
        instrumentation.uiAutomation.setRotation(rotation)
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
