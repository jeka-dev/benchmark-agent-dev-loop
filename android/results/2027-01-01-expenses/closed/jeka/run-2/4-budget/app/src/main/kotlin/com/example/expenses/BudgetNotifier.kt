package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.core.formatAmount
import java.math.BigDecimal

/** Notifies that the budget is exceeded. Android ignores the notification if the user doesn't allow them. */
class BudgetNotifier(private val context: Context) {

    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing if the channel exists, except updating its name if the language has changed
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.budget), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val locale = context.resources.configuration.locales[0]
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.getString(R.string.total, formatAmount(total, locale)))
            .setContentIntent(openApplication())
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** Same intent as the launcher, to come back to the application if it is already started. */
    private fun openApplication(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val CHANNEL = "budget"
        const val NOTIFICATION_ID = 1
    }
}
