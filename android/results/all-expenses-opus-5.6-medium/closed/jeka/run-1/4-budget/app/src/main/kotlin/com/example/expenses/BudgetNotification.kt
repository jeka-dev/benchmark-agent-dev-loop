package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.core.formatAmount
import java.math.BigDecimal

private const val CHANNEL_ID = "budget"
private const val NOTIFICATION_ID = 1

/** Android ignores the notification when the user does not allow them. */
fun notifyBudgetExceeded(context: Context, total: BigDecimal) {
    val manager = context.getSystemService(NotificationManager::class.java)
    // Does nothing if the channel exists, except updating its name when the language has changed
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, context.getString(R.string.budget), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val openApplication = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val totalText = context.getString(
        R.string.total,
        formatAmount(total, context.getString(R.string.decimal_separator)),
    )
    manager.notify(
        NOTIFICATION_ID,
        Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(totalText)
            .setContentIntent(openApplication)
            .setAutoCancel(true)
            .build(),
    )
}
