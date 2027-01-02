package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.core.formatAmount
import java.math.BigDecimal

private const val CHANNEL = "budget"
private const val NOTIFICATION_ID = 1

/** Warns that the total is over the budget. Android ignores it if the user refuses the notifications. */
fun notifyBudgetExceeded(context: Context, total: BigDecimal) {
    val manager = context.getSystemService(NotificationManager::class.java)
    // Does nothing if the channel exists, except for its name, which follows the language.
    manager.createNotificationChannel(
        NotificationChannel(
            CHANNEL,
            context.getString(R.string.budget_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
    val openApp = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )
    val amount = formatAmount(total, context.getString(R.string.decimal_separator))
    manager.notify(
        NOTIFICATION_ID,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.getString(R.string.total, amount))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build(),
    )
}
