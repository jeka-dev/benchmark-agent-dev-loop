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
    fun importsASharedText() {
        addCard("Capital of Italy?", "Rome")
        waitForText("1 card")

        share("My cards\nCapital of Spain?; Madrid\ncapital of italy?;Roma\nCapital of Peru?;Lima")

        waitForText("2 cards imported")
        waitForText("3 cards")
        compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        compose.onNodeWithText("Capital of Peru?").assertIsDisplayed()
    }

    /** As another application does: Android finds the activity from the manifest. */
    private fun share(text: String) {
        val activity = compose.activity
        activity.startActivity(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .setPackage(activity.packageName)
                .putExtra(Intent.EXTRA_TEXT, text),
        )
    }
}
