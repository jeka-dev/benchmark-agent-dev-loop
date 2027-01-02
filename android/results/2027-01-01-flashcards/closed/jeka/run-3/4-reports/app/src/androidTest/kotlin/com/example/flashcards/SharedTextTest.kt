package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dao = CardDatabase.get(context).cardDao()

    @Test
    fun cardsOfSharedTextAreAddedToTheList() {
        runBlocking { dao.insert(Card(question = "Capital of France?", answer = "Paris")) }
        val share = shareIntent(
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

    @Test
    fun textSharedWhileTheApplicationIsOpenIsImported() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitForText("0 cards")

            scenario.onActivity { it.startActivity(shareIntent("Capital of France?;Paris")) }

            compose.waitForText("1 card imported")
            compose.waitForText("1 card")
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        }
    }

    @Test
    fun turningThePhoneDoesNotImportTheTextAgain() {
        val share = shareIntent("Capital of France?;Paris\nCapital of Italy?;Rome")
        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            compose.waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            compose.waitForText("1 card")

            // What Android does when the phone is turned
            scenario.recreate()

            // An import runs in the background: this card, added after it, tells that it would be done
            compose.addCard("Capital of Spain?", "Madrid")
            compose.waitForText("Capital of Spain?")
            val questions = runBlocking { dao.observeAll().first() }.map { it.question }
            assertEquals(listOf("Capital of Italy?", "Capital of Spain?"), questions)
        }
    }

    /** Without the class of the activity: the manifest has to declare that it accepts the text. */
    private fun shareIntent(text: String): Intent = Intent(Intent.ACTION_SEND)
        .setPackage(context.packageName)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
}
