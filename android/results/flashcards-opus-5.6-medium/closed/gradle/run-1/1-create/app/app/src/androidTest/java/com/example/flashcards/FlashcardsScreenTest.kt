package com.example.flashcards

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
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

    private fun addCard(question: String, answer: String) {
        compose.onNodeWithContentDescription("Question").performTextInput(question)
        compose.onNodeWithContentDescription("Answer").performTextInput(answer)
        compose.onNodeWithText("Add").performClick()
    }
}
