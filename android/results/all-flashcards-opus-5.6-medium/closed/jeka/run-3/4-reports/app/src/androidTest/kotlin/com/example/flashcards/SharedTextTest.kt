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

/** Starts the real activity, as another application does, with a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FlashcardsApplication
    private val realDatabase = app.database
    private val database = Room.inMemoryDatabaseBuilder(app, CardDatabase::class.java).build()

    @Before
    fun useDatabaseInMemory() {
        app.database = database
    }

    @After
    fun restoreDatabase() {
        app.database = realDatabase
        database.close()
    }

    @Test
    fun importsTheCardsOfASharedText() {
        runBlocking { database.cardDao().insert(Card("Italy", "Rome")) }

        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(app.packageName)
            .putExtra(Intent.EXTRA_TEXT, "Capitals\nSpain ; Madrid\nITALY;Roma\nFrance;Paris")
        // Found from the type of the content only, as when the user chooses the application
        share.component = share.resolveActivity(app.packageManager)

        ActivityScenario.launch<MainActivity>(share).use {
            compose.waitUntilExactlyOneExists(hasText("2 cards imported"), 10_000)
            compose.waitUntilExactlyOneExists(hasText("3 cards"), 10_000)
            for (question in listOf("Italy", "Spain", "France")) {
                compose.onNodeWithText(question).assertIsDisplayed()
            }
        }
    }
}
