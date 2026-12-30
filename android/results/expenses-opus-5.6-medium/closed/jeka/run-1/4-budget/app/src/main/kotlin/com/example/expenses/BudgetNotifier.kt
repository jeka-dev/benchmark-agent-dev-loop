package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.math.BigDecimal

private const val CHANNEL_ID = "budget"
private const val NOTIFICATION_ID = 1

class BudgetNotifier(private val context: Context) {

    /** Android ignores the notification when the user has not allowed them. */
    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing when the channel exists, except updating its name if the language changed
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.budget_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val openApplication = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.resources.totalText(total))
                .setContentIntent(openApplication)
                .setAutoCancel(true)
                .build(),
        )
    }
}
