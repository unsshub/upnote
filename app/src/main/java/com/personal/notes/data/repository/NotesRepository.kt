package com.personal.notes.data.repository

import com.personal.notes.data.attachments.ProcessedImageFile
import com.personal.notes.data.backup.BackupManager
import com.personal.notes.data.backup.FolioBackupBundle
import com.personal.notes.data.backup.RestoreSummary
import com.personal.notes.data.db.NotesDao
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NoteLinkCrossRef
import com.personal.notes.data.model.NoteNotebookCrossRef
import com.personal.notes.data.model.NoteTagCrossRef
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagEntity
import com.personal.notes.data.parser.MarkdownParser
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.sync.RoomSyncStore
import com.personal.notes.sync.SupabaseHttpSyncBackend
import com.personal.notes.sync.SyncEngine
import com.personal.notes.sync.SyncRemoteBackend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class SyncResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val conflictsCount: Int,
    val error: String? = null,
)

interface CloudSyncGateway {
    suspend fun syncPendingNotes(email: String, pendingNotes: List<NoteEntity>): SyncResult
}

/**
 * Local-ready gateway stub so every screen and WorkManager job works end-to-end
 * before live Supabase credentials are wired in during /replica-backend.
 */
class LocalStubSyncGateway : CloudSyncGateway {
    override suspend fun syncPendingNotes(email: String, pendingNotes: List<NoteEntity>): SyncResult {
        return SyncResult(pushedCount = pendingNotes.size, pulledCount = 0, conflictsCount = 0)
    }
}

