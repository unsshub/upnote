package com.personal.notes.data.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.sync.ServerClockSync

object ReminderAlarmScheduler {
    const val CHANNEL_ID = "folio_reminders"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_SCHEDULED_UTC_MS = "extra_scheduled_utc_ms"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Note Reminders",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "On-time alerts for Folio Notes reminders"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun schedule(context: Context, reminder: ReminderEntity) {
        // Always cancel any existing alarm for this reminder ID before rescheduling
        cancel(context, reminder.id)
        if (reminder.isDeleted || reminder.isCompleted) {
            return
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val effectiveTrueUtc = reminder.snoozedUntil ?: reminder.triggerAt
        val pendingIntent = buildPendingIntent(
            context = context,
            reminderId = reminder.id,
            title = reminder.title,
            noteId = reminder.noteId,
            scheduledUtcMs = effectiveTrueUtc,
        )
        val deviceRtcTriggerAt = ServerClockSync.trueUtcToDeviceRtcMs(effectiveTrueUtc)
        val triggerAt = maxOf(deviceRtcTriggerAt, System.currentTimeMillis() + 500L)
        Log.i("FolioReminderTZ", ServerClockSync.formatDiagnostic("Android-Alarm", reminder.id, effectiveTrueUtc))

        if (canScheduleExactAlarms(context)) {
            // setAlarmClock is exempt from Doze 9-min throttling and OEM/MIUI alarm batching
            val showIntent = PendingIntent.getActivity(
                context,
                reminder.id.hashCode(),
                Intent(context, com.personal.notes.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    if (!reminder.noteId.isNullOrBlank()) putExtra(EXTRA_NOTE_ID, reminder.noteId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(context, reminderId, "", null, 0L)
        alarmManager.cancel(pendingIntent)
    }

    fun rescheduleAll(context: Context, reminders: List<ReminderEntity>) {
        reminders.filter { !it.isDeleted && !it.isCompleted && it.firedAtAndroid == null }
            .forEach { schedule(context, it) }
    }

    private fun buildPendingIntent(
        context: Context,
        reminderId: String,
        title: String,
        noteId: String?,
        scheduledUtcMs: Long,
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_SCHEDULED_UTC_MS, scheduledUtcMs)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
