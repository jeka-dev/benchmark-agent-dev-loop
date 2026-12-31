package com.example.flashcards

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Starts the real activity, as another application does, but on a database in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SharedTextTest {

    @get:Rule(order = 0)
    val database = InMemoryDatabaseRule()

    @get:Rule(order = 1)
    val rotation = RotationRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @Test
    fun sharedText_isImported() {
        database.insert("Capital of France?", "Paris")
        val text = "Capital of Italy? ; Rome\nnot a card\ncapital of france?;Paris\nCapital of Spain?;Madrid"

        ActivityScenario.launch<MainActivity>(shareIntent(text)).use {
            waitForText("2 cards imported")
            waitForText("3 cards")
            compose.onNodeWithText("Capital of France?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
            compose.onNodeWithText("Capital of Spain?").assertIsDisplayed()
        }
    }

    /** The application is open because of a first share: Android can then take the second one for the same request. */
    @Test
    fun sharedText_isImported_whenTheApplicationIsAlreadyOpen() {
        ActivityScenario.launch<MainActivity>(shareIntent("Capital of France?;Paris")).use {
            waitForText("1 card imported")

            val secondShare = shareIntent("Capital of Italy?;Rome\nCapital of Spain?;Madrid")
            database.app.startActivity(secondShare.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

            waitForText("2 cards imported")
            waitForText("3 cards")
        }
    }

    @Test
    fun deletedCard_doesNotComeBack_whenTheDeviceIsTurnedAfterAnImport() {
        ActivityScenario.launch<MainActivity>(shareIntent("Capital of France?;Paris\nCapital of Italy?;Rome")).use {
            waitForText("2 cards")
            compose.onNodeWithContentDescription("Delete Capital of France?").performClick()
            waitForText("1 card")

            rotation.turnDevice(it, compose)

            // Leaves an import the time to happen: it shows how many cards it added, even if there are none.
            waitForText("1 card")
            Thread.sleep(1_000)
            waitForText("1 card")
            compose.onNodeWithText("Capital of France?").assertDoesNotExist()
            compose.onNodeWithText("Capital of Italy?").assertIsDisplayed()
        }
    }

    /** Finds the activity from the manifest, as the share menu does. */
    private fun shareIntent(text: String): Intent {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        val app = database.app
        val activity = app.packageManager.queryIntentActivities(intent, 0)
            .single { it.activityInfo.packageName == app.packageName }.activityInfo
        return intent.setClassName(activity.packageName, activity.name)
    }

    private fun waitForText(text: String) = compose.waitUntilExactlyOneExists(hasText(text), 10_000)
}
