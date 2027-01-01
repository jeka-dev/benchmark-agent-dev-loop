package com.example.flashcards

import android.content.Intent
import android.content.pm.ActivityInfo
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

/** Uses the real activity, on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, FlashcardDatabase::class.java).build()

    @Before
    fun useDatabaseInMemory() {
        FlashcardDatabase.replaceForTest(database)
    }

    @After
    fun restoreDatabase() {
        FlashcardDatabase.replaceForTest(null)
        database.close()
    }

    @Test
    fun cardsOfSharedTextAreAddedToTheList() {
        runBlocking { database.flashcardDao().insert(Flashcard(question = "Capital of France?", answer = "Paris")) }
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(context.packageName)
            .putExtra(Intent.EXTRA_TEXT, "My cards\nCapital of Italy?; Rome\ncapital of france?;Lyon\nCapital of Spain?;Madrid")
        // Fails if the application is not among those proposed for a plain text
        val activity = context.packageManager.resolveActivity(share, 0)!!.activityInfo
        share.setClassName(activity.packageName, activity.name)

        ActivityScenario.launch<MainActivity>(share).use {
            compose.waitUntilAtLeastOneExists(hasText("2 cards imported"), timeoutMillis = 10_000)
            compose.waitUntilAtLeastOneExists(hasText("3 cards"), timeoutMillis = 10_000)
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }

    @Test
    fun reviewGoesOnWhenThePhoneIsTurned() {
        insertCard("Capital of France?", "Paris")
        insertCard("Capital of Italy?", "Rome")

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForText("2 cards")
            press("Review")
            press("Show answer")
            press("Again")
            press("Show answer")

            turnPhone(scenario)

            waitForText("2 / 3")
            compose.onNodeWithText("Rome").assertIsDisplayed()
            press("Known")
            compose.onNodeWithText("3 / 3").assertIsDisplayed()
            press("Show answer")
            press("Known")
            compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
        }
    }

    @Test
    fun textSharedWhileTheApplicationIsOpenIsImported() {
        insertCard("Capital of France?", "Paris")

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("1 card")

            context.startActivity(shareIntent("Capital of Italy?;Rome").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            waitForText("1 card imported")
            waitForText("2 cards")
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        }
    }

    @Test
    fun importedCardThatIsDeletedDoesNotComeBackWhenThePhoneIsTurned() {
        val share = shareIntent("Capital of France?;Paris\nCapital of Italy?;Rome")

        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            waitForText("1 card")

            turnPhone(scenario)
            turnPhone(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            compose.waitForIdle()

            // The writes are done one after the other: this one ends after a second import, if there is one
            insertCard("Capital of Spain?", "Madrid")
            waitForText("Capital of Spain?")
            val questions = runBlocking { database.flashcardDao().questions() }
            assertEquals(listOf("Capital of Italy?", "Capital of Spain?"), questions)
            compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        }
    }

    private fun insertCard(question: String, answer: String) = runBlocking {
        database.flashcardDao().insert(Flashcard(question = question, answer = answer))
    }

    private fun shareIntent(text: String) = Intent(Intent.ACTION_SEND)
        .setClass(context, MainActivity::class.java)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)

    /** Really turns the screen, and waits for the activity created for the new orientation. */
    private fun turnPhone(
        scenario: ActivityScenario<MainActivity>,
        orientation: Int = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
    ) {
        val before = scenario.current()
        scenario.onActivity { it.requestedOrientation = orientation }
        compose.waitUntil(timeoutMillis = 10_000) { scenario.current() !== before }
    }

    private fun ActivityScenario<MainActivity>.current(): MainActivity {
        lateinit var activity: MainActivity
        onActivity { activity = it }
        return activity
    }

    private fun press(text: String) = compose.onNodeWithText(text).performClick()

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
