package com.example.flashcards

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** The problems reported by the users. The application is started by a shared text. */
@RunWith(AndroidJUnit4::class)
class ReportedProblemsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Before the application starts, as it imports the shared text at once. */
    @get:Rule(order = 0)
    val emptyDatabase = object : ExternalResource() {
        override fun before() {
            turnToPortrait()
            (context.applicationContext as FlashcardsApplication).database.clearAllTables()
        }
    }

    @get:Rule(order = 1)
    val compose = AndroidComposeTestRule(
        ActivityScenarioRule<MainActivity>(
            shareIntent("Italy?;Rome\nSpain?;Madrid").setClass(context, MainActivity::class.java),
        ),
    ) { rule ->
        lateinit var activity: MainActivity
        rule.scenario.onActivity { activity = it }
        activity
    }

    @After
    fun restoreRotation() = turnToPortrait()

    @Test
    fun turningThePhoneKeepsTheReviewWhereItIs() {
        compose.waitForText("2 cards")
        compose.press("Review")
        compose.press("Show answer")
        compose.press("Again")
        compose.press("Show answer")

        compose.turnToLandscape()

        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.onNodeWithText("Spain?").assertIsDisplayed()
        compose.onNodeWithText("Madrid").assertIsDisplayed()

        compose.press("Known")
        compose.press("Show answer")
        compose.press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneKeepsTheReviewOfAnApplicationStoppedByAndroid() {
        compose.waitForText("2 cards")
        compose.press("Review")
        compose.press("Show answer")
        compose.press("Again")
        compose.press("Show answer")

        losingWhatIsInMemory { compose.turnToLandscape() }

        compose.waitForText("2 / 3")
        compose.onNodeWithText("Spain?").assertIsDisplayed()
        compose.onNodeWithText("Madrid").assertIsDisplayed()

        compose.press("Known")
        compose.press("Show answer")
        compose.press("Known")
        compose.onNodeWithText("Finished: 2 known, 1 again").assertIsDisplayed()
    }

    @Test
    fun aTextSharedToTheOpenApplicationIsImported() {
        compose.waitForText("2 cards imported")

        shareFromAnotherTask("France?;Paris")

        compose.waitForText("1 card imported")
        compose.waitForText("3 cards")
        compose.onNodeWithText("France?").assertIsDisplayed()
    }

    @Test
    fun turningThePhoneDoesNotBringBackDeletedCards() {
        compose.waitForText("2 cards imported")
        // One text received at start, and another one when already open: neither must be imported again.
        shareFromAnotherTask("France?;Paris")
        compose.waitForText("3 cards")
        for (question in listOf("Italy?", "France?")) {
            compose.onNodeWithContentDescription("Delete $question").performClick()
        }
        compose.waitForText("1 card")

        compose.turnToLandscape()

        // A second import would be done before this one, so its cards would be there too.
        shareFromAnotherTask("Greece?;Athens")
        compose.waitForText("1 card imported")
        compose.waitForText("2 cards")
        compose.onNodeWithText("Italy?").assertDoesNotExist()
        compose.onNodeWithText("France?").assertDoesNotExist()
    }

    private fun shareFromAnotherTask(text: String) =
        context.startActivity(shareIntent(text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /**
     * A test cannot stop its own process. Clearing the view models of the destroyed activity has the same effect:
     * the next one only gets what Android has saved.
     */
    private fun losingWhatIsInMemory(action: () -> Unit) {
        val application = context.applicationContext as Application
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityDestroyed(activity: Activity) = (activity as ComponentActivity).viewModelStore.clear()
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        }
        application.registerActivityLifecycleCallbacks(callbacks)
        try {
            action()
        } finally {
            application.unregisterActivityLifecycleCallbacks(callbacks)
        }
    }
}
