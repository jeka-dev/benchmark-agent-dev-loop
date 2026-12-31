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

/** The system ignores the notifications when the user refused them. */
class BudgetNotifier(private val context: Context) {

    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Without effect when the channel exists, except on its name, which follows the language.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.budget), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApplication = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val separator = context.getString(R.string.decimal_separator).single()
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.getString(R.string.total, formatAmount(total, separator)))
                .setContentIntent(openApplication)
                .setAutoCancel(true)
                .build(),
        )
    }
}
