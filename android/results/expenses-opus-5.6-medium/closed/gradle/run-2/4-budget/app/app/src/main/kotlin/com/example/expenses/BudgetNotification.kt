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

/** Android ignores the notification when the user refuses them. */
fun notifyBudgetExceeded(context: Context, total: BigDecimal) {
    val manager = context.getSystemService(NotificationManager::class.java)
    // Does nothing when the channel exists, except updating its name when the language changed.
    manager.createNotificationChannel(
        NotificationChannel(
            CHANNEL,
            context.getString(R.string.budget),
            NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
    // The same intent as the launcher, to come back to the application if it is already open.
    val open = Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    manager.notify(
        NOTIFICATION_ID,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.resources.totalText(total))
            .setContentIntent(
                PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE),
            )
            .setAutoCancel(true)
            .build(),
    )
}
