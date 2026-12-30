package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.math.BigDecimal

/** Warns the user that the budget is exceeded. Android drops the warning when they refused notifications. */
class BudgetNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun notifyExceeded(total: BigDecimal) {
        // Creating an existing channel only updates its name, when the language changed.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.budget_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        // Comes back to the screen when it is already open, instead of opening a second one.
        val openApplication = Intent(context, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.resources.totalText(total))
            .setContentIntent(PendingIntent.getActivity(context, 0, openApplication, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL_ID = "budget"
        const val NOTIFICATION_ID = 1
    }
}
