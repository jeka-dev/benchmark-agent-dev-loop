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
    val rule = createAndroidComposeRule<MainActivity>()

    private fun assertResult(expected: String, amount: String, people: String) {
        rule.onNodeWithContentDescription("Amount").performTextReplacement(amount)
        rule.onNodeWithContentDescription("People").performTextReplacement(people)
        rule.onNodeWithText("Split").performClick()
        rule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun showsWhatEachPersonPays() {
        assertResult("Each pays 3.34 €", "10", "3")
        assertResult("Invalid", "10", "0")
        assertResult("Each pays 2.50 €", "10", "4")
        assertResult("Invalid", "10.001", "4")
    }
}
