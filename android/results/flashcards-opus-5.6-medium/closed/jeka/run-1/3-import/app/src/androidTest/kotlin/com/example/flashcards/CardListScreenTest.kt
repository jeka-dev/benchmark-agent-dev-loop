package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardListScreenTest : ScreenTest() {

    @Test
    fun addedCardIsInTheList() {
        addCard("Capital of France?", "Paris")

        waitForText("1 card")
        rule.onNodeWithText("Capital of France?").assertIsDisplayed()
        rule.onNodeWithText("Paris").assertDoesNotExist()
    }

    @Test
    fun deletedCardIsNoLongerInTheList() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")
        addCard("Capital of Italy?", "Rome")
        waitForText("2 cards")

        rule.onNodeWithContentDescription("Delete Capital of France?").performClick()

        waitForText("1 card")
        rule.onNodeWithText("Capital of France?").assertDoesNotExist()
        rule.onNodeWithText("Capital of Italy?").assertIsDisplayed()
    }
}
