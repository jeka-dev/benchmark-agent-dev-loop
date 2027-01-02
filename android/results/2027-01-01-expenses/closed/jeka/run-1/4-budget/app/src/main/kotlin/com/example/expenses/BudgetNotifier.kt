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

/** Android ignores the notification if the user doesn't allow them. */
fun notifyOverBudget(context: Context, total: BigDecimal) {
    val manager = context.getSystemService(NotificationManager::class.java)
    // Does nothing if the channel exists, except updating its name if the language changed
    manager.createNotificationChannel(
        NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.budget_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
    // Comes back to the screen if it is already open, with what was being typed
    val openApp = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val notification = Notification.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.budget_exceeded))
        .setContentText(context.resources.totalText(total))
        .setContentIntent(PendingIntent.getActivity(context, 0, openApp, PendingIntent.FLAG_IMMUTABLE))
        .setAutoCancel(true)
        .build()
    manager.notify(NOTIFICATION_ID, notification)
}
