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
        // Does nothing when the channel exists, except updating its name to the current language
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL, context.getString(R.string.budget_channel), NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_budget)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.resources.totalText(total))
                .setContentIntent(openApplication())
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Comes back to the screen if it is already open, with what is being typed. */
    private fun openApplication(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )
}
