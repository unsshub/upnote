package com.personal.notes.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * Faithful in-memory simulation of the Postgres RPCs in `replica/schema.sql`:
 * - Monotonic server-side `seq` cursor (`sync_change_log`)
 * - Idempotent `sync_applied_mutations` table
 * - Optimistic concurrency (`base_version`) checks
 * - Canonical tag merge on `lower(name)` collision
 * - Fault injection (`dropNextResponseAfterCommit`) to test lost-response retries
 */
class InMemorySyncServer : SyncRemoteBackend {
    private data class ChangeEntry(val seq: Long, val entityType: String, val entityId: String)

    private val lock = Mutex()
    private var nextSeq = 0L
    private val changeLog = mutableListOf<ChangeEntry>()
    private val appliedMutations = mutableMapOf<String, Pair<String, Int>>() // mutationId -> (entityId, version)

    val notebooks = linkedMapOf<String, SyncNotebookRecord>()
    val notes = linkedMapOf<String, SyncNoteRecord>()
    val noteNotebooks = linkedMapOf<String, MutableSet<String>>() // noteId -> notebookIds
    val tags = linkedMapOf<String, SyncTagRecord>()
    val reminders = linkedMapOf<String, SyncReminderRecord>()
    val attachments = linkedMapOf<String, SyncAttachmentRecord>()
    val storageObjects = linkedMapOf<String, Pair<String, ByteArray>>() // remotePath -> (contentType, bytes)

    /** Optional userId for simulating Supabase Storage RLS folder isolation (`{userId}/...`). */
    var currentStorageUserId: String? = null

    /** If true, the next push commits on the server and then throws IOException to simulate a lost response. */
    var dropNextResponseAfterCommit: Boolean = false

    private fun logChange(entityType: String, entityId: String) {
        nextSeq += 1
        changeLog.add(ChangeEntry(nextSeq, entityType, entityId))
    }

    private fun maybeDropResponse() {
        if (dropNextResponseAfterCommit) {
            dropNextResponseAfterCommit = false
            throw IOException("Simulated network drop after server commit")
        }
    }

    override suspend fun pushNotebook(
        notebook: SyncNotebookRecord,
        mutationId: String,
    ): PushResult<SyncNotebookRecord> = lock.withLock {
        appliedMutations[mutationId]?.let { (id, _) ->
            return@withLock PushResult(PushStatus.ALREADY_APPLIED, notebooks[id])
        }
        val existing = notebooks[notebook.id]
        val saved = if (existing != null) {
            if (existing.version != notebook.baseVersion) {
                return@withLock PushResult(PushStatus.CONFLICT, existing)
            }
            notebook.copy(
                version = existing.version + 1,
                baseVersion = existing.version + 1,
                isPending = false,
                clientMutationId = null,
            )
        } else {
            notebook.copy(version = 1, baseVersion = 1, isPending = false, clientMutationId = null)
        }
        notebooks[saved.id] = saved
        appliedMutations[mutationId] = saved.id to saved.version
        logChange("notebook", saved.id)
        maybeDropResponse()
        return@withLock PushResult(PushStatus.APPLIED, saved)
    }

    override suspend fun pushNote(
        note: SyncNoteRecord,
        notebookIds: List<String>,
        mutationId: String,
    ): PushResult<SyncNoteRecord> = lock.withLock {
        appliedMutations[mutationId]?.let { (id, _) ->
            return@withLock PushResult(PushStatus.ALREADY_APPLIED, notes[id])
        }
        val existing = notes[note.id]
        val saved = if (existing != null) {
            if (existing.version != note.baseVersion) {
                return@withLock PushResult(PushStatus.CONFLICT, existing)
            }
            note.copy(
                version = existing.version + 1,
                baseVersion = existing.version + 1,
                isPending = false,
                clientMutationId = null,
            )
        } else {
            note.copy(version = 1, baseVersion = 1, isPending = false, clientMutationId = null)
        }
        notes[saved.id] = saved
        noteNotebooks[saved.id] = notebookIds.filter { it in notebooks }.toMutableSet()
        appliedMutations[mutationId] = saved.id to saved.version
        logChange("note", saved.id)
        maybeDropResponse()
        return@withLock PushResult(PushStatus.APPLIED, saved)
    }

    override suspend fun pushTag(
        tag: SyncTagRecord,
        mutationId: String,
    ): PushResult<SyncTagRecord> = lock.withLock {
        appliedMutations[mutationId]?.let { (id, _) ->
            return@withLock PushResult(PushStatus.ALREADY_APPLIED, tags[id])
        }
        val existing = tags[tag.id]
        if (existing != null) {
            if (existing.version != tag.baseVersion) {
                return@withLock PushResult(PushStatus.CONFLICT, existing)
            }
            val saved = tag.copy(
                version = existing.version + 1,
                baseVersion = existing.version + 1,
                isPending = false,
                clientMutationId = null,
            )
            tags[saved.id] = saved
            appliedMutations[mutationId] = saved.id to saved.version
            logChange("tag", saved.id)
            maybeDropResponse()
            return@withLock PushResult(PushStatus.APPLIED, saved)
        }
        val sameName = tags.values.firstOrNull { !it.isDeleted && it.name.equals(tag.name, ignoreCase = true) }
        if (sameName != null) {
            appliedMutations[mutationId] = sameName.id to sameName.version
            maybeDropResponse()
            return@withLock PushResult(PushStatus.MERGED_CANONICAL, sameName)
        }
        val saved = tag.copy(version = 1, baseVersion = 1, isPending = false, clientMutationId = null)
        tags[saved.id] = saved
        appliedMutations[mutationId] = saved.id to saved.version
        logChange("tag", saved.id)
        maybeDropResponse()
        return@withLock PushResult(PushStatus.APPLIED, saved)
    }

