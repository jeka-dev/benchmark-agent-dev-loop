package com.example.split

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun split(amount: String, people: String) {
        for ((name, text) in listOf("Amount" to amount, "People" to people)) {
            rule.onNode(hasSetTextAction() and hasContentDescriptionExactly(name))
                .performTextReplacement(text)
        }
        rule.onNode(hasText("Split") and hasClickAction()).performClick()
    }

    @Test
    fun showsTheShareOrInvalid() {
        rule.onAllNodesWithText("Invalid").assertCountEquals(0)

        split("10", "3")
        rule.onNodeWithText("Each pays 3.34 €").assertIsDisplayed()

        split("10", "0")
        rule.onNodeWithText("Invalid").assertIsDisplayed()
        rule.onAllNodesWithText("Each pays 3.34 €").assertCountEquals(0)

        split("12.50", "2")
        rule.onNodeWithText("Each pays 6.25 €").assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Each pays 6.25 €").assertIsDisplayed()
    }
}
