package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    /** Runs before the activity starts, so that each test starts without any card. */
    @get:Rule(order = 0)
    val noCards = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            CardDatabase.get(context).clearAllTables()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addsACard() {
        waitForText("0 cards")

        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsAllKnown() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()

        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Known")
        reviewCard("2 / 2", "Capital of Italy?", "Rome", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsACardMarkedAgain() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()

        reviewCard("1 / 2", "Capital of France?", "Paris", mark = "Again")
        reviewCard("2 / 3", "Capital of Italy?", "Rome", mark = "Known")
        reviewCard("3 / 3", "Capital of France?", "Paris", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()

        compose.onNodeWithText("Show answer").performClick()

        compose.onNodeWithText(answer).assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        compose.onNodeWithText(mark).performClick()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")

        shareText("My cards\nCapital of Italy? ; Rome\nCAPITAL OF FRANCE?;Lyon\nCapital of Spain?;Madrid")

        waitForText("2 cards imported")
        waitForText("3 cards")
        val tops = listOf("Capital of France?", "Capital of Italy?", "Capital of Spain?").map {
            compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(tops.sorted(), tops)
    }

    /** Lets Android find the activity from the manifest, as when another application shares the text. */
    private fun shareText(text: String) {
        compose.activity.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(compose.activity.packageName)
                .putExtra(Intent.EXTRA_TEXT, text),
        )
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database is read and written in the background. */
    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 10_000)
}
