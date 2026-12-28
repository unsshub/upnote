package com.personal.notes.desktop

import com.personal.notes.desktop.daemon.CinnamonNotificationDispatcher
import com.personal.notes.desktop.daemon.DesktopIpcServer
import com.personal.notes.desktop.daemon.DesktopNotificationPayload
import com.personal.notes.desktop.daemon.DesktopReminderScheduler
import com.personal.notes.desktop.data.DesktopSqliteStore
import com.personal.notes.sync.InMemorySyncServer
import com.personal.notes.sync.SyncEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class DesktopReminderDaemonTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun reminderLifecycle_editSnoozeCompletedDeleted_andSimulatedDowntimeMissedOnce() = runTest {
        val dbFile = File(tempFolder.root, "reminders.db")
        val lockFile = File(tempFolder.root, "scheduler.lock")
        val clock = AtomicLong(1_700_000_000_000L)
        val fired = mutableListOf<DesktopNotificationPayload>()
        var clickedNoteId: String? = null

        DesktopSqliteStore(dbFile).use { store ->
            val note = store.createNote(title = "Quarterly Taxes", contentMarkdown = "Submit forms")

            // 1. Missed reminder from 3 hours ago (simulated PC off / asleep)
            val missedRem = store.createReminder(note.id, "File Q4 return", clock.get() - 3 * 3600_000L)
            // 2. Completed reminder (past due -> MUST NOT fire)
            val completedRem = store.createReminder(note.id, "Already done", clock.get() - 60_000L)
            store.setReminderCompleted(completedRem.id, true)
            // 3. Deleted reminder (past due -> MUST NOT fire)
            val deletedRem = store.createReminder(note.id, "Deleted task", clock.get() - 60_000L)
            store.deleteReminder(deletedRem.id)
            // 4. Future reminder that we edit and snooze
            val editableRem = store.createReminder(note.id, "Initial title", clock.get() + 600_000L)
            store.updateReminder(editableRem.id, "Edited title", clock.get() + 300_000L)
            store.snoozeReminder(editableRem.id, clock.get() + 900_000L)

            val scheduler = DesktopReminderScheduler(
                store = store,
                lockFile = lockFile,
                dispatcher = { payload, openNote ->
                    fired += payload
                    payload.noteId?.let(openNote)
                },
                onOpenNote = { clickedNoteId = it },
                nowProvider = { clock.get() },
            )

            scheduler.use { sched ->
                // First tick after downtime -> ONLY missedRem fires, with isMissed = true and note title
                assertEquals(1, sched.checkDueRemindersOnce())
                assertEquals(1, fired.size)
                assertEquals(missedRem.id, fired[0].reminderId)
                assertEquals("Quarterly Taxes", fired[0].noteTitle)
                assertTrue(fired[0].isMissed)
                assertEquals("Quarterly Taxes (Missed Reminder)", CinnamonNotificationDispatcher.buildSummary(fired[0]))
                assertEquals(note.id, clickedNoteId)

                // Subsequent tick -> missedRem does NOT fire a second time
                assertEquals(0, sched.checkDueRemindersOnce())
                assertEquals(1, fired.size)

                // Advance past original trigger (+300s) but BEFORE snoozedUntil (+900s) -> must NOT fire
                clock.addAndGet(400_000L)
                assertEquals(0, sched.checkDueRemindersOnce())

                // Advance past snoozedUntil (+900s) -> edited & snoozed reminder fires ONCE
                clock.addAndGet(600_000L)
                assertEquals(1, sched.checkDueRemindersOnce())
                assertEquals(2, fired.size)
                assertEquals(editableRem.id, fired[1].reminderId)
                assertEquals("Edited title", fired[1].reminderTitle)
                assertFalse(fired[1].isMissed)

                // Next tick -> never fires again
                assertEquals(0, sched.checkDueRemindersOnce())
            }

            // Simulate daemon restart -> still 0 unfired reminders
            DesktopReminderScheduler(
                store = store,
                lockFile = lockFile,
                dispatcher = { payload, _ -> fired += payload },
                nowProvider = { clock.get() },
            ).use { restarted ->
                assertEquals(0, restarted.checkDueRemindersOnce())
                assertEquals(2, fired.size)
            }
        }
    }

    @Test
    fun dualScheduler_guiAndDaemonRunningSimultaneously_neverFiresTwice() = runTest {
        val dbFile = File(tempFolder.root, "dual.db")
        val sharedLock = File(tempFolder.root, "shared.lock")
        val altLock = File(tempFolder.root, "alt.lock")
        val now = 1_700_000_000_000L
        val fired = mutableListOf<String>()

        DesktopSqliteStore(dbFile).use { daemonStore ->
            DesktopSqliteStore(dbFile).use { guiStore ->
                val note = daemonStore.createNote(title = "Standup", contentMarkdown = "Daily sync")
                val rem1 = daemonStore.createReminder(note.id, "Join call", now - 5_000L)

                // Case A: Both share the same OS FileLock -> second scheduler yields cleanly
                val daemonSched = DesktopReminderScheduler(
                    store = daemonStore,
                    lockFile = sharedLock,
                    dispatcher = { p, _ -> fired += "daemon:${p.reminderId}" },
                    nowProvider = { now },
                )
                val guiSched = DesktopReminderScheduler(
                    store = guiStore,
                    lockFile = sharedLock,
                    dispatcher = { p, _ -> fired += "gui:${p.reminderId}" },
                    nowProvider = { now },
                )
                daemonSched.use { d ->
                    guiSched.use { g ->
                        assertEquals(1, d.checkDueRemindersOnce())
                        assertEquals(0, g.checkDueRemindersOnce())
                        assertEquals(listOf("daemon:${rem1.id}"), fired)
                    }
                }

                // Case B: Even with separate lock files, atomic SQLite claim prevents any double-fire
                val rem2 = daemonStore.createReminder(note.id, "Second check", now - 1_000L)
                DesktopReminderScheduler(
                    store = daemonStore,
                    lockFile = sharedLock,
                    dispatcher = { p, _ -> fired += "d2:${p.reminderId}" },
                    nowProvider = { now },
                ).use { d2 ->
                    DesktopReminderScheduler(
                        store = guiStore,
                        lockFile = altLock,
                        dispatcher = { p, _ -> fired += "g2:${p.reminderId}" },
                        nowProvider = { now },
                    ).use { g2 ->
                        val total = d2.checkDueRemindersOnce() + g2.checkDueRemindersOnce()
                        assertEquals(1, total)
                        assertTrue(fired.any { it.endsWith(rem2.id) })
                    }
                }
            }
        }
    }

    @Test
    fun phoneCreatedReminder_syncsToPcAndFires_andCompletedFromPhoneDoesNotFire() = runTest {
        val server = InMemorySyncServer()
        val userId = "00000000-0000-0000-0000-000000000099"
        val now = 1_700_000_000_000L
        val fired = mutableListOf<DesktopNotificationPayload>()

        DesktopSqliteStore(File(tempFolder.root, "phone_sim.db")).use { phone ->
            DesktopSqliteStore(File(tempFolder.root, "pc_daemon.db")).use { pc ->
                val phoneEngine = SyncEngine(phone, server, deviceLabel = "Android")
                val pcEngine = SyncEngine(pc, server, deviceLabel = "Linux-Daemon")

                // Phone creates note + 2 reminders (one active due, one completed before sync)
                val note = phone.createNote(title = "Dentist Appointment", contentMarkdown = "Bring ID", userId = userId)
                val activeRem = phone.createReminder(note.id, "Leave for dentist", now - 10_000L, userId = userId)
                val doneOnPhone = phone.createReminder(note.id, "Confirm booking", now - 10_000L, userId = userId)
                phone.setReminderCompleted(doneOnPhone.id, true)

                assertNull(phoneEngine.sync(userId).error)
                assertNull(pcEngine.sync(userId).error)

                // PC daemon checks reminders -> ONLY activeRem fires with note title "Dentist Appointment"
                DesktopReminderScheduler(
                    store = pc,
                    lockFile = File(tempFolder.root, "pc.lock"),
                    dispatcher = { payload, _ -> fired += payload },
                    nowProvider = { now },
                ).use { sched ->
                    assertEquals(1, sched.checkDueRemindersOnce())
                    assertEquals(activeRem.id, fired.single().reminderId)
                    assertEquals("Dentist Appointment", fired.single().noteTitle)
                }

                // PC snoozes reminder and syncs back to Phone
                val snoozeTime = now + 3_600_000L
                pc.snoozeReminder(activeRem.id, snoozeTime)
                assertNull(pcEngine.sync(userId).error)
                assertNull(phoneEngine.sync(userId).error)
                assertEquals(snoozeTime, phone.getLocalReminder(activeRem.id)?.snoozedUntilEpochMs)
            }
        }
    }

    @Test
    fun ipcBridge_deliversNotificationClickToRunningGui() {
        val dataDir = File(tempFolder.root, "ipc_data").apply { mkdirs() }
        val latch = CountDownLatch(1)
        val received = AtomicReference<String?>(null)

        DesktopIpcServer(dataDir = dataDir, onOpenNote = { noteId ->
            received.set(noteId)
            latch.countDown()
        }).use { server ->
            server.start()
            val delivered = DesktopIpcServer.trySendToRunningUi("note-abc-123", dataDir = dataDir)
            assertTrue("IPC message should deliver to running GUI socket", delivered)
            assertTrue(latch.await(3, TimeUnit.SECONDS))
            assertEquals("note-abc-123", received.get())
        }
    }
}
