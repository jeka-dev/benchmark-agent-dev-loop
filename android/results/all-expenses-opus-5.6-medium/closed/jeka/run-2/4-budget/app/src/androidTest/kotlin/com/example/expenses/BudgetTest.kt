package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.math.BigDecimal
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val BUDGET_DATABASE = "budget-test.db"

@RunWith(AndroidJUnit4::class)
class BudgetTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val notifications = context.getSystemService(NotificationManager::class.java)

    @Before
    @After
    fun cleanUp() {
        context.deleteDatabase(BUDGET_DATABASE)
        notifications.cancelAll()
    }

    @Test
    fun warnsOnceEachTimeTheTotalGoesOverTheBudget() {
        val database = ExpenseDatabase.open(context, BUDGET_DATABASE)
        val dao = database.expenseDao()
        val warnings = mutableListOf<String>()
        val viewModel = ExpenseViewModel(dao) { warnings += it.toPlainString() }

        fun waitForCount(count: Int) = runBlocking {
            withTimeout(5_000) { dao.newestFirst().first { it.size == count } }
        }.also { instrumentation.waitForIdleSync() }

        fun add(amount: String) {
            val count = runBlocking { dao.all().size }
            instrumentation.runOnMainSync { viewModel.add("x", amount) }
            waitForCount(count + 1)
        }

        fun deleteNewest() {
            val expenses = runBlocking { dao.newestFirst().first() }
            instrumentation.runOnMainSync { viewModel.delete(expenses.first()) }
            waitForCount(expenses.size - 1)
        }

        try {
            add("100")
            add("0.01") // over
            add("5")
            deleteNewest() // still over
            add("6")
            deleteNewest()
            deleteNewest() // exactly the budget
            add("20,50") // over again
            add("1")
            // Warnings follow the insertion: give the last ones the time to come.
            Thread.sleep(500)
            instrumentation.waitForIdleSync()
            assertEquals(listOf("100.01", "120.50"), warnings)
        } finally {
            database.close()
        }
    }

    @Test
    fun notifiesInTheLanguageOfTheApplication() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        assertEquals("Budget exceeded" to "Total: 120.50 €", notificationIn("de"))
        assertEquals("Budget dépassé" to "Total : 120,50 €", notificationIn("fr"))
    }

    /** The title and the text of the notification. */
    private fun notificationIn(language: String): Pair<String?, String?> {
        notifications.cancelAll()
        waitUntil { notifications.activeNotifications.isEmpty() }
        val configuration = Configuration(context.resources.configuration)
            .apply { setLocale(Locale.forLanguageTag(language)) }
        BudgetNotifier(context.createConfigurationContext(configuration)).notifyExceeded(BigDecimal("120.50"))
        waitUntil { notifications.activeNotifications.isNotEmpty() }
        val extras = notifications.activeNotifications.single().notification.extras
        return extras.getString(Notification.EXTRA_TITLE) to extras.getString(Notification.EXTRA_TEXT)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) Thread.sleep(50)
    }
}
