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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dao = CardDatabase.get(context).cardDao()

    @Test
    fun sharedText_addsItsCardsToTheList() {
        runBlocking {
            dao.insert(Card(question = "Capital of France?", answer = "Paris"))
        }

        ActivityScenario.launch<MainActivity>(
            shareIntent("My cards\nCapital of Italy?; Rome\ncapital of france?;Lyon\nCapital of Spain?;Madrid"),
        ).use {
            compose.waitForText("2 cards imported")
            compose.waitForText("3 cards")
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }

    /** Opened by a first share, as Android then takes the second one for the same request. */
    @Test
    fun sharedText_isImportedWhenTheApplicationIsAlreadyOpen() {
        ActivityScenario.launch<MainActivity>(shareIntent("Capital of France?;Paris")).use {
            compose.waitForText("1 card")

            context.startActivity(
                shareIntent("Capital of Italy?;Rome\nCapital of Spain?;Madrid").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )

            compose.waitForText("2 cards imported")
            compose.waitForText("3 cards")
        }
    }

    @Test
    fun cardDeletedAfterAnImport_staysDeletedWhenTheDeviceIsTurned() {
        ActivityScenario.launch<MainActivity>(
            shareIntent("Capital of France?;Paris\nCapital of Italy?;Rome"),
        ).use { scenario ->
            compose.waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            compose.waitForText("1 card")

            compose.withDeviceTurned(scenario) {
                // Written after a second import, if there was one: no need to guess how long to wait for it
                val questions = runBlocking {
                    dao.insert(Card(question = "Capital of Spain?", answer = "Madrid"))
                    dao.questions()
                }
                assertEquals(setOf("Capital of Italy?", "Capital of Spain?"), questions.toSet())
                compose.waitForText("2 cards")
            }
        }
    }

    /** Android chooses the activity, as when another application shares a text. */
    private fun shareIntent(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .setPackage(context.packageName)
        return intent.setComponent(intent.resolveActivity(context.packageManager))
    }
}
