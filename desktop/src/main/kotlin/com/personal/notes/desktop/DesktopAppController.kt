package com.personal.notes.desktop

import com.personal.notes.desktop.daemon.DesktopIpcServer
import com.personal.notes.desktop.daemon.DesktopReminderScheduler
import com.personal.notes.desktop.data.DesktopImageProcessor
import com.personal.notes.desktop.data.DesktopMarkdownUtils
import com.personal.notes.desktop.data.DesktopNotebookTreeNode
import com.personal.notes.desktop.data.DesktopSessionStore
import com.personal.notes.desktop.data.DesktopSqliteStore
import com.personal.notes.sync.SupabaseHttpSyncBackend
import com.personal.notes.sync.SupabaseRealtimeListener
import com.personal.notes.sync.SupabaseSession
import com.personal.notes.sync.SyncAttachmentRecord
import com.personal.notes.sync.SyncEngine
import com.personal.notes.sync.SyncNoteRecord
import com.personal.notes.sync.SyncNotebookRecord
import com.personal.notes.sync.SyncReminderRecord
import com.personal.notes.sync.SyncSummary
import com.personal.notes.sync.SyncTagRecord
import com.personal.notes.sync.TaskAttachmentParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.io.Closeable
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.time.Instant

sealed interface DesktopScope {
    data object AllNotes : DesktopScope
    data object QuickAccess : DesktopScope
    data object Todos : DesktopScope
    data object Unsynced : DesktopScope
    data object Reminders : DesktopScope
    data object NotebooksGrid : DesktopScope
    data object Trash : DesktopScope
    data class Notebook(val id: String, val name: String) : DesktopScope
    data class Tag(val name: String) : DesktopScope
}

enum class DesktopSortMode(val label: String) {
    UPDATED_DESC("Recently Updated"),
    CREATED_DESC("Recently Created"),
    TITLE_ASC("Title A–Z"),
}

data class DesktopUiState(
    val scope: DesktopScope = DesktopScope.AllNotes,
    val searchQuery: String = "",
    val sortMode: DesktopSortMode = DesktopSortMode.UPDATED_DESC,
    val darkMode: Boolean = false,
    val largeImages: Boolean = false,
    val notebooks: List<DesktopNotebookTreeNode> = emptyList(),
    val rawNotebooks: List<SyncNotebookRecord> = emptyList(),
    val notebookCoverPaths: Map<String, String?> = emptyMap(),
    val allAttachmentsById: Map<String, SyncAttachmentRecord> = emptyMap(),
    val tags: List<SyncTagRecord> = emptyList(),
    val notes: List<SyncNoteRecord> = emptyList(),
    val reminders: List<SyncReminderRecord> = emptyList(),
    val selectedNoteId: String? = null,
    val selectedNote: SyncNoteRecord? = null,
    val selectedNoteNotebookIds: List<String> = emptyList(),
    val selectedNoteReminders: List<SyncReminderRecord> = emptyList(),
    val selectedNoteAttachments: List<SyncAttachmentRecord> = emptyList(),
    val selectedNoteBacklinks: List<SyncNoteRecord> = emptyList(),
    val pendingCount: Int = 0,
    val session: SupabaseSession? = null,
    val isSupabaseConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
    val lastSyncError: String? = null,
    val statusMessage: String? = null,
    val pendingTrashedNoteUndo: SyncNoteRecord? = null,
    val authError: String? = null,
    val isAuthBusy: Boolean = false,
)

