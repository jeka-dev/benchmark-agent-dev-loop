package com.example.split

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
    fun showsTheShareThenInvalid() {
        rule.onNodeWithContentDescription("Amount").performTextInput("10")
        rule.onNodeWithContentDescription("People").performTextInput("3")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        rule.onNodeWithContentDescription("People").performTextReplacement("0")
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()
    }
}
