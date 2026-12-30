package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.math.BigDecimal
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BudgetNotifierTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        manager.cancelAll()
    }

    @After
    fun removeNotifications() = manager.cancelAll()

    @Test
    fun notifiesInEnglish() = assertNotification("en", "Budget exceeded", "Total: 120.30 €")

    @Test
    fun notifiesInFrench() = assertNotification("fr", "Budget dépassé", "Total : 120,30 €")

    private fun assertNotification(language: String, title: String, text: String) {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language))
        BudgetNotifier(context.createConfigurationContext(configuration)).notifyExceeded(BigDecimal("120.30"))

        val notification = awaitNotification()
        assertEquals(title, notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(text, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertNotNull(notification.contentIntent)
    }

    /** Android posts the notifications asynchronously. */
    private fun awaitNotification(): Notification {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            manager.activeNotifications.singleOrNull()?.let { return it.notification }
            SystemClock.sleep(50)
        }
        throw AssertionError("No notification")
    }
}
