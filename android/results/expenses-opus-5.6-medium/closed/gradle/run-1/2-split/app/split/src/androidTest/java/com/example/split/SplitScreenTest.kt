package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsTheShareOrInvalid() {
        split("10", "3")
        compose.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        compose.onNodeWithText("Invalid").assertIsDisplayed()
        compose.onNodeWithText("Each pays", substring = true).assertDoesNotExist()

        split("10", "4")
        compose.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
        compose.onNodeWithText("Invalid").assertDoesNotExist()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
    }

    private fun split(amount: String, people: String) {
        compose.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        compose.onNodeWithContentDescription("People").performTextReplacement(people)
        compose.onNodeWithText("Split").performClick()
    }
}
