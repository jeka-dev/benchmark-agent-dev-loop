package com.example.flashcards

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardsScreenTest {

    // Does not start the activity by itself: the cards have to be erased before.
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun startWithoutCards() {
        ApplicationProvider.getApplicationContext<Context>()
            .deleteDatabase(SqliteCardStore.DATABASE_NAME)
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        activity.close()
    }

    @Test
    fun addsACard() {
        compose.onNodeWithText("0 cards").assertIsDisplayed()

        addCard("Capital of France?", "Paris")

        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        compose.onNodeWithText("2 cards").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsAllKnown() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")

        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        press("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        press("Known")

        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsACardMarkedAgain() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")

        press("Show answer")
        press("Again")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("3 / 3").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of France?", "Paris")

        shareText("capital of france?;Lyon\nCapital of Italy? ; Rome\nnot a card\nCapital of Spain?;Madrid")

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    /** As another application does, once the user has chosen this one. */
    private fun shareText(text: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }

    private fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }
}
