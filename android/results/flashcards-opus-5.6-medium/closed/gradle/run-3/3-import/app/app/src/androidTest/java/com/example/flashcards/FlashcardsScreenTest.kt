package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardsScreenTest {

    /** Runs before the activity starts, so that each test begins without any card. */
    @get:Rule(order = 0)
    val emptyStore = object : ExternalResource() {
        override fun before() {
            InstrumentationRegistry.getInstrumentation().targetContext
                .deleteDatabase(CardStore.DATABASE_NAME)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addsACard() {
        compose.onNodeWithText("0 cards").assertIsDisplayed()

        addCard("Capital of France", "Paris")

        compose.onNodeWithText("Capital of France").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        compose.onNodeWithText("2 cards").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Capital of France").performClick()

        compose.onNodeWithText("Capital of France").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
        compose.onNodeWithText("1 card").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsThatAreAllKnown() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        press("Review")

        assertCardIsShown("1 / 2", "Capital of France", hiddenAnswer = "Paris")
        press("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        press("Known")

        assertCardIsShown("2 / 2", "Capital of Italy", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        press("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        addCard("Capital of France", "Paris")
        addCard("Capital of Italy", "Rome")
        press("Review")

        press("Show answer")
        press("Again")
        assertCardIsShown("2 / 3", "Capital of Italy", hiddenAnswer = "Rome")
        press("Show answer")
        press("Known")

        assertCardIsShown("3 / 3", "Capital of France", hiddenAnswer = "Paris")
        press("Show answer")
        press("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of France", "Paris")

        shareText("Capital of Italy ; Rome\ncapital of france;Lyon\nno card\nCapital of Spain;Madrid")

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain").assertIsDisplayed()
    }

    /** Shares a text as another application does, once the user has chosen this one. */
    private fun shareText(text: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun press(button: String) {
        compose.onNodeWithText(button).performClick()
    }

    private fun assertCardIsShown(position: String, question: String, hiddenAnswer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(hiddenAnswer).assertDoesNotExist()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        press("Add")
    }
}
