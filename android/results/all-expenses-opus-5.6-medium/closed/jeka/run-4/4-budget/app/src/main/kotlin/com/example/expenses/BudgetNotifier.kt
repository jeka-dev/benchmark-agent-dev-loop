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
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Android ignores the notification when the user refuses them. */
    fun notifyExceeded(total: BigDecimal) {
        val name = context.getString(R.string.budget_channel)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.launcher_background))
            .setContentTitle(context.getString(R.string.budget_exceeded))
            .setContentText(context.resources.totalText(total))
            .setContentIntent(openApplication())
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** As the launcher does: goes back to the application if it is already started. */
    private fun openApplication(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }
}
