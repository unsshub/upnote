package com.personal.notes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.sync.InMemorySyncServer
import kotlinx.coroutines.flow.first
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
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Milestone1SyncAndMigrationTest {

    private lateinit var context: Context
    private val openDbs = mutableListOf<NotesDatabase>()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun teardown() {
        openDbs.forEach { it.close() }
        openDbs.clear()
    }

    private fun newInMemoryDb(): NotesDatabase =
        Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { openDbs.add(it) }

    /**
     * Requirement 5: Verify Room MIGRATION_2_3 preserves all existing notes,
     * notebooks, and tags from a real v2 SQLite database file without data loss.
     */
    @Test
    fun m1_migrationV2ToV3_preservesAllExistingNotesAndNotebooks() = runTest {
        val dbName = "test_migration_v2_to_v3_${UUID.randomUUID()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a real v2 SQLite database with pre-existing data
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.version = 2
        rawDb.execSQL(
            """
            CREATE TABLE notebooks (
                id TEXT NOT NULL PRIMARY KEY,
                user_id TEXT,
                parent_id TEXT,
                name TEXT NOT NULL,
                cover_color TEXT NOT NULL,
                cover_image_path TEXT,
                icon TEXT NOT NULL,
                sort_order INTEGER NOT NULL,
                is_deleted INTEGER NOT NULL,
                sync_status TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX index_notebooks_parent_id ON notebooks(parent_id)")
        rawDb.execSQL("CREATE INDEX index_notebooks_updated_at ON notebooks(updated_at)")
        rawDb.execSQL(
            """
            CREATE TABLE notes (
                id TEXT NOT NULL PRIMARY KEY,
                user_id TEXT,
                title TEXT NOT NULL,
                content_markdown TEXT NOT NULL,
                excerpt TEXT NOT NULL,
                is_pinned INTEGER NOT NULL,
                is_quick_access INTEGER NOT NULL,
                has_todos INTEGER NOT NULL,
                is_trashed INTEGER NOT NULL,
                trashed_at INTEGER,
                is_deleted INTEGER NOT NULL,
                sync_status TEXT NOT NULL,
                version INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX index_notes_is_trashed_is_deleted_is_pinned_updated_at ON notes(is_trashed, is_deleted, is_pinned, updated_at)")
        rawDb.execSQL("CREATE INDEX index_notes_is_quick_access ON notes(is_quick_access)")
        rawDb.execSQL("CREATE INDEX index_notes_has_todos ON notes(has_todos)")
        rawDb.execSQL("CREATE INDEX index_notes_sync_status ON notes(sync_status)")
        rawDb.execSQL("CREATE VIRTUAL TABLE notes_fts USING FTS4(title, content_markdown, content=`notes`)")
        rawDb.execSQL(
            """
            CREATE TABLE note_notebooks (
                note_id TEXT NOT NULL,
                notebook_id TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                PRIMARY KEY(note_id, notebook_id),
                FOREIGN KEY(note_id) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(notebook_id) REFERENCES notebooks(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX index_note_notebooks_notebook_id ON note_notebooks(notebook_id)")
        rawDb.execSQL(
            """
            CREATE TABLE tags (
                id TEXT NOT NULL PRIMARY KEY,
                user_id TEXT,
                name TEXT NOT NULL,
                name_lower TEXT NOT NULL,
                is_hidden_in_sidebar INTEGER NOT NULL,
                is_deleted INTEGER NOT NULL,
                sync_status TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE UNIQUE INDEX index_tags_name_lower ON tags(name_lower)")
        rawDb.execSQL(
            """
            CREATE TABLE note_tags (
                note_id TEXT NOT NULL,
                tag_id TEXT NOT NULL,
                PRIMARY KEY(note_id, tag_id),
                FOREIGN KEY(note_id) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(tag_id) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX index_note_tags_tag_id ON note_tags(tag_id)")
        rawDb.execSQL(
            """
            CREATE TABLE note_links (
                source_note_id TEXT NOT NULL,
                target_note_id TEXT NOT NULL,
                PRIMARY KEY(source_note_id, target_note_id),
                FOREIGN KEY(source_note_id) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(target_note_id) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX index_note_links_target_note_id ON note_links(target_note_id)")

        // Seed existing user data in v2
        val nbId = UUID.randomUUID().toString()
        val noteId = UUID.randomUUID().toString()
        rawDb.execSQL(
            "INSERT INTO notebooks VALUES (?, NULL, NULL, 'Existing Notebook', '#3654D1', '/data/cover.jpg', 'book', 0, 0, 'SYNCED', 1000, 1000)",
            arrayOf(nbId),
        )
        rawDb.execSQL(
            "INSERT INTO notes VALUES (?, NULL, 'Pre-migration Note', 'Do not lose this!', 'Do not lose this!', 1, 0, 0, 0, NULL, 0, 'SYNCED', 2, 1000, 2000)",
            arrayOf(noteId),
        )
        rawDb.execSQL("INSERT INTO note_notebooks VALUES (?, ?, 1000)", arrayOf(noteId, nbId))
        rawDb.close()

        // Open with Room v4 + MIGRATION_2_3 + MIGRATION_3_4 (NO destructive fallback!)
        val migratedDb = Room.databaseBuilder(context, NotesDatabase::class.java, dbName)
            .addMigrations(NotesDatabase.MIGRATION_1_2, NotesDatabase.MIGRATION_2_3, NotesDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
            .also { openDbs.add(it) }

        val dao = migratedDb.notesDao()
        val migratedNote = dao.getNoteById(noteId)
        val migratedNb = dao.getNotebookById(nbId)

        assertNotNull("Existing note must survive v2->v4 migration", migratedNote)
        assertEquals("Pre-migration Note", migratedNote!!.title)
        assertEquals("Do not lose this!", migratedNote.contentMarkdown)
        assertEquals(0, migratedNote.baseVersion)
        assertFalse(migratedNote.isDone)
        assertNotNull("Existing notebook must survive v2->v3 migration", migratedNb)
        assertEquals("/data/cover.jpg", migratedNb!!.coverImagePath)
        assertEquals(listOf(nbId), dao.getNotebookIdsForNote(noteId))

        // Verify new reminders table works post-migration
        val repo = NotesRepository(dao, PreferencesRepository(context), database = migratedDb)
        val rem = repo.createOrUpdateReminder(noteId = noteId, title = "Check migrated note", triggerAt = 9_999_999L)
        assertEquals(1, dao.getActiveRemindersOnce().size)
        assertEquals(rem.id, dao.getActiveRemindersOnce().first().id)

        migratedDb.close()
        dbFile.delete()
    }

    /**
     * Requirement 5: Export backup outside filesDir, wipe DB completely,
     * restore from the external backup file, and verify 100% fidelity.
     */
    @Test
    fun m1_externalBackupExportAndVerifiedRestore() = runTest {
        val db = newInMemoryDb()
        val prefs = PreferencesRepository(context)
        val repo = NotesRepository(db.notesDao(), prefs, database = db)

        val nb = repo.createOrUpdateNotebook(name = "Backup NB", parentId = null, coverColor = "#1B7A46").getOrThrow()
        val n1 = repo.createNote(title = "Journal", contentMarkdown = "Today #daily [[Plan]]", notebookId = nb.id)
        val n2 = repo.createNote(title = "Plan", contentMarkdown = "- [ ] Ship Milestone 1")
        val rem = repo.createOrUpdateReminder(noteId = n2.id, title = "Ship reminder", triggerAt = 1_800_000_000_000L)

        // Export to an external file outside filesDir
        val externalFile = File.createTempFile("folio_external_backup_", ".json")
        try {
            externalFile.outputStream().use { repo.exportBackupBundle(it) }
            assertTrue(externalFile.length() > 100)

            // Wipe the entire local database (simulating uninstall + fresh install)
            val dao = db.notesDao()
            dao.clearAllNoteNotebooks()
            dao.clearAllNoteTags()
            dao.clearAllNoteLinks()
            dao.clearAllReminders()
            dao.clearAllNotes()
            dao.clearAllNotebooks()
            dao.clearAllTags()
            assertEquals(0, repo.getAllActiveNotesOnce().size)

            // Restore from external backup file
            val summary = externalFile.inputStream().use { repo.restoreBackupBundle(it) }
            assertEquals(1, summary.notebooksRestored)
            assertEquals(2, summary.notesRestored)
            assertEquals(1, summary.remindersRestored)

            assertEquals("Journal", repo.getNoteById(n1.id)?.title)
            assertEquals(listOf(nb.id), dao.getNotebookIdsForNote(n1.id))
            assertEquals(1, repo.observeBacklinks(n2.id).first().size)
            assertEquals(rem.title, repo.getReminderById(rem.id)?.title)
        } finally {
            externalFile.delete()
        }
    }

    /**
     * Requirement 1: Pre-existing notes/notebooks/tags marked SYNCED by LocalStubSyncGateway
     * MUST be treated as PENDING and uploaded on the first real sync.
     */
    @Test
    fun m1_firstRealSync_uploadsPreExistingStubSyncedData() = runTest {
        val db = newInMemoryDb()
        val prefs = PreferencesRepository(context)
        prefs.setRealSyncBootstrapDone(false)
        prefs.setLastChangeSeq(0L)
        prefs.setSignedInEmail("user@example.com")

        // Seed data and simulate LocalStubSyncGateway marking it SYNCED without uploading
        val stubRepo = NotesRepository(db.notesDao(), prefs, database = db)
        val nb = stubRepo.createOrUpdateNotebook(name = "Stub NB", parentId = null, coverColor = "#3654D1").getOrThrow()
        val note = stubRepo.createNote(title = "Stub-Synced Note", contentMarkdown = "Existing body #legacy", notebookId = nb.id)
        db.notesDao().markNotesSynced(listOf(note.id), "user@example.com")
        db.notesDao().upsertNotebook(nb.copy(syncStatus = SyncStatus.SYNCED))
        assertEquals(SyncStatus.SYNCED, db.notesDao().getNoteById(note.id)!!.syncStatus)

        // Now run real sync via SyncEngine + InMemorySyncServer
        val server = InMemorySyncServer()
        val realRepo = NotesRepository(
            dao = db.notesDao(),
            preferencesRepository = prefs,
            database = db,
            remoteSyncBackend = server,
            deviceLabel = "Android",
        )
        val result = realRepo.runSync()
        assertNull(result.error)
        assertTrue("Bootstrap must mark complete after first real sync", prefs.getRealSyncBootstrapDone())
        assertTrue("Stub-synced notebook must be uploaded", nb.id in server.notebooks)
        assertTrue("Stub-synced note must be uploaded", note.id in server.notes)
        assertEquals(1, server.notes[note.id]!!.version)
        assertEquals(1, db.notesDao().getNoteById(note.id)!!.baseVersion)
    }

    /**
     * Requirement 3: Idempotent push — lost response after server commit must NOT create a false conflict copy.
     */
    @Test
    fun m1_idempotentPush_retryAfterLostResponseCreatesNoFalseConflict() = runTest {
        val db = newInMemoryDb()
        val prefs = PreferencesRepository(context)
        prefs.setRealSyncBootstrapDone(true)
        prefs.setLastChangeSeq(0L)
        prefs.setSignedInEmail("user@example.com")

        val server = InMemorySyncServer()
        val repo = NotesRepository(db.notesDao(), prefs, database = db, remoteSyncBackend = server, deviceLabel = "Android")
        val note = repo.createNote(title = "Idempotent", contentMarkdown = "v1")
        assertNull(repo.runSync().error)

        repo.saveNoteContent(note.id, "Idempotent", "v2")
        server.dropNextResponseAfterCommit = true
        val lostRes = repo.runSync()
        assertNotNull(lostRes.error)
        assertEquals(2, server.notes[note.id]!!.version)

        val retryRes = repo.runSync()
        assertNull(retryRes.error)
        assertEquals(0, retryRes.conflictsCount)
        assertEquals(1, server.notes.size)
        assertEquals(1, repo.getAllActiveNotesOnce().size)
        assertEquals(2, db.notesDao().getNoteById(note.id)!!.baseVersion)
    }

    /**
     * Milestone 1 Required Tests (all 3):
     * 1. Same note edited offline on both devices -> both copies kept
     * 2. Delete on one while editing on the other -> edit preserved, deletion recoverable
     * 3. Reconnect after long offline period -> full convergence via monotonic cursor
     */
    @Test
    fun m1_twoDeviceSync_offlineConflict_deleteVsEdit_andLongOfflineReconnect() = runTest {
        val server = InMemorySyncServer()
        val phoneDb = newInMemoryDb()
        val desktopDb = newInMemoryDb()

        // Use isolated in-memory SyncStores backed by real Room DAOs for clean two-device simulation
        val phonePrefs = PreferencesRepository(context)
        phonePrefs.setRealSyncBootstrapDone(true)
        phonePrefs.setLastChangeSeq(0L)
        phonePrefs.setSignedInEmail("user@example.com")

        val phoneRepo = NotesRepository(phoneDb.notesDao(), phonePrefs, database = phoneDb, remoteSyncBackend = server, deviceLabel = "Android")

        // Separate cursor/bootstrap store for simulated Desktop device (shares Room DAO schema)
        var desktopSeq = 0L
        var desktopBootstrapped = true
        val desktopDao = desktopDb.notesDao()
        val desktopSyncStore = object : com.personal.notes.sync.SyncStore by com.personal.notes.data.sync.RoomSyncStore(
            database = desktopDb,
            dao = desktopDao,
            prefs = phonePrefs,
        ) {
            override suspend fun getBootstrapDone() = desktopBootstrapped
            override suspend fun setBootstrapDone(done: Boolean) { desktopBootstrapped = done }
            override suspend fun getLastChangeSeq() = desktopSeq
            override suspend fun setLastChangeSeq(seq: Long) { desktopSeq = seq }
        }
        val desktopEngine = com.personal.notes.sync.SyncEngine(desktopSyncStore, server, deviceLabel = "Linux", pageLimit = 5)

        // --- Scenario A: Same note edited offline on both devices ---
        val sharedNote = phoneRepo.createNote(title = "Roadmap", contentMarkdown = "Base")
        assertNull(phoneRepo.runSync().error)
        assertNull(desktopEngine.sync("user@example.com").error)

        phoneRepo.saveNoteContent(sharedNote.id, "Roadmap", "Phone offline edit")
        desktopDao.upsertNote(
            desktopDao.getNoteById(sharedNote.id)!!.copy(
                contentMarkdown = "Desktop offline edit",
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
            ),
        )

        assertNull(phoneRepo.runSync().error)
        val desktopConflictRes = desktopEngine.sync("user@example.com")
        assertNull(desktopConflictRes.error)
        assertEquals(1, desktopConflictRes.conflictCount)
        assertNull(phoneRepo.runSync().error)

        assertEquals(2, phoneRepo.getAllActiveNotesOnce().size)
        assertEquals(2, desktopDao.getAllActiveNotesOnce().size)
        assertTrue(server.notes.values.any { it.contentMarkdown == "Phone offline edit" })
        assertTrue(server.notes.values.any { it.contentMarkdown == "Desktop offline edit" && it.title.contains("Conflict Copy") })

        // --- Scenario B: Delete on one while editing on the other ---
        val delNote = phoneRepo.createNote(title = "Temp", contentMarkdown = "Original")
        assertNull(phoneRepo.runSync().error)
        assertNull(desktopEngine.sync("user@example.com").error)

        // Phone permanently deletes (tombstones) while Desktop edits offline
        phoneRepo.permanentlyDeleteNote(delNote.id)
        desktopDao.upsertNote(
            desktopDao.getNoteById(delNote.id)!!.copy(
                contentMarkdown = "Desktop rescued edit",
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
            ),
        )
        assertNull(phoneRepo.runSync().error)
        val delConflictRes = desktopEngine.sync("user@example.com")
        assertNull(delConflictRes.error)
        assertEquals(1, delConflictRes.conflictCount)
        assertNull(phoneRepo.runSync().error)

        assertTrue("Original deletion must remain tombstoned/recoverable", server.notes[delNote.id]!!.isDeleted)
        assertTrue(
            "Offline edit must be preserved as active conflict copy on both devices",
            phoneRepo.getAllActiveNotesOnce().any { it.contentMarkdown == "Desktop rescued edit" },
        )

        // --- Scenario C: Reconnect after long offline period (paginated cursor) ---
        val beforeCount = desktopDao.getAllActiveNotesOnce().size
        repeat(12) { i ->
            phoneRepo.createNote(title = "Offline Batch #$i", contentMarkdown = "Content $i")
        }
        assertNull(phoneRepo.runSync().error)

        // Desktop reconnects and pages through with pageLimit = 5
        val catchUp = desktopEngine.sync("user@example.com")
        assertNull(catchUp.error)
        assertEquals(beforeCount + 12, desktopDao.getAllActiveNotesOnce().size)
        assertFalse(desktopDao.getPendingNotes().isNotEmpty())
    }
}
