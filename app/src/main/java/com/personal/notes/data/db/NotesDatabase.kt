package com.personal.notes.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteFtsEntity
import com.personal.notes.data.model.NoteLinkCrossRef
import com.personal.notes.data.model.NoteNotebookCrossRef
import com.personal.notes.data.model.NoteTagCrossRef
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

class Converters {
    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.PENDING)
}

@Dao
interface NotesDao {
    // --- Notes ---
    @Query("SELECT * FROM notes WHERE is_trashed = 0 AND is_deleted = 0 ORDER BY is_pinned DESC, updated_at DESC")
    fun observeAllActiveNotes(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 0 AND is_deleted = 0
          AND id NOT IN (SELECT note_id FROM note_notebooks)
        ORDER BY is_pinned DESC, updated_at DESC
        """
    )
    fun observeUncategorizedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE is_trashed = 0 AND is_deleted = 0 AND has_todos = 1 ORDER BY is_pinned DESC, updated_at DESC")
    fun observeTodoNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE is_trashed = 0 AND is_deleted = 0 AND sync_status != 'SYNCED' ORDER BY is_pinned DESC, updated_at DESC")
    fun observeUnsyncedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE is_trashed = 0 AND is_deleted = 0 AND is_quick_access = 1 ORDER BY updated_at DESC")
    fun observeQuickAccessNotes(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT n.* FROM notes n
        INNER JOIN note_notebooks nn ON n.id = nn.note_id
        WHERE nn.notebook_id = :notebookId AND n.is_trashed = 0 AND n.is_deleted = 0
        ORDER BY n.is_pinned DESC, n.updated_at DESC
        """
    )
    fun observeNotesInNotebook(notebookId: String): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT n.* FROM notes n
        INNER JOIN note_tags nt ON n.id = nt.note_id
        WHERE nt.tag_id = :tagId AND n.is_trashed = 0 AND n.is_deleted = 0
        ORDER BY n.is_pinned DESC, n.updated_at DESC
        """
    )
    fun observeNotesWithTag(tagId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE is_trashed = 1 AND is_deleted = 0 ORDER BY trashed_at DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    fun observeNoteById(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE is_trashed = 0 AND is_deleted = 0")
    suspend fun getAllActiveNotesOnce(): List<NoteEntity>

    @Query("SELECT COUNT(*) FROM notes WHERE is_deleted = 0")
    suspend fun countAllNotes(): Int

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Upsert
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun hardDeleteNote(id: String)

    @Query("UPDATE notes SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING', client_mutation_id = :mutationId WHERE id = :id")
    suspend fun tombstoneNote(id: String, now: Long, mutationId: String)

    @Query("UPDATE notes SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING', client_mutation_id = :mutationId WHERE is_trashed = 1 AND is_deleted = 0")
    suspend fun tombstoneTrashedNotes(now: Long, mutationId: String)

    @Query("DELETE FROM notes WHERE is_trashed = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesIncludingDeleted(): List<NoteEntity>

    // --- FTS Search ---
    @Query(
        """
        SELECT notes.* FROM notes
        JOIN notes_fts ON notes.rowid = notes_fts.rowid
        WHERE notes_fts MATCH :ftsQuery
          AND notes.is_trashed = 0 AND notes.is_deleted = 0
        ORDER BY notes.is_pinned DESC, notes.updated_at DESC
        """
    )
    suspend fun searchNotesFts(ftsQuery: String): List<NoteEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 0 AND is_deleted = 0
          AND (title LIKE '%' || :query || '%' OR content_markdown LIKE '%' || :query || '%')
        ORDER BY is_pinned DESC, updated_at DESC
        """
    )
    suspend fun searchNotesFallback(query: String): List<NoteEntity>

    // --- Notebooks ---
    @Query("SELECT * FROM notebooks WHERE is_deleted = 0 ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    fun observeNotebooks(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebooks WHERE is_deleted = 0")
    suspend fun getNotebooksOnce(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks")
    suspend fun getAllNotebooksIncludingDeleted(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks WHERE id = :id LIMIT 1")
    suspend fun getNotebookById(id: String): NotebookEntity?

    @Upsert
    suspend fun upsertNotebook(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET parent_id = NULL WHERE parent_id = :notebookId")
    suspend fun detachChildNotebooks(notebookId: String)

    @Query("UPDATE notebooks SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING', client_mutation_id = :mutationId WHERE id = :notebookId")
    suspend fun softDeleteNotebook(notebookId: String, now: Long, mutationId: String)

    // --- Note <-> Notebook ---
    @Query("SELECT * FROM note_notebooks")
    fun observeAllNoteNotebooks(): Flow<List<NoteNotebookCrossRef>>

    @Query("SELECT notebook_id FROM note_notebooks WHERE note_id = :noteId")
    fun observeNotebookIdsForNote(noteId: String): Flow<List<String>>

    @Query("SELECT notebook_id FROM note_notebooks WHERE note_id = :noteId")
    suspend fun getNotebookIdsForNote(noteId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteNotebook(crossRef: NoteNotebookCrossRef)

    @Query("DELETE FROM note_notebooks WHERE note_id = :noteId AND notebook_id = :notebookId")
    suspend fun deleteNoteNotebook(noteId: String, notebookId: String)

    @Query("DELETE FROM note_notebooks WHERE note_id = :noteId")
    suspend fun clearNotebooksForNote(noteId: String)

    @Transaction
    suspend fun replaceNotebooksForNote(noteId: String, notebookIds: Set<String>) {
        clearNotebooksForNote(noteId)
        notebookIds.forEach { nbId ->
            insertNoteNotebook(NoteNotebookCrossRef(noteId = noteId, notebookId = nbId))
        }
    }

    // --- Tags ---
    @Query("SELECT * FROM tags WHERE is_deleted = 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE name_lower = :lowerName LIMIT 1")
    suspend fun getTagByLowerName(lowerName: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getTagById(id: String): TagEntity?

    @Upsert
    suspend fun upsertTag(tag: TagEntity)

    @Query("SELECT * FROM tags")
    suspend fun getAllTagsIncludingDeleted(): List<TagEntity>

    @Query("UPDATE tags SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING', client_mutation_id = :mutationId WHERE id = :tagId")
    suspend fun softDeleteTag(tagId: String, now: Long, mutationId: String)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun hardDeleteTagById(tagId: String)

    @Query("SELECT note_id FROM note_tags WHERE tag_id = :tagId")
    suspend fun getNoteIdsForTag(tagId: String): List<String>

    @Query("SELECT * FROM note_tags")
    fun observeAllNoteTags(): Flow<List<NoteTagCrossRef>>

    @Query("DELETE FROM note_tags WHERE note_id = :noteId")
    suspend fun clearTagsForNote(noteId: String)

    @Query("DELETE FROM note_tags WHERE tag_id = :tagId")
    suspend fun clearNotesForTag(tagId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTag(crossRef: NoteTagCrossRef)

    @Query(
        """
        SELECT n.* FROM notes n
        INNER JOIN note_tags nt ON n.id = nt.note_id
        WHERE nt.tag_id = :tagId AND n.is_deleted = 0
        """
    )
    suspend fun getNotesWithTagOnce(tagId: String): List<NoteEntity>

    // --- Backlinks (note_links) ---
    @Query(
        """
        SELECT n.* FROM notes n
        INNER JOIN note_links nl ON n.id = nl.source_note_id
        WHERE nl.target_note_id = :targetNoteId AND n.is_trashed = 0 AND n.is_deleted = 0
        ORDER BY n.updated_at DESC
        """
    )
    fun observeBacklinks(targetNoteId: String): Flow<List<NoteEntity>>

    @Query("DELETE FROM note_links WHERE source_note_id = :sourceNoteId")
    suspend fun clearLinksFromNote(sourceNoteId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteLink(link: NoteLinkCrossRef)

    // --- Reminders ---
    @Query("SELECT * FROM reminders WHERE note_id = :noteId AND is_deleted = 0 ORDER BY trigger_at ASC")
    fun observeRemindersForNote(noteId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE is_deleted = 0 AND is_completed = 0 ORDER BY trigger_at ASC")
    fun observeActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE is_deleted = 0 AND is_completed = 0 ORDER BY trigger_at ASC")
    suspend fun getActiveRemindersOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersIncludingDeleted(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: String): ReminderEntity?

    @Upsert
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING', client_mutation_id = :mutationId WHERE id = :id")
    suspend fun softDeleteReminder(id: String, now: Long, mutationId: String)

    // --- Sync helpers ---
    @Query("SELECT * FROM notes WHERE sync_status != 'SYNCED'")
    suspend fun getPendingNotes(): List<NoteEntity>

    @Query("SELECT * FROM notebooks WHERE sync_status != 'SYNCED'")
    suspend fun getPendingNotebooks(): List<NotebookEntity>

    @Query("SELECT * FROM tags WHERE sync_status != 'SYNCED'")
    suspend fun getPendingTags(): List<TagEntity>

    @Query("SELECT * FROM reminders WHERE sync_status != 'SYNCED'")
    suspend fun getPendingReminders(): List<ReminderEntity>

    @Query("UPDATE notebooks SET client_mutation_id = :mutationId WHERE id = :id")
    suspend fun saveNotebookMutationId(id: String, mutationId: String)

    @Query("UPDATE notes SET client_mutation_id = :mutationId WHERE id = :id")
    suspend fun saveNoteMutationId(id: String, mutationId: String)

    @Query("UPDATE tags SET client_mutation_id = :mutationId WHERE id = :id")
    suspend fun saveTagMutationId(id: String, mutationId: String)

    @Query("UPDATE reminders SET client_mutation_id = :mutationId WHERE id = :id")
    suspend fun saveReminderMutationId(id: String, mutationId: String)

    @Query("UPDATE notes SET sync_status = 'PENDING', user_id = :userId, base_version = 0")
    suspend fun markAllNotesPendingForBootstrap(userId: String)

    @Query("UPDATE notebooks SET sync_status = 'PENDING', user_id = :userId, base_version = 0")
    suspend fun markAllNotebooksPendingForBootstrap(userId: String)

    @Query("UPDATE tags SET sync_status = 'PENDING', user_id = :userId, base_version = 0")
    suspend fun markAllTagsPendingForBootstrap(userId: String)

    @Query("UPDATE reminders SET sync_status = 'PENDING', user_id = :userId, base_version = 0")
    suspend fun markAllRemindersPendingForBootstrap(userId: String)

    // --- Attachments ---
    @Query("SELECT * FROM attachments WHERE is_deleted = 0 ORDER BY created_at ASC")
    fun observeAllActiveAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE note_id = :noteId AND is_deleted = 0 ORDER BY created_at ASC")
    fun observeAttachmentsForNote(noteId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :id LIMIT 1")
    suspend fun getAttachmentById(id: String): AttachmentEntity?

    @Query("SELECT * FROM attachments WHERE sync_status != 'SYNCED'")
    suspend fun getPendingAttachments(): List<AttachmentEntity>

    @Query("SELECT * FROM attachments")
    suspend fun getAllAttachmentsIncludingDeleted(): List<AttachmentEntity>

    @Upsert
    suspend fun upsertAttachment(attachment: AttachmentEntity)

    @Query("UPDATE attachments SET client_mutation_id = :mutationId WHERE id = :id")
    suspend fun saveAttachmentMutationId(id: String, mutationId: String)

    @Query("UPDATE attachments SET sync_status = 'PENDING', user_id = :userId, base_version = 0")
    suspend fun markAllAttachmentsPendingForBootstrap(userId: String)

    @Query("UPDATE attachments SET is_deleted = 1, deleted_at = :deletedAt, sync_status = 'PENDING', client_mutation_id = :mutationId, updated_at = :deletedAt WHERE id = :id")
    suspend fun softDeleteAttachment(id: String, deletedAt: Long, mutationId: String)

    @Query("UPDATE attachments SET is_deleted = 0, deleted_at = NULL, sync_status = 'PENDING', client_mutation_id = :mutationId, updated_at = :updatedAt WHERE id = :id")
    suspend fun restoreAttachment(id: String, updatedAt: Long, mutationId: String)

    @Query("UPDATE notes SET sync_status = 'SYNCED', user_id = :userId WHERE id IN (:ids)")
    suspend fun markNotesSynced(ids: List<String>, userId: String?)

    @Query("UPDATE notes SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalNotesWithUser(userId: String)

    @Query("UPDATE notebooks SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalNotebooksWithUser(userId: String)

    @Query("UPDATE tags SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalTagsWithUser(userId: String)

    @Query("SELECT * FROM note_notebooks")
    suspend fun getAllNoteNotebooksOnce(): List<NoteNotebookCrossRef>

    @Query("DELETE FROM note_notebooks")
    suspend fun clearAllNoteNotebooks()

    @Query("DELETE FROM note_tags")
    suspend fun clearAllNoteTags()

    @Query("DELETE FROM note_links")
    suspend fun clearAllNoteLinks()

    @Query("DELETE FROM reminders")
    suspend fun clearAllReminders()

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM notebooks")
    suspend fun clearAllNotebooks()

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()
}

@Database(
    entities = [
        NotebookEntity::class,
        NoteEntity::class,
        NoteFtsEntity::class,
        NoteNotebookCrossRef::class,
        TagEntity::class,
        NoteTagCrossRef::class,
        NoteLinkCrossRef::class,
        ReminderEntity::class,
        AttachmentEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notesDao(): NotesDao

    companion object {
        const val DB_NAME = "folio_notes.db"

        @Volatile
        private var INSTANCE: NotesDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notebooks ADD COLUMN cover_image_path TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notebooks ADD COLUMN cover_image_remote_path TEXT")
                db.execSQL("ALTER TABLE notebooks ADD COLUMN deleted_at INTEGER")
                db.execSQL("ALTER TABLE notebooks ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE notebooks ADD COLUMN base_version INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notebooks ADD COLUMN client_mutation_id TEXT")

                db.execSQL("ALTER TABLE notes ADD COLUMN deleted_at INTEGER")
                db.execSQL("ALTER TABLE notes ADD COLUMN base_version INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN client_mutation_id TEXT")

                db.execSQL("ALTER TABLE tags ADD COLUMN deleted_at INTEGER")
                db.execSQL("ALTER TABLE tags ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tags ADD COLUMN base_version INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tags ADD COLUMN client_mutation_id TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reminders (
                        id TEXT NOT NULL PRIMARY KEY,
                        user_id TEXT,
                        note_id TEXT,
                        title TEXT NOT NULL,
                        trigger_at INTEGER NOT NULL,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        fired_at_android INTEGER,
                        fired_at_desktop INTEGER,
                        snoozed_until INTEGER,
                        is_deleted INTEGER NOT NULL DEFAULT 0,
                        deleted_at INTEGER,
                        sync_status TEXT NOT NULL DEFAULT 'PENDING',
                        version INTEGER NOT NULL DEFAULT 1,
                        base_version INTEGER NOT NULL DEFAULT 0,
                        client_mutation_id TEXT,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_note_id ON reminders(note_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_trigger_at ON reminders(trigger_at)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_sync_status ON reminders(sync_status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS attachments (
                        id TEXT NOT NULL PRIMARY KEY,
                        user_id TEXT,
                        note_id TEXT,
                        file_name TEXT NOT NULL,
                        mime_type TEXT NOT NULL,
                        size_bytes INTEGER NOT NULL DEFAULT 0,
                        sha256 TEXT NOT NULL,
                        local_path TEXT,
                        storage_path TEXT,
                        is_deleted INTEGER NOT NULL DEFAULT 0,
                        deleted_at INTEGER,
                        sync_status TEXT NOT NULL DEFAULT 'PENDING',
                        version INTEGER NOT NULL DEFAULT 1,
                        base_version INTEGER NOT NULL DEFAULT 0,
                        client_mutation_id TEXT,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_note_id ON attachments(note_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_sync_status ON attachments(sync_status)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN is_done INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Copies the existing SQLite database file to filesDir/backups/ before opening
         * Room v3, as an extra safety net alongside external SAF backups.
         */
        private fun createPreMigrationBackupIfNeeded(context: Context) {
            runCatching {
                val dbFile = context.getDatabasePath(DB_NAME)
                if (!dbFile.exists()) return
                val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
                val marker = File(backupDir, "pre_v3_backup_done.flag")
                if (marker.exists()) return
                val stamp = System.currentTimeMillis()
                dbFile.copyTo(File(backupDir, "folio_notes_pre_v3_$stamp.db"), overwrite = true)
                File("${dbFile.path}-wal").takeIf { it.exists() }
                    ?.copyTo(File(backupDir, "folio_notes_pre_v3_$stamp.db-wal"), overwrite = true)
                File("${dbFile.path}-shm").takeIf { it.exists() }
                    ?.copyTo(File(backupDir, "folio_notes_pre_v3_$stamp.db-shm"), overwrite = true)
                marker.writeText(stamp.toString())
            }
        }

        fun getInstance(context: Context): NotesDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    createPreMigrationBackupIfNeeded(context.applicationContext)
                    Room.databaseBuilder(
                        context.applicationContext,
                        NotesDatabase::class.java,
                        DB_NAME,
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                        .build()
                        .also { INSTANCE = it }
                }
            }
    }
}
