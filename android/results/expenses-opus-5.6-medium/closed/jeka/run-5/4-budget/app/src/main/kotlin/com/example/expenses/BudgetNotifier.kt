package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.math.BigDecimal

private const val CHANNEL = "budget"
private const val NOTIFICATION_ID = 1

class BudgetNotifier(private val context: Context) {

    /** The system ignores the notification when the user has not allowed them. */
    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing when the channel exists, except updating its name when the language has changed.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.budget_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.resources.totalText(total))
                .setContentIntent(openApplication())
                .setAutoCancel(true)
                .build(),
        )
    }

    /** As the launcher does: comes back to the screen when it is already open. */
    private fun openApplication(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }
}
