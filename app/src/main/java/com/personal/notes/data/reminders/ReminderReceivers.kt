package com.personal.notes.data.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.notes.MainActivity
import com.personal.notes.NotesApplication
import com.personal.notes.data.sync.SyncWorker
import com.personal.notes.sync.ServerClockSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val noteId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_NOTE_ID)
        val reminderTitle = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_TITLE).orEmpty()
            .ifBlank { "Folio Notes Reminder" }
        val scheduledUtcMs = intent.getLongExtra(ReminderAlarmScheduler.EXTRA_SCHEDULED_UTC_MS, 0L)
        val actualTrueUtcMs = ServerClockSync.nowTrueUtcMs()
        val delayMs = if (scheduledUtcMs > 0L) actualTrueUtcMs - scheduledUtcMs else 0L

        Log.i(
            "FolioReminderTZ",
            "[Android-Alarm-Fired] reminder=$reminderId noteId=$noteId " +
                "scheduledUtc=${if (scheduledUtcMs > 0L) Instant.ofEpochMilli(scheduledUtcMs) else "unknown"} " +
                "actualUtc=${Instant.ofEpochMilli(actualTrueUtcMs)} delayMs=$delayMs",
        )

        ReminderAlarmScheduler.ensureNotificationChannel(context)

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? NotesApplication
                val reminder = app?.repository?.getReminderById(reminderId)
                if (reminder != null && (reminder.isCompleted || reminder.isDeleted)) {
                    return@launch
                }
                val linkedNote = if (!noteId.isNullOrBlank()) app?.repository?.getNoteById(noteId) else null
                if (linkedNote != null && (linkedNote.isDone || linkedNote.isTrashed || linkedNote.isDeleted)) {
                    Log.i("FolioReminderTZ", "[Android-Alarm-Suppressed] reminder=$reminderId noteId=$noteId done=${linkedNote.isDone} trashed=${linkedNote.isTrashed}")
                    return@launch
                }
                val notifTitle = linkedNote?.title?.takeIf { it.isNotBlank() } ?: "Reminder"

                if (canNotify) {
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        action = "com.personal.notes.OPEN_REMINDER_NOTE_$reminderId"
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        if (!noteId.isNullOrBlank()) {
                            putExtra(ReminderAlarmScheduler.EXTRA_NOTE_ID, noteId)
                        }
                        putExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                    }
                    val contentIntent = PendingIntent.getActivity(
                        context,
                        reminderId.hashCode(),
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val notification = NotificationCompat.Builder(context, ReminderAlarmScheduler.CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_popup_reminder)
                        .setContentTitle(notifTitle)
                        .setContentText(reminderTitle)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setCategory(NotificationCompat.CATEGORY_REMINDER)
                        .setAutoCancel(true)
                        .setContentIntent(contentIntent)
                        .build()
                    NotificationManagerCompat.from(context).notify(reminderId.hashCode(), notification)
                }

                app?.repository?.markReminderFiredOnAndroid(reminderId)
                runCatching { SyncWorker.enqueueImmediate(context) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? NotesApplication ?: return@launch
                val active = app.repository.getActiveRemindersOnce().filter { rem ->
                    val nid = rem.noteId
                    if (nid.isNullOrBlank()) true
                    else {
                        val n = app.repository.getNoteById(nid)
                        n != null && !n.isDone && !n.isTrashed && !n.isDeleted
                    }
                }
                ReminderAlarmScheduler.rescheduleAll(context, active)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
