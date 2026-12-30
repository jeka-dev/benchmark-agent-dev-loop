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
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun startEmpty() {
        ApplicationProvider.getApplicationContext<Context>()
            .deleteDatabase(SqliteCardStore.DATABASE_NAME)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() = scenario.close()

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
        click("Review")

        assertHiddenCard("1 / 2", "Capital of France?", "Paris")
        click("Show answer")
        compose.onNodeWithText("Paris").assertIsDisplayed()
        compose.onNodeWithText("Show answer").assertDoesNotExist()
        click("Known")

        assertHiddenCard("2 / 2", "Capital of Italy?", "Rome")
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 0 again").assertIsDisplayed()
        click("Back to the list")
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun reviewsACardMarkedAgain() {
        addCard("Capital of France?", "Paris")
        addCard("Capital of Italy?", "Rome")
        click("Review")

        click("Show answer")
        click("Again")

        assertHiddenCard("2 / 3", "Capital of Italy?", "Rome")
        click("Show answer")
        click("Known")

        assertHiddenCard("3 / 3", "Capital of France?", "Paris")
        click("Show answer")
        click("Known")

        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("2 cards").assertIsDisplayed()
    }

    @Test
    fun importsASharedText() {
        addCard("Capital of France?", "Paris")

        // Not aimed at the activity, so that the manifest is tested too.
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(
                    Intent.EXTRA_TEXT,
                    "Capital of Italy? ; Rome\nnot a card\ncapital of france?;Lyon\nCapital of Spain?;Madrid",
                )
        )
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2 cards imported").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("3 cards").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }

    private fun assertHiddenCard(position: String, question: String, answer: String) {
        compose.onNodeWithText(position).assertIsDisplayed()
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText(answer).assertDoesNotExist()
        compose.onNodeWithText("Known").assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        click("Add")
    }
}
