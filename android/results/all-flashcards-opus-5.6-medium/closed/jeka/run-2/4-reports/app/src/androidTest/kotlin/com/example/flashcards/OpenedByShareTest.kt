package com.example.flashcards

import android.content.Intent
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The application is not open yet when the text is shared: the activity is created with this text. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class OpenedByShareTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun doesNotBringBackDeletedCardsWhenThePhoneIsTurned() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FlashcardsApplication
        app.database.clearAllTables()
        val share = Intent(app, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Capital of France?;Paris\nCapital of Italy?;Rome")

        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            waitForText("2 cards imported")
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            waitForText("1 card")

            // What Android does when the phone is turned
            scenario.recreate()

            // Added after what the activity does when it is created: once this card is there, a second import would be too
            compose.onNodeWithContentDescription("Question").performTextInput("Capital of Spain?")
            compose.onNodeWithContentDescription("Answer").performTextInput("Madrid")
            compose.onNodeWithText("Add").performClick()
            waitForText("Capital of Spain?")
            compose.onNodeWithText("Capital of France?").assertDoesNotExist()
            compose.onNodeWithText("2 cards").assertIsDisplayed()
        }
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
