package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportScreenTest : ScreenTest() {

    @Test
    fun cardsOfSharedTextAreAddedAtTheEndOfTheList() {
        addCard("Italy", "Rome")
        waitForText("1 card")

        // Without the name of the activity: Android finds it as for a share by another application
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(InstrumentationRegistry.getInstrumentation().targetContext.packageName)
            .putExtra(Intent.EXTRA_TEXT, "My cards\nSpain ; Madrid\nITALY;Milan\nFrance;Paris")
        ActivityScenario.launch<MainActivity>(share).use {
            waitForText("2 cards imported")
            waitForText("3 cards")
            val questions = listOf("Italy", "Spain", "France")
            questions.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            assertEquals(
                questions,
                questions.sortedBy { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top },
            )
        }
    }
}
