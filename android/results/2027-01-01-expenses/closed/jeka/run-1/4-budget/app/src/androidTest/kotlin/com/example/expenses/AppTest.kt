package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/** The whole application, with its database. */
@RunWith(AndroidJUnit4::class)
class AppTest {

    // Before the activity starts, or its question would hide the screen
    @get:Rule(order = 0)
    val allowNotifications: TestRule =
        if (Build.VERSION.SDK_INT < 33) RuleChain.emptyRuleChain()
        else GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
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

    @Test
    fun notifiesWhenTheTotalGoesOverTheBudget() {
        val total = runBlocking { totalOf(ExpenseDatabase.get(compose.activity).expenses().all()) }
        assumeTrue("The budget is already exceeded", total <= BUDGET)
        val manager = compose.activity.getSystemService(NotificationManager::class.java)
        manager.cancelAll()

        val label = "Bike ${System.nanoTime()}"
        compose.onNodeWithContentDescription("Label").performTextInput(label)
        compose.onNodeWithContentDescription("Amount").performTextInput("100.01")
        compose.onNodeWithText("Add").performClick()

        compose.waitUntil(5_000) { manager.activeNotifications.isNotEmpty() }
        val extras = manager.activeNotifications.single().notification.extras
        assertEquals("Budget exceeded", extras.getString(Notification.EXTRA_TITLE))
        assertEquals(
            compose.activity.resources.totalText(total + BigDecimal("100.01")),
            extras.getString(Notification.EXTRA_TEXT),
        )

        manager.cancelAll()
        waitForCount(label, 1)
        compose.onNodeWithContentDescription("Delete $label").performClick()
        waitForCount(label, 0)
    }
}
