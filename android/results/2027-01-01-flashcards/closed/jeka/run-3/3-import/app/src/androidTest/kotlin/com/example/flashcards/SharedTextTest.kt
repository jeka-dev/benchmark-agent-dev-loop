package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Test
    fun cardsOfSharedTextAreAddedToTheList() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking { CardDatabase.get(context).cardDao().insert(Card(question = "Capital of France?", answer = "Paris")) }
        // Without the class of the activity: the manifest has to declare that it accepts the text
        val share = Intent(Intent.ACTION_SEND)
            .setPackage(context.packageName)
            .setType("text/plain")
            .putExtra(
                Intent.EXTRA_TEXT,
                "My cards\ncapital of france?;Lyon\n Capital of Italy? ; Rome \nCapital of Spain?;Madrid",
            )

        ActivityScenario.launch<MainActivity>(share).use {
            compose.waitForText("2 cards imported")
            compose.waitForText("3 cards")
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }
}
