package com.personal.notes.sync

/**
 * Local persistence contract implemented by Android Room (Milestone 1) and
 * Linux Desktop SQLite (Milestone 2) so [SyncEngine] is 100% shared.
 */
interface SyncStore {
    suspend fun getBootstrapDone(): Boolean
    suspend fun setBootstrapDone(done: Boolean)

    suspend fun getLastChangeSeq(): Long
    suspend fun setLastChangeSeq(seq: Long)

    /**
     * Point 1: Mark ALL pre-existing local records (including those previously
     * marked SYNCED by LocalStubSyncGateway) as PENDING with baseVersion = 0.
     */
    suspend fun markAllLocalDataPendingForBootstrap(userId: String)

    suspend fun getPendingNotebooks(): List<SyncNotebookRecord>
    suspend fun getPendingNotes(): List<SyncNoteRecord>
    suspend fun getPendingTags(): List<SyncTagRecord>
    suspend fun getPendingReminders(): List<SyncReminderRecord>

    suspend fun getAllNotebooks(): List<SyncNotebookRecord>
    suspend fun getNotebookIdsForNote(noteId: String): List<String>

    suspend fun getLocalNotebook(id: String): SyncNotebookRecord?
    suspend fun getLocalNote(id: String): SyncNoteRecord?
    suspend fun getLocalTag(id: String): SyncTagRecord?
    suspend fun getLocalReminder(id: String): SyncReminderRecord?

    suspend fun saveNotebookMutationId(id: String, mutationId: String)
    suspend fun saveNoteMutationId(id: String, mutationId: String)
    suspend fun saveTagMutationId(id: String, mutationId: String)
    suspend fun saveReminderMutationId(id: String, mutationId: String)

    suspend fun upsertNotebookFromSync(record: SyncNotebookRecord, markPending: Boolean = false)
    suspend fun upsertNoteFromSync(
        record: SyncNoteRecord,
        notebookIds: List<String>? = null,
        markPending: Boolean = false,
    )
    suspend fun upsertTagFromSync(record: SyncTagRecord, markPending: Boolean = false)
    suspend fun upsertReminderFromSync(record: SyncReminderRecord, markPending: Boolean = false)

    /**
     * Remaps local tag references from [oldTagId] to [canonicalTag] and removes the duplicate row.
     */
    suspend fun remapTagToCanonical(oldTagId: String, canonicalTag: SyncTagRecord)

    suspend fun getLocalNotebookCoverPath(notebookId: String): String? = null
    suspend fun setLocalNotebookCoverPath(notebookId: String, localPath: String?) {}
    suspend fun saveDownloadedNotebookCover(notebookId: String, remotePath: String, bytes: ByteArray): String? = null

    suspend fun getPendingAttachments(): List<SyncAttachmentRecord> = emptyList()
    suspend fun getAllAttachments(): List<SyncAttachmentRecord> = emptyList()
    suspend fun getLocalAttachment(id: String): SyncAttachmentRecord? = null
    suspend fun saveAttachmentMutationId(id: String, mutationId: String) {}
    suspend fun setAttachmentUploadState(id: String, state: String, error: String? = null) {}
    suspend fun upsertAttachmentFromSync(record: SyncAttachmentRecord, markPending: Boolean = false) {}
    suspend fun saveDownloadedAttachment(attachmentId: String, remotePath: String, bytes: ByteArray): String? = null

    suspend fun <T> runInTransaction(block: suspend () -> T): T
}

interface SyncRemoteBackend {
    suspend fun pushNotebook(notebook: SyncNotebookRecord, mutationId: String): PushResult<SyncNotebookRecord>
    suspend fun pushNote(
        note: SyncNoteRecord,
        notebookIds: List<String>,
        mutationId: String,
    ): PushResult<SyncNoteRecord>
    suspend fun pushTag(tag: SyncTagRecord, mutationId: String): PushResult<SyncTagRecord>
    suspend fun pushReminder(reminder: SyncReminderRecord, mutationId: String): PushResult<SyncReminderRecord>
    suspend fun pushAttachment(attachment: SyncAttachmentRecord, mutationId: String): PushResult<SyncAttachmentRecord> =
        PushResult(PushStatus.APPLIED, attachment)
    suspend fun pullChanges(sinceSeq: Long, pageLimit: Int = 200): PullChangesPage

    suspend fun uploadCover(remotePath: String, bytes: ByteArray, contentType: String): Boolean = false
    suspend fun downloadCover(remotePath: String): ByteArray? = null
}
