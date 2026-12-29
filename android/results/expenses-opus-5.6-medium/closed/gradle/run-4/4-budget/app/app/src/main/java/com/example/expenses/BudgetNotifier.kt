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
private const val NOTIFICATION = 1

class BudgetNotifier(private val context: Context) {

    /** Tells that [total] is over the budget. Android ignores it when the user refused. */
    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing when the channel exists, except to update its name in the current language.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.budget),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
        val amount = formatAmount(total, context.getString(R.string.decimal_separator))
        val openApplication = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION,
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