class NotesRepository(
    private val dao: NotesDao,
    val preferencesRepository: PreferencesRepository,
    private val syncGateway: CloudSyncGateway = LocalStubSyncGateway(),
    private val database: NotesDatabase? = null,
    private val remoteSyncBackend: SyncRemoteBackend? = null,
    private val deviceLabel: String = "Android",
    private val coversDir: java.io.File? = null,
) {

    var onLocalMutation: (() -> Unit)? = null
    var onAuthChanged: ((Boolean) -> Unit)? = null

    private val syncMutex = Mutex()
    @Volatile
    private var trailingSyncRequested = false

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _attachmentUploadStates = MutableStateFlow<Map<String, Pair<String, String?>>>(emptyMap())
    val attachmentUploadStates: StateFlow<Map<String, Pair<String, String?>>> = _attachmentUploadStates.asStateFlow()

    private fun notifyLocalMutation() {
        onLocalMutation?.invoke()
    }

    private val syncEngine: SyncEngine? by lazy {
        val remote = remoteSyncBackend ?: return@lazy null
        SyncEngine(
            store = RoomSyncStore(
                database = database,
                dao = dao,
                prefs = preferencesRepository,
                onNoteApplied = { reindexDerivedRelations(it) },
                coversDir = coversDir,
                attachmentsDir = coversDir?.parentFile?.resolve("attachments"),
                onAttachmentUploadStateChanged = { id, state, err ->
                    _attachmentUploadStates.value = _attachmentUploadStates.value + (id to (state to err))
                },
            ),
            remote = remote,
            deviceLabel = deviceLabel,
        )
    }

    fun observeNotes(scope: NoteFilterScope): Flow<List<NoteEntity>> = when (scope) {
        NoteFilterScope.AllNotes -> dao.observeAllActiveNotes()
        NoteFilterScope.Uncategorized -> dao.observeUncategorizedNotes()
        NoteFilterScope.ToDo -> dao.observeTodoNotes()
        NoteFilterScope.Unsynced -> dao.observeUnsyncedNotes()
        NoteFilterScope.QuickAccess -> dao.observeQuickAccessNotes()
        is NoteFilterScope.Notebook -> dao.observeNotesInNotebook(scope.notebookId)
        is NoteFilterScope.Tag -> dao.observeNotesWithTag(scope.tagId)
    }

    fun observeTrashedNotes(): Flow<List<NoteEntity>> = dao.observeTrashedNotes()
    fun observeQuickAccessNotes(): Flow<List<NoteEntity>> = dao.observeQuickAccessNotes()
    fun observeNotebooks(): Flow<List<NotebookEntity>> = dao.observeNotebooks()
    fun observeTags(): Flow<List<TagEntity>> = dao.observeTags()
    fun observeAllNoteNotebooks(): Flow<List<NoteNotebookCrossRef>> = dao.observeAllNoteNotebooks()
    fun observeAllNoteTags(): Flow<List<NoteTagCrossRef>> = dao.observeAllNoteTags()
    fun observeNoteById(noteId: String): Flow<NoteEntity?> = dao.observeNoteById(noteId)
    fun observeNotebookIdsForNote(noteId: String): Flow<List<String>> = dao.observeNotebookIdsForNote(noteId)
    fun observeBacklinks(noteId: String): Flow<List<NoteEntity>> = dao.observeBacklinks(noteId)
    fun observeRemindersForNote(noteId: String): Flow<List<ReminderEntity>> = dao.observeRemindersForNote(noteId)
    fun observeAllActiveAttachments(): Flow<List<AttachmentEntity>> = dao.observeAllActiveAttachments()
    fun observeAttachmentsForNote(noteId: String): Flow<List<AttachmentEntity>> = dao.observeAttachmentsForNote(noteId)

    suspend fun createImageAttachment(
        noteId: String,
        processed: ProcessedImageFile,
    ): AttachmentEntity {
        val now = System.currentTimeMillis()
        val session = preferencesRepository.getSupabaseSession()
        val entity = AttachmentEntity(
            id = UUID.randomUUID().toString(),
            userId = session?.userId,
            noteId = noteId,
            fileName = processed.fileName,
            mimeType = processed.mimeType,
            sizeBytes = processed.sizeBytes,
            sha256 = processed.sha256,
            localPath = processed.file.absolutePath,
            storagePath = null,
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertAttachment(entity)
        _attachmentUploadStates.value = _attachmentUploadStates.value + (entity.id to ("PENDING" to null))
        notifyLocalMutation()
        return entity
    }

    suspend fun softDeleteAttachment(attachmentId: String) {
        dao.softDeleteAttachment(attachmentId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun restoreAttachment(attachmentId: String) {
        dao.restoreAttachment(attachmentId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun getAttachmentById(attachmentId: String): AttachmentEntity? = dao.getAttachmentById(attachmentId)
    fun observeActiveReminders(): Flow<List<ReminderEntity>> = dao.observeActiveReminders()

    suspend fun getNoteById(noteId: String): NoteEntity? = dao.getNoteById(noteId)
    suspend fun getAllActiveNotesOnce(): List<NoteEntity> = dao.getAllActiveNotesOnce()
    suspend fun getActiveRemindersOnce(): List<ReminderEntity> = dao.getActiveRemindersOnce()
    suspend fun getReminderById(id: String): ReminderEntity? = dao.getReminderById(id)

    suspend fun createNote(
        title: String = "",
        contentMarkdown: String = "",
        notebookId: String? = null,
    ): NoteEntity {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val note = NoteEntity(
            id = id,
            title = title,
            contentMarkdown = contentMarkdown,
            excerpt = MarkdownParser.buildExcerpt(contentMarkdown),
            hasTodos = MarkdownParser.hasChecklists(contentMarkdown),
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertNote(note)
        if (notebookId != null) {
            dao.insertNoteNotebook(NoteNotebookCrossRef(noteId = id, notebookId = notebookId))
        }
        reindexDerivedRelations(note)
        notifyLocalMutation()
        return note
    }

    suspend fun saveNoteContent(noteId: String, title: String, contentMarkdown: String): NoteEntity? {
        val existing = dao.getNoteById(noteId) ?: return null
        if (existing.title == title && existing.contentMarkdown == contentMarkdown) return existing
        val updated = existing.copy(
            title = title,
            contentMarkdown = contentMarkdown,
            excerpt = MarkdownParser.buildExcerpt(contentMarkdown),
            hasTodos = MarkdownParser.hasChecklists(contentMarkdown),
            syncStatus = SyncStatus.PENDING,
            version = existing.version + 1,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertNote(updated)
        reindexDerivedRelations(updated)
        notifyLocalMutation()
        return updated
    }

    suspend fun togglePin(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        dao.upsertNote(
            note.copy(
                isPinned = !note.isPinned,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        notifyLocalMutation()
    }

    suspend fun setPinned(noteIds: Set<String>, pinned: Boolean) {
        val now = System.currentTimeMillis()
        noteIds.forEach { id ->
            dao.getNoteById(id)?.let {
                dao.upsertNote(
                    it.copy(
                        isPinned = pinned,
                        syncStatus = SyncStatus.PENDING,
                        clientMutationId = UUID.randomUUID().toString(),
                        updatedAt = now,
                    )
                )
            }
        }
        notifyLocalMutation()
    }

    suspend fun toggleQuickAccess(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        dao.upsertNote(
            note.copy(
                isQuickAccess = !note.isQuickAccess,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        notifyLocalMutation()
    }

    suspend fun duplicateNote(noteId: String): NoteEntity? {
        val source = dao.getNoteById(noteId) ?: return null
        val nbIds = dao.getNotebookIdsForNote(noteId).toSet()
        val copyTitle = if (source.title.isBlank()) "Untitled (Copy)" else "${source.title} (Copy)"
        val copy = createNote(title = copyTitle, contentMarkdown = source.contentMarkdown)
        if (nbIds.isNotEmpty()) {
            dao.replaceNotebooksForNote(copy.id, nbIds)
        }
        return copy
    }

    suspend fun mergeNotes(noteIds: Set<String>): NoteEntity? {
        val notes = noteIds.mapNotNull { dao.getNoteById(it) }.sortedBy { it.createdAt }
        if (notes.size < 2) return null
        val mergedTitle = notes.first().title.ifBlank { "Merged Note" } + " (Merged)"
        val mergedBody = notes.joinToString("\n\n---\n\n") { n ->
            buildString {
                if (n.title.isNotBlank()) append("## ${n.title}\n\n")
                append(n.contentMarkdown)
            }
        }
        return createNote(title = mergedTitle, contentMarkdown = mergedBody)
    }

    suspend fun moveNoteToTrash(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertNote(
            note.copy(
                isTrashed = true,
                trashedAt = now,
                isQuickAccess = false,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = now,
            )
        )
        notifyLocalMutation()
    }

    suspend fun moveNotesToTrash(noteIds: Set<String>) {
        noteIds.forEach { moveNoteToTrash(it) }
    }

    suspend fun restoreNoteFromTrash(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        dao.upsertNote(
            note.copy(
                isTrashed = false,
                trashedAt = null,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        notifyLocalMutation()
    }

    suspend fun permanentlyDeleteNote(noteId: String) {
        // Tombstone delete so permanent deletions sync reliably and remain recoverable
        dao.tombstoneNote(noteId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun emptyTrash() {
        dao.tombstoneTrashedNotes(System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun setNotebooksForNote(noteId: String, notebookIds: Set<String>) {
        dao.replaceNotebooksForNote(noteId, notebookIds)
        dao.getNoteById(noteId)?.let { note ->
            dao.upsertNote(
                note.copy(
                    syncStatus = SyncStatus.PENDING,
                    clientMutationId = UUID.randomUUID().toString(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        notifyLocalMutation()
    }

    suspend fun createOrUpdateNotebook(
        id: String? = null,
        name: String,
        parentId: String?,
        coverColor: String,
        coverImagePath: String? = null,
    ): Result<NotebookEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Notebook name cannot be empty"))
        val existingList = dao.getNotebooksOnce()
        val targetId = id ?: UUID.randomUUID().toString()
        if (MarkdownParser.wouldCreateNotebookCycle(existingList, targetId, parentId)) {
            return Result.failure(IllegalArgumentException("Cannot nest a notebook inside itself"))
        }
        val now = System.currentTimeMillis()
        val existing = existingList.find { it.id == targetId }
        val coverChanged = existing?.coverImagePath != coverImagePath
        val entity = (existing ?: NotebookEntity(id = targetId, name = trimmed, createdAt = now)).copy(
            name = trimmed,
            parentId = parentId,
            coverColor = coverColor,
            coverImagePath = coverImagePath,
            coverImageRemotePath = if (coverChanged) null else existing?.coverImageRemotePath,
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAt = now,
        )
        dao.upsertNotebook(entity)
        notifyLocalMutation()
        return Result.success(entity)
    }

    suspend fun deleteNotebook(notebookId: String) {
        dao.detachChildNotebooks(notebookId)
        dao.softDeleteNotebook(notebookId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun renameTag(tagId: String, newName: String): Result<Unit> {
        val clean = newName.trim().removePrefix("#")
        if (clean.isEmpty() || !clean.matches(Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,49}"))) {
            return Result.failure(IllegalArgumentException("Tag must start with a letter or number"))
        }
        val tag = dao.getTagById(tagId) ?: return Result.failure(IllegalArgumentException("Tag not found"))
        val conflict = dao.getTagByLowerName(clean.lowercase())
        if (conflict != null && conflict.id != tagId && !conflict.isDeleted) {
            return Result.failure(IllegalArgumentException("A tag named #$clean already exists"))
        }
        val notes = dao.getNotesWithTagOnce(tagId)
        val oldName = tag.name
        dao.upsertTag(
            tag.copy(
                name = clean,
                nameLower = clean.lowercase(),
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        val oldPattern = Regex("(?<=^|[\\s(])#${Regex.escape(oldName)}(?![A-Za-z0-9_-])", RegexOption.IGNORE_CASE)
        notes.forEach { note ->
            val replaced = oldPattern.replace(note.contentMarkdown, "#$clean")
            saveNoteContent(note.id, note.title, replaced)
        }
        notifyLocalMutation()
        return Result.success(Unit)
    }

    suspend fun toggleTagHidden(tagId: String) {
        val tag = dao.getTagById(tagId) ?: return
        dao.upsertTag(
            tag.copy(
                isHiddenInSidebar = !tag.isHiddenInSidebar,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        notifyLocalMutation()
    }

    suspend fun deleteTag(tagId: String) {
        dao.clearNotesForTag(tagId)
        dao.softDeleteTag(tagId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    // --- Reminders CRUD ---
    suspend fun createOrUpdateReminder(
        id: String? = null,
        noteId: String?,
        title: String,
        triggerAt: Long,
    ): ReminderEntity {
        val now = System.currentTimeMillis()
        val existing = id?.let { dao.getReminderById(it) }
        val reminder = (existing ?: ReminderEntity(
            id = id ?: UUID.randomUUID().toString(),
            noteId = noteId,
            title = title.trim(),
            triggerAt = triggerAt,
            createdAt = now,
        )).copy(
            noteId = noteId,
            title = title.trim().ifBlank { "Reminder" },
            triggerAt = triggerAt,
            snoozedUntil = null,
            isCompleted = false,
            firedAtAndroid = null,
            firedAtDesktop = null,
            isDeleted = false,
            deletedAt = null,
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAt = now,
        )
        dao.upsertReminder(reminder)
        notifyLocalMutation()
        return reminder
    }

    suspend fun setReminderCompleted(reminderId: String, completed: Boolean): ReminderEntity? {
        val existing = dao.getReminderById(reminderId) ?: return null
        val updated = existing.copy(
            isCompleted = completed,
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertReminder(updated)
        notifyLocalMutation()
        return updated
    }

    suspend fun markReminderFiredOnAndroid(reminderId: String, firedAt: Long = System.currentTimeMillis()) {
        val existing = dao.getReminderById(reminderId) ?: return
        dao.upsertReminder(
            existing.copy(
                firedAtAndroid = firedAt,
                syncStatus = SyncStatus.PENDING,
                clientMutationId = UUID.randomUUID().toString(),
                updatedAt = firedAt,
            ),
        )
        notifyLocalMutation()
    }

    suspend fun deleteReminder(reminderId: String) {
        dao.softDeleteReminder(reminderId, System.currentTimeMillis(), UUID.randomUUID().toString())
        notifyLocalMutation()
    }

    suspend fun getActiveRemindersForNoteOnce(noteId: String): List<ReminderEntity> =
        dao.getActiveRemindersOnce().filter { it.noteId == noteId && !it.isCompleted && !it.isDeleted }

    /**
     * Marks a whole note done or not done without changing its text or checklist items.
     * Saves with SyncStatus.PENDING so it syncs across devices (including offline).
     */
    suspend fun toggleNoteDone(noteId: String): NoteEntity? {
        val existing = dao.getNoteById(noteId) ?: return null
        if (existing.isTrashed || existing.isDeleted) return null
        val updated = existing.copy(
            isDone = !existing.isDone,
            syncStatus = SyncStatus.PENDING,
            clientMutationId = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertNote(updated)
        notifyLocalMutation()
        return updated
    }

    // --- External Backup & Restore (survives uninstall) ---
    suspend fun exportBackupBundle(output: OutputStream): FolioBackupBundle =
        BackupManager.exportToStream(dao, output)

    suspend fun restoreBackupBundle(input: InputStream): RestoreSummary =
        BackupManager.restoreFromStream(dao, input) { note -> reindexDerivedRelations(note) }

    suspend fun searchNotes(rawQuery: String, titleOnly: Boolean): List<NoteEntity> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()

        val tagTokens = Regex("#([A-Za-z0-9][A-Za-z0-9_-]*)").findAll(trimmed)
            .map { it.groupValues[1].lowercase() }
            .toSet()
        val textQuery = trimmed.replace(Regex("#[A-Za-z0-9][A-Za-z0-9_-]*"), "").trim()

        val candidates: List<NoteEntity> = if (textQuery.isEmpty()) {
            dao.getAllActiveNotesOnce()
        } else {
            val ftsSafe = buildFtsQuery(textQuery)
            runCatching { dao.searchNotesFts(ftsSafe) }
                .getOrElse { dao.searchNotesFallback(textQuery.replace("\"", "")) }
        }

        val filteredByTitle = if (titleOnly && textQuery.isNotEmpty()) {
            val clean = textQuery.replace("\"", "").lowercase()
            candidates.filter { it.title.lowercase().contains(clean) }
        } else {
            candidates
        }

        if (tagTokens.isEmpty()) return filteredByTitle
        return filteredByTitle.filter { note ->
            val noteTags = MarkdownParser.extractInlineTags(note.contentMarkdown).map { it.lowercase() }.toSet()
            tagTokens.all { it in noteTags }
        }
    }

    suspend fun signInWithSupabase(email: String, password: String): SyncResult {
        val backend = remoteSyncBackend as? SupabaseHttpSyncBackend
            ?: return signInAndSync(email)
        return runCatching {
            val session = backend.signInWithPassword(email, password)
            preferencesRepository.saveSupabaseSession(session)
            onAuthChanged?.invoke(true)
            runSync()
        }.getOrElse { e ->
            _lastSyncError.value = e.message ?: "Sign-in failed"
            SyncResult(0, 0, 0, error = e.message ?: "Sign-in failed")
        }
    }

    suspend fun signInAndSync(email: String): SyncResult {
        preferencesRepository.setSignedInEmail(email)
        dao.stampLocalNotesWithUser(email)
        dao.stampLocalNotebooksWithUser(email)
        dao.stampLocalTagsWithUser(email)
        onAuthChanged?.invoke(true)
        return runSync()
    }

    suspend fun signOut() {
        preferencesRepository.saveSupabaseSession(null)
        _lastSyncError.value = null
        onAuthChanged?.invoke(false)
    }

    suspend fun runSync(): SyncResult {
        if (!syncMutex.tryLock()) {
            trailingSyncRequested = true
            return SyncResult(0, 0, 0)
        }
        try {
            var latestResult: SyncResult
            do {
                trailingSyncRequested = false
                _isSyncing.value = true
                latestResult = runSyncInternal()
                _lastSyncError.value = latestResult.error
                _isSyncing.value = false
            } while (trailingSyncRequested)
            return latestResult
        } finally {
            _isSyncing.value = false
            syncMutex.unlock()
        }
    }

    private suspend fun runSyncInternal(): SyncResult {
        val prefs = preferencesRepository.preferences.first()
        val session = preferencesRepository.getSupabaseSession()
        val engine = syncEngine
        if (engine != null) {
            val userId = session?.userId ?: prefs.signedInEmail
                ?: return SyncResult(0, 0, 0, error = "Sign in to sync your notes")
            val summary = engine.sync(userId)
            if (summary.error == null) {
                preferencesRepository.setLastSyncedAt(System.currentTimeMillis())
            }
            return SyncResult(
                pushedCount = summary.pushedCount,
                pulledCount = summary.pulledCount,
                conflictsCount = summary.conflictCount,
                error = summary.error,
            )
        }

        val email = prefs.signedInEmail
            ?: return SyncResult(0, 0, 0, error = "Sign in to sync your notes")
        val pending = dao.getPendingNotes()
        val result = syncGateway.syncPendingNotes(email, pending)
        if (result.error == null && pending.isNotEmpty()) {
            dao.markNotesSynced(pending.map { it.id }, email)
        }
        if (result.error == null) {
            preferencesRepository.setLastSyncedAt(System.currentTimeMillis())
        }
        return result
    }

    suspend fun exportAllAsMarkdownBundle(): String {
        val notes = dao.getAllActiveNotesOnce()
        return notes.joinToString("\n\n<!-- === NOTE === -->\n\n") { n ->
            "# ${n.title.ifBlank { "Untitled" }}\n\n${n.contentMarkdown}"
        }
    }

    suspend fun seedInitialDataIfEmpty() {
        if (dao.countAllNotes() > 0) return

        val gettingStartedNb = createOrUpdateNotebook(
            name = "Getting Started",
            parentId = null,
            coverColor = "#3654D1",
        ).getOrThrow()

        val projectsNb = createOrUpdateNotebook(
            name = "Projects",
            parentId = null,
            coverColor = "#1B7A46",
        ).getOrThrow()

        val ideasSubNb = createOrUpdateNotebook(
            name = "App Ideas",
            parentId = projectsNb.id,
            coverColor = "#9A5B00",
        ).getOrThrow()

        val welcome = createNote(
            title = "Welcome to Folio Notes",
            contentMarkdown = """
                ## Fast, calm, offline-first writing
                
                Write freely with live **Markdown** formatting, *nested notebooks*, and inline #welcome #guide tags.
                
                ### Try these shortcuts
                - [x] Create your first note
                - [ ] Open the formatting bar above the keyboard
                - [ ] Link another note like [[Weekly Plan]]
                - [ ] Pull down on the list to trigger sync
                
                > Tip: Tap the info icon in the top bar to see word counts, headings, and backlinks.
            """.trimIndent(),
            notebookId = gettingStartedNb.id,
        )
        togglePin(welcome.id)
        toggleQuickAccess(welcome.id)

        createNote(
            title = "Weekly Plan",
            contentMarkdown = """
                # Priorities
                
                - [ ] Review project milestones #planning
                - [ ] Draft architecture notes
                - [x] Set up nested notebooks
                
                ## Reference
                See [[Welcome to Folio Notes]] for formatting tips.
            """.trimIndent(),
            notebookId = projectsNb.id,
        )

        createNote(
            title = "Reading List",
            contentMarkdown = """
                ## Books to explore
                - Designing Data-Intensive Applications #reading #tech
                - The Elements of Typographic Style #design
                
                ```kotlin
                val focus = "Write without distractions"
                ```
            """.trimIndent(),
            notebookId = ideasSubNb.id,
        )
    }

    private suspend fun reindexDerivedRelations(note: NoteEntity) {
        // 1. Reindex inline #tags
        val tagNames = MarkdownParser.extractInlineTags(note.contentMarkdown)
        dao.clearTagsForNote(note.id)
        val now = System.currentTimeMillis()
        for (name in tagNames) {
            val lower = name.lowercase()
            val existing = dao.getTagByLowerName(lower)
            val tagId = if (existing != null) {
                if (existing.isDeleted) {
                    dao.upsertTag(existing.copy(isDeleted = false, name = name, updatedAt = now))
                }
                existing.id
            } else {
                val newTag = TagEntity(id = UUID.randomUUID().toString(), name = name, nameLower = lower)
                dao.upsertTag(newTag)
                newTag.id
            }
            dao.insertNoteTag(NoteTagCrossRef(noteId = note.id, tagId = tagId))
        }

        // 2. Reindex [[wikilinks]] for backlinks
        val linkedTitles = MarkdownParser.extractWikiLinks(note.contentMarkdown)
        dao.clearLinksFromNote(note.id)
        if (linkedTitles.isNotEmpty()) {
            val allNotes = dao.getAllActiveNotesOnce()
            val byLowerTitle = allNotes.associateBy { it.title.trim().lowercase() }
            for (targetTitle in linkedTitles) {
                val target = byLowerTitle[targetTitle.lowercase()]
                if (target != null && target.id != note.id) {
                    dao.insertNoteLink(NoteLinkCrossRef(sourceNoteId = note.id, targetNoteId = target.id))
                }
            }
        }
    }

    private fun buildFtsQuery(input: String): String {
        val trimmed = input.trim()
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
            return trimmed
        }
        return trimmed.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                val clean = token.replace(Regex("[^A-Za-z0-9_]"), "")
                if (clean.isEmpty()) token else "$clean*"
            }
    }
}
