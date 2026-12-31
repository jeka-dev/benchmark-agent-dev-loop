package com.example.flashcards

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReviewRotationTest {

    @get:Rule(order = 0)
    val database = InMemoryDatabaseRule()

    @get:Rule(order = 1)
    val rotation = RotationRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @Test
    fun review_staysOnTheSameCard_whenTheDeviceIsTurned() {
        database.insert("Capital of France?", "Paris")
        database.insert("Capital of Italy?", "Rome")

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForText("2 cards")
            compose.onNodeWithText("Review").performClick()
            compose.onNodeWithText("Show answer").performClick()
            compose.onNodeWithText("Again").performClick()
            compose.onNodeWithText("Show answer").performClick()

            rotation.turnDevice(scenario, compose)

            waitForText("2 / 3")
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Rome").assertIsDisplayed()
        }
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
