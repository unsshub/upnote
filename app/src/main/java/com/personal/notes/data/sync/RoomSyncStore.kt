package com.personal.notes.data.sync

import androidx.room.withTransaction
import com.personal.notes.data.db.NotesDao
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteTagCrossRef
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagEntity
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.sync.CoverStoragePaths
import com.personal.notes.sync.SyncAttachmentRecord
import com.personal.notes.sync.SyncNoteRecord
import com.personal.notes.sync.SyncNotebookRecord
import com.personal.notes.sync.SyncReminderRecord
import com.personal.notes.sync.SyncStore
import com.personal.notes.sync.SyncTagRecord
import java.io.File

class RoomSyncStore(
    private val database: NotesDatabase?,
    private val dao: NotesDao,
    private val prefs: PreferencesRepository,
    private val onNoteApplied: suspend (NoteEntity) -> Unit = {},
    private val coversDir: File? = null,
    private val attachmentsDir: File? = null,
    private val onAttachmentUploadStateChanged: (String, String, String?) -> Unit = { _, _, _ -> },
) : SyncStore {

    override suspend fun getBootstrapDone(): Boolean = prefs.getRealSyncBootstrapDone()
    override suspend fun setBootstrapDone(done: Boolean) = prefs.setRealSyncBootstrapDone(done)

    override suspend fun getLastChangeSeq(): Long = prefs.getLastChangeSeq()
    override suspend fun setLastChangeSeq(seq: Long) = prefs.setLastChangeSeq(seq)

    override suspend fun markAllLocalDataPendingForBootstrap(userId: String) {
        dao.markAllNotebooksPendingForBootstrap(userId)
        dao.markAllNotesPendingForBootstrap(userId)
        dao.markAllTagsPendingForBootstrap(userId)
        dao.markAllRemindersPendingForBootstrap(userId)
        dao.markAllAttachmentsPendingForBootstrap(userId)
    }

    override suspend fun getPendingNotebooks(): List<SyncNotebookRecord> =
        dao.getPendingNotebooks().map { it.toSyncRecord() }

    override suspend fun getPendingNotes(): List<SyncNoteRecord> =
        dao.getPendingNotes().map { it.toSyncRecord() }

    override suspend fun getPendingTags(): List<SyncTagRecord> =
        dao.getPendingTags().map { it.toSyncRecord() }

    override suspend fun getPendingReminders(): List<SyncReminderRecord> =
        dao.getPendingReminders().map { it.toSyncRecord() }

    override suspend fun getAllNotebooks(): List<SyncNotebookRecord> =
        dao.getAllNotebooksIncludingDeleted().map { it.toSyncRecord() }

    override suspend fun getNotebookIdsForNote(noteId: String): List<String> =
        dao.getNotebookIdsForNote(noteId)

    override suspend fun getLocalNotebook(id: String): SyncNotebookRecord? =
        dao.getNotebookById(id)?.toSyncRecord()

    override suspend fun getLocalNote(id: String): SyncNoteRecord? =
        dao.getNoteById(id)?.toSyncRecord()

    override suspend fun getLocalTag(id: String): SyncTagRecord? =
        dao.getTagById(id)?.toSyncRecord()

    override suspend fun getLocalReminder(id: String): SyncReminderRecord? =
        dao.getReminderById(id)?.toSyncRecord()

    override suspend fun saveNotebookMutationId(id: String, mutationId: String) =
        dao.saveNotebookMutationId(id, mutationId)

    override suspend fun saveNoteMutationId(id: String, mutationId: String) =
        dao.saveNoteMutationId(id, mutationId)

    override suspend fun saveTagMutationId(id: String, mutationId: String) =
        dao.saveTagMutationId(id, mutationId)

    override suspend fun saveReminderMutationId(id: String, mutationId: String) =
        dao.saveReminderMutationId(id, mutationId)

    override suspend fun upsertNotebookFromSync(record: SyncNotebookRecord, markPending: Boolean) {
        val existing = dao.getNotebookById(record.id)
        // If another device removed a previously-synced cover, clear the DB link without deleting local files.
        val resolvedLocalCoverPath = if (
            record.coverImageRemotePath == null &&
            existing?.coverImageRemotePath != null &&
            !markPending
        ) {
            null
        } else {
            existing?.coverImagePath
        }
        dao.upsertNotebook(
            NotebookEntity(
                id = record.id,
                userId = record.userId,
                parentId = record.parentId,
                name = record.name,
                coverColor = record.coverColor,
                coverImagePath = resolvedLocalCoverPath,
                coverImageRemotePath = record.coverImageRemotePath,
                icon = record.icon,
                sortOrder = record.sortOrder,
                isDeleted = record.isDeleted,
                deletedAt = record.deletedAtEpochMs,
                syncStatus = if (markPending) SyncStatus.PENDING else SyncStatus.SYNCED,
                version = record.version,
                baseVersion = record.baseVersion,
                clientMutationId = if (markPending) record.clientMutationId else null,
                createdAt = record.createdAtEpochMs,
                updatedAt = record.updatedAtEpochMs,
            ),
        )
    }

    override suspend fun upsertNoteFromSync(
        record: SyncNoteRecord,
        notebookIds: List<String>?,
        markPending: Boolean,
    ) {
        val entity = NoteEntity(
            id = record.id,
            userId = record.userId,
            title = record.title,
            contentMarkdown = record.contentMarkdown,
            excerpt = record.excerpt,
            isPinned = record.isPinned,
            isQuickAccess = record.isQuickAccess,
            hasTodos = record.hasTodos,
            isDone = record.isDone,
            isTrashed = record.isTrashed,
            trashedAt = record.trashedAtEpochMs,
            isDeleted = record.isDeleted,
            deletedAt = record.deletedAtEpochMs,
            syncStatus = if (markPending) SyncStatus.PENDING else SyncStatus.SYNCED,
            version = record.version,
            baseVersion = record.baseVersion,
            clientMutationId = if (markPending) record.clientMutationId else null,
            createdAt = record.createdAtEpochMs,
            updatedAt = record.updatedAtEpochMs,
        )
        dao.upsertNote(entity)
        if (notebookIds != null) {
            val validNotebookIds = notebookIds.filter { dao.getNotebookById(it) != null }.toSet()
            dao.replaceNotebooksForNote(entity.id, validNotebookIds)
        }
        if (!entity.isDeleted) {
            onNoteApplied(entity)
        }
    }

    override suspend fun upsertTagFromSync(record: SyncTagRecord, markPending: Boolean) {
        dao.upsertTag(
            TagEntity(
                id = record.id,
                userId = record.userId,
                name = record.name,
                nameLower = record.name.lowercase(),
                isHiddenInSidebar = record.isHiddenInSidebar,
                isDeleted = record.isDeleted,
                deletedAt = record.deletedAtEpochMs,
                syncStatus = if (markPending) SyncStatus.PENDING else SyncStatus.SYNCED,
                version = record.version,
                baseVersion = record.baseVersion,
                clientMutationId = if (markPending) record.clientMutationId else null,
                createdAt = record.createdAtEpochMs,
                updatedAt = record.updatedAtEpochMs,
            ),
        )
    }

    override suspend fun upsertReminderFromSync(record: SyncReminderRecord, markPending: Boolean) {
        dao.upsertReminder(
            ReminderEntity(
                id = record.id,
                userId = record.userId,
                noteId = record.noteId,
                title = record.title,
                triggerAt = record.triggerAtEpochMs,
                isCompleted = record.isCompleted,
                firedAtAndroid = record.firedAtAndroidEpochMs,
                firedAtDesktop = record.firedAtDesktopEpochMs,
                snoozedUntil = record.snoozedUntilEpochMs,
                isDeleted = record.isDeleted,
                deletedAt = record.deletedAtEpochMs,
                syncStatus = if (markPending) SyncStatus.PENDING else SyncStatus.SYNCED,
                version = record.version,
                baseVersion = record.baseVersion,
                clientMutationId = if (markPending) record.clientMutationId else null,
                createdAt = record.createdAtEpochMs,
                updatedAt = record.updatedAtEpochMs,
            ),
        )
    }

    override suspend fun remapTagToCanonical(oldTagId: String, canonicalTag: SyncTagRecord) {
        val affectedNoteIds = dao.getNoteIdsForTag(oldTagId)
        dao.clearNotesForTag(oldTagId)
        dao.hardDeleteTagById(oldTagId)
        upsertTagFromSync(canonicalTag, markPending = false)
        affectedNoteIds.forEach { nId ->
            dao.insertNoteTag(NoteTagCrossRef(noteId = nId, tagId = canonicalTag.id))
        }
    }

    override suspend fun getLocalNotebookCoverPath(notebookId: String): String? =
        dao.getNotebookById(notebookId)?.coverImagePath

    override suspend fun setLocalNotebookCoverPath(notebookId: String, localPath: String?) {
        val existing = dao.getNotebookById(notebookId) ?: return
        if (existing.coverImagePath == localPath) return
        dao.upsertNotebook(existing.copy(coverImagePath = localPath))
    }

    override suspend fun saveDownloadedNotebookCover(
        notebookId: String,
        remotePath: String,
        bytes: ByteArray,
    ): String? {
        val dir = coversDir ?: return null
        dir.mkdirs()
        val dest = File(dir, CoverStoragePaths.cacheFileName(remotePath))
        if (!dest.exists()) {
            dest.writeBytes(bytes)
        }
        return dest.absolutePath
    }

    override suspend fun getPendingAttachments(): List<SyncAttachmentRecord> =
        dao.getPendingAttachments().map { it.toSyncRecord() }

    override suspend fun getAllAttachments(): List<SyncAttachmentRecord> =
        dao.getAllAttachmentsIncludingDeleted().map { it.toSyncRecord() }

    override suspend fun getLocalAttachment(id: String): SyncAttachmentRecord? =
        dao.getAttachmentById(id)?.toSyncRecord()

    override suspend fun saveAttachmentMutationId(id: String, mutationId: String) =
        dao.saveAttachmentMutationId(id, mutationId)

    override suspend fun setAttachmentUploadState(id: String, state: String, error: String?) {
        onAttachmentUploadStateChanged(id, state, error)
    }

    override suspend fun upsertAttachmentFromSync(record: SyncAttachmentRecord, markPending: Boolean) {
        val existing = dao.getAttachmentById(record.id)
        dao.upsertAttachment(
            AttachmentEntity(
                id = record.id,
                userId = record.userId ?: existing?.userId,
                noteId = record.noteId ?: existing?.noteId,
                fileName = record.fileName,
                mimeType = record.mimeType,
                sizeBytes = record.sizeBytes,
                sha256 = record.sha256,
                localPath = record.localPath ?: existing?.localPath,
                storagePath = record.storagePath ?: existing?.storagePath,
                isDeleted = record.isDeleted,
                deletedAt = record.deletedAtEpochMs,
                syncStatus = if (markPending) SyncStatus.PENDING else SyncStatus.SYNCED,
                version = record.version,
                baseVersion = record.baseVersion,
                clientMutationId = if (markPending) record.clientMutationId else null,
                createdAt = record.createdAtEpochMs,
                updatedAt = record.updatedAtEpochMs,
            ),
        )
        onAttachmentUploadStateChanged(record.id, if (markPending) record.uploadState else "SYNCED", record.uploadError)
    }

    override suspend fun saveDownloadedAttachment(
        attachmentId: String,
        remotePath: String,
        bytes: ByteArray,
    ): String? {
        val dir = attachmentsDir ?: coversDir?.parentFile?.resolve("attachments") ?: return null
        dir.mkdirs()
        val dest = File(dir, CoverStoragePaths.cacheFileName(remotePath))
        if (!dest.exists()) {
            dest.writeBytes(bytes)
        }
        return dest.absolutePath
    }

    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
        return if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    private fun NotebookEntity.toSyncRecord() = SyncNotebookRecord(
        id = id,
        userId = userId,
        parentId = parentId,
        name = name,
        coverColor = coverColor,
        coverImageRemotePath = coverImageRemotePath,
        icon = icon,
        sortOrder = sortOrder,
        isDeleted = isDeleted,
        deletedAtEpochMs = deletedAt,
        version = version,
        baseVersion = baseVersion,
        clientMutationId = clientMutationId,
        isPending = syncStatus != SyncStatus.SYNCED,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )

    private fun NoteEntity.toSyncRecord() = SyncNoteRecord(
        id = id,
        userId = userId,
        title = title,
        contentMarkdown = contentMarkdown,
        excerpt = excerpt,
        isPinned = isPinned,
        isQuickAccess = isQuickAccess,
        hasTodos = hasTodos,
        isDone = isDone,
        isTrashed = isTrashed,
        trashedAtEpochMs = trashedAt,
        isDeleted = isDeleted,
        deletedAtEpochMs = deletedAt,
        version = version,
        baseVersion = baseVersion,
        clientMutationId = clientMutationId,
        isPending = syncStatus != SyncStatus.SYNCED,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )

    private fun TagEntity.toSyncRecord() = SyncTagRecord(
        id = id,
        userId = userId,
        name = name,
        isHiddenInSidebar = isHiddenInSidebar,
        isDeleted = isDeleted,
        deletedAtEpochMs = deletedAt,
        version = version,
        baseVersion = baseVersion,
        clientMutationId = clientMutationId,
        isPending = syncStatus != SyncStatus.SYNCED,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )

    private fun ReminderEntity.toSyncRecord() = SyncReminderRecord(
        id = id,
        userId = userId,
        noteId = noteId,
        title = title,
        triggerAtEpochMs = triggerAt,
        isCompleted = isCompleted,
        firedAtAndroidEpochMs = firedAtAndroid,
        firedAtDesktopEpochMs = firedAtDesktop,
        snoozedUntilEpochMs = snoozedUntil,
        isDeleted = isDeleted,
        deletedAtEpochMs = deletedAt,
        version = version,
        baseVersion = baseVersion,
        clientMutationId = clientMutationId,
        isPending = syncStatus != SyncStatus.SYNCED,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )

    private fun AttachmentEntity.toSyncRecord() = SyncAttachmentRecord(
        id = id,
        userId = userId,
        noteId = noteId,
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        storagePath = storagePath,
        localPath = localPath,
        uploadState = if (syncStatus == SyncStatus.SYNCED) "SYNCED" else "PENDING",
        isDeleted = isDeleted,
        deletedAtEpochMs = deletedAt,
        version = version,
        baseVersion = baseVersion,
        clientMutationId = clientMutationId,
        isPending = syncStatus != SyncStatus.SYNCED,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )
}
