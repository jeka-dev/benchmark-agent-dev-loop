package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportTest : ScreenTest() {

    @Test
    fun importsASharedText() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")

        val text = "My cards\nCapital of Spain?; Madrid\ncapital of italy?;Roma\nCapital of Peru?;Lima"
        scenario.onActivity { it.startActivity(sharedText(text)) }

        waitForText("2 cards imported")
        waitForText("3 cards")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Peru?").assertIsDisplayed()
    }
}
