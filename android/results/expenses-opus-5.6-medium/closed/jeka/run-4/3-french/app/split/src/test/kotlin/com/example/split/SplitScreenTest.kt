package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsTheShareOrInvalid() {
        rule.onNodeWithText("Invalid").assertDoesNotExist()

        split("10", "3")
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()

        split("10.001", "2")
        rule.onNodeWithText("Invalid").assertIsDisplayed()

        split("10", "4")
        rule.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()
        rule.onNodeWithText("Invalid").assertDoesNotExist()
    }

    private fun split(amount: String, people: String) {
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithContentDescription("People").performTextReplacement(people)
        rule.onNodeWithText("Split").performClick()
    }
}
