package com.personal.notes.desktop.data

import com.personal.notes.sync.CoverStoragePaths
import com.personal.notes.sync.SyncAttachmentRecord
import com.personal.notes.sync.SyncNoteRecord
import com.personal.notes.sync.SyncNotebookRecord
import com.personal.notes.sync.SyncReminderRecord
import com.personal.notes.sync.SyncStore
import com.personal.notes.sync.SyncTagRecord
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.Closeable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types
import java.util.UUID

/**
 * Local SQLite persistence for Linux Desktop implementing [:shared]'s [SyncStore]
 * plus offline CRUD, FTS5 full-text search, tag extraction, backlinks, and reminders.
 */
class DesktopSqliteStore(
    dbFile: File = DesktopSessionStore.defaultDbFile(),
    val coversDir: File = File(dbFile.parentFile ?: DesktopSessionStore.defaultDataDir(), "covers"),
    val attachmentsDir: File = File(dbFile.parentFile ?: DesktopSessionStore.defaultDataDir(), "attachments"),
) : SyncStore, Closeable {

    private val mutex = Mutex()
    private val conn: Connection

    init {
        dbFile.parentFile?.mkdirs()
        conn = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        conn.createStatement().use { st ->
            st.execute("PRAGMA journal_mode = WAL;")
            st.execute("PRAGMA busy_timeout = 5000;")
            st.execute("PRAGMA foreign_keys = ON;")
        }
        createSchema()
    }

    private fun createSchema() {
        val ddl = listOf(
            """
            CREATE TABLE IF NOT EXISTS sync_meta (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS notebooks (
                id TEXT PRIMARY KEY,
                user_id TEXT,
                parent_id TEXT,
                name TEXT NOT NULL,
                cover_color TEXT NOT NULL DEFAULT '#3654D1',
                cover_image_path TEXT,
                cover_image_remote_path TEXT,
                icon TEXT NOT NULL DEFAULT 'book',
                sort_order INTEGER NOT NULL DEFAULT 0,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER,
                version INTEGER NOT NULL DEFAULT 1,
                base_version INTEGER NOT NULL DEFAULT 0,
                client_mutation_id TEXT,
                is_pending INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS notes (
                id TEXT PRIMARY KEY,
                user_id TEXT,
                title TEXT NOT NULL DEFAULT '',
                content_markdown TEXT NOT NULL DEFAULT '',
                excerpt TEXT NOT NULL DEFAULT '',
                is_pinned INTEGER NOT NULL DEFAULT 0,
                is_quick_access INTEGER NOT NULL DEFAULT 0,
                has_todos INTEGER NOT NULL DEFAULT 0,
                is_done INTEGER NOT NULL DEFAULT 0,
                is_trashed INTEGER NOT NULL DEFAULT 0,
                trashed_at INTEGER,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER,
                version INTEGER NOT NULL DEFAULT 1,
                base_version INTEGER NOT NULL DEFAULT 0,
                client_mutation_id TEXT,
                is_pending INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS note_notebooks (
                note_id TEXT NOT NULL,
                notebook_id TEXT NOT NULL,
                PRIMARY KEY (note_id, notebook_id)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS tags (
                id TEXT PRIMARY KEY,
                user_id TEXT,
                name TEXT NOT NULL,
                is_hidden_in_sidebar INTEGER NOT NULL DEFAULT 0,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER,
                version INTEGER NOT NULL DEFAULT 1,
                base_version INTEGER NOT NULL DEFAULT 0,
                client_mutation_id TEXT,
                is_pending INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS note_tags (
                note_id TEXT NOT NULL,
                tag_id TEXT NOT NULL,
                PRIMARY KEY (note_id, tag_id)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS reminders (
                id TEXT PRIMARY KEY,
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
                version INTEGER NOT NULL DEFAULT 1,
                base_version INTEGER NOT NULL DEFAULT 0,
                client_mutation_id TEXT,
                is_pending INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS attachments (
                id TEXT PRIMARY KEY,
                user_id TEXT,
                note_id TEXT,
                file_name TEXT NOT NULL,
                mime_type TEXT NOT NULL DEFAULT 'image/jpeg',
                size_bytes INTEGER NOT NULL DEFAULT 0,
                sha256 TEXT NOT NULL DEFAULT '',
                local_path TEXT,
                storage_path TEXT,
                upload_state TEXT NOT NULL DEFAULT 'PENDING',
                upload_error TEXT,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER,
                version INTEGER NOT NULL DEFAULT 1,
                base_version INTEGER NOT NULL DEFAULT 0,
                client_mutation_id TEXT,
                is_pending INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS notes_fts USING fts5(
                note_id UNINDEXED,
                title,
                content_markdown
            )
            """.trimIndent(),
        )
        conn.createStatement().use { st ->
            ddl.forEach { st.execute(it) }
            // Safe migration for desktop DBs created before cover_image_path existed
            runCatching { st.execute("ALTER TABLE notebooks ADD COLUMN cover_image_path TEXT") }
            // Safe migration for desktop DBs created before notes.is_done existed
            val hasIsDone = st.executeQuery("PRAGMA table_info(notes)").use { rs ->
                var found = false
                while (rs.next()) {
                    if (rs.getString("name") == "is_done") {
                        found = true
                        break
                    }
                }
                found
            }
            if (!hasIsDone) {
                st.execute("ALTER TABLE notes ADD COLUMN is_done INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    // -------------------------------------------------------------------------
    // SyncStore implementation (shared with SyncEngine)
    // -------------------------------------------------------------------------

    override suspend fun getBootstrapDone(): Boolean = mutex.withLock {
        getMeta("bootstrap_done") == "1"
    }

    override suspend fun setBootstrapDone(done: Boolean) = mutex.withLock {
        setMeta("bootstrap_done", if (done) "1" else "0")
    }

    override suspend fun getLastChangeSeq(): Long = mutex.withLock {
        getMeta("last_change_seq")?.toLongOrNull() ?: 0L
    }

    override suspend fun setLastChangeSeq(seq: Long) = mutex.withLock {
        setMeta("last_change_seq", seq.toString())
    }

    override suspend fun markAllLocalDataPendingForBootstrap(userId: String) = mutex.withLock {
        for (table in listOf("notebooks", "notes", "tags", "reminders", "attachments")) {
            conn.prepareStatement(
                "UPDATE $table SET user_id = COALESCE(user_id, ?), is_pending = 1, base_version = 0"
            ).use { ps ->
                ps.setString(1, userId)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun getPendingNotebooks(): List<SyncNotebookRecord> = mutex.withLock {
        queryList("SELECT * FROM notebooks WHERE is_pending = 1", ::readNotebook)
    }

    override suspend fun getPendingNotes(): List<SyncNoteRecord> = mutex.withLock {
        queryList("SELECT * FROM notes WHERE is_pending = 1", ::readNote)
    }

    override suspend fun getPendingTags(): List<SyncTagRecord> = mutex.withLock {
        queryList("SELECT * FROM tags WHERE is_pending = 1", ::readTag)
    }

    override suspend fun getPendingReminders(): List<SyncReminderRecord> = mutex.withLock {
        queryList("SELECT * FROM reminders WHERE is_pending = 1", ::readReminder)
    }

    override suspend fun getAllNotebooks(): List<SyncNotebookRecord> = mutex.withLock {
        queryList("SELECT * FROM notebooks ORDER BY sort_order ASC, LOWER(name) ASC", ::readNotebook)
    }

    override suspend fun getNotebookIdsForNote(noteId: String): List<String> = mutex.withLock {
        val list = mutableListOf<String>()
        conn.prepareStatement("SELECT notebook_id FROM note_notebooks WHERE note_id = ?").use { ps ->
            ps.setString(1, noteId)
            ps.executeQuery().use { rs ->
                while (rs.next()) list += rs.getString(1)
            }
        }
        list
    }

    override suspend fun getLocalNotebook(id: String): SyncNotebookRecord? = mutex.withLock {
        querySingle("SELECT * FROM notebooks WHERE id = ?", id, ::readNotebook)
    }

    override suspend fun getLocalNote(id: String): SyncNoteRecord? = mutex.withLock {
        querySingle("SELECT * FROM notes WHERE id = ?", id, ::readNote)
    }

    override suspend fun getLocalTag(id: String): SyncTagRecord? = mutex.withLock {
        querySingle("SELECT * FROM tags WHERE id = ?", id, ::readTag)
    }

    override suspend fun getLocalReminder(id: String): SyncReminderRecord? = mutex.withLock {
        querySingle("SELECT * FROM reminders WHERE id = ?", id, ::readReminder)
    }

    override suspend fun saveNotebookMutationId(id: String, mutationId: String) = mutex.withLock {
        updateMutationId("notebooks", id, mutationId)
    }

    override suspend fun saveNoteMutationId(id: String, mutationId: String) = mutex.withLock {
        updateMutationId("notes", id, mutationId)
    }

    override suspend fun saveTagMutationId(id: String, mutationId: String) = mutex.withLock {
        updateMutationId("tags", id, mutationId)
    }

    override suspend fun saveReminderMutationId(id: String, mutationId: String) = mutex.withLock {
        updateMutationId("reminders", id, mutationId)
    }

    override suspend fun upsertNotebookFromSync(record: SyncNotebookRecord, markPending: Boolean) = mutex.withLock {
        val existingRow = querySingle("SELECT * FROM notebooks WHERE id = ?", record.id, ::readNotebook)
        val existingLocalPath = getLocalCoverPathInternal(record.id)
        // If another device removed a previously-synced cover, clear the DB link without deleting local files.
        val resolvedLocalPath = if (
            record.coverImageRemotePath == null &&
            existingRow?.coverImageRemotePath != null &&
            !markPending
        ) {
            null
        } else {
            existingLocalPath
        }
        upsertNotebookInternal(record.copy(isPending = markPending), localCoverPath = resolvedLocalPath)
    }

    override suspend fun upsertNoteFromSync(
        record: SyncNoteRecord,
        notebookIds: List<String>?,
        markPending: Boolean,
    ) = mutex.withLock {
        val toSave = record.copy(isPending = markPending)
        upsertNoteInternal(toSave)
        if (notebookIds != null) {
            replaceNoteNotebooksInternal(toSave.id, notebookIds)
        }
        reindexFtsInternal(toSave)
        reindexNoteTagsInternal(toSave, createMissingTagsAsPending = false)
    }

    override suspend fun upsertTagFromSync(record: SyncTagRecord, markPending: Boolean) = mutex.withLock {
        upsertTagInternal(record.copy(isPending = markPending))
    }

    override suspend fun upsertReminderFromSync(record: SyncReminderRecord, markPending: Boolean) = mutex.withLock {
        upsertReminderInternal(record.copy(isPending = markPending))
    }

    override suspend fun remapTagToCanonical(oldTagId: String, canonicalTag: SyncTagRecord) {
        mutex.withLock {
            upsertTagInternal(canonicalTag.copy(isPending = false))
            conn.prepareStatement(
                "INSERT OR IGNORE INTO note_tags (note_id, tag_id) SELECT note_id, ? FROM note_tags WHERE tag_id = ?"
            ).use { ps ->
                ps.setString(1, canonicalTag.id)
                ps.setString(2, oldTagId)
                ps.executeUpdate()
            }
            conn.prepareStatement("DELETE FROM note_tags WHERE tag_id = ?").use { ps ->
                ps.setString(1, oldTagId)
                ps.executeUpdate()
            }
            conn.prepareStatement("DELETE FROM tags WHERE id = ?").use { ps ->
                ps.setString(1, oldTagId)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun getLocalNotebookCoverPath(notebookId: String): String? = mutex.withLock {
        getLocalCoverPathInternal(notebookId)
    }

    override suspend fun setLocalNotebookCoverPath(notebookId: String, localPath: String?) {
        mutex.withLock {
            conn.prepareStatement("UPDATE notebooks SET cover_image_path = ? WHERE id = ?").use { ps ->
                ps.setNullableString(1, localPath)
                ps.setString(2, notebookId)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun saveDownloadedNotebookCover(
        notebookId: String,
        remotePath: String,
        bytes: ByteArray,
    ): String? {
        coversDir.mkdirs()
        val dest = File(coversDir, CoverStoragePaths.cacheFileName(remotePath))
        if (!dest.exists()) {
            dest.writeBytes(bytes)
        }
        return dest.absolutePath
    }

    override suspend fun getPendingAttachments(): List<SyncAttachmentRecord> = mutex.withLock {
        queryList("SELECT * FROM attachments WHERE is_pending = 1", ::readAttachment)
    }

    override suspend fun getAllAttachments(): List<SyncAttachmentRecord> = mutex.withLock {
        queryList("SELECT * FROM attachments", ::readAttachment)
    }

    override suspend fun getLocalAttachment(id: String): SyncAttachmentRecord? = mutex.withLock {
        querySingle("SELECT * FROM attachments WHERE id = ?", id, ::readAttachment)
    }

    override suspend fun saveAttachmentMutationId(id: String, mutationId: String) = mutex.withLock {
        updateMutationId("attachments", id, mutationId)
    }

    override suspend fun setAttachmentUploadState(id: String, state: String, error: String?) {
        mutex.withLock {
            conn.prepareStatement("UPDATE attachments SET upload_state = ?, upload_error = ? WHERE id = ?").use { ps ->
                ps.setString(1, state)
                ps.setNullableString(2, error)
                ps.setString(3, id)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun upsertAttachmentFromSync(record: SyncAttachmentRecord, markPending: Boolean) = mutex.withLock {
        val existing = querySingle("SELECT * FROM attachments WHERE id = ?", record.id, ::readAttachment)
        upsertAttachmentInternal(
            record.copy(
                localPath = record.localPath ?: existing?.localPath,
                storagePath = record.storagePath ?: existing?.storagePath,
                isPending = markPending,
            )
        )
    }

    override suspend fun saveDownloadedAttachment(
        attachmentId: String,
        remotePath: String,
        bytes: ByteArray,
    ): String? {
        attachmentsDir.mkdirs()
        val dest = File(attachmentsDir, CoverStoragePaths.cacheFileName(remotePath))
        if (!dest.exists()) {
            dest.writeBytes(bytes)
        }
        return dest.absolutePath
    }

    suspend fun listAllActiveAttachments(): List<SyncAttachmentRecord> = mutex.withLock {
        queryList("SELECT * FROM attachments WHERE is_deleted = 0 ORDER BY created_at ASC", ::readAttachment)
    }

    suspend fun listAttachmentsForNote(noteId: String): List<SyncAttachmentRecord> = mutex.withLock {
        val list = mutableListOf<SyncAttachmentRecord>()
        conn.prepareStatement("SELECT * FROM attachments WHERE note_id = ? AND is_deleted = 0 ORDER BY created_at ASC").use { ps ->
            ps.setString(1, noteId)
            ps.executeQuery().use { rs -> while (rs.next()) list += readAttachment(rs) }
        }
        list
    }

    suspend fun createAttachment(
        noteId: String?,
        processed: DesktopProcessedImage,
        userId: String? = null,
    ): SyncAttachmentRecord = mutex.withLock {
        val now = System.currentTimeMillis()
        val rec = SyncAttachmentRecord(
            id = UUID.randomUUID().toString(),
            userId = userId,
            noteId = noteId,
            fileName = processed.fileName,
            mimeType = processed.mimeType,
            sizeBytes = processed.sizeBytes,
            sha256 = processed.sha256,
            storagePath = null,
            localPath = processed.file.absolutePath,
            uploadState = "PENDING",
            uploadError = null,
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertAttachmentInternal(rec)
        rec
    }

    suspend fun softDeleteAttachment(attachmentId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM attachments WHERE id = ?", attachmentId, ::readAttachment) ?: return@withLock
        val now = System.currentTimeMillis()
        upsertAttachmentInternal(
            cur.copy(
                isDeleted = true,
                deletedAtEpochMs = now,
                isPending = true,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAtEpochMs = now,
            )
        )
    }

    suspend fun restoreAttachment(attachmentId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM attachments WHERE id = ?", attachmentId, ::readAttachment) ?: return@withLock
        val now = System.currentTimeMillis()
        upsertAttachmentInternal(
            cur.copy(
                isDeleted = false,
                deletedAtEpochMs = null,
                isPending = true,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAtEpochMs = now,
            )
        )
    }

    suspend fun getAllLocalCoverPaths(): Map<String, String?> = mutex.withLock {
        val map = mutableMapOf<String, String?>()
        conn.createStatement().use { st ->
            st.executeQuery("SELECT id, cover_image_path FROM notebooks WHERE is_deleted = 0").use { rs ->
                while (rs.next()) map[rs.getString(1)] = rs.getString(2)
            }
        }
        map
    }

    fun copyCoverImageToCache(sourceFile: File): String? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        return runCatching {
            val bytes = sourceFile.readBytes()
            val (ext, _) = CoverStoragePaths.detectImageExtensionAndMime(sourceFile.name, bytes)
            coversDir.mkdirs()
            val dest = File(coversDir, "cover_${UUID.randomUUID()}.$ext")
            dest.writeBytes(bytes)
            dest.absolutePath
        }.getOrNull()
    }

    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
        // Operations inside block acquire mutex per call; keep lightweight wrapper for JVM SQLite
        return block()
    }

    // -------------------------------------------------------------------------
    // Desktop App CRUD & Query Operations
    // -------------------------------------------------------------------------

    suspend fun listActiveNotebooks(): List<SyncNotebookRecord> = mutex.withLock {
        queryList("SELECT * FROM notebooks WHERE is_deleted = 0 ORDER BY sort_order ASC, LOWER(name) ASC", ::readNotebook)
    }

    suspend fun getNotebookNoteCounts(): Map<String, Int> = mutex.withLock {
        val map = mutableMapOf<String, Int>()
        conn.createStatement().use { st ->
            st.executeQuery(
                """
                SELECT nn.notebook_id, COUNT(*)
                FROM note_notebooks nn
                JOIN notes n ON n.id = nn.note_id
                WHERE n.is_deleted = 0 AND n.is_trashed = 0
                GROUP BY nn.notebook_id
                """.trimIndent()
            ).use { rs ->
                while (rs.next()) map[rs.getString(1)] = rs.getInt(2)
            }
        }
        map
    }

    suspend fun listActiveNotes(): List<SyncNoteRecord> = mutex.withLock {
        queryList(
            "SELECT * FROM notes WHERE is_deleted = 0 AND is_trashed = 0 ORDER BY is_pinned DESC, updated_at DESC",
            ::readNote,
        )
    }

    suspend fun listTrashedNotes(): List<SyncNoteRecord> = mutex.withLock {
        queryList(
            "SELECT * FROM notes WHERE is_deleted = 0 AND is_trashed = 1 ORDER BY COALESCE(trashed_at, updated_at) DESC",
            ::readNote,
        )
    }

    suspend fun listNotesInNotebook(notebookId: String): List<SyncNoteRecord> = mutex.withLock {
        val list = mutableListOf<SyncNoteRecord>()
        conn.prepareStatement(
            """
            SELECT n.* FROM notes n
            JOIN note_notebooks nn ON nn.note_id = n.id
            WHERE nn.notebook_id = ? AND n.is_deleted = 0 AND n.is_trashed = 0
            ORDER BY n.is_pinned DESC, n.updated_at DESC
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, notebookId)
            ps.executeQuery().use { rs -> while (rs.next()) list += readNote(rs) }
        }
        list
    }

    suspend fun listNotesWithTag(tagName: String): List<SyncNoteRecord> = mutex.withLock {
        val list = mutableListOf<SyncNoteRecord>()
        conn.prepareStatement(
            """
            SELECT DISTINCT n.* FROM notes n
            JOIN note_tags nt ON nt.note_id = n.id
            JOIN tags t ON t.id = nt.tag_id
            WHERE LOWER(t.name) = LOWER(?) AND t.is_deleted = 0 AND n.is_deleted = 0 AND n.is_trashed = 0
            ORDER BY n.is_pinned DESC, n.updated_at DESC
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, tagName)
            ps.executeQuery().use { rs -> while (rs.next()) list += readNote(rs) }
        }
        list
    }

    suspend fun searchNotes(query: String): List<SyncNoteRecord> = mutex.withLock {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withLock queryList(
                "SELECT * FROM notes WHERE is_deleted = 0 AND is_trashed = 0 ORDER BY is_pinned DESC, updated_at DESC",
                ::readNote,
            )
        }
        // Try FTS5 first, fall back to LIKE on syntax edge cases
        val ftsResult = runCatching {
            val sanitized = trimmed.replace("\"", "\"\"")
            val list = mutableListOf<SyncNoteRecord>()
            conn.prepareStatement(
                """
                SELECT n.* FROM notes n
                JOIN notes_fts f ON f.note_id = n.id
                WHERE notes_fts MATCH ? AND n.is_deleted = 0 AND n.is_trashed = 0
                ORDER BY n.is_pinned DESC, n.updated_at DESC
                """.trimIndent()
            ).use { ps ->
                ps.setString(1, "\"$sanitized\"*")
                ps.executeQuery().use { rs -> while (rs.next()) list += readNote(rs) }
            }
            list
        }.getOrNull()
        if (!ftsResult.isNullOrEmpty()) return@withLock ftsResult

        val like = "%${trimmed.lowercase()}%"
        val list = mutableListOf<SyncNoteRecord>()
        conn.prepareStatement(
            """
            SELECT * FROM notes
            WHERE is_deleted = 0 AND is_trashed = 0
              AND (LOWER(title) LIKE ? OR LOWER(content_markdown) LIKE ?)
            ORDER BY is_pinned DESC, updated_at DESC
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, like)
            ps.setString(2, like)
            ps.executeQuery().use { rs -> while (rs.next()) list += readNote(rs) }
        }
        list
    }

    suspend fun listActiveTags(): List<SyncTagRecord> = mutex.withLock {
        queryList("SELECT * FROM tags WHERE is_deleted = 0 ORDER BY LOWER(name) ASC", ::readTag)
    }

    suspend fun listActiveReminders(): List<SyncReminderRecord> = mutex.withLock {
        queryList("SELECT * FROM reminders WHERE is_deleted = 0 ORDER BY is_completed ASC, trigger_at ASC", ::readReminder)
    }

    suspend fun listRemindersForNote(noteId: String): List<SyncReminderRecord> = mutex.withLock {
        val list = mutableListOf<SyncReminderRecord>()
        conn.prepareStatement(
            "SELECT * FROM reminders WHERE note_id = ? AND is_deleted = 0 ORDER BY is_completed ASC, trigger_at ASC"
        ).use { ps ->
            ps.setString(1, noteId)
            ps.executeQuery().use { rs -> while (rs.next()) list += readReminder(rs) }
        }
        list
    }

    suspend fun findBacklinks(noteTitle: String, excludeNoteId: String): List<SyncNoteRecord> = mutex.withLock {
        val t = noteTitle.trim()
        if (t.isEmpty()) return@withLock emptyList()
        val pattern = "%[[${t.lowercase()}]]%"
        val list = mutableListOf<SyncNoteRecord>()
        conn.prepareStatement(
            """
            SELECT * FROM notes
            WHERE id <> ? AND is_deleted = 0 AND is_trashed = 0
              AND LOWER(content_markdown) LIKE ?
            ORDER BY updated_at DESC
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, excludeNoteId)
            ps.setString(2, pattern)
            ps.executeQuery().use { rs -> while (rs.next()) list += readNote(rs) }
        }
        list
    }

    suspend fun createNotebook(
        name: String,
        parentId: String? = null,
        coverColor: String = "#3654D1",
        coverImagePath: String? = null,
        userId: String? = null,
    ): SyncNotebookRecord = mutex.withLock {
        val existing = queryList("SELECT * FROM notebooks WHERE is_deleted = 0", ::readNotebook)
        val id = UUID.randomUUID().toString()
        val safeParent = if (DesktopMarkdownUtils.wouldCreateNotebookCycle(existing, id, parentId)) null else parentId
        val now = System.currentTimeMillis()
        val rec = SyncNotebookRecord(
            id = id,
            userId = userId,
            parentId = safeParent,
            name = name.trim().ifEmpty { "Untitled Notebook" },
            coverColor = coverColor,
            coverImageRemotePath = null,
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertNotebookInternal(rec, localCoverPath = coverImagePath)
        rec
    }

    suspend fun updateNotebook(
        notebookId: String,
        name: String,
        parentId: String?,
        coverColor: String,
        coverImagePath: String?,
        userId: String? = null,
    ): SyncNotebookRecord? = mutex.withLock {
        val cur = querySingle("SELECT * FROM notebooks WHERE id = ?", notebookId, ::readNotebook) ?: return@withLock null
        val existingList = queryList("SELECT * FROM notebooks WHERE is_deleted = 0", ::readNotebook)
        val safeParent = if (DesktopMarkdownUtils.wouldCreateNotebookCycle(existingList, notebookId, parentId)) {
            cur.parentId
        } else {
            parentId
        }
        val oldLocalPath = getLocalCoverPathInternal(notebookId)
        val coverChanged = oldLocalPath != coverImagePath
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            userId = cur.userId ?: userId,
            parentId = safeParent,
            name = name.trim().ifEmpty { cur.name },
            coverColor = coverColor,
            coverImageRemotePath = if (coverChanged) null else cur.coverImageRemotePath,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNotebookInternal(updated, localCoverPath = coverImagePath)
        updated
    }

    suspend fun deleteNotebook(notebookId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM notebooks WHERE id = ?", notebookId, ::readNotebook) ?: return@withLock
        val oldLocalPath = getLocalCoverPathInternal(notebookId)
        val now = System.currentTimeMillis()
        upsertNotebookInternal(
            cur.copy(
                isDeleted = true,
                deletedAtEpochMs = now,
                isPending = true,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAtEpochMs = now,
            ),
            localCoverPath = oldLocalPath,
        )
    }

    suspend fun createNote(
        title: String = "",
        contentMarkdown: String = "",
        notebookIds: List<String> = emptyList(),
        userId: String? = null,
    ): SyncNoteRecord = mutex.withLock {
        val now = System.currentTimeMillis()
        val rec = SyncNoteRecord(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = title,
            contentMarkdown = contentMarkdown,
            excerpt = DesktopMarkdownUtils.generateExcerpt(contentMarkdown),
            hasTodos = DesktopMarkdownUtils.hasTodos(contentMarkdown),
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(rec)
        if (notebookIds.isNotEmpty()) replaceNoteNotebooksInternal(rec.id, notebookIds)
        reindexFtsInternal(rec)
        reindexNoteTagsInternal(rec, createMissingTagsAsPending = true)
        rec
    }

    suspend fun saveNote(
        noteId: String,
        title: String,
        contentMarkdown: String,
        isPinned: Boolean? = null,
        isQuickAccess: Boolean? = null,
        notebookIds: List<String>? = null,
    ): SyncNoteRecord? = mutex.withLock {
        val cur = querySingle("SELECT * FROM notes WHERE id = ?", noteId, ::readNote) ?: return@withLock null
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            title = title,
            contentMarkdown = contentMarkdown,
            excerpt = DesktopMarkdownUtils.generateExcerpt(contentMarkdown),
            hasTodos = DesktopMarkdownUtils.hasTodos(contentMarkdown),
            isPinned = isPinned ?: cur.isPinned,
            isQuickAccess = isQuickAccess ?: cur.isQuickAccess,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(updated)
        if (notebookIds != null) replaceNoteNotebooksInternal(noteId, notebookIds)
        reindexFtsInternal(updated)
        reindexNoteTagsInternal(updated, createMissingTagsAsPending = true)
        updated
    }

    suspend fun toggleNoteDone(noteId: String): SyncNoteRecord? = mutex.withLock {
        val cur = querySingle("SELECT * FROM notes WHERE id = ?", noteId, ::readNote) ?: return@withLock null
        if (cur.isTrashed || cur.isDeleted) return@withLock null
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            isDone = !cur.isDone,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(updated)
        updated
    }

    suspend fun trashNote(noteId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM notes WHERE id = ?", noteId, ::readNote) ?: return@withLock
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            isTrashed = true,
            trashedAtEpochMs = now,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(updated)
    }

    suspend fun restoreNote(noteId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM notes WHERE id = ?", noteId, ::readNote) ?: return@withLock
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            isTrashed = false,
            trashedAtEpochMs = null,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(updated)
    }

    suspend fun deleteNotePermanently(noteId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM notes WHERE id = ?", noteId, ::readNote) ?: return@withLock
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            isTrashed = true,
            isDeleted = true,
            deletedAtEpochMs = now,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(updated)
        conn.prepareStatement("DELETE FROM notes_fts WHERE note_id = ?").use { ps ->
            ps.setString(1, noteId)
            ps.executeUpdate()
        }
    }

    suspend fun createReminder(
        noteId: String?,
        title: String,
        triggerAtEpochMs: Long,
        userId: String? = null,
    ): SyncReminderRecord = mutex.withLock {
        val now = System.currentTimeMillis()
        val rec = SyncReminderRecord(
            id = UUID.randomUUID().toString(),
            userId = userId,
            noteId = noteId,
            title = title.trim().ifEmpty { "Reminder" },
            triggerAtEpochMs = triggerAtEpochMs,
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertReminderInternal(rec)
        rec
    }

    suspend fun updateReminder(
        reminderId: String,
        title: String,
        triggerAtEpochMs: Long,
    ): SyncReminderRecord? = mutex.withLock {
        val cur = querySingle("SELECT * FROM reminders WHERE id = ?", reminderId, ::readReminder) ?: return@withLock null
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            title = title.trim().ifEmpty { cur.title },
            triggerAtEpochMs = triggerAtEpochMs,
            snoozedUntilEpochMs = null,
            isCompleted = false,
            firedAtDesktopEpochMs = null,
            firedAtAndroidEpochMs = null,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertReminderInternal(updated)
        updated
    }

    suspend fun snoozeReminder(
        reminderId: String,
        snoozedUntilEpochMs: Long,
    ): SyncReminderRecord? = mutex.withLock {
        val cur = querySingle("SELECT * FROM reminders WHERE id = ?", reminderId, ::readReminder) ?: return@withLock null
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            snoozedUntilEpochMs = snoozedUntilEpochMs,
            isCompleted = false,
            firedAtDesktopEpochMs = null,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAtEpochMs = now,
        )
        upsertReminderInternal(updated)
        updated
    }

    suspend fun listDueUnfiredReminders(nowEpochMs: Long = System.currentTimeMillis()): List<SyncReminderRecord> = mutex.withLock {
        val list = mutableListOf<SyncReminderRecord>()
        conn.prepareStatement(
            """
            SELECT r.* FROM reminders r
            LEFT JOIN notes n ON n.id = r.note_id
            WHERE r.is_deleted = 0
              AND r.is_completed = 0
              AND r.fired_at_desktop IS NULL
              AND COALESCE(r.snoozed_until, r.trigger_at) <= ?
              AND (r.note_id IS NULL OR (n.id IS NOT NULL AND n.is_done = 0 AND n.is_trashed = 0 AND n.is_deleted = 0))
            ORDER BY COALESCE(r.snoozed_until, r.trigger_at) ASC
            """.trimIndent()
        ).use { ps ->
            ps.setLong(1, nowEpochMs)
            ps.executeQuery().use { rs -> while (rs.next()) list += readReminder(rs) }
        }
        list
    }

    /**
     * Atomically claims a due reminder so it can NEVER fire twice across concurrent
     * GUI and daemon processes sharing the same SQLite database.
     */
    suspend fun claimReminderForDesktopFire(
        reminderId: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean = mutex.withLock {
        val mutId = UUID.randomUUID().toString()
        conn.prepareStatement(
            """
            UPDATE reminders
            SET fired_at_desktop = ?,
                is_pending = 1,
                client_mutation_id = ?,
                updated_at = ?
            WHERE id = ?
              AND is_deleted = 0
              AND is_completed = 0
              AND fired_at_desktop IS NULL
              AND COALESCE(snoozed_until, trigger_at) <= ?
            """.trimIndent()
        ).use { ps ->
            ps.setLong(1, nowEpochMs)
            ps.setString(2, mutId)
            ps.setLong(3, nowEpochMs)
            ps.setString(4, reminderId)
            ps.setLong(5, nowEpochMs)
            ps.executeUpdate() == 1
        }
    }

    suspend fun setReminderCompleted(reminderId: String, completed: Boolean) = mutex.withLock {
        val cur = querySingle("SELECT * FROM reminders WHERE id = ?", reminderId, ::readReminder) ?: return@withLock
        val now = System.currentTimeMillis()
        upsertReminderInternal(
            cur.copy(
                isCompleted = completed,
                isPending = true,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAtEpochMs = now,
            )
        )
    }

    suspend fun deleteReminder(reminderId: String) = mutex.withLock {
        val cur = querySingle("SELECT * FROM reminders WHERE id = ?", reminderId, ::readReminder) ?: return@withLock
        val now = System.currentTimeMillis()
        upsertReminderInternal(
            cur.copy(
                isDeleted = true,
                deletedAtEpochMs = now,
                isPending = true,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAtEpochMs = now,
            )
        )
    }

    suspend fun seedWelcomeNoteIfEmpty() = mutex.withLock {
        val count = conn.createStatement().use { st ->
            st.executeQuery("SELECT COUNT(*) FROM notes").use { rs ->
                if (rs.next()) rs.getInt(1) else 0
            }
        }
        if (count > 0) return@withLock
        val now = System.currentTimeMillis()
        val nb = SyncNotebookRecord(
            id = UUID.randomUUID().toString(),
            name = "Getting Started",
            coverColor = "#3654D1",
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertNotebookInternal(nb)
        val body = """
            # Welcome to Folio Notes Desktop

            Your offline-first Markdown notes, synced with Android via Supabase.

            - [ ] Sign in to sync with your phone
            - [ ] Try `#tags` and `[[wikilinks]]`
            - [ ] Add a reminder to this note

            #welcome #desktop
        """.trimIndent()
        val note = SyncNoteRecord(
            id = UUID.randomUUID().toString(),
            title = "Welcome to Folio Notes",
            contentMarkdown = body,
            excerpt = DesktopMarkdownUtils.generateExcerpt(body),
            isPinned = true,
            hasTodos = true,
            version = 1,
            baseVersion = 0,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertNoteInternal(note)
        replaceNoteNotebooksInternal(note.id, listOf(nb.id))
        reindexFtsInternal(note)
        reindexNoteTagsInternal(note, createMissingTagsAsPending = true)
    }

    override fun close() {
        conn.close()
    }

    // -------------------------------------------------------------------------
    // Internal SQL helpers (caller holds mutex)
    // -------------------------------------------------------------------------

    private fun getMeta(key: String): String? =
        conn.prepareStatement("SELECT value FROM sync_meta WHERE key = ?").use { ps ->
            ps.setString(1, key)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
        }

    private fun setMeta(key: String, value: String) {
        conn.prepareStatement(
            "INSERT INTO sync_meta (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value"
        ).use { ps ->
            ps.setString(1, key)
            ps.setString(2, value)
            ps.executeUpdate()
        }
    }

    private fun updateMutationId(table: String, id: String, mutationId: String) {
        conn.prepareStatement("UPDATE $table SET client_mutation_id = ? WHERE id = ?").use { ps ->
            ps.setString(1, mutationId)
            ps.setString(2, id)
            ps.executeUpdate()
        }
    }

    private fun getLocalCoverPathInternal(notebookId: String): String? =
        conn.prepareStatement("SELECT cover_image_path FROM notebooks WHERE id = ?").use { ps ->
            ps.setString(1, notebookId)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
        }

    private fun upsertNotebookInternal(r: SyncNotebookRecord, localCoverPath: String? = null) {
        conn.prepareStatement(
            """
            INSERT INTO notebooks (
                id, user_id, parent_id, name, cover_color, cover_image_path, cover_image_remote_path,
                icon, sort_order, is_deleted, deleted_at, version, base_version,
                client_mutation_id, is_pending, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                user_id = excluded.user_id,
                parent_id = excluded.parent_id,
                name = excluded.name,
                cover_color = excluded.cover_color,
                cover_image_path = excluded.cover_image_path,
                cover_image_remote_path = excluded.cover_image_remote_path,
                icon = excluded.icon,
                sort_order = excluded.sort_order,
                is_deleted = excluded.is_deleted,
                deleted_at = excluded.deleted_at,
                version = excluded.version,
                base_version = excluded.base_version,
                client_mutation_id = excluded.client_mutation_id,
                is_pending = excluded.is_pending,
                updated_at = excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, r.id)
            ps.setNullableString(2, r.userId)
            ps.setNullableString(3, r.parentId)
            ps.setString(4, r.name)
            ps.setString(5, r.coverColor)
            ps.setNullableString(6, localCoverPath)
            ps.setNullableString(7, r.coverImageRemotePath)
            ps.setString(8, r.icon)
            ps.setInt(9, r.sortOrder)
            ps.setInt(10, if (r.isDeleted) 1 else 0)
            ps.setNullableLong(11, r.deletedAtEpochMs)
            ps.setInt(12, r.version)
            ps.setInt(13, r.baseVersion)
            ps.setNullableString(14, r.clientMutationId)
            ps.setInt(15, if (r.isPending) 1 else 0)
            ps.setLong(16, r.createdAtEpochMs)
            ps.setLong(17, r.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    private fun upsertNoteInternal(r: SyncNoteRecord) {
        conn.prepareStatement(
            """
            INSERT INTO notes (
                id, user_id, title, content_markdown, excerpt,
                is_pinned, is_quick_access, has_todos, is_done, is_trashed, trashed_at,
                is_deleted, deleted_at, version, base_version,
                client_mutation_id, is_pending, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                user_id = excluded.user_id,
                title = excluded.title,
                content_markdown = excluded.content_markdown,
                excerpt = excluded.excerpt,
                is_pinned = excluded.is_pinned,
                is_quick_access = excluded.is_quick_access,
                has_todos = excluded.has_todos,
                is_done = excluded.is_done,
                is_trashed = excluded.is_trashed,
                trashed_at = excluded.trashed_at,
                is_deleted = excluded.is_deleted,
                deleted_at = excluded.deleted_at,
                version = excluded.version,
                base_version = excluded.base_version,
                client_mutation_id = excluded.client_mutation_id,
                is_pending = excluded.is_pending,
                updated_at = excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, r.id)
            ps.setNullableString(2, r.userId)
            ps.setString(3, r.title)
            ps.setString(4, r.contentMarkdown)
            ps.setString(5, r.excerpt)
            ps.setInt(6, if (r.isPinned) 1 else 0)
            ps.setInt(7, if (r.isQuickAccess) 1 else 0)
            ps.setInt(8, if (r.hasTodos) 1 else 0)
            ps.setInt(9, if (r.isDone) 1 else 0)
            ps.setInt(10, if (r.isTrashed) 1 else 0)
            ps.setNullableLong(11, r.trashedAtEpochMs)
            ps.setInt(12, if (r.isDeleted) 1 else 0)
            ps.setNullableLong(13, r.deletedAtEpochMs)
            ps.setInt(14, r.version)
            ps.setInt(15, r.baseVersion)
            ps.setNullableString(16, r.clientMutationId)
            ps.setInt(17, if (r.isPending) 1 else 0)
            ps.setLong(18, r.createdAtEpochMs)
            ps.setLong(19, r.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    private fun replaceNoteNotebooksInternal(noteId: String, notebookIds: List<String>) {
        conn.prepareStatement("DELETE FROM note_notebooks WHERE note_id = ?").use { ps ->
            ps.setString(1, noteId)
            ps.executeUpdate()
        }
        conn.prepareStatement("INSERT OR IGNORE INTO note_notebooks (note_id, notebook_id) VALUES (?, ?)").use { ps ->
            for (nbId in notebookIds.distinct()) {
                ps.setString(1, noteId)
                ps.setString(2, nbId)
                ps.executeUpdate()
            }
        }
    }

    private fun reindexFtsInternal(note: SyncNoteRecord) {
        conn.prepareStatement("DELETE FROM notes_fts WHERE note_id = ?").use { ps ->
            ps.setString(1, note.id)
            ps.executeUpdate()
        }
        if (!note.isDeleted) {
            conn.prepareStatement("INSERT INTO notes_fts (note_id, title, content_markdown) VALUES (?, ?, ?)").use { ps ->
                ps.setString(1, note.id)
                ps.setString(2, note.title)
                ps.setString(3, note.contentMarkdown)
                ps.executeUpdate()
            }
        }
    }

    private fun reindexNoteTagsInternal(note: SyncNoteRecord, createMissingTagsAsPending: Boolean) {
        conn.prepareStatement("DELETE FROM note_tags WHERE note_id = ?").use { ps ->
            ps.setString(1, note.id)
            ps.executeUpdate()
        }
        if (note.isDeleted) return
        val tagNames = DesktopMarkdownUtils.extractInlineTags(note.contentMarkdown)
        val now = System.currentTimeMillis()
        for (tagName in tagNames) {
            val existingId = conn.prepareStatement(
                "SELECT id FROM tags WHERE LOWER(name) = LOWER(?) AND is_deleted = 0 LIMIT 1"
            ).use { ps ->
                ps.setString(1, tagName)
                ps.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
            }
            val tagId = existingId ?: run {
                val newId = UUID.randomUUID().toString()
                upsertTagInternal(
                    SyncTagRecord(
                        id = newId,
                        userId = note.userId,
                        name = tagName,
                        version = 1,
                        baseVersion = 0,
                        clientMutationId = if (createMissingTagsAsPending) UUID.randomUUID().toString() else null,
                        isPending = createMissingTagsAsPending,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now,
                    )
                )
                newId
            }
            conn.prepareStatement("INSERT OR IGNORE INTO note_tags (note_id, tag_id) VALUES (?, ?)").use { ps ->
                ps.setString(1, note.id)
                ps.setString(2, tagId)
                ps.executeUpdate()
            }
        }
    }

    private fun upsertTagInternal(r: SyncTagRecord) {
        conn.prepareStatement(
            """
            INSERT INTO tags (
                id, user_id, name, is_hidden_in_sidebar, is_deleted, deleted_at,
                version, base_version, client_mutation_id, is_pending, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                user_id = excluded.user_id,
                name = excluded.name,
                is_hidden_in_sidebar = excluded.is_hidden_in_sidebar,
                is_deleted = excluded.is_deleted,
                deleted_at = excluded.deleted_at,
                version = excluded.version,
                base_version = excluded.base_version,
                client_mutation_id = excluded.client_mutation_id,
                is_pending = excluded.is_pending,
                updated_at = excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, r.id)
            ps.setNullableString(2, r.userId)
            ps.setString(3, r.name)
            ps.setInt(4, if (r.isHiddenInSidebar) 1 else 0)
            ps.setInt(5, if (r.isDeleted) 1 else 0)
            ps.setNullableLong(6, r.deletedAtEpochMs)
            ps.setInt(7, r.version)
            ps.setInt(8, r.baseVersion)
            ps.setNullableString(9, r.clientMutationId)
            ps.setInt(10, if (r.isPending) 1 else 0)
            ps.setLong(11, r.createdAtEpochMs)
            ps.setLong(12, r.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    private fun upsertReminderInternal(r: SyncReminderRecord) {
        conn.prepareStatement(
            """
            INSERT INTO reminders (
                id, user_id, note_id, title, trigger_at, is_completed,
                fired_at_android, fired_at_desktop, snoozed_until,
                is_deleted, deleted_at, version, base_version,
                client_mutation_id, is_pending, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                user_id = excluded.user_id,
                note_id = excluded.note_id,
                title = excluded.title,
                trigger_at = excluded.trigger_at,
                is_completed = excluded.is_completed,
                fired_at_android = excluded.fired_at_android,
                fired_at_desktop = excluded.fired_at_desktop,
                snoozed_until = excluded.snoozed_until,
                is_deleted = excluded.is_deleted,
                deleted_at = excluded.deleted_at,
                version = excluded.version,
                base_version = excluded.base_version,
                client_mutation_id = excluded.client_mutation_id,
                is_pending = excluded.is_pending,
                updated_at = excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, r.id)
            ps.setNullableString(2, r.userId)
            ps.setNullableString(3, r.noteId)
            ps.setString(4, r.title)
            ps.setLong(5, r.triggerAtEpochMs)
            ps.setInt(6, if (r.isCompleted) 1 else 0)
            ps.setNullableLong(7, r.firedAtAndroidEpochMs)
            ps.setNullableLong(8, r.firedAtDesktopEpochMs)
            ps.setNullableLong(9, r.snoozedUntilEpochMs)
            ps.setInt(10, if (r.isDeleted) 1 else 0)
            ps.setNullableLong(11, r.deletedAtEpochMs)
            ps.setInt(12, r.version)
            ps.setInt(13, r.baseVersion)
            ps.setNullableString(14, r.clientMutationId)
            ps.setInt(15, if (r.isPending) 1 else 0)
            ps.setLong(16, r.createdAtEpochMs)
            ps.setLong(17, r.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    private fun <T> queryList(sql: String, mapper: (ResultSet) -> T): List<T> {
        val list = mutableListOf<T>()
        conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs -> while (rs.next()) list += mapper(rs) }
        }
        return list
    }

    private fun <T> querySingle(sql: String, id: String, mapper: (ResultSet) -> T): T? =
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, id)
            ps.executeQuery().use { rs -> if (rs.next()) mapper(rs) else null }
        }

    private fun readNotebook(rs: ResultSet) = SyncNotebookRecord(
        id = rs.getString("id"),
        userId = rs.getString("user_id"),
        parentId = rs.getString("parent_id"),
        name = rs.getString("name"),
        coverColor = rs.getString("cover_color"),
        coverImageRemotePath = rs.getString("cover_image_remote_path"),
        icon = rs.getString("icon"),
        sortOrder = rs.getInt("sort_order"),
        isDeleted = rs.getInt("is_deleted") == 1,
        deletedAtEpochMs = rs.getNullableLong("deleted_at"),
        version = rs.getInt("version"),
        baseVersion = rs.getInt("base_version"),
        clientMutationId = rs.getString("client_mutation_id"),
        isPending = rs.getInt("is_pending") == 1,
        createdAtEpochMs = rs.getLong("created_at"),
        updatedAtEpochMs = rs.getLong("updated_at"),
    )


    private fun readNote(rs: ResultSet) = SyncNoteRecord(
        id = rs.getString("id"),
        userId = rs.getString("user_id"),
        title = rs.getString("title"),
        contentMarkdown = rs.getString("content_markdown"),
        excerpt = rs.getString("excerpt"),
        isPinned = rs.getInt("is_pinned") == 1,
        isQuickAccess = rs.getInt("is_quick_access") == 1,
        hasTodos = rs.getInt("has_todos") == 1,
        isDone = rs.getInt("is_done") == 1,
        isTrashed = rs.getInt("is_trashed") == 1,
        trashedAtEpochMs = rs.getNullableLong("trashed_at"),
        isDeleted = rs.getInt("is_deleted") == 1,
        deletedAtEpochMs = rs.getNullableLong("deleted_at"),
        version = rs.getInt("version"),
        baseVersion = rs.getInt("base_version"),
        clientMutationId = rs.getString("client_mutation_id"),
        isPending = rs.getInt("is_pending") == 1,
        createdAtEpochMs = rs.getLong("created_at"),
        updatedAtEpochMs = rs.getLong("updated_at"),
    )


    private fun readTag(rs: ResultSet) = SyncTagRecord(
        id = rs.getString("id"),
        userId = rs.getString("user_id"),
        name = rs.getString("name"),
        isHiddenInSidebar = rs.getInt("is_hidden_in_sidebar") == 1,
        isDeleted = rs.getInt("is_deleted") == 1,
        deletedAtEpochMs = rs.getNullableLong("deleted_at"),
        version = rs.getInt("version"),
        baseVersion = rs.getInt("base_version"),
        clientMutationId = rs.getString("client_mutation_id"),
        isPending = rs.getInt("is_pending") == 1,
        createdAtEpochMs = rs.getLong("created_at"),
        updatedAtEpochMs = rs.getLong("updated_at"),
    )


    private fun readReminder(rs: ResultSet) = SyncReminderRecord(
        id = rs.getString("id"),
        userId = rs.getString("user_id"),
        noteId = rs.getString("note_id"),
        title = rs.getString("title"),
        triggerAtEpochMs = rs.getLong("trigger_at"),
        isCompleted = rs.getInt("is_completed") == 1,
        firedAtAndroidEpochMs = rs.getNullableLong("fired_at_android"),
        firedAtDesktopEpochMs = rs.getNullableLong("fired_at_desktop"),
        snoozedUntilEpochMs = rs.getNullableLong("snoozed_until"),
        isDeleted = rs.getInt("is_deleted") == 1,
        deletedAtEpochMs = rs.getNullableLong("deleted_at"),
        version = rs.getInt("version"),
        baseVersion = rs.getInt("base_version"),
        clientMutationId = rs.getString("client_mutation_id"),
        isPending = rs.getInt("is_pending") == 1,
        createdAtEpochMs = rs.getLong("created_at"),
        updatedAtEpochMs = rs.getLong("updated_at"),
    )

    private fun upsertAttachmentInternal(r: SyncAttachmentRecord) {
        conn.prepareStatement(
            """
            INSERT INTO attachments (
                id, user_id, note_id, file_name, mime_type, size_bytes, sha256,
                local_path, storage_path, upload_state, upload_error,
                is_deleted, deleted_at, version, base_version,
                client_mutation_id, is_pending, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                user_id = excluded.user_id,
                note_id = excluded.note_id,
                file_name = excluded.file_name,
                mime_type = excluded.mime_type,
                size_bytes = excluded.size_bytes,
                sha256 = excluded.sha256,
                local_path = COALESCE(excluded.local_path, attachments.local_path),
                storage_path = COALESCE(excluded.storage_path, attachments.storage_path),
                upload_state = excluded.upload_state,
                upload_error = excluded.upload_error,
                is_deleted = excluded.is_deleted,
                deleted_at = excluded.deleted_at,
                version = excluded.version,
                base_version = excluded.base_version,
                client_mutation_id = excluded.client_mutation_id,
                is_pending = excluded.is_pending,
                updated_at = excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, r.id)
            ps.setNullableString(2, r.userId)
            ps.setNullableString(3, r.noteId)
            ps.setString(4, r.fileName)
            ps.setString(5, r.mimeType)
            ps.setLong(6, r.sizeBytes)
            ps.setString(7, r.sha256)
            ps.setNullableString(8, r.localPath)
            ps.setNullableString(9, r.storagePath)
            ps.setString(10, r.uploadState)
            ps.setNullableString(11, r.uploadError)
            ps.setInt(12, if (r.isDeleted) 1 else 0)
            ps.setNullableLong(13, r.deletedAtEpochMs)
            ps.setInt(14, r.version)
            ps.setInt(15, r.baseVersion)
            ps.setNullableString(16, r.clientMutationId)
            ps.setInt(17, if (r.isPending) 1 else 0)
            ps.setLong(18, r.createdAtEpochMs)
            ps.setLong(19, r.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    private fun readAttachment(rs: ResultSet) = SyncAttachmentRecord(
        id = rs.getString("id"),
        userId = rs.getString("user_id"),
        noteId = rs.getString("note_id"),
        fileName = rs.getString("file_name"),
        mimeType = rs.getString("mime_type"),
        sizeBytes = rs.getLong("size_bytes"),
        sha256 = rs.getString("sha256"),
        localPath = rs.getString("local_path"),
        storagePath = rs.getString("storage_path"),
        uploadState = rs.getString("upload_state"),
        uploadError = rs.getString("upload_error"),
        isDeleted = rs.getInt("is_deleted") == 1,
        deletedAtEpochMs = rs.getNullableLong("deleted_at"),
        version = rs.getInt("version"),
        baseVersion = rs.getInt("base_version"),
        clientMutationId = rs.getString("client_mutation_id"),
        isPending = rs.getInt("is_pending") == 1,
        createdAtEpochMs = rs.getLong("created_at"),
        updatedAtEpochMs = rs.getLong("updated_at"),
    )

    private fun PreparedStatement.setNullableString(idx: Int, value: String?) {
        if (value == null) setNull(idx, Types.VARCHAR) else setString(idx, value)
    }

    private fun PreparedStatement.setNullableLong(idx: Int, value: Long?) {
        if (value == null) setNull(idx, Types.BIGINT) else setLong(idx, value)
    }

    private fun ResultSet.getNullableLong(col: String): Long? {
        val v = getLong(col)
        return if (wasNull()) null else v
    }
}
