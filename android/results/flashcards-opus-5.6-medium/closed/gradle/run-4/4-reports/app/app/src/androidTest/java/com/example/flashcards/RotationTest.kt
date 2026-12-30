package com.example.flashcards

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the user keeps when the device is turned. Android then recreates the activity, which
 * the tests ask for directly: a real rotation depends on the state of the emulator.
 */
@RunWith(AndroidJUnit4::class)
class RotationTest {

    @get:Rule(order = 0)
    val noCards = EmptyDatabaseRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun reviewStaysOnItsCardWhenTheDeviceIsTurned() {
        FlashcardDatabase(context).use {
            it.addAll(listOf(CardDraft("Capital of France?", "Paris"), CardDraft("Capital of Italy?", "Rome")))
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Review").performClick()
            compose.onNodeWithText("Show answer").performClick()
            compose.onNodeWithText("Again").performClick()
            compose.onNodeWithText("Show answer").performClick()

            scenario.recreate()

            compose.onNodeWithText("2 / 3").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Rome").assertIsDisplayed()
        }
    }

    @Test
    fun deletedImportedCardStaysDeletedWhenTheDeviceIsTurned() {
        // The application is started by the shared text, which its activity then keeps.
        val share = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Capital of France?;Paris\nCapital of Italy?;Rome")
        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            compose.onNodeWithText("2 cards imported").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            compose.onNodeWithText("1 card").assertIsDisplayed()

            scenario.recreate()

            compose.onNodeWithText("1 card").assertIsDisplayed()
            compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        }
    }
}
