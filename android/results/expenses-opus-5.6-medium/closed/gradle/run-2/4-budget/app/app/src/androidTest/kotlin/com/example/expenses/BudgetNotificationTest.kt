package com.example.expenses

import android.app.Notification
import android.app.NotificationManager
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.math.BigDecimal
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BudgetNotificationTest {

    @get:Rule
    val permission = allowNotifications()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    @After
    fun cancelNotifications() = manager.cancelAll()

    private fun assertNotifies(language: String, title: String, text: String) {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language))
        notifyBudgetExceeded(
            context.createConfigurationContext(configuration),
            BigDecimal("120.30"),
        )

        // Android shows it a little later.
        fun shown() = manager.activeNotifications.map { it.notification.extras }.map {
            it.getString(Notification.EXTRA_TITLE) to it.getString(Notification.EXTRA_TEXT)
        }
        val expected = listOf(title to text)
        val end = System.nanoTime() + 5_000_000_000
        while (shown() != expected && System.nanoTime() < end) Thread.sleep(50)
        assertEquals(expected, shown())
    }

    @Test
    fun isInEnglish() = assertNotifies("en-US", "Budget exceeded", "Total: 120.30 €")

    @Test
    fun isInFrench() = assertNotifies("fr-FR", "Budget dépassé", "Total : 120,30 €")
}
