package com.personal.notes.data.backup

import com.personal.notes.data.db.NotesDao
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteNotebookCrossRef
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class FolioBackupBundle(
    val formatVersion: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val notebooks: List<BackupNotebook> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val noteNotebooks: List<BackupNoteNotebook> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val reminders: List<BackupReminder> = emptyList(),
)

@Serializable
data class BackupNotebook(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val coverColor: String = "#3654D1",
    val coverImagePath: String? = null,
    val coverImageRemotePath: String? = null,
    val icon: String = "book",
    val sortOrder: Int = 0,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupNote(
    val id: String,
    val title: String,
    val contentMarkdown: String,
    val excerpt: String,
    val isPinned: Boolean,
    val isQuickAccess: Boolean,
    val hasTodos: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupNoteNotebook(
    val noteId: String,
    val notebookId: String,
    val createdAt: Long,
)

@Serializable
data class BackupTag(
    val id: String,
    val name: String,
    val isHiddenInSidebar: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupReminder(
    val id: String,
    val noteId: String? = null,
    val title: String,
    val triggerAt: Long,
    val isCompleted: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

data class RestoreSummary(
    val notebooksRestored: Int,
    val notesRestored: Int,
    val tagsRestored: Int,
    val remindersRestored: Int,
)

/**
 * Exports and restores complete Folio Notes backups outside `filesDir`
 * (via Android Storage Access Framework URIs or any external OutputStream/InputStream)
 * so backups survive app uninstall.
 */
object BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToStream(dao: NotesDao, output: OutputStream): FolioBackupBundle {
        val bundle = FolioBackupBundle(
            exportedAtEpochMs = System.currentTimeMillis(),
            notebooks = dao.getAllNotebooksIncludingDeleted().map {
                BackupNotebook(
                    id = it.id,
                    parentId = it.parentId,
                    name = it.name,
                    coverColor = it.coverColor,
                    coverImagePath = it.coverImagePath,
                    coverImageRemotePath = it.coverImageRemotePath,
                    icon = it.icon,
                    sortOrder = it.sortOrder,
                    isDeleted = it.isDeleted,
                    deletedAt = it.deletedAt,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            notes = dao.getAllNotesIncludingDeleted().map {
                BackupNote(
                    id = it.id,
                    title = it.title,
                    contentMarkdown = it.contentMarkdown,
                    excerpt = it.excerpt,
                    isPinned = it.isPinned,
                    isQuickAccess = it.isQuickAccess,
                    hasTodos = it.hasTodos,
                    isTrashed = it.isTrashed,
                    trashedAt = it.trashedAt,
                    isDeleted = it.isDeleted,
                    deletedAt = it.deletedAt,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            noteNotebooks = dao.getAllNoteNotebooksOnce().map {
                BackupNoteNotebook(it.noteId, it.notebookId, it.createdAt)
            },
            tags = dao.getAllTagsIncludingDeleted().map {
                BackupTag(
                    id = it.id,
                    name = it.name,
                    isHiddenInSidebar = it.isHiddenInSidebar,
                    isDeleted = it.isDeleted,
                    deletedAt = it.deletedAt,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            reminders = dao.getAllRemindersIncludingDeleted().map {
                BackupReminder(
                    id = it.id,
                    noteId = it.noteId,
                    title = it.title,
                    triggerAt = it.triggerAt,
                    isCompleted = it.isCompleted,
                    isDeleted = it.isDeleted,
                    deletedAt = it.deletedAt,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
        )
        output.write(json.encodeToString(bundle).toByteArray(Charsets.UTF_8))
        output.flush()
        return bundle
    }

    suspend fun restoreFromStream(
        dao: NotesDao,
        input: InputStream,
        onReindexNote: suspend (NoteEntity) -> Unit = {},
    ): RestoreSummary {
        val raw = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val bundle = json.decodeFromString<FolioBackupBundle>(raw)

        // Restore parents before children
        bundle.notebooks.forEach { nb ->
            dao.upsertNotebook(
                NotebookEntity(
                    id = nb.id,
                    parentId = nb.parentId,
                    name = nb.name,
                    coverColor = nb.coverColor,
                    coverImagePath = nb.coverImagePath,
                    coverImageRemotePath = nb.coverImageRemotePath,
                    icon = nb.icon,
                    sortOrder = nb.sortOrder,
                    isDeleted = nb.isDeleted,
                    deletedAt = nb.deletedAt,
                    syncStatus = SyncStatus.PENDING,
                    createdAt = nb.createdAt,
                    updatedAt = nb.updatedAt,
                ),
            )
        }

        bundle.tags.forEach { tag ->
            dao.upsertTag(
                TagEntity(
                    id = tag.id,
                    name = tag.name,
                    nameLower = tag.name.lowercase(),
                    isHiddenInSidebar = tag.isHiddenInSidebar,
                    isDeleted = tag.isDeleted,
                    deletedAt = tag.deletedAt,
                    syncStatus = SyncStatus.PENDING,
                    createdAt = tag.createdAt,
                    updatedAt = tag.updatedAt,
                ),
            )
        }

        val restoredNotes = bundle.notes.map { n ->
            NoteEntity(
                id = n.id,
                title = n.title,
                contentMarkdown = n.contentMarkdown,
                excerpt = n.excerpt,
                isPinned = n.isPinned,
                isQuickAccess = n.isQuickAccess,
                hasTodos = n.hasTodos,
                isTrashed = n.isTrashed,
                trashedAt = n.trashedAt,
                isDeleted = n.isDeleted,
                deletedAt = n.deletedAt,
                syncStatus = SyncStatus.PENDING,
                createdAt = n.createdAt,
                updatedAt = n.updatedAt,
            ).also { dao.upsertNote(it) }
        }

        bundle.noteNotebooks.forEach { link ->
            dao.insertNoteNotebook(NoteNotebookCrossRef(link.noteId, link.notebookId, link.createdAt))
        }

        bundle.reminders.forEach { r ->
            dao.upsertReminder(
                ReminderEntity(
                    id = r.id,
                    noteId = r.noteId,
                    title = r.title,
                    triggerAt = r.triggerAt,
                    isCompleted = r.isCompleted,
                    isDeleted = r.isDeleted,
                    deletedAt = r.deletedAt,
                    syncStatus = SyncStatus.PENDING,
                    createdAt = r.createdAt,
                    updatedAt = r.updatedAt,
                ),
            )
        }

        restoredNotes.filter { !it.isDeleted }.forEach { onReindexNote(it) }

        return RestoreSummary(
            notebooksRestored = bundle.notebooks.size,
            notesRestored = bundle.notes.size,
            tagsRestored = bundle.tags.size,
            remindersRestored = bundle.reminders.size,
        )
    }
}
