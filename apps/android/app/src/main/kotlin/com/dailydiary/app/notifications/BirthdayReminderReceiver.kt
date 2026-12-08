package com.dailydiary.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.dailydiary.app.ui.MainActivity

/**
 * Delivers scheduled local Event & Birthday reminder notifications inside Daily Diary AI.
 */
class BirthdayReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_BIRTHDAY
        val itemId = intent.getStringExtra(EXTRA_ID) ?: System.currentTimeMillis().toString()
        val name = intent.getStringExtra(EXTRA_NAME) ?: "Reminder"
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            itemId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Events & Birthday Reminders", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val titleText = if (kind == KIND_EVENT) "Event Reminder: $name" else "Birthday Today: $name"
        val bodyText = subtitle.ifBlank {
            if (kind == KIND_EVENT) "Tap to view details on your calendar" else "Tap to view birthday reminder in Daily Diary AI"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        nm.notify(itemId.hashCode(), notification)
    }

    companion object {
        const val CHANNEL_ID = "diary_calendar_reminders"
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val KIND_BIRTHDAY = "birthday"
        const val KIND_EVENT = "event"
    }
}
