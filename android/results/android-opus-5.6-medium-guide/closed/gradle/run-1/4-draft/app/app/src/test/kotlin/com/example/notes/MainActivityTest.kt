package com.example.notes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The whole application, from the screen to Room. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `starts empty, then adds and deletes a note`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)

        compose.onNodeWithContentDescription("New note").performTextInput("  Buy milk ")
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), TIMEOUT)
        compose.onNodeWithText("Buy milk").assertExists()

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), TIMEOUT)
    }

    @Test
    fun `switches the order at each press`() {
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
    }

    @Test
    fun `keeps the text being typed when the activity is created again, as by a rotation`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")

        compose.activityRule.scenario.recreate()

        compose.onNodeWithContentDescription("New note").assertTextContains("Buy mi")
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
