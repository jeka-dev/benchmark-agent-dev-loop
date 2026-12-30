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

        waitForText("2 cards imported")
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    @Test
    fun keepsThePlaceInTheReviewWhenThePhoneIsTurned() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        press("Review")
        press("Show answer")
        press("Again")
        press("Show answer")

        turnPhone()

        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertIsDisplayed()
        press("Known")
        press("Show answer")
        press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsEachTextSharedWhileTheApplicationIsOpen() {
        restartWithSharedText("Capital of France?;Paris")
        compose.onNodeWithText("1 card imported").assertIsDisplayed()

        shareText("Capital of Italy?;Rome\nCapital of Spain?;Madrid")
        waitForText("2 cards imported")
        compose.onNodeWithText("3 cards").assertIsDisplayed()

        press("Review")
        shareText("Capital of Peru?;Lima")
        waitForText("1 card imported")
        compose.onNodeWithText("4 cards").assertIsDisplayed()
    }

    @Test
    fun doesNotImportAgainWhenThePhoneIsTurned() {
        restartWithSharedText("Capital of France?;Paris\nCapital of Italy?;Rome")
        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
        compose.onNodeWithText("1 card").assertIsDisplayed()

        turnPhone()

        compose.onNodeWithText("1 card").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
    }

    /** As another application does, once the user has chosen this one. */
    private fun shareText(text: String) {
        ApplicationProvider.getApplicationContext<Context>().startActivity(shareIntent(text))
    }

    /** Closes the application, then opens it by sharing a text to it. */
    private fun restartWithSharedText(text: String) {
        activity.close()
        activity = ActivityScenario.launch(shareIntent(text))
    }

    private fun shareIntent(text: String): Intent =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .setPackage(ApplicationProvider.getApplicationContext<Context>().packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Destroys the activity and creates it again from its saved state, as Android does when the
     * phone is turned. A real rotation comes late, and can disturb the next test.
     */
    private fun turnPhone() {
        activity.recreate()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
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
