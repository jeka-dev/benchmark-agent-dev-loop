package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun startWithoutCards() = compose.deleteAllCards()

    @Test
    fun importsTheCardsOfASharedText() {
        compose.addCard("Capital of Italy?", "Rome")
        compose.waitForText("1 card")

        compose.activity.startActivity(
            shareIntent("My cards\nCapital of Spain?;Madrid\ncapital of italy?;Milan\nCapital of France? ; Paris"),
        )

        compose.waitForText("2 cards imported")
        compose.waitForText("3 cards")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("Capital of France?").assertIsDisplayed()
    }
}
