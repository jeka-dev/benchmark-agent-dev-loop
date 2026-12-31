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
import androidx.room.Room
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

/** What users reported about the life of the real activity: the phone turned, or a text shared while it is open. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as FlashcardsApplication
    private val realDatabase = app.database
    private val database = Room.inMemoryDatabaseBuilder(app, CardDatabase::class.java).build()

    @Before
    fun useDatabaseInMemory() {
        app.database = database
    }

    @After
    fun restoreDatabaseAndRotation() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        app.database = realDatabase
        database.close()
    }

    @Test
    fun turningThePhoneKeepsThePlaceInTheReview() {
        addCards("Italy;Rome\nSpain;Madrid\nFrance;Paris")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForText("3 cards")
            press("Review")
            press("Show answer")
            press("Again")
            press("Show answer")

            turnPhoneAndBack(scenario)

            waitForText("2 / 4")
            compose.onNodeWithText("Spain").assertIsDisplayed()
            compose.onNodeWithText("Madrid").assertIsDisplayed()
        }
    }

    @Test
    fun aTextSharedWhileTheApplicationIsOpenIsImported() {
        addCards("Italy;Rome")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("1 card")

            app.startActivity(shareIntent("Spain;Madrid\nFrance;Paris").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            waitForText("2 cards imported")
            waitForText("3 cards")
        }
    }

    @Test
    fun turningThePhoneAfterAnImportDoesNotBringBackDeletedCards() {
        ActivityScenario.launch<MainActivity>(shareIntent("Spain;Madrid\nFrance;Paris")).use { scenario ->
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Spain").performClick()
            waitForText("1 card")

            turnPhoneAndBack(scenario)

            // Goes through the database after any import started by the rotation
            addCards("")
            assertEquals(listOf("France"), runBlocking { database.cardDao().getAll() }.map { it.question })
            waitForText("1 card")
        }
    }

    private fun addCards(text: String) {
        runBlocking { database.cardDao().importText(text) }
    }

    private fun shareIntent(text: String): Intent {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(app.packageName)
            .putExtra(Intent.EXTRA_TEXT, text)
        return share.setComponent(share.resolveActivity(app.packageManager))
    }

    /** Really turns the screen, twice: the activity is created again each time. */
    private fun turnPhoneAndBack(scenario: ActivityScenario<MainActivity>) {
        turnPhone(scenario, UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)
        turnPhone(scenario, UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)
    }

    private fun turnPhone(scenario: ActivityScenario<MainActivity>, rotation: Int, orientation: Int) {
        instrumentation.uiAutomation.setRotation(rotation)
        compose.waitUntil(10_000) {
            var current = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { current = it.resources.configuration.orientation }
            current == orientation
        }
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
