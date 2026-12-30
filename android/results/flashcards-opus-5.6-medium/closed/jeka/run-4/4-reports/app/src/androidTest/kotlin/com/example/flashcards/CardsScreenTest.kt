package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The tests run on the real database of the app: they delete the cards that are on the device. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() {
        CardDatabase.get(compose.activity).clearAllTables()
        waitForText("0 cards")
    }

    @Test
    fun addsACard() {
        addCard("Capital of Peru?", "Lima")

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Capital of Peru?").assertIsDisplayed()
        compose.onNodeWithText("Lima").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        addCard("Capital of Peru?", "Lima")
        waitForText("1 card")
        addCard("Capital of Chile?", "Santiago")
        waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Peru?").performClick()

        waitForText("1 card")
        compose.onNodeWithText("Capital of Peru?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Chile?").assertIsDisplayed()
    }

    @Test
    fun reviewsCardsThatAreAllKnown() {
        addCard("Capital of Peru?", "Lima")
        waitForText("1 card")
        addCard("Capital of Chile?", "Santiago")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()

        reviewCard("1 / 2", "Capital of Peru?", "Lima", mark = "Known")
        reviewCard("2 / 2", "Capital of Chile?", "Santiago", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        compose.onNodeWithText("Back to the list").performClick()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsAgainACardMarkedAgain() {
        addCard("Capital of Peru?", "Lima")
        waitForText("1 card")
        addCard("Capital of Chile?", "Santiago")
        waitForText("2 cards")
        compose.onNodeWithText("Review").performClick()

        reviewCard("1 / 2", "Capital of Peru?", "Lima", mark = "Again")
        reviewCard("2 / 3", "Capital of Chile?", "Santiago", mark = "Known")
        reviewCard("3 / 3", "Capital of Peru?", "Lima", mark = "Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of Peru?", "Lima")
        waitForText("1 card")

        // Without naming the activity: Android finds it as when another app shares a text
        compose.activity.startActivity(
            Intent(Intent.ACTION_SEND)
                .setPackage(compose.activity.packageName)
                .setType("text/plain")
                .putExtra(
                    Intent.EXTRA_TEXT,
                    "My cards\nCapital of Chile? ; Santiago\ncapital of peru?;Lima\nCapital of Cuba?;Havana",
                )
        )

        waitForText("2 cards imported")
        waitForText("3 cards")
        for (question in listOf("Capital of Peru?", "Capital of Chile?", "Capital of Cuba?")) {
            // In landscape, the list is too short to show them all
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(question))
            compose.onNodeWithText(question).assertIsDisplayed()
        }
    }

    private fun reviewCard(position: String, question: String, answer: String, mark: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText(mark).assertDoesNotExist()

        compose.onNodeWithText("Show answer").performClick()

        compose.onNodeWithText(answer).assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        compose.onNodeWithText(mark).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }

    /** The database works in the background: Compose does not wait for it by itself. */
    private fun waitForText(text: String) =
        compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}
