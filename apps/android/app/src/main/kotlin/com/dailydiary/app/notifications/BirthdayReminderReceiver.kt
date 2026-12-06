package com.dailydiary.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * Fires birthday reminders and attaches a Play-Store-compliant 1-tap WhatsApp Wish action (https://wa.me/...).
 */
class BirthdayReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val friendName = intent.getStringExtra(EXTRA_NAME) ?: "Your friend"
        val e164Phone = intent.getStringExtra(EXTRA_PHONE)?.replace("+", "")?.replace(" ", "") ?: return
        val wishText = intent.getStringExtra(EXTRA_WISH) ?: "Happy Birthday $friendName!"

        val waIntent = buildWhatsAppWishIntent(e164Phone, wishText)
        val pendingWa = PendingIntent.getActivity(
            context,
            friendName.hashCode(),
            waIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Birthday Reminders", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Birthday Today: $friendName")
            .setContentText("Tap to send your prepared WhatsApp wish")
            .setContentIntent(pendingWa)
            .addAction(0, "Send WhatsApp Wish", pendingWa)
            .setAutoCancel(true)
            .build()

        nm.notify(friendName.hashCode(), notification)
    }

    companion object {
        const val CHANNEL_ID = "birthday_reminders"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_WISH = "extra_wish"

        fun buildWhatsAppWishIntent(phoneDigits: String, wish: String): Intent {
            val clean = phoneDigits.filter { it.isDigit() }
            val uri = Uri.parse("https://wa.me/$clean?text=${Uri.encode(wish)}")
            return Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
