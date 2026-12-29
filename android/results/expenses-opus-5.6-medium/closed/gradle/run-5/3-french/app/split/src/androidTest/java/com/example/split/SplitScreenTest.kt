package com.example.split

import android.os.Build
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
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitScreenTest {
    /** Starts in English, even on a device in another language, and before the activity exists. */
    @get:Rule(order = 0)
    val english = object : ExternalResource() {
        override fun before() {
            if (Build.VERSION.SDK_INT >= 33) setApplicationLanguage("en")
        }
    }

    @get:Rule(order = 1)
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
