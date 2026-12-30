package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The application is closed when the text is shared: the activity is started by the share. */
@RunWith(AndroidJUnit4::class)
class SharedTextAtStartTest {

    @get:Rule(order = 0)
    val phone = PhoneRotation()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun removeSavedCards() = DeckStore(context).clear()

    @Test
    fun importedCardThenDeletedStaysDeletedWhenThePhoneTurns() {
        val share = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Capital of France?;Paris\nCapital of Italy?;Rome")
        ActivityScenario.launch<MainActivity>(share).use {
            compose.onNodeWithText("2 cards imported").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            compose.onNodeWithText("1 card").assertIsDisplayed()

            phone.turnToLandscape()

            compose.onNodeWithText("1 card").assertIsDisplayed()
            compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        }
    }
}
