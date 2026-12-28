package com.personal.notes.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.personal.notes.data.model.CompletedTodoStyle
import com.personal.notes.data.model.DefaultHeadingStyle
import com.personal.notes.data.model.FontFamilyChoice
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.NotebookTreeNode
import com.personal.notes.data.model.SortDirection
import com.personal.notes.data.model.SortField
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.TagWithCount
import com.personal.notes.data.model.ThemeMode
import com.personal.notes.data.model.UserPreferences
import com.personal.notes.data.parser.MarkdownParser
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.repository.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NotesAppViewModel(
    private val repository: NotesRepository,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _activeScope = MutableStateFlow<NoteFilterScope>(NoteFilterScope.AllNotes)
    val activeScope: StateFlow<NoteFilterScope> = _activeScope.asStateFlow()

    private val _collapsedNotebookIds = MutableStateFlow<Set<String>>(emptySet())
    val collapsedNotebookIds: StateFlow<Set<String>> = _collapsedNotebookIds.asStateFlow()

    private val _pendingTrashedNoteUndo = MutableStateFlow<NoteEntity?>(null)
    val pendingTrashedNoteUndo: StateFlow<NoteEntity?> = _pendingTrashedNoteUndo.asStateFlow()
    private var noteUndoExpiryJob: Job? = null

    private val _selectedNoteIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedNoteIds: StateFlow<Set<String>> = _selectedNoteIds.asStateFlow()

    val isSyncing: StateFlow<Boolean> = repository.isSyncing
    val lastSyncError: StateFlow<String?> = repository.lastSyncError

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _searchResults = MutableStateFlow<List<NoteEntity>>(emptyList())
    val searchResults: StateFlow<List<NoteEntity>> = _searchResults.asStateFlow()

    val quickAccessNotes: StateFlow<List<NoteEntity>> = repository.observeQuickAccessNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trashedNotes: StateFlow<List<NoteEntity>> = repository.observeTrashedNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allNotebooks: StateFlow<List<NotebookEntity>> = repository.observeNotebooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allActiveNotesCount: StateFlow<Int> = repository.observeNotes(NoteFilterScope.AllNotes)
        .combine(MutableStateFlow(Unit)) { list, _ -> list.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val allAttachmentsById: StateFlow<Map<String, AttachmentEntity>> = repository.observeAllActiveAttachments()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val unsyncedCount: StateFlow<Int> = repository.observeNotes(NoteFilterScope.AllNotes)
        .combine(MutableStateFlow(Unit)) { list, _ -> list.count { it.syncStatus != SyncStatus.SYNCED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val notebookTree: StateFlow<List<NotebookTreeNode>> = combine(
        repository.observeNotebooks(),
        repository.observeAllNoteNotebooks(),
        repository.observeNotes(NoteFilterScope.AllNotes),
        _collapsedNotebookIds,
    ) { notebooks, crossRefs, activeNotes, collapsed ->
        val activeIds = activeNotes.map { it.id }.toSet()
        val counts = crossRefs.filter { it.noteId in activeIds }.groupingBy { it.notebookId }.eachCount()
        MarkdownParser.buildNotebookTree(notebooks, counts, collapsed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tagsWithCounts: StateFlow<List<TagWithCount>> = combine(
        repository.observeTags(),
        repository.observeAllNoteTags(),
        repository.observeNotes(NoteFilterScope.AllNotes),
    ) { tags, crossRefs, activeNotes ->
        val activeIds = activeNotes.map { it.id }.toSet()
        val counts = crossRefs.filter { it.noteId in activeIds }.groupingBy { it.tagId }.eachCount()
        tags.map { TagWithCount(it, counts[it.id] ?: 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val visibleNotes: StateFlow<List<NoteEntity>> = combine(
        _activeScope.flatMapLatest { scope -> repository.observeNotes(scope) },
        preferences,
    ) { notes, prefs ->
        sortNotes(notes, prefs.sortField, prefs.sortDirection)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectScope(scope: NoteFilterScope) {
        _activeScope.value = scope
        _selectedNoteIds.value = emptySet()
    }

    fun toggleNotebookCollapsed(notebookId: String) {
        val current = _collapsedNotebookIds.value
        _collapsedNotebookIds.value = if (notebookId in current) current - notebookId else current + notebookId
    }

    fun toggleNoteSelection(noteId: String) {
        val current = _selectedNoteIds.value
        _selectedNoteIds.value = if (noteId in current) current - noteId else current + noteId
    }

    fun clearSelection() {
        _selectedNoteIds.value = emptySet()
    }

    fun createNoteInActiveScope(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val nbId = (_activeScope.value as? NoteFilterScope.Notebook)?.notebookId
            val note = repository.createNote(notebookId = nbId)
            onCreated(note.id)
        }
    }

    fun togglePin(noteId: String) {
        viewModelScope.launch { repository.togglePin(noteId) }
    }

    fun toggleQuickAccess(noteId: String) {
        viewModelScope.launch { repository.toggleQuickAccess(noteId) }
    }

    fun duplicateNote(noteId: String) {
        viewModelScope.launch {
            repository.duplicateNote(noteId)
            _snackbarMessage.value = "Note duplicated"
        }
    }

    fun moveNoteToTrash(noteId: String) {
        viewModelScope.launch {
            repository.moveNoteToTrash(noteId)
            _snackbarMessage.value = "Moved to Trash"
        }
    }

    fun batchPinSelected(pinned: Boolean) {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setPinned(ids, pinned)
            clearSelection()
            _snackbarMessage.value = if (pinned) "Pinned ${ids.size} notes" else "Unpinned ${ids.size} notes"
        }
    }

    fun batchTrashSelected() {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveNotesToTrash(ids)
            clearSelection()
            _snackbarMessage.value = "Moved ${ids.size} notes to Trash"
        }
    }

    fun batchMergeSelected(onMerged: (String) -> Unit) {
        val ids = _selectedNoteIds.value
        if (ids.size < 2) return
        viewModelScope.launch {
            val merged = repository.mergeNotes(ids)
            clearSelection()
            if (merged != null) {
                _snackbarMessage.value = "Merged ${ids.size} notes"
                onMerged(merged.id)
            }
        }
    }

    fun restoreFromTrash(noteId: String) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(noteId)
            _snackbarMessage.value = "Note restored"
        }
    }

    fun permanentlyDelete(noteId: String) {
        viewModelScope.launch {
            repository.permanentlyDeleteNote(noteId)
            _snackbarMessage.value = "Deleted permanently"
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            _snackbarMessage.value = "Trash emptied"
        }
    }

    fun saveNotebook(
        id: String?,
        name: String,
        parentId: String?,
        coverColor: String,
        coverImagePath: String? = null,
        onError: (String) -> Unit,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.createOrUpdateNotebook(id, name, parentId, coverColor, coverImagePath)
            result.onSuccess {
                onDone()
            }.onFailure { err ->
                onError(err.message ?: "Could not save notebook")
            }
        }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.deleteNotebook(notebookId)
            if ((_activeScope.value as? NoteFilterScope.Notebook)?.notebookId == notebookId) {
                _activeScope.value = NoteFilterScope.AllNotes
            }
            _snackbarMessage.value = "Notebook deleted"
        }
    }

    fun renameTag(tagId: String, newName: String, onError: (String) -> Unit, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.renameTag(tagId, newName)
                .onSuccess { onDone() }
                .onFailure { onError(it.message ?: "Invalid tag name") }
        }
    }

    fun toggleTagHidden(tagId: String) {
        viewModelScope.launch { repository.toggleTagHidden(tagId) }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            if ((_activeScope.value as? NoteFilterScope.Tag)?.tagId == tagId) {
                _activeScope.value = NoteFilterScope.AllNotes
            }
            _snackbarMessage.value = "Tag removed"
        }
    }

    fun runSearch(query: String, titleOnly: Boolean) {
        viewModelScope.launch {
            val results = repository.searchNotes(query, titleOnly)
            _searchResults.value = results
            val trimmed = query.trim()
            if (trimmed.isNotEmpty()) {
                _recentSearches.value = (listOf(trimmed) + _recentSearches.value.filterNot { it.equals(trimmed, true) }).take(8)
            }
        }
    }

    fun triggerSync() {
        viewModelScope.launch {
            val res = repository.runSync()
            _snackbarMessage.value = res.error ?: buildString {
                append("Synced (${res.pushedCount} pushed, ${res.pulledCount} pulled")
                if (res.conflictsCount > 0) append(", ${res.conflictsCount} conflict copies kept")
                append(")")
            }
        }
    }

    fun signIn(email: String, password: String = "", onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            val res = if (password.isNotBlank()) {
                repository.signInWithSupabase(email.trim(), password)
            } else {
                repository.signInAndSync(email.trim())
            }
            onComplete(res.error)
        }
    }

    fun exportExternalBackup(output: java.io.OutputStream, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = runCatching {
                val bundle = output.use { repository.exportBackupBundle(it) }
                "Exported ${bundle.notes.size} notes, ${bundle.notebooks.size} notebooks, ${bundle.reminders.size} reminders"
            }.getOrElse { "Backup export failed: ${it.message}" }
            onResult(msg)
        }
    }

    fun restoreExternalBackup(input: java.io.InputStream, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = runCatching {
                val summary = input.use { repository.restoreBackupBundle(it) }
                "Restored ${summary.notesRestored} notes, ${summary.notebooksRestored} notebooks, ${summary.remindersRestored} reminders"
            }.getOrElse { "Backup restore failed: ${it.message}" }
            onResult(msg)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _snackbarMessage.value = "Signed out — notes remain offline"
        }
    }

    fun exportMarkdownBundle(onExported: (String) -> Unit) {
        viewModelScope.launch {
            onExported(repository.exportAllAsMarkdownBundle())
        }
    }

    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.preferencesRepository.updateThemeMode(mode) }
    fun updateAccentHex(hex: String) = viewModelScope.launch { repository.preferencesRepository.updateAccentHex(hex) }
    fun updateFontFamily(family: FontFamilyChoice) = viewModelScope.launch { repository.preferencesRepository.updateFontFamily(family) }
    fun updateFontSize(sizeSp: Int) = viewModelScope.launch { repository.preferencesRepository.updateFontSize(sizeSp) }
    fun updateLineSpacing(spacing: Float) = viewModelScope.launch { repository.preferencesRepository.updateLineSpacing(spacing) }
    fun updateDefaultHeading(style: DefaultHeadingStyle) = viewModelScope.launch { repository.preferencesRepository.updateDefaultHeading(style) }
    fun updateCompletedTodoStyle(style: CompletedTodoStyle) = viewModelScope.launch { repository.preferencesRepository.updateCompletedTodoStyle(style) }
    fun updateTypewriterMode(enabled: Boolean) = viewModelScope.launch { repository.preferencesRepository.updateTypewriterMode(enabled) }
    fun updateLargeImages(enabled: Boolean) = viewModelScope.launch { repository.preferencesRepository.updateLargeImages(enabled) }
    fun updateListLayout(layout: NoteListLayout) = viewModelScope.launch { repository.preferencesRepository.updateListLayout(layout) }
    fun updateSort(field: SortField, direction: SortDirection) = viewModelScope.launch { repository.preferencesRepository.updateSort(field, direction) }

    fun toggleNoteDone(noteId: String, context: Context) {
        viewModelScope.launch {
            val updated = repository.toggleNoteDone(noteId) ?: return@launch
            val reminders = repository.getActiveRemindersForNoteOnce(noteId)
            val now = System.currentTimeMillis()
            if (updated.isDone) {
                reminders.forEach { rem -> ReminderAlarmScheduler.cancel(context, rem.id) }
            } else {
                reminders.forEach { rem ->
                    val effectiveTrigger = rem.snoozedUntil ?: rem.triggerAt
                    if (effectiveTrigger > now) {
                        ReminderAlarmScheduler.schedule(context, rem)
                    }
                }
            }
        }
    }

    fun trashNoteWithUndo(noteId: String, context: Context) {
        viewModelScope.launch {
            val note = repository.getNoteById(noteId) ?: return@launch
            if (note.isTrashed || note.isDeleted) return@launch
            val reminders = repository.getActiveRemindersForNoteOnce(noteId)
            repository.moveNoteToTrash(noteId)
            reminders.forEach { rem -> ReminderAlarmScheduler.cancel(context, rem.id) }

            _pendingTrashedNoteUndo.value = note
            noteUndoExpiryJob?.cancel()
            noteUndoExpiryJob = viewModelScope.launch {
                delay(6_000L) // Keep Undo visible for >= 5 seconds
                _pendingTrashedNoteUndo.value = null
            }
        }
    }

    fun undoTrashNote(context: Context) {
        val note = _pendingTrashedNoteUndo.value ?: return
        noteUndoExpiryJob?.cancel()
        _pendingTrashedNoteUndo.value = null
        viewModelScope.launch {
            repository.restoreNoteFromTrash(note.id)
            val restored = repository.getNoteById(note.id)
            if (restored != null && !restored.isDone && !restored.isTrashed && !restored.isDeleted) {
                val now = System.currentTimeMillis()
                repository.getActiveRemindersForNoteOnce(note.id).forEach { rem ->
                    val effectiveTrigger = rem.snoozedUntil ?: rem.triggerAt
                    if (effectiveTrigger > now) {
                        ReminderAlarmScheduler.schedule(context, rem)
                    }
                }
            }
        }
    }

    fun dismissTrashUndo() {
        noteUndoExpiryJob?.cancel()
        _pendingTrashedNoteUndo.value = null
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun sortNotes(notes: List<NoteEntity>, field: SortField, direction: SortDirection): List<NoteEntity> {
        val comparator = when (field) {
            SortField.UPDATED_AT -> compareBy<NoteEntity> { it.updatedAt }
            SortField.CREATED_AT -> compareBy<NoteEntity> { it.createdAt }
            SortField.TITLE -> compareBy<NoteEntity> { it.title.lowercase() }
        }
        val ordered = if (direction == SortDirection.DESC) comparator.reversed() else comparator
        return notes.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.then(ordered))
    }

    companion object {
        fun factory(repository: NotesRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    NotesAppViewModel(repository) as T
            }
    }
}
