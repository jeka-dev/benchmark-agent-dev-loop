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
class ImportTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun sharedText_addsItsCardsToTheList() {
        runBlocking {
            CardDatabase.get(context).cardDao().insert(Card(question = "Capital of France?", answer = "Paris"))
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

    /** Android chooses the activity, as when another application shares a text. */
    private fun shareIntent(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .setPackage(context.packageName)
        return intent.setComponent(intent.resolveActivity(context.packageManager))
    }
}
