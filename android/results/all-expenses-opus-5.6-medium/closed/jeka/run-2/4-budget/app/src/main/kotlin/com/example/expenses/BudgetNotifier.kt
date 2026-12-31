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

    /** Does nothing when the user refused the notifications: the system ignores them. */
    fun notifyExceeded(total: BigDecimal) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Creating it again only updates its name, when the language changed.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.budget_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.resources.totalText(total))
                .setContentIntent(openApplication())
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Comes back to the running screen, if any: MainActivity is `singleTop`. */
    private fun openApplication(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }
}
