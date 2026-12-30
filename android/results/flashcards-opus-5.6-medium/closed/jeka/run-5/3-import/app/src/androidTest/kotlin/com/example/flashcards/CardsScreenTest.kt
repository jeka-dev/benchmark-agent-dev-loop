package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() = compose.deleteAllCards()

    @Test
    fun addsACard() {
        compose.addCard("Capital of Italy?", "Rome")

        compose.waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Rome").assertDoesNotExist()
    }

    @Test
    fun deletesACard() {
        compose.addCard("Capital of Italy?", "Rome")
        compose.addCard("Capital of Spain?", "Madrid")
        compose.waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of Italy?").performClick()

        compose.waitForText("1 card")
        compose.onNodeWithText("Capital of Italy?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }
}
