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

/** Starts the real activity as another application does, but on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ShareTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, CardDatabase::class.java).build()

    @Before
    fun useDatabaseInMemory() = CardDatabase.replaceForTest(database)

    @After
    fun closeDatabase() {
        CardDatabase.replaceForTest(null)
        database.close()
    }

    @Test
    fun importsASharedText() {
        runBlocking { database.cardDao().insert(Card("Capital of Peru?", "Lima")) }
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(context.packageName)
            .putExtra(
                Intent.EXTRA_TEXT,
                "My cards\nCapital of Chile?;Santiago\ncapital of peru?;Lima\nCapital of Cuba?;Havana",
            )
        // Found with the intent filter of the manifest.
        intent.component = intent.resolveActivity(context.packageManager)

        ActivityScenario.launch<MainActivity>(intent).use {
            compose.waitUntilExactlyOneExists(hasText("2 cards imported"), 5_000)
            compose.waitUntilExactlyOneExists(hasText("3 cards"), 5_000)
            compose.onNodeWithText("Capital of Chile?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Cuba?").assertIsDisplayed()
        }
    }
}
