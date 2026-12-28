package com.personal.notes.desktop.daemon

import com.personal.notes.desktop.data.DesktopSessionStore
import com.personal.notes.desktop.data.DesktopSqliteStore
import com.personal.notes.sync.ServerClockSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock

/**
 * Fires due & missed desktop reminders cleanly with TWO layers of double-fire protection:
 * 1. OS-level exclusive [FileLock] on `reminder-scheduler.lock` so when both the GUI app
 *    and the `systemd --user` daemon are running, only ONE process owns the firing loop.
 * 2. Atomic SQLite `claimReminderForDesktopFire()` (`WHERE fired_at_desktop IS NULL`),
 *    guaranteeing a reminder can NEVER fire twice even across crashes or restarts.
 */
class DesktopReminderScheduler(
    private val store: DesktopSqliteStore,
    private val lockFile: File = File(DesktopSessionStore.defaultDataDir(), "reminder-scheduler.lock"),
    private val dispatcher: NotificationDispatcher = CinnamonNotificationDispatcher(),
    private val onOpenNote: (String) -> Unit = { noteId -> DesktopIpcServer.requestOpenNote(noteId) },
    private val onReminderFired: () -> Unit = {},
    private val nowProvider: () -> Long = { ServerClockSync.nowTrueUtcMs() },
    private val pollIntervalMs: Long = 5_000L,
    private val missedThresholdMs: Long = 120_000L,
) : Closeable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var lockRaf: RandomAccessFile? = null
    private var fileLock: FileLock? = null

    fun start() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                if (ensureLockHeld()) {
                    checkDueRemindersOnce()
                }
                delay(pollIntervalMs)
            }
        }
    }

    /**
     * Checks due & missed reminders right now (e.g., immediately after sync or wake-up).
     * Returns the number of reminders actually claimed and fired.
     */
    suspend fun checkDueRemindersOnce(): Int {
        if (!ensureLockHeld()) return 0
        val now = nowProvider()
        val due = store.listDueUnfiredReminders(now)
        var firedCount = 0
        for (rem in due) {
            // Atomic DB claim ensures a reminder NEVER fires twice
            val claimed = store.claimReminderForDesktopFire(rem.id, now)
            if (!claimed) continue

            val effectiveTrigger = rem.snoozedUntilEpochMs ?: rem.triggerAtEpochMs
            println(ServerClockSync.formatDiagnostic("Desktop-Fire", rem.id, effectiveTrigger))
            val isMissed = (now - effectiveTrigger) > missedThresholdMs
            val linkedNote = rem.noteId?.let { store.getLocalNote(it) }
            val noteTitle = linkedNote?.title?.takeIf { it.isNotBlank() }

            dispatcher.show(
                DesktopNotificationPayload(
                    reminderId = rem.id,
                    noteId = rem.noteId,
                    noteTitle = noteTitle,
                    reminderTitle = rem.title,
                    isMissed = isMissed,
                ),
                onOpenNote = onOpenNote,
            )
            firedCount++
        }
        if (firedCount > 0) {
            onReminderFired()
        }
        return firedCount
    }

    @Synchronized
    private fun ensureLockHeld(): Boolean {
        val existing = fileLock
        if (existing != null && existing.isValid) return true
        return runCatching {
            lockFile.parentFile?.mkdirs()
            val raf = lockRaf ?: RandomAccessFile(lockFile, "rw").also { lockRaf = it }
            val acquired = raf.channel.tryLock()
            if (acquired != null) {
                fileLock = acquired
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    @Synchronized
    override fun close() {
        pollJob?.cancel()
        pollJob = null
        runCatching { fileLock?.release() }
        fileLock = null
        runCatching { lockRaf?.close() }
        lockRaf = null
    }
}
