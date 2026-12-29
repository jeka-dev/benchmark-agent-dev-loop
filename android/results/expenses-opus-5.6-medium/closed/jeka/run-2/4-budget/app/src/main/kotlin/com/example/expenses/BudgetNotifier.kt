package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.core.formatAmount
import java.math.BigDecimal

class BudgetNotifier(private val context: Context) {

    /** Does nothing when the user refused the notifications: the system drops them. */
    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Does nothing if the channel exists, except updating its name when the language changed.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.budget), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.getString(R.string.total, context.resources.formatAmount(total)))
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** As the launcher does: brings back the application if it is already open. */
    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val CHANNEL = "budget"
        const val NOTIFICATION_ID = 1
    }
}
