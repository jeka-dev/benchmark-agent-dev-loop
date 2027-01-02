package com.example.expenses

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 36])
class BudgetNotifierTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun notified(): Notification {
        notifyOverBudget(context, BigDecimal("120.30"))
        return shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.single()
    }

    private fun assertTexts(title: String, text: String) {
        val extras = notified().extras
        assertEquals(title, extras.getString(Notification.EXTRA_TITLE))
        assertEquals(text, extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun showsTheTotal() = assertTexts("Budget exceeded", "Total: 120.30 €")

    @Test
    @Config(qualifiers = "fr-rFR")
    fun isInFrench() = assertTexts("Budget dépassé", "Total : 120,30 €")

    @Test
    fun opensTheApplication() {
        notified().contentIntent.send()
        assertEquals(MainActivity::class.java.name, shadowOf(context).nextStartedActivity.component?.className)
    }
}
