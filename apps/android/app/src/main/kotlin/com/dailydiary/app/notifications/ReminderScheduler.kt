package com.dailydiary.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

object ReminderScheduler {

    fun scheduleEventReminder(
        context: Context,
        eventId: String,
        title: String,
        isoDate: String,
        timeLabel: String,
        location: String,
        minutesBefore: Int = 30
    ): Boolean {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return false
        val parsedTime = parseLocalTime(timeLabel) ?: LocalTime.of(9, 0)
        var triggerAt = LocalDateTime.of(date, parsedTime).minusMinutes(minutesBefore.toLong())
        val now = LocalDateTime.now()
        if (triggerAt.isBefore(now)) {
            triggerAt = LocalDateTime.of(date, parsedTime)
        }
        if (triggerAt.isBefore(now)) return false

        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            putExtra(BirthdayReminderReceiver.EXTRA_KIND, BirthdayReminderReceiver.KIND_EVENT)
            putExtra(BirthdayReminderReceiver.EXTRA_ID, eventId)
            putExtra(BirthdayReminderReceiver.EXTRA_NAME, title)
            putExtra(BirthdayReminderReceiver.EXTRA_SUBTITLE, "$timeLabel • ${location.ifBlank { "Personal Event" }}")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("ev-$eventId").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleTrigger(context, triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
        return true
    }

    fun scheduleBirthdayReminder(
        context: Context,
        birthdayId: String,
        personName: String,
        monthDay: String,
        note: String
    ): Boolean {
        val parts = monthDay.trim().split("-")
        val month = parts.getOrNull(0)?.toIntOrNull() ?: return false
        val day = parts.getOrNull(1)?.toIntOrNull() ?: return false
        val today = LocalDate.now()
        var target = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return false
        var triggerAt = LocalDateTime.of(target, LocalTime.of(9, 0))
        if (triggerAt.isBefore(LocalDateTime.now())) {
            target = target.plusYears(1)
            triggerAt = LocalDateTime.of(target, LocalTime.of(9, 0))
        }

        val intent = Intent(context, BirthdayReminderReceiver::class.java).apply {
            putExtra(BirthdayReminderReceiver.EXTRA_KIND, BirthdayReminderReceiver.KIND_BIRTHDAY)
            putExtra(BirthdayReminderReceiver.EXTRA_ID, birthdayId)
            putExtra(BirthdayReminderReceiver.EXTRA_NAME, personName)
            putExtra(BirthdayReminderReceiver.EXTRA_SUBTITLE, note.ifBlank { "Birthday celebration today" })
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("bd-$birthdayId").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleTrigger(context, triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
        return true
    }

    fun cancelReminder(context: Context, key: String) {
        val intent = Intent(context, BirthdayReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleTrigger(context: Context, millis: Long, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        }.onFailure {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    private fun parseLocalTime(raw: String): LocalTime? {
        val clean = raw.trim().uppercase(Locale.US).substringBefore("-").trim()
        val amPmMatch = Regex("""(\d{1,2}):(\d{2})\s*(AM|PM)""").find(clean)
        if (amPmMatch != null) {
            var h = amPmMatch.groupValues[1].toIntOrNull() ?: return null
            val m = amPmMatch.groupValues[2].toIntOrNull() ?: return null
            val ap = amPmMatch.groupValues[3]
            if (ap == "PM" && h < 12) h += 12
            if (ap == "AM" && h == 12) h = 0
            return runCatching { LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)) }.getOrNull()
        }
        val m24 = Regex("""(\d{1,2}):(\d{2})""").find(clean) ?: return null
        val h = m24.groupValues[1].toIntOrNull() ?: return null
        val m = m24.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)) }.getOrNull()
    }
}
