package com.example.flashcards

import android.content.Intent
import android.content.pm.ActivityInfo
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

/** Starts the real activity, as the launcher or another application does, but on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, CardDatabase::class.java).build()

    @Before
    fun prepare() {
        CardDatabase.replaceForTest(database)
        // The phone may still be turned by a former test: it must not turn back in the middle of this one.
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        compose.waitUntil(10_000) { display.rotation == Surface.ROTATION_0 }
    }

    @After
    fun closeDatabase() {
        CardDatabase.replaceForTest(null)
        database.close()
    }

    @Test
    fun importsASharedText() {
        insert(Card("Capital of Peru?", "Lima"))
        val intent = shareIntent(
            "My cards\nCapital of Chile?;Santiago\ncapital of peru?;Lima\nCapital of Cuba?;Havana",
        )

        ActivityScenario.launch<MainActivity>(intent).use {
            waitForText("2 cards imported")
            waitForText("3 cards")
            compose.onNodeWithText("Capital of Chile?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Cuba?").assertIsDisplayed()
        }
    }

    @Test
    fun importsATextSharedWhileAlreadyOpen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("0 cards")

            context.startActivity(shareIntent("One;uno\nTwo;dos").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            waitForText("2 cards imported")
            waitForText("2 cards")
        }
    }

    @Test
    fun turningThePhoneKeepsThePlaceInTheReview() {
        insert(Card("One", "uno"))
        insert(Card("Two", "dos"))

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForText("2 cards")
            click("Review")
            click("Show answer")
            click("Again")
            waitForText("2 / 3")
            click("Show answer")

            turnPhone(scenario)

            waitForText("2 / 3")
            compose.onNodeWithText("Two").assertIsDisplayed()
            compose.onNodeWithText("dos").assertIsDisplayed()
        }
    }

    @Test
    fun turningThePhoneDoesNotImportAgain() {
        ActivityScenario.launch<MainActivity>(shareIntent("One;uno\nTwo;dos")).use { scenario ->
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete One").performClick()
            waitForText("1 card")

            turnPhone(scenario)

            // The database writes in order: once this card is there, another import would be too.
            insert(Card("Three", "tres"))
            assertEquals(listOf("Two", "Three"), runBlocking { database.cardDao().current() }.map { it.question })
            waitForText("2 cards")
        }
    }

    /** What another application sends. The activity is found with the intent filter of the manifest. */
    private fun shareIntent(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(context.packageName)
            .putExtra(Intent.EXTRA_TEXT, text)
        return intent.setComponent(intent.resolveActivity(context.packageManager))
    }

    private fun turnPhone(scenario: ActivityScenario<MainActivity>) {
        lateinit var before: MainActivity
        scenario.onActivity {
            before = it
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        // Android replaces the activity. Until then, the former one is still there, and would prove nothing.
        compose.waitUntil(10_000) {
            var turned = false
            scenario.onActivity {
                turned = it !== before &&
                    it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            turned
        }
    }

    private fun insert(card: Card) = runBlocking { database.cardDao().insert(card) }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 5_000)
}
