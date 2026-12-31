package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportScreenTest : ScreenTest() {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun cardsOfSharedTextAreAddedAtTheEndOfTheList() {
        addCard("Italy", "Rome")
        waitForText("1 card")

        ActivityScenario.launch<MainActivity>(share("My cards\nSpain ; Madrid\nITALY;Milan\nFrance;Paris")).use {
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

    @Test
    fun textSharedWhileTheApplicationIsOpenIsImported() {
        // Opened by a share, and not from its icon as the rule does: Android then handles the next share differently
        compose.activityRule.scenario.close()
        ActivityScenario.launch<MainActivity>(share("Italy;Rome")).use {
            waitForText("1 card imported")

            context.startActivity(share("Spain;Madrid\nFrance;Paris").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            waitForText("2 cards imported")
            waitForText("3 cards")
        }
    }

    @Test
    fun turningThePhoneDoesNotBringBackDeletedCards() {
        ActivityScenario.launch<MainActivity>(share("Italy;Rome\nSpain;Madrid")).use { scenario ->
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Spain").performClick()
            waitForText("1 card")

            turnPhoneAndBack(scenario)

            // Written after the cards of a second import, if there was one
            addCard("France", "Paris")
            waitForText("France")
            compose.onNodeWithText("Spain").assertDoesNotExist()
            compose.onNodeWithText("2 cards").assertIsDisplayed()
        }
    }

    /** Without the name of the activity: Android finds it as for a share by another application. */
    private fun share(text: String): Intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(context.packageName)
        .putExtra(Intent.EXTRA_TEXT, text)
}
