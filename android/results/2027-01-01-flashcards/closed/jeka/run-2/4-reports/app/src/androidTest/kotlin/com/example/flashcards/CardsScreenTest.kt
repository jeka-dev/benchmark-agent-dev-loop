package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardsScreenTest {

    @get:Rule(order = 0)
    val noCards = NoCardsRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun addedCard_isListedAndCounted() {
        compose.waitForText("0 cards")

        compose.addCard("Capital of France?", "Paris")

        compose.waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
        compose.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCard_isRemovedFromTheList() {
        compose.addCard("Capital of France?", "Paris")
        compose.waitForText("1 card")
        compose.addCard("Capital of Italy?", "Rome")
        compose.waitForText("2 cards")

        compose.onNodeWithContentDescription("Delete Capital of France?").performClick()

        compose.waitForText("1 card")
        compose.onNodeWithText("Capital of France?").assertDoesNotExist()
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }
}
