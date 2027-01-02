package com.example.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, with its database. */
@RunWith(AndroidJUnit4::class)
class AppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForCount(text: String, count: Int) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count }

    @Test
    fun addsKeepsAndDeletesAnExpense() {
        val label = "Bread ${System.nanoTime()}"
        compose.onNodeWithContentDescription("Label").performTextInput(" $label ")
        compose.onNodeWithContentDescription("Amount").performTextInput("2.5")
        compose.onNodeWithText("Add").performClick()
        waitForCount(label, 1)

        compose.activityRule.scenario.recreate()
        waitForCount(label, 1)

        compose.onNodeWithContentDescription("Delete $label").performClick()
        waitForCount(label, 0)
        compose.onNode(hasText("Total: ", substring = true)).assertIsDisplayed()
    }
}
