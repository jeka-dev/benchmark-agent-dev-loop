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

/** Starts the real activity, as another application does, but on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FlashcardsApplication
    private val deviceDatabase = app.database

    @Before
    fun useDatabaseInMemory() {
        app.database = Room.inMemoryDatabaseBuilder(app, CardDatabase::class.java).build()
    }

    @After
    fun restoreDatabase() {
        app.database.close()
        app.database = deviceDatabase
    }

    @Test
    fun sharedText_isImported() {
        runBlocking { app.database.cardDao().insert(Card(question = "Capital of France?", answer = "Paris")) }
        val text = "Capital of Italy? ; Rome\nnot a card\ncapital of france?;Paris\nCapital of Spain?;Madrid"

        ActivityScenario.launch<MainActivity>(shareIntent(text)).use {
            waitForText("2 cards imported")
            waitForText("3 cards")
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }

    /** Finds the activity from the manifest, as the share menu does. */
    private fun shareIntent(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        val activity = app.packageManager.queryIntentActivities(intent, 0)
            .single { it.activityInfo.packageName == app.packageName }.activityInfo
        return intent.setClassName(activity.packageName, activity.name)
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