class DesktopAppController(
    val store: DesktopSqliteStore = DesktopSqliteStore(),
    val sessionStore: DesktopSessionStore = DesktopSessionStore(),
    initialOpenNoteId: String? = null,
    private val onRequestFocusWindow: () -> Unit = {},
) : Closeable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val endpoint = DesktopSessionStore.resolveSupabaseConfig()

    private val backend: SupabaseHttpSyncBackend? = if (endpoint.isConfigured) {
        SupabaseHttpSyncBackend(
            supabaseUrl = endpoint.url,
            supabaseAnonKey = endpoint.anonKey,
            sessionProvider = { getValidSession() },
        )
    } else null

    private val syncEngine: SyncEngine? = backend?.let {
        SyncEngine(store = store, remote = it, deviceLabel = "Linux")
    }

    private val realtimeListener: SupabaseRealtimeListener? = if (endpoint.isConfigured) {
        SupabaseRealtimeListener(
            supabaseUrl = endpoint.url,
            supabaseAnonKey = endpoint.anonKey,
            sessionProvider = { getValidSession() },
            onRemoteChange = { scheduleRealtimeSync() },
        )
    } else null

    // Fallback scheduler when systemd --user daemon is not running; shares OS FileLock so never double-fires
    private val reminderScheduler = DesktopReminderScheduler(
        store = store,
        onOpenNote = { noteId -> openNoteFromNotification(noteId) },
        onReminderFired = {
            scope.launch { refreshAll(preserveSelectedId = _state.value.selectedNoteId) }
            scheduleDebouncedSync(delayMs = 1_500L)
        },
    )

    private val syncMutex = Mutex()
    @Volatile
    private var trailingSyncRequested = false
    @Volatile
    private var lastWindowFocusSyncMs = 0L

    private val _state = MutableStateFlow(DesktopUiState())
    val state: StateFlow<DesktopUiState> = _state.asStateFlow()

    private var periodicSyncJob: Job? = null
    private var debouncedSyncJob: Job? = null
    private var realtimeSyncJob: Job? = null
    private var networkWatcherJob: Job? = null
    private var noteUndoExpiryJob: Job? = null

    init {
        val cfg = sessionStore.load()
        _state.update {
            it.copy(
                darkMode = cfg.darkMode,
                largeImages = cfg.largeImages,
                session = cfg.session,
                lastSyncedAtEpochMs = cfg.lastSyncedAtEpochMs,
                isSupabaseConfigured = endpoint.isConfigured,
            )
        }
        scope.launch {
            store.seedWelcomeNoteIfEmpty()
            refreshAll(preserveSelectedId = initialOpenNoteId)
            reminderScheduler.start()
            if (cfg.session != null && syncEngine != null) {
                realtimeListener?.start()
                syncNow(silent = true)
            }
        }
        startPeriodicSync()
        startNetworkReturnWatcher()
    }

    private fun startPeriodicSync() {
        periodicSyncJob?.cancel()
        periodicSyncJob = scope.launch {
            while (isActive) {
                delay(60_000L)
                if (_state.value.session != null && syncEngine != null) {
                    syncNow(silent = true)
                }
            }
        }
    }

    private fun startNetworkReturnWatcher() {
        val host = runCatching { URI(endpoint.url).host }.getOrNull() ?: return
        networkWatcherJob?.cancel()
        networkWatcherJob = scope.launch {
            var wasOffline = false
            while (isActive) {
                delay(5_000L)
                if (_state.value.session == null) continue
                val needsCheck = wasOffline || _state.value.lastSyncError != null
                if (!needsCheck) continue
                val reachable = runCatching {
                    Socket().use { s -> s.connect(InetSocketAddress(host, 443), 2_000) }
                    true
                }.getOrDefault(false)
                if (reachable) {
                    wasOffline = false
                    realtimeListener?.reconnectNow()
                    syncNow(silent = true)
                } else {
                    wasOffline = true
                }
            }
        }
    }

    fun onWindowFocused() {
        val now = System.currentTimeMillis()
        if (now - lastWindowFocusSyncMs < 2_000L) return
        lastWindowFocusSyncMs = now
        if (_state.value.session != null && syncEngine != null) {
            realtimeListener?.reconnectNow()
            syncNow(silent = true)
        }
    }

    private fun scheduleDebouncedSync(delayMs: Long = 2_500L) {
        if (_state.value.session == null || syncEngine == null) return
        debouncedSyncJob?.cancel()
        debouncedSyncJob = scope.launch {
            delay(delayMs)
            syncNow(silent = true)
        }
    }

    private fun scheduleRealtimeSync() {
        if (_state.value.session == null || syncEngine == null) return
        realtimeSyncJob?.cancel()
        realtimeSyncJob = scope.launch {
            delay(500L)
            syncNow(silent = true)
        }
    }

    private suspend fun getValidSession(): SupabaseSession? {
        val current = sessionStore.getSession() ?: return null
        val nowSec = Instant.now().epochSecond
        if (current.expiresAtEpochSec > nowSec + 60L || current.refreshToken.isBlank()) {
            return current
        }
        val b = backend ?: return current
        return runCatching {
            val refreshed = b.refreshSession(current.refreshToken, current.email)
            sessionStore.saveSession(refreshed)
            _state.update { it.copy(session = refreshed) }
            refreshed
        }.getOrElse { current }
    }

    fun selectScope(newScope: DesktopScope) {
        _state.update { it.copy(scope = newScope, searchQuery = "") }
        scope.launch { refreshAll() }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        scope.launch { refreshAll() }
    }

    fun cycleSortMode() {
        val modes = DesktopSortMode.entries
        val next = modes[(modes.indexOf(_state.value.sortMode) + 1) % modes.size]
        _state.update { it.copy(sortMode = next) }
        scope.launch { refreshAll() }
    }

    fun toggleDarkMode() {
        val next = !_state.value.darkMode
        sessionStore.setDarkMode(next)
        _state.update { it.copy(darkMode = next) }
    }

    fun setLargeImages(enabled: Boolean) {
        sessionStore.setLargeImages(enabled)
        _state.update { it.copy(largeImages = enabled) }
    }

    fun toggleLargeImages() {
        setLargeImages(!_state.value.largeImages)
    }

    fun toggleNoteDone(noteId: String) {
        scope.launch {
            store.toggleNoteDone(noteId) ?: return@launch
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            scheduleDebouncedSync()
        }
    }

    fun trashNoteWithUndo(noteId: String) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            if (note.isTrashed || note.isDeleted) return@launch
            store.trashNote(noteId)
            _state.update { it.copy(pendingTrashedNoteUndo = note) }
            noteUndoExpiryJob?.cancel()
            noteUndoExpiryJob = scope.launch {
                delay(6_000L) // Keep Undo visible for >= 5 seconds
                _state.update { cur -> if (cur.pendingTrashedNoteUndo?.id == note.id) cur.copy(pendingTrashedNoteUndo = null) else cur }
            }
            val nextSelected = if (_state.value.selectedNoteId == noteId) null else _state.value.selectedNoteId
            refreshAll(preserveSelectedId = nextSelected)
            scheduleDebouncedSync()
        }
    }

    fun undoTrashNote() {
        val note = _state.value.pendingTrashedNoteUndo ?: return
        noteUndoExpiryJob?.cancel()
        _state.update { it.copy(pendingTrashedNoteUndo = null) }
        scope.launch {
            store.restoreNote(note.id)
            refreshAll(preserveSelectedId = _state.value.selectedNoteId ?: note.id)
            scheduleDebouncedSync()
        }
    }

    fun dismissTrashUndo() {
        noteUndoExpiryJob?.cancel()
        _state.update { it.copy(pendingTrashedNoteUndo = null) }
    }

    fun selectNote(noteId: String?) {
        _state.update { it.copy(selectedNoteId = noteId) }
        scope.launch { refreshSelectedNoteDetail(noteId) }
    }

    fun openNoteFromNotification(noteId: String) {
        scope.launch {
            val target = store.getLocalNote(noteId)
            if (target == null || target.isDeleted) {
                _state.update { it.copy(statusMessage = "This note was deleted.") }
                refreshAll()
            } else {
                _state.update {
                    it.copy(
                        scope = if (target.isTrashed) DesktopScope.Trash else DesktopScope.AllNotes,
                        searchQuery = "",
                        selectedNoteId = noteId,
                    )
                }
                refreshAll(preserveSelectedId = noteId)
            }
        }
        onRequestFocusWindow()
    }

    fun createNewNote() {
        scope.launch {
            val currentScope = _state.value.scope
            val nbIds = if (currentScope is DesktopScope.Notebook) listOf(currentScope.id) else emptyList()
            val initialBody = if (currentScope is DesktopScope.Tag) "#${currentScope.name}\n\n" else ""
            val created = store.createNote(
                title = "",
                contentMarkdown = initialBody,
                notebookIds = nbIds,
                userId = _state.value.session?.userId,
            )
            if (currentScope is DesktopScope.Trash || currentScope is DesktopScope.Reminders) {
                _state.update { it.copy(scope = DesktopScope.AllNotes) }
            }
            _state.update { it.copy(selectedNoteId = created.id) }
            refreshAll()
            scheduleDebouncedSync()
        }
    }

    fun saveNoteContent(noteId: String, title: String, contentMarkdown: String) {
        scope.launch {
            store.saveNote(noteId = noteId, title = title, contentMarkdown = contentMarkdown)
            refreshAll(preserveSelectedId = noteId)
            scheduleDebouncedSync()
        }
    }

    fun togglePin(noteId: String) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            store.saveNote(noteId, note.title, note.contentMarkdown, isPinned = !note.isPinned)
            refreshAll(preserveSelectedId = noteId)
            scheduleDebouncedSync()
        }
    }

    fun toggleQuickAccess(noteId: String) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            store.saveNote(noteId, note.title, note.contentMarkdown, isQuickAccess = !note.isQuickAccess)
            refreshAll(preserveSelectedId = noteId)
            scheduleDebouncedSync()
        }
    }

    fun toggleNoteNotebook(noteId: String, notebookId: String) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            val current = store.getNotebookIdsForNote(noteId).toMutableList()
            if (notebookId in current) current.remove(notebookId) else current.add(notebookId)
            store.saveNote(noteId, note.title, note.contentMarkdown, notebookIds = current)
            refreshAll(preserveSelectedId = noteId)
            scheduleDebouncedSync()
        }
    }

    fun trashNote(noteId: String) {
        scope.launch {
            store.trashNote(noteId)
            refreshAll()
            _state.update { it.copy(statusMessage = "Moved note to Trash") }
            scheduleDebouncedSync()
        }
    }

    fun restoreNote(noteId: String) {
        scope.launch {
            store.restoreNote(noteId)
            refreshAll()
            _state.update { it.copy(statusMessage = "Restored note") }
            scheduleDebouncedSync()
        }
    }

    fun deleteNotePermanently(noteId: String) {
        scope.launch {
            store.deleteNotePermanently(noteId)
            refreshAll()
            _state.update { it.copy(statusMessage = "Permanently deleted note") }
            scheduleDebouncedSync()
        }
    }

    fun importCoverImage(sourceFile: java.io.File): String? = store.copyCoverImageToCache(sourceFile)

    fun createOrUpdateNotebook(
        notebookId: String?,
        name: String,
        parentId: String?,
        coverColor: String,
        coverImagePath: String?,
    ) {
        scope.launch {
            if (notebookId == null) {
                val nb = store.createNotebook(
                    name = name,
                    parentId = parentId,
                    coverColor = coverColor,
                    coverImagePath = coverImagePath,
                    userId = _state.value.session?.userId,
                )
                refreshAll()
                _state.update { it.copy(statusMessage = "Created notebook \"${nb.name}\"") }
            } else {
                val updated = store.updateNotebook(
                    notebookId = notebookId,
                    name = name,
                    parentId = parentId,
                    coverColor = coverColor,
                    coverImagePath = coverImagePath,
                    userId = _state.value.session?.userId,
                )
                if (updated != null && (_state.value.scope as? DesktopScope.Notebook)?.id == notebookId) {
                    _state.update { it.copy(scope = DesktopScope.Notebook(notebookId, updated.name)) }
                }
                refreshAll()
                _state.update { it.copy(statusMessage = "Updated notebook \"${updated?.name ?: name}\"") }
            }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun deleteNotebook(notebookId: String) {
        scope.launch {
            store.deleteNotebook(notebookId)
            if ((_state.value.scope as? DesktopScope.Notebook)?.id == notebookId) {
                _state.update { it.copy(scope = DesktopScope.AllNotes) }
            }
            refreshAll()
            scheduleDebouncedSync()
        }
    }

    fun addReminder(noteId: String?, title: String, triggerAtEpochMs: Long) {
        scope.launch {
            store.createReminder(
                noteId = noteId,
                title = title,
                triggerAtEpochMs = triggerAtEpochMs,
                userId = _state.value.session?.userId,
            )
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            _state.update { it.copy(statusMessage = "Reminder scheduled") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun updateReminder(reminderId: String, title: String, triggerAtEpochMs: Long) {
        scope.launch {
            store.updateReminder(reminderId, title, triggerAtEpochMs)
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            _state.update { it.copy(statusMessage = "Reminder updated") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun snoozeReminder(reminderId: String, snoozedUntilEpochMs: Long) {
        scope.launch {
            store.snoozeReminder(reminderId, snoozedUntilEpochMs)
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            _state.update { it.copy(statusMessage = "Reminder snoozed") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun toggleReminderCompleted(reminderId: String, completed: Boolean) {
        scope.launch {
            store.setReminderCompleted(reminderId, completed)
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun deleteReminder(reminderId: String) {
        scope.launch {
            store.deleteReminder(reminderId)
            refreshAll(preserveSelectedId = _state.value.selectedNoteId)
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun attachImageFileToTask(noteId: String, taskLineIndex: Int?, file: java.io.File) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            val targetLine = taskLineIndex ?: DesktopMarkdownUtils.extractChecklistItems(note.contentMarkdown).firstOrNull()?.lineIndex
            if (targetLine == null) {
                _state.update { it.copy(statusMessage = "Add a checklist task (- [ ]) first to attach an image") }
                return@launch
            }
            val processed = DesktopImageProcessor.processFile(store.attachmentsDir, file) ?: run {
                _state.update { it.copy(statusMessage = "Could not read image file") }
                return@launch
            }
            val att = store.createAttachment(noteId = noteId, processed = processed, userId = _state.value.session?.userId)
            val updatedBody = TaskAttachmentParser.appendImageToTaskLine(note.contentMarkdown, targetLine, att.id, "image")
            store.saveNote(noteId, note.title, updatedBody)
            refreshAll(preserveSelectedId = noteId)
            _state.update { it.copy(statusMessage = "Image attached to task") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun pasteClipboardImageToTask(noteId: String? = _state.value.selectedNoteId, taskLineIndex: Int? = null): Boolean {
        val targetNoteId = noteId ?: return false
        val processed = DesktopImageProcessor.processClipboardImage(store.attachmentsDir) ?: return false
        scope.launch {
            val note = store.getLocalNote(targetNoteId) ?: return@launch
            val targetLine = taskLineIndex ?: DesktopMarkdownUtils.extractChecklistItems(note.contentMarkdown).firstOrNull()?.lineIndex
            if (targetLine == null) {
                _state.update { it.copy(statusMessage = "Add a checklist task (- [ ]) first to paste a screenshot") }
                return@launch
            }
            val att = store.createAttachment(noteId = targetNoteId, processed = processed, userId = _state.value.session?.userId)
            val updatedBody = TaskAttachmentParser.appendImageToTaskLine(note.contentMarkdown, targetLine, att.id, "screenshot")
            store.saveNote(targetNoteId, note.title, updatedBody)
            refreshAll(preserveSelectedId = targetNoteId)
            _state.update { it.copy(statusMessage = "Screenshot pasted into task") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
        return true
    }

    fun removeAttachmentFromTask(noteId: String, taskLineIndex: Int, attachmentId: String) {
        scope.launch {
            val note = store.getLocalNote(noteId) ?: return@launch
            val updatedBody = TaskAttachmentParser.removeImageFromTaskLine(note.contentMarkdown, taskLineIndex, attachmentId)
            store.softDeleteAttachment(attachmentId)
            store.saveNote(noteId, note.title, updatedBody)
            refreshAll(preserveSelectedId = noteId)
            _state.update { it.copy(statusMessage = "Image removed (soft-deleted, recoverable)") }
            scheduleDebouncedSync(delayMs = 1_500L)
        }
    }

    fun signIn(email: String, password: String, isSignUp: Boolean, onSuccess: () -> Unit = {}) {
        val b = backend
        if (b == null) {
            _state.update { it.copy(authError = "Supabase URL / anon key not configured in local.properties") }
            return
        }
        scope.launch {
            _state.update { it.copy(isAuthBusy = true, authError = null) }
            try {
                val session = if (isSignUp) {
                    b.signUp(email.trim(), password)
                } else {
                    b.signInWithPassword(email.trim(), password)
                }
                sessionStore.saveSession(session)
                _state.update {
                    it.copy(
                        session = session,
                        isAuthBusy = false,
                        authError = null,
                        statusMessage = "Signed in as ${session.email}",
                    )
                }
                onSuccess()
                realtimeListener?.reconnectNow()
                syncNow()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAuthBusy = false,
                        authError = e.message ?: "Authentication failed",
                    )
                }
            }
        }
    }

    fun signOut() {
        realtimeListener?.stop()
        sessionStore.saveSession(null)
        _state.update {
            it.copy(
                session = null,
                lastSyncError = null,
                statusMessage = "Signed out (local notes kept offline)",
            )
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun syncNow(silent: Boolean = false) {
        val engine = syncEngine ?: run {
            if (!silent) _state.update { it.copy(statusMessage = "Configure SUPABASE_URL & SUPABASE_ANON_KEY to sync") }
            return
        }
        val session = _state.value.session ?: run {
            if (!silent) _state.update { it.copy(statusMessage = "Sign in to sync with Supabase") }
            return
        }
        scope.launch {
            if (!syncMutex.tryLock()) {
                trailingSyncRequested = true
                return@launch
            }
            try {
                do {
                    trailingSyncRequested = false
                    _state.update { it.copy(isSyncing = true) }
                    val summary: SyncSummary = engine.sync(session.userId)
                    val now = System.currentTimeMillis()
                    if (summary.error == null) {
                        sessionStore.setLastSyncedAt(now)
                    }
                    reminderScheduler.checkDueRemindersOnce()
                    refreshAll(preserveSelectedId = _state.value.selectedNoteId)
                    val msg = when {
                        summary.error != null -> "Sync error: ${summary.error}"
                        silent -> null
                        summary.conflictCount > 0 -> "Synced (↑${summary.pushedCount} ↓${summary.pulledCount}, ${summary.conflictCount} conflict copy)"
                        else -> "Synced (↑${summary.pushedCount} ↓${summary.pulledCount})"
                    }
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            lastSyncedAtEpochMs = if (summary.error == null) now else it.lastSyncedAtEpochMs,
                            lastSyncError = summary.error,
                            statusMessage = msg ?: it.statusMessage,
                        )
                    }
                } while (trailingSyncRequested)
            } finally {
                _state.update { it.copy(isSyncing = false) }
                syncMutex.unlock()
            }
        }
    }

    private suspend fun refreshAll(preserveSelectedId: String? = _state.value.selectedNoteId) {
        val rawNotebooks = store.listActiveNotebooks()
        val counts = store.getNotebookNoteCounts()
        val coverPaths = store.getAllLocalCoverPaths()
        val tree = DesktopMarkdownUtils.buildNotebookTree(rawNotebooks, counts)
        val tags = store.listActiveTags()
        val reminders = store.listActiveReminders()
        val allAttachmentsById = store.listAllActiveAttachments().associateBy { it.id }
        val pendingCount =
            store.getPendingNotes().size +
                store.getPendingNotebooks().size +
                store.getPendingTags().size +
                store.getPendingReminders().size +
                store.getPendingAttachments().size

        val curScope = _state.value.scope
        val query = _state.value.searchQuery.trim()
        val rawNotes = if (query.isNotEmpty()) {
            store.searchNotes(query)
        } else {
            when (curScope) {
                DesktopScope.AllNotes -> store.listActiveNotes()
                DesktopScope.QuickAccess -> store.listActiveNotes().filter { it.isQuickAccess }
                DesktopScope.Todos -> store.listActiveNotes().filter { it.hasTodos }
                DesktopScope.Unsynced -> store.listActiveNotes().filter { it.isPending }
                DesktopScope.Trash -> store.listTrashedNotes()
                is DesktopScope.Notebook -> store.listNotesInNotebook(curScope.id)
                is DesktopScope.Tag -> store.listNotesWithTag(curScope.name)
                DesktopScope.Reminders -> store.listActiveNotes()
                DesktopScope.NotebooksGrid -> store.listActiveNotes()
            }
        }

        val sortedNotes = when (_state.value.sortMode) {
            DesktopSortMode.UPDATED_DESC -> rawNotes.sortedWith(
                compareByDescending<SyncNoteRecord> { it.isPinned }.thenByDescending { it.updatedAtEpochMs }
            )
            DesktopSortMode.CREATED_DESC -> rawNotes.sortedWith(
                compareByDescending<SyncNoteRecord> { it.isPinned }.thenByDescending { it.createdAtEpochMs }
            )
            DesktopSortMode.TITLE_ASC -> rawNotes.sortedWith(
                compareByDescending<SyncNoteRecord> { it.isPinned }.thenBy { it.title.lowercase() }
            )
        }

        val effectiveSelectedId = when {
            preserveSelectedId != null && sortedNotes.any { it.id == preserveSelectedId } -> preserveSelectedId
            sortedNotes.isNotEmpty() -> sortedNotes.first().id
            else -> null
        }

        _state.update {
            it.copy(
                rawNotebooks = rawNotebooks,
                notebooks = tree,
                notebookCoverPaths = coverPaths,
                allAttachmentsById = allAttachmentsById,
                tags = tags,
                notes = sortedNotes,
                reminders = reminders,
                pendingCount = pendingCount,
                selectedNoteId = effectiveSelectedId,
            )
        }
        refreshSelectedNoteDetail(effectiveSelectedId)
    }

    private suspend fun refreshSelectedNoteDetail(noteId: String?) {
        if (noteId == null) {
            _state.update {
                it.copy(
                    selectedNote = null,
                    selectedNoteNotebookIds = emptyList(),
                    selectedNoteReminders = emptyList(),
                    selectedNoteAttachments = emptyList(),
                    selectedNoteBacklinks = emptyList(),
                )
            }
            return
        }
        val note = store.getLocalNote(noteId)
        val nbIds = store.getNotebookIdsForNote(noteId)
        val rems = store.listRemindersForNote(noteId)
        val atts = store.listAttachmentsForNote(noteId)
        val backlinks = if (note != null && note.title.isNotBlank()) {
            store.findBacklinks(note.title, note.id)
        } else emptyList()

        _state.update {
            it.copy(
                selectedNote = note,
                selectedNoteNotebookIds = nbIds,
                selectedNoteReminders = rems,
                selectedNoteAttachments = atts,
                selectedNoteBacklinks = backlinks,
            )
        }
    }

    override fun close() {
        periodicSyncJob?.cancel()
        debouncedSyncJob?.cancel()
        realtimeSyncJob?.cancel()
        networkWatcherJob?.cancel()
        realtimeListener?.close()
        reminderScheduler.close()
        store.close()
    }
}
