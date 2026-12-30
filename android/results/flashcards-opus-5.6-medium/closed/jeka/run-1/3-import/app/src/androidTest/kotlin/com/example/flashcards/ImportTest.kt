package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportTest : ScreenTest() {

    @Test
    fun sharedTextAddsItsCards() {
        addCard("Capital of France?", "Paris")
        waitForText("1 card")

        // Without the name of the activity, to check that Android finds it for a plain text
        rule.activity.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(rule.activity.packageName)
                .putExtra(
                    Intent.EXTRA_TEXT,
                    "My cards\nCapital of Italy? ; Rome\ncapital of france?;Lyon\nCapital of Spain?;Madrid",
                ),
        )

        waitForText("2 cards imported")
        waitForText("3 cards")
        rule.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        rule.onNodeWithText("Capital of Spain?").assertIsDisplayed()
    }
}
