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

/** Has no effect if the user does not allow the notifications. */
fun Context.notifyBudgetExceeded(total: BigDecimal) {
    val manager = getSystemService(NotificationManager::class.java)
    // Has no effect on an existing channel, except to update its name when the language changes.
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, getString(R.string.budget_channel), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val openApp = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )
    manager.notify(
        NOTIFICATION_ID,
        Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.budget_exceeded))
            .setContentText(getString(R.string.total, resources.formatAmount(total)))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build(),
    )
}
