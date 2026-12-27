package com.personal.notes.sync

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Shared offline-first sync engine for Android and Linux Desktop.
 *
 * Guarantees:
 * 1. First real sync bootstraps all pre-existing local data (even if previously marked SYNCED by stub).
 * 2. Pulls via monotonic server-side change cursor (`sinceSeq`), never timestamp alone.
 * 3. Pushes are idempotent via persisted `clientMutationId` (safe against lost responses).
 * 4. Never silently overwrites: resolves conflicts cleanly for notes, notebooks, tags, and reminders.
 */
class SyncEngine(
    private val store: SyncStore,
    private val remote: SyncRemoteBackend,
    private val deviceLabel: String = "Android",
    private val pageLimit: Int = 200,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun sync(userId: String): SyncSummary {
        var pushed = 0
        var pulled = 0
        var conflicts = 0
        var bootstrapPerformed = false

        return try {
            // 1. Recover from LocalStubSyncGateway on first real sync
            if (!store.getBootstrapDone()) {
                store.runInTransaction {
                    store.markAllLocalDataPendingForBootstrap(userId)
                    store.setLastChangeSeq(0L)
                }
                bootstrapPerformed = true
            }

            // 1.5 Upload any existing or newly selected local notebook cover images
            uploadPendingNotebookCovers(userId)

            // 2. Push pending local changes (idempotent)
            val pushStats = pushAllPending(userId)
            pushed += pushStats.pushed
            conflicts += pushStats.conflicts

            // 3. Pull remote changes via monotonic server cursor (paginated)
            val pullStats = pullAllPages(userId)
            pulled += pullStats.pulled
            conflicts += pullStats.conflicts

            // 3.5 Download & cache any missing remote notebook covers for offline viewing
            downloadMissingNotebookCovers()

            // 4. If conflict resolution created new copies or merged rows, push them right away
            if (conflicts > 0 || hasAnyPending()) {
                val followUp = pushAllPending(userId)
                pushed += followUp.pushed
                conflicts += followUp.conflicts
            }

            if (bootstrapPerformed) {
                store.setBootstrapDone(true)
            }

            SyncSummary(
                pushedCount = pushed,
                pulledCount = pulled,
                conflictCount = conflicts,
                bootstrapPerformed = bootstrapPerformed,
            )
        } catch (e: Exception) {
            SyncSummary(
                pushedCount = pushed,
                pulledCount = pulled,
                conflictCount = conflicts,
                bootstrapPerformed = bootstrapPerformed,
                error = e.message ?: e::class.simpleName ?: "Sync failed",
            )
        }
    }

    private suspend fun hasAnyPending(): Boolean {
        return store.getPendingNotebooks().isNotEmpty() ||
            store.getPendingNotes().isNotEmpty() ||
            store.getPendingTags().isNotEmpty() ||
            store.getPendingReminders().isNotEmpty()
    }

    private suspend fun uploadPendingNotebookCovers(userId: String) {
        val activeNotebooks = store.getAllNotebooks().filter { !it.isDeleted }
        for (nb in activeNotebooks) {
            if (!nb.coverImageRemotePath.isNullOrBlank()) continue
            val localPath = store.getLocalNotebookCoverPath(nb.id) ?: continue
            val file = File(localPath)
            if (!file.exists() || !file.isFile) continue
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            if (bytes.isEmpty()) continue
            val remotePath = CoverStoragePaths.remoteCoverPath(userId, nb.id, bytes, file.name)
            val (_, mime) = CoverStoragePaths.detectImageExtensionAndMime(file.name, bytes)
            val uploaded = runCatching { remote.uploadCover(remotePath, bytes, mime) }.getOrDefault(false)
            if (uploaded) {
                store.upsertNotebookFromSync(
                    nb.copy(
                        userId = userId,
                        coverImageRemotePath = remotePath,
                        isPending = true,
                        clientMutationId = UUID.randomUUID().toString(),
                        updatedAtEpochMs = nowProvider(),
                    ),
                    markPending = true,
                )
            }
        }
    }

    private suspend fun downloadMissingNotebookCovers() {
        val activeNotebooks = store.getAllNotebooks().filter { !it.isDeleted }
        for (nb in activeNotebooks) {
            val remotePath = nb.coverImageRemotePath?.takeIf { it.isNotBlank() } ?: continue
            val localPath = store.getLocalNotebookCoverPath(nb.id)
            val expectedCacheName = CoverStoragePaths.cacheFileName(remotePath)
            val alreadyCached = if (!localPath.isNullOrBlank()) {
                val f = File(localPath)
                f.exists() && f.isFile && (
                    f.name == expectedCacheName ||
                        runCatching { remotePath.contains("_${CoverStoragePaths.sha256Short(f.readBytes())}.") }.getOrDefault(false)
                    )
            } else false
            if (alreadyCached) continue

            val bytes = runCatching { remote.downloadCover(remotePath) }.getOrNull() ?: continue
            if (bytes.isEmpty()) continue
            val savedPath = store.saveDownloadedNotebookCover(nb.id, remotePath, bytes)
            if (!savedPath.isNullOrBlank()) {
                store.setLocalNotebookCoverPath(nb.id, savedPath)
            }
        }
    }

    private data class PushStats(val pushed: Int, val conflicts: Int)
    private data class PullStats(val pulled: Int, val conflicts: Int)

    private suspend fun pushAllPending(userId: String): PushStats {
        var pushed = 0
        var conflicts = 0

        // Order matters: notebooks first (parents before children), then notes, tags, reminders
        val pendingNotebooks = sortNotebooksParentsFirst(store.getPendingNotebooks())
        for (nb in pendingNotebooks) {
            val mutationId = nb.clientMutationId ?: UUID.randomUUID().toString().also {
                store.saveNotebookMutationId(nb.id, it)
            }
            val res = remote.pushNotebook(nb.copy(userId = userId, clientMutationId = mutationId), mutationId)
            when (res.status) {
                PushStatus.APPLIED, PushStatus.ALREADY_APPLIED -> {
                    res.serverRow?.let { server ->
                        store.upsertNotebookFromSync(
                            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pushed++
                }
                PushStatus.CONFLICT -> {
                    val server = res.serverRow ?: continue
                    resolveNotebookConflict(local = nb, server = server, userId = userId)
                    conflicts++
                }
                PushStatus.MERGED_CANONICAL -> Unit
            }
        }

        val pendingNotes = store.getPendingNotes()
        for (note in pendingNotes) {
            val mutationId = note.clientMutationId ?: UUID.randomUUID().toString().also {
                store.saveNoteMutationId(note.id, it)
            }
            val nbIds = store.getNotebookIdsForNote(note.id)
            val res = remote.pushNote(note.copy(userId = userId, clientMutationId = mutationId), nbIds, mutationId)
            when (res.status) {
                PushStatus.APPLIED, PushStatus.ALREADY_APPLIED -> {
                    res.serverRow?.let { server ->
                        store.upsertNoteFromSync(
                            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
                            notebookIds = nbIds,
                            markPending = false,
                        )
                    }
                    pushed++
                }
                PushStatus.CONFLICT -> {
                    val server = res.serverRow ?: continue
                    resolveNoteConflict(local = note, localNotebookIds = nbIds, server = server, userId = userId)
                    conflicts++
                }
                PushStatus.MERGED_CANONICAL -> Unit
            }
        }

        val pendingTags = store.getPendingTags()
        for (tag in pendingTags) {
            val mutationId = tag.clientMutationId ?: UUID.randomUUID().toString().also {
                store.saveTagMutationId(tag.id, it)
            }
            val res = remote.pushTag(tag.copy(userId = userId, clientMutationId = mutationId), mutationId)
            when (res.status) {
                PushStatus.APPLIED, PushStatus.ALREADY_APPLIED -> {
                    res.serverRow?.let { server ->
                        store.upsertTagFromSync(
                            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pushed++
                }
                PushStatus.MERGED_CANONICAL -> {
                    val canonical = res.serverRow ?: continue
                    store.remapTagToCanonical(
                        oldTagId = tag.id,
                        canonicalTag = canonical.copy(
                            baseVersion = canonical.version,
                            isPending = false,
                            clientMutationId = null,
                        ),
                    )
                    pushed++
                }
                PushStatus.CONFLICT -> {
                    val server = res.serverRow ?: continue
                    resolveTagConflict(local = tag, server = server, userId = userId)
                    conflicts++
                }
            }
        }

        val pendingReminders = store.getPendingReminders()
        for (reminder in pendingReminders) {
            val mutationId = reminder.clientMutationId ?: UUID.randomUUID().toString().also {
                store.saveReminderMutationId(reminder.id, it)
            }
            val res = remote.pushReminder(
                reminder.copy(userId = userId, clientMutationId = mutationId),
                mutationId,
            )
            when (res.status) {
                PushStatus.APPLIED, PushStatus.ALREADY_APPLIED -> {
                    res.serverRow?.let { server ->
                        store.upsertReminderFromSync(
                            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pushed++
                }
                PushStatus.CONFLICT -> {
                    val server = res.serverRow ?: continue
                    resolveReminderConflict(local = reminder, server = server, userId = userId)
                    conflicts++
                }
                PushStatus.MERGED_CANONICAL -> Unit
            }
        }

        return PushStats(pushed = pushed, conflicts = conflicts)
    }

    private suspend fun pullAllPages(userId: String): PullStats {
        var pulled = 0
        var conflicts = 0
        var cursor = store.getLastChangeSeq()

        while (true) {
            val page = remote.pullChanges(sinceSeq = cursor, pageLimit = pageLimit)
            val linksByNote = page.noteNotebooks.groupBy { it.noteId }.mapValues { (_, v) -> v.map { it.notebookId } }

            store.runInTransaction {
                for (remoteNb in sortNotebooksParentsFirst(page.notebooks)) {
                    val local = store.getLocalNotebook(remoteNb.id)
                    if (local != null && local.isPending) {
                        if (local.baseVersion < remoteNb.version) {
                            resolveNotebookConflict(local = local, server = remoteNb, userId = userId)
                            conflicts++
                        }
                    } else {
                        store.upsertNotebookFromSync(
                            remoteNb.copy(baseVersion = remoteNb.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pulled++
                }

                for (remoteNote in page.notes) {
                    val local = store.getLocalNote(remoteNote.id)
                    val remoteNbIds = linksByNote[remoteNote.id]
                    if (local != null && local.isPending) {
                        if (local.baseVersion < remoteNote.version) {
                            val localNbIds = store.getNotebookIdsForNote(local.id)
                            resolveNoteConflict(
                                local = local,
                                localNotebookIds = localNbIds,
                                server = remoteNote,
                                userId = userId,
                                serverNotebookIds = remoteNbIds,
                            )
                            conflicts++
                        }
                    } else {
                        store.upsertNoteFromSync(
                            remoteNote.copy(baseVersion = remoteNote.version, isPending = false, clientMutationId = null),
                            notebookIds = remoteNbIds,
                            markPending = false,
                        )
                    }
                    pulled++
                }

                for (remoteTag in page.tags) {
                    val local = store.getLocalTag(remoteTag.id)
                    if (local != null && local.isPending) {
                        if (local.baseVersion < remoteTag.version) {
                            resolveTagConflict(local = local, server = remoteTag, userId = userId)
                            conflicts++
                        }
                    } else {
                        store.upsertTagFromSync(
                            remoteTag.copy(baseVersion = remoteTag.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pulled++
                }

                for (remoteRem in page.reminders) {
                    val local = store.getLocalReminder(remoteRem.id)
                    if (local != null && local.isPending) {
                        if (local.baseVersion < remoteRem.version) {
                            resolveReminderConflict(local = local, server = remoteRem, userId = userId)
                            conflicts++
                        }
                    } else {
                        store.upsertReminderFromSync(
                            remoteRem.copy(baseVersion = remoteRem.version, isPending = false, clientMutationId = null),
                            markPending = false,
                        )
                    }
                    pulled++
                }

                if (page.nextSeq > cursor) {
                    store.setLastChangeSeq(page.nextSeq)
                }
            }

            if (!page.hasMore || page.nextSeq <= cursor) {
                break
            }
            cursor = page.nextSeq
        }

        return PullStats(pulled = pulled, conflicts = conflicts)
    }

    // --- Conflict Resolvers (Point 4: Never silently overwrite) ---

    private suspend fun resolveNoteConflict(
        local: SyncNoteRecord,
        localNotebookIds: List<String>,
        server: SyncNoteRecord,
        userId: String,
        serverNotebookIds: List<String>? = null,
    ) {
        // 1. Accept server row on the original ID
        store.upsertNoteFromSync(
            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
            notebookIds = serverNotebookIds,
            markPending = false,
        )

        // 2. If local was a pure delete/trash while server edited it, server edit already won cleanly
        val localWasActiveEdit = !local.isDeleted && !local.isTrashed
        val contentDiffers = local.title != server.title || local.contentMarkdown != server.contentMarkdown
        val deleteVsEdit = (server.isDeleted || server.isTrashed) && localWasActiveEdit

        if (localWasActiveEdit && (contentDiffers || deleteVsEdit)) {
            val stamp = formatConflictStamp(nowProvider())
            val baseTitle = local.title.ifBlank { "Untitled" }
            val copyTitle = "$baseTitle (Conflict Copy - $deviceLabel $stamp)"
            val now = nowProvider()
            val conflictCopy = local.copy(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = copyTitle,
                isTrashed = false,
                trashedAtEpochMs = null,
                isDeleted = false,
                deletedAtEpochMs = null,
                version = 1,
                baseVersion = 0,
                clientMutationId = UUID.randomUUID().toString(),
                isPending = true,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            store.upsertNoteFromSync(conflictCopy, notebookIds = localNotebookIds, markPending = true)
        }
    }

    private suspend fun resolveNotebookConflict(
        local: SyncNotebookRecord,
        server: SyncNotebookRecord,
        userId: String,
    ) {
        // Delete vs. active edit: resurrect notebook so no notes are orphaned
        val resurrect = (server.isDeleted && !local.isDeleted) || (!server.isDeleted && local.isDeleted)
        val mergedDeleted = if (resurrect) false else server.isDeleted
        val mergedDeletedAt = if (mergedDeleted) server.deletedAtEpochMs ?: nowProvider() else null

        val mergedName = when {
            local.name.equals(server.name, ignoreCase = true) -> server.name
            local.isDeleted && !server.isDeleted -> server.name
            server.isDeleted && !local.isDeleted -> local.name
            server.name.contains(local.name, ignoreCase = true) -> server.name
            else -> "${server.name} / ${local.name}"
        }

        // Prevent circular parent conflicts by checking existing tree; fall back to server parent or root
        val allNotebooks = store.getAllNotebooks()
        val candidateParent = if (local.parentId != null && !wouldCycle(allNotebooks, server.id, local.parentId)) {
            if (server.parentId != null && server.parentId != local.parentId) server.parentId else local.parentId
        } else {
            server.parentId?.takeIf { !wouldCycle(allNotebooks, server.id, it) }
        }

        val merged = server.copy(
            userId = userId,
            name = mergedName,
            parentId = candidateParent,
            coverColor = if (!local.isDeleted) local.coverColor else server.coverColor,
            coverImageRemotePath = local.coverImageRemotePath ?: server.coverImageRemotePath,
            isDeleted = mergedDeleted,
            deletedAtEpochMs = mergedDeletedAt,
            version = server.version + 1,
            baseVersion = server.version,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            updatedAtEpochMs = nowProvider(),
        )
        store.upsertNotebookFromSync(merged, markPending = true)
    }

    private suspend fun resolveTagConflict(
        local: SyncTagRecord,
        server: SyncTagRecord,
        userId: String,
    ) {
        // Delete vs. active use: keep tag alive
        val mergedDeleted = if (server.isDeleted != local.isDeleted) false else server.isDeleted
        val merged = server.copy(
            userId = userId,
            name = if (!local.isDeleted) local.name else server.name,
            isHiddenInSidebar = server.isHiddenInSidebar && local.isHiddenInSidebar,
            isDeleted = mergedDeleted,
            deletedAtEpochMs = if (mergedDeleted) server.deletedAtEpochMs ?: nowProvider() else null,
            version = server.version + 1,
            baseVersion = server.version,
            clientMutationId = UUID.randomUUID().toString(),
            isPending = true,
            updatedAtEpochMs = nowProvider(),
        )
        store.upsertTagFromSync(merged, markPending = true)
    }

    private suspend fun resolveReminderConflict(
        local: SyncReminderRecord,
        server: SyncReminderRecord,
        userId: String,
    ) {
        val now = nowProvider()
        val localRescheduled = !local.isDeleted && !local.isCompleted && local.triggerAtEpochMs != server.triggerAtEpochMs

        // Case 1: Complete/Delete vs. Reschedule -> Reschedule wins on original or active copy
        if (localRescheduled && (server.isCompleted || server.isDeleted)) {
            val rescheduled = server.copy(
                userId = userId,
                title = local.title,
                triggerAtEpochMs = local.triggerAtEpochMs,
                isCompleted = false,
                firedAtAndroidEpochMs = null,
                firedAtDesktopEpochMs = null,
                isDeleted = false,
                deletedAtEpochMs = null,
                version = server.version + 1,
                baseVersion = server.version,
                clientMutationId = UUID.randomUUID().toString(),
                isPending = true,
                updatedAtEpochMs = now,
            )
            store.upsertReminderFromSync(rescheduled, markPending = true)
            return
        }

        // Case 2: Keep server reminder on original ID
        store.upsertReminderFromSync(
            server.copy(baseVersion = server.version, isPending = false, clientMutationId = null),
            markPending = false,
        )

        // Case 3: Active edit vs. active edit (or delete vs. edit) -> keep second reminder copy so no alert is missed
        val localWasActive = !local.isDeleted && !local.isCompleted
        val differs = local.title != server.title || local.triggerAtEpochMs != server.triggerAtEpochMs
        if (localWasActive && (differs || server.isDeleted)) {
            val conflictCopy = local.copy(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = "${local.title} (Conflict Copy)",
                isCompleted = false,
                isDeleted = false,
                deletedAtEpochMs = null,
                version = 1,
                baseVersion = 0,
                clientMutationId = UUID.randomUUID().toString(),
                isPending = true,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            store.upsertReminderFromSync(conflictCopy, markPending = true)
        }
    }

    private fun sortNotebooksParentsFirst(notebooks: List<SyncNotebookRecord>): List<SyncNotebookRecord> {
        val byId = notebooks.associateBy { it.id }
        val depthCache = mutableMapOf<String, Int>()
        fun depth(id: String, visited: MutableSet<String> = mutableSetOf()): Int {
            depthCache[id]?.let { return it }
            if (!visited.add(id)) return 0
            val parent = byId[id]?.parentId ?: return 0.also { depthCache[id] = 0 }
            val d = if (parent in byId) 1 + depth(parent, visited) else 0
            depthCache[id] = d
            return d
        }
        return notebooks.sortedBy { depth(it.id) }
    }

    private fun wouldCycle(
        allNotebooks: List<SyncNotebookRecord>,
        notebookId: String,
        proposedParentId: String?,
    ): Boolean {
        if (proposedParentId == null) return false
        if (proposedParentId == notebookId) return true
        val parentMap = allNotebooks.associate { it.id to it.parentId }
        var cursor: String? = proposedParentId
        val visited = mutableSetOf<String>()
        while (cursor != null) {
            if (cursor == notebookId) return true
            if (!visited.add(cursor)) return true
            cursor = parentMap[cursor]
        }
        return false
    }

    private fun formatConflictStamp(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(epochMs))
    }
}
