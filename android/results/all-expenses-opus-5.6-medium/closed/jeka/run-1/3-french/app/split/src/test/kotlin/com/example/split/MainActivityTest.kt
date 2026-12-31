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
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w400dp-h800dp")
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows what each person pays, or that a field is not valid`() {
        rule.onNodeWithText("Invalid").assertDoesNotExist()

        split("10", "3")
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onNodeWithText("Each pays 3.34 €").assertDoesNotExist()

        split("10", "4")
        rule.onNodeWithText("Each pays 2.50 €").assertIsDisplayed()

        split("10.001", "4")
        rule.onNodeWithText("Invalid").assertIsDisplayed()
    }

    private fun split(amount: String, people: String) {
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithContentDescription("People").performTextReplacement(people)
        rule.onNodeWithText("Split").performClick()
    }
}
