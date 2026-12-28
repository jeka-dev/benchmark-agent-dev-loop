package com.example.notes

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The whole application, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the text being typed is kept when the activity is recreated, as by a rotation`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("New note").assertTextContains("Buy mi")
    }
}
