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
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteFtsEntity
import com.personal.notes.data.model.NoteLinkCrossRef
import com.personal.notes.data.model.NoteNotebookCrossRef
import com.personal.notes.data.model.NoteTagCrossRef
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagEntity
import kotlinx.coroutines.flow.Flow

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

    @Query("DELETE FROM notes WHERE is_trashed = 1")
    suspend fun emptyTrash()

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

    @Upsert
    suspend fun upsertNotebook(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET parent_id = NULL WHERE parent_id = :notebookId")
    suspend fun detachChildNotebooks(notebookId: String)

    @Query("UPDATE notebooks SET is_deleted = 1, updated_at = :now, sync_status = 'PENDING' WHERE id = :notebookId")
    suspend fun softDeleteNotebook(notebookId: String, now: Long)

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

    @Query("UPDATE tags SET is_deleted = 1, updated_at = :now, sync_status = 'PENDING' WHERE id = :tagId")
    suspend fun softDeleteTag(tagId: String, now: Long)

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

    // --- Sync helpers ---
    @Query("SELECT * FROM notes WHERE sync_status != 'SYNCED'")
    suspend fun getPendingNotes(): List<NoteEntity>

    @Query("UPDATE notes SET sync_status = 'SYNCED', user_id = :userId WHERE id IN (:ids)")
    suspend fun markNotesSynced(ids: List<String>, userId: String?)

    @Query("UPDATE notes SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalNotesWithUser(userId: String)

    @Query("UPDATE notebooks SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalNotebooksWithUser(userId: String)

    @Query("UPDATE tags SET user_id = :userId, sync_status = 'PENDING' WHERE user_id IS NULL")
    suspend fun stampLocalTagsWithUser(userId: String)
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
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notesDao(): NotesDao

    companion object {
        @Volatile
        private var INSTANCE: NotesDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notebooks ADD COLUMN cover_image_path TEXT")
            }
        }

        fun getInstance(context: Context): NotesDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotesDatabase::class.java,
                    "folio_notes.db",
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