    override suspend fun pushReminder(
        reminder: SyncReminderRecord,
        mutationId: String,
    ): PushResult<SyncReminderRecord> = lock.withLock {
        appliedMutations[mutationId]?.let { (id, _) ->
            return@withLock PushResult(PushStatus.ALREADY_APPLIED, reminders[id])
        }
        val existing = reminders[reminder.id]
        val saved = if (existing != null) {
            if (existing.version != reminder.baseVersion) {
                return@withLock PushResult(PushStatus.CONFLICT, existing)
            }
            reminder.copy(
                firedAtAndroidEpochMs = reminder.firedAtAndroidEpochMs ?: existing.firedAtAndroidEpochMs,
                firedAtDesktopEpochMs = reminder.firedAtDesktopEpochMs ?: existing.firedAtDesktopEpochMs,
                version = existing.version + 1,
                baseVersion = existing.version + 1,
                isPending = false,
                clientMutationId = null,
            )
        } else {
            reminder.copy(version = 1, baseVersion = 1, isPending = false, clientMutationId = null)
        }
        reminders[saved.id] = saved
        appliedMutations[mutationId] = saved.id to saved.version
        logChange("reminder", saved.id)
        maybeDropResponse()
        return@withLock PushResult(PushStatus.APPLIED, saved)
    }

    override suspend fun pushAttachment(
        attachment: SyncAttachmentRecord,
        mutationId: String,
    ): PushResult<SyncAttachmentRecord> = lock.withLock {
        appliedMutations[mutationId]?.let { (id, _) ->
            return@withLock PushResult(PushStatus.ALREADY_APPLIED, attachments[id])
        }
        val existing = attachments[attachment.id]
        val saved = if (existing != null) {
            if (existing.version != attachment.baseVersion) {
                return@withLock PushResult(PushStatus.CONFLICT, existing)
            }
            attachment.copy(version = existing.version + 1, baseVersion = existing.version + 1, isPending = false, clientMutationId = null, uploadState = "SYNCED")
        } else {
            attachment.copy(version = 1, baseVersion = 1, isPending = false, clientMutationId = null, uploadState = "SYNCED")
        }
        attachments[saved.id] = saved
        appliedMutations[mutationId] = saved.id to saved.version
        logChange("attachment", saved.id)
        maybeDropResponse()
        return@withLock PushResult(PushStatus.APPLIED, saved)
    }

    override suspend fun pullChanges(sinceSeq: Long, pageLimit: Int): PullChangesPage = lock.withLock {
        val clamped = pageLimit.coerceIn(1, 1000)
        val matching = changeLog.filter { it.seq > sinceSeq }
        val hasMore = matching.size > clamped
        val bounded = matching.take(clamped)
        val maxSeq = bounded.maxOfOrNull { it.seq } ?: sinceSeq

        val nbIds = bounded.filter { it.entityType == "notebook" }.map { it.entityId }.toSet()
        val noteIds = bounded.filter { it.entityType == "note" }.map { it.entityId }.toSet()
        val tagIds = bounded.filter { it.entityType == "tag" }.map { it.entityId }.toSet()
        val remIds = bounded.filter { it.entityType == "reminder" }.map { it.entityId }.toSet()
        val attIds = bounded.filter { it.entityType == "attachment" }.map { it.entityId }.toSet()

        val links = noteIds.flatMap { nId ->
            noteNotebooks[nId].orEmpty().map { nbId -> SyncNoteNotebookLink(nId, nbId) }
        }

        return@withLock PullChangesPage(
            nextSeq = maxSeq,
            hasMore = hasMore,
            notebooks = nbIds.mapNotNull { notebooks[it] },
            notes = noteIds.mapNotNull { notes[it] },
            noteNotebooks = links,
            tags = tagIds.mapNotNull { tags[it] },
            reminders = remIds.mapNotNull { reminders[it] },
            attachments = attIds.mapNotNull { attachments[it] },
        )
    }

    override suspend fun uploadCover(remotePath: String, bytes: ByteArray, contentType: String): Boolean = lock.withLock {
        val clean = remotePath.trimStart('/')
        val activeUser = currentStorageUserId
        if (activeUser != null && !clean.startsWith("$activeUser/")) {
            throw IOException("Storage RLS denied upload to $clean for user $activeUser")
        }
        storageObjects[clean] = contentType to bytes.copyOf()
        true
    }

    override suspend fun downloadCover(remotePath: String): ByteArray? = lock.withLock {
        val clean = remotePath.trimStart('/')
        val activeUser = currentStorageUserId
        if (activeUser != null && !clean.startsWith("$activeUser/")) {
            throw IOException("Storage RLS denied download of $clean for user $activeUser")
        }
        storageObjects[clean]?.second?.copyOf()
    }
}
