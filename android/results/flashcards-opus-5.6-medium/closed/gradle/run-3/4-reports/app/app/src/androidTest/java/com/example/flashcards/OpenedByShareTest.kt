package com.example.flashcards

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The application is closed when the text is shared: the share is what opens it. */
@RunWith(AndroidJUnit4::class)
class OpenedByShareTest {

    @get:Rule(order = 0)
    val emptyStore = EmptyStoreRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    /** Android gives the shared text again to the activity it recreates when the phone is turned. */
    @Test
    fun doesNotBringBackADeletedCardWhenThePhoneIsTurned() {
        ActivityScenario.launch<MainActivity>(
            shareIntent("Capital of France;Paris\nCapital of Italy;Rome")
        ).use { scenario ->
            compose.onNodeWithText("2 cards imported").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete Capital of France").performClick()
            compose.onNodeWithText("1 card").assertIsDisplayed()

            scenario.recreate()

            compose.onNodeWithText("1 card").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy").assertIsDisplayed()
            compose.onNodeWithText("Capital of France").assertDoesNotExist()
        }
    }
}
