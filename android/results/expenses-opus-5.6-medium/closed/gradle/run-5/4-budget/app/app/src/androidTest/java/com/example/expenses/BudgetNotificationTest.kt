package com.example.expenses

import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class BudgetNotificationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val manager = instrumentation.targetContext.getSystemService(NotificationManager::class.java)

    @Before
    fun setUp() {
        allowNotifications()
        manager.cancelAll()
    }

    @After
    fun closeNotifications() {
        manager.cancelAll()
        device.pressHome()
    }

    /** The title and the text of each notification that is shown. */
    private fun shown() = manager.activeNotifications.map {
        val extras = it.notification.extras
        extras.getString(Notification.EXTRA_TITLE) to extras.getString(Notification.EXTRA_TEXT)
    }

    private fun waitForNotification(title: String, text: String) {
        val end = System.nanoTime() + 5_000_000_000
        while (shown().isEmpty() && System.nanoTime() < end) Thread.sleep(50)
        assertEquals(listOf(title to text), shown())
    }

    private fun assertNoNotification() {
        Thread.sleep(1_000)
        assertEquals(emptyList<Any>(), shown())
    }

    @Test
    fun notifiesOnceThenOpensTheApplication() {
        setApplicationLanguage("en")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.deleteAllExpenses() }
            with(device) {
                fun add(label: String, amount: String, total: String) {
                    type("Label", label)
                    type("Amount", amount)
                    find(By.text("Add")).click()
                    find(By.text(total))
                }
                add("Shoes", "100", "Total: 100.00 €")
                assertNoNotification()
                add("Bread", "2.50", "Total: 102.50 €")
                waitForNotification("Budget exceeded", "Total: 102.50 €")

                pressHome()
                openNotification()
                find(By.text("Budget exceeded")).click()
                find(By.desc("Delete Bread"))
                assertNoNotification()

                add("Milk", "1", "Total: 103.50 €")
                assertNoNotification()
            }
        }
    }

    @Test
    fun notifiesInFrench() {
        setApplicationLanguage("fr")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.deleteAllExpenses() }
            with(device) {
                type("Libellé", "Chaussures")
                type("Montant", "120,30")
                find(By.text("Ajouter")).click()
                waitForNotification("Budget dépassé", "Total : 120,30 €")
            }
        }
    }
}
