package com.example.split

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, on the JVM. */
@RunWith(AndroidJUnit4::class)
class SplitAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows what each person pays, or Invalid`() {
        compose.onAllNodesWithText("Invalid").assertCountEquals(0)

        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onAllNodesWithText("Each pays 3.34 €").assertCountEquals(0)

        split("9", "2")
        compose.onNodeWithText("Each pays 4.50 €").assertIsDisplayed()

        split("abc", "2")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
    }

    private fun split(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }
}
