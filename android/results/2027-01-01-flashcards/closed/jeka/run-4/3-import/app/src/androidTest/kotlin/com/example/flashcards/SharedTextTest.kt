package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Shares a text with the real activity, on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, FlashcardDatabase::class.java).build()

    @Before
    fun useDatabaseInMemory() = FlashcardDatabase.replaceForTest(database)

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
}
