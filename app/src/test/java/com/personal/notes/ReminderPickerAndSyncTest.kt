package com.personal.notes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.reminders.ReminderTimeUtils
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.sync.InMemorySyncServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ReminderPickerAndSyncTest {

    private lateinit var context: Context
    private lateinit var db: NotesDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun utcDatePickerMillis_combinesAccuratelyAcrossTimeZones() {
        val chosenDate = LocalDate.of(2027, 3, 15)
        val utcDateMidnight = chosenDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        // Test negative, zero, fractional-positive, and positive offsets
        val zones = listOf(
            ZoneId.of("America/New_York"),
            ZoneId.of("UTC"),
            ZoneId.of("Asia/Kolkata"),
            ZoneId.of("Asia/Tokyo"),
        )
        for (zone in zones) {
            val combined = ReminderTimeUtils.combineUtcDateAndLocalTime(
                selectedUtcDateMillis = utcDateMidnight,
                hourOfDay = 14,
                minute = 35,
                zoneId = zone,
            )
            val expected = LocalDateTime.of(2027, 3, 15, 14, 35)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            assertEquals("Mismatch for zone $zone", expected, combined)

            // Round-trip back to DatePicker UTC midnight & TimePicker hour/minute
            assertEquals(utcDateMidnight, ReminderTimeUtils.localEpochToUtcDateMidnightMillis(combined, zone))
            assertEquals(14 to 35, ReminderTimeUtils.extractLocalHourAndMinute(combined, zone))

            // Both Phone and PC interpret the same epochMs as the exact same Instant
            assertEquals(Instant.ofEpochMilli(expected), Instant.ofEpochMilli(combined))
        }
    }

    @Test
    fun validateFutureTrigger_blocksPastAndNow_allowsFuture() {
        val now = 1_800_000_000_000L
        assertNotNull(ReminderTimeUtils.validateFutureTrigger(now - 1_000L, now))
        assertNotNull(ReminderTimeUtils.validateFutureTrigger(now, now))
        assertNull(ReminderTimeUtils.validateFutureTrigger(now + 60_000L, now))
    }

    @Test
    fun editExistingReminder_updatesInPlaceWithoutDuplicate_andSyncsExactCustomTime() = runTest {
        val server = InMemorySyncServer()
        val prefs = PreferencesRepository(context)
        val repo = NotesRepository(
            dao = db.notesDao(),
            preferencesRepository = prefs,
            database = db,
            remoteSyncBackend = server,
        )
        prefs.setSignedInEmail("user@example.com")

        val note = repo.createNote(title = "Flight Check-in", contentMarkdown = "Online check-in")
        val initialTime = System.currentTimeMillis() + 3_600_000L
        val created = repo.createOrUpdateReminder(
            noteId = note.id,
            title = "Check in",
            triggerAt = initialTime,
        )
        ReminderAlarmScheduler.schedule(context, created)
        assertNull(repo.runSync().error)
        assertEquals(1, repo.getActiveRemindersOnce().size)
        assertEquals(initialTime, server.reminders[created.id]?.triggerAtEpochMs)

        // Edit the existing reminder to a new custom UTC-combined time
        val newTime = initialTime + 7_200_000L
        ReminderAlarmScheduler.cancel(context, created.id)
        val updated = repo.createOrUpdateReminder(
            id = created.id,
            noteId = note.id,
            title = "Check in (updated)",
            triggerAt = newTime,
        )
        ReminderAlarmScheduler.schedule(context, updated)
        assertNull(repo.runSync().error)

        // Must update the SAME reminder (no duplicate) and sync the new custom timestamp
        val active = repo.getActiveRemindersOnce()
        assertEquals(1, active.size)
        assertEquals(created.id, active.first().id)
        assertEquals("Check in (updated)", active.first().title)
        assertEquals(newTime, active.first().triggerAt)
        assertNull(active.first().snoozedUntil)
        assertEquals(newTime, server.reminders[created.id]?.triggerAtEpochMs)
    }

    @Test
    fun wholeNoteDoneAndTrashUndo_preservesContentAndSyncsOnAndroid() = runTest {
        val server = InMemorySyncServer()
        val prefs = PreferencesRepository(context)
        val repo = NotesRepository(
            dao = db.notesDao(),
            preferencesRepository = prefs,
            database = db,
            remoteSyncBackend = server,
        )
        prefs.setSignedInEmail("user@example.com")

        val md = "- [ ] Item 1\n- [ ] Item 2\nBody text"
        val note = repo.createNote(title = "Weekly Plan", contentMarkdown = md)
        assertNull(repo.runSync().error)
        assertEquals(false, server.notes[note.id]?.isDone)

        // Toggle whole-note Done: content & checklists unchanged, synced to server
        val done = repo.toggleNoteDone(note.id)!!
        assertTrue(done.isDone)
        assertEquals(md, done.contentMarkdown)
        assertNull(repo.runSync().error)
        assertEquals(true, server.notes[note.id]?.isDone)

        // Move to Trash (never permanent delete) & sync
        repo.moveNoteToTrash(note.id)
        val trashed = repo.getNoteById(note.id)!!
        assertTrue(trashed.isTrashed)
        assertFalse(trashed.isDeleted)
        assertNull(repo.runSync().error)
        assertEquals(true, server.notes[note.id]?.isTrashed)

        // Undo Trash -> restores note & syncs
        repo.restoreNoteFromTrash(note.id)
        val restored = repo.getNoteById(note.id)!!
        assertFalse(restored.isTrashed)
        assertEquals(md, restored.contentMarkdown)
        assertNull(repo.runSync().error)
        assertEquals(false, server.notes[note.id]?.isTrashed)
        prefs.setSignedInEmail(null)
    }
}
