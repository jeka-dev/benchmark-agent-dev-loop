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

/** Tells the user that the budget is exceeded. The system ignores it if the user refused the notifications. */
class BudgetNotifier(private val context: Context) {

    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing if the channel exists, but updating its name
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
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
        val amount = formatAmount(total, context.getString(R.string.decimal_separator))
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.getString(R.string.total, amount))
                .setContentIntent(openApplication)
                .setAutoCancel(true)
                .build(),
        )
    }
}
