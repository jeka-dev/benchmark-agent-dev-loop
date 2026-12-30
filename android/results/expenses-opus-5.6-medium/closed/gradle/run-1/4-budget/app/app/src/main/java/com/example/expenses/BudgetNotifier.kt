package com.example.expenses

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.core.Money

/** Sends the notification about the budget. Without the permission, the system ignores it. */
class BudgetNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    /** To be called before [notifyExceeded]. Calling it again only updates the name of the channel. */
    fun createChannel() {
        val name = context.getString(R.string.budget_channel)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun notifyExceeded(total: Money) {
        // The activity is singleTop: this comes back to the one that is running, if any.
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.budget_exceeded))
                .setContentText(context.resources.moneyText(R.string.total, total))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private companion object {
        const val CHANNEL = "budget"
        const val NOTIFICATION_ID = 1
    }
}
