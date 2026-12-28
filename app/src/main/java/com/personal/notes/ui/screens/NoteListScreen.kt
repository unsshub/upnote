package com.personal.notes.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.SortDirection
import com.personal.notes.data.model.SortField
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.ui.components.EmptyStateView
import com.personal.notes.ui.components.FullSizeImageLightboxDialog
import com.personal.notes.ui.components.NoteCardItem
import com.personal.notes.ui.components.NoteTrashedUndoBar
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteListScreen(
    appViewModel: NotesAppViewModel,
    repository: NotesRepository,
    snackbarHostState: SnackbarHostState,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNote: (String) -> Unit,
) {
    val activeScope by appViewModel.activeScope.collectAsState()
    val notes by appViewModel.visibleNotes.collectAsState()
    val prefs by appViewModel.preferences.collectAsState()
    val selectedIds by appViewModel.selectedNoteIds.collectAsState()
    val isSyncing by appViewModel.isSyncing.collectAsState()
    val allAttachmentsById by appViewModel.allAttachmentsById.collectAsState()
    val pendingTrashedNoteUndo by appViewModel.pendingTrashedNoteUndo.collectAsState()
    val context = LocalContext.current
    var viewingAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }

    var showSortSheet by remember { mutableStateOf(false) }
    var actionTargetNote by remember { mutableStateOf<NoteEntity?>(null) }
    var notebookPickerNoteId by remember { mutableStateOf<String?>(null) }

    val scopeTitle = when (val s = activeScope) {
        NoteFilterScope.AllNotes -> "All Notes"
        NoteFilterScope.Uncategorized -> "Uncategorized"
        NoteFilterScope.ToDo -> "To-Do"
        NoteFilterScope.Unsynced -> "Unsynced"
        NoteFilterScope.QuickAccess -> "Quick Access"
        is NoteFilterScope.Notebook -> s.name
        is NoteFilterScope.Tag -> "#${s.name}"
    }

    val cs = MaterialTheme.colorScheme

    Scaffold(
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedIds.isNotEmpty()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                    navigationIcon = {
                        IconButton(onClick = { appViewModel.clearSelection() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                    },
                    title = { Text("${selectedIds.size} selected") },
                    actions = {
                        IconButton(onClick = { appViewModel.batchPinSelected(true) }) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Pin selected")
                        }
                        if (selectedIds.size >= 2) {
                            IconButton(onClick = { appViewModel.batchMergeSelected(onOpenNote) }) {
                                Icon(Icons.Rounded.MergeType, contentDescription = "Merge selected")
                            }
                        }
                        IconButton(onClick = { appViewModel.batchTrashSelected() }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move selected to trash")
                        }
                    },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                    navigationIcon = {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu")
                        }
                    },
                    title = {
                        Text(
                            text = scopeTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    actions = {
                        IconButton(onClick = { appViewModel.updateLargeImages(!prefs.largeImages) }) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoSizeSelectLarge,
                                contentDescription = if (prefs.largeImages) "Large images on" else "Large images off",
                                tint = if (prefs.largeImages) cs.primary else cs.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search notes")
                        }
                        IconButton(onClick = { showSortSheet = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Sort and layout")
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (selectedIds.isEmpty()) {
                FloatingActionButton(
                    onClick = { appViewModel.createNoteInActiveScope(onOpenNote) },
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New note")
                }
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isSyncing,
            onRefresh = { appViewModel.triggerSync() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (notes.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Description,
                    title = "No notes here yet",
                    subtitle = "Tap the button below to start writing.",
                    modifier = Modifier.fillMaxSize(),
                    action = {
                        Button(onClick = { appViewModel.createNoteInActiveScope(onOpenNote) }) {
                            Text("Create note")
                        }
                    },
                )
            } else if (prefs.noteListLayout == NoteListLayout.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(NoteSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteCardItem(
                            note = note,
                            layout = NoteListLayout.GRID,
                            isSelected = note.id in selectedIds,
                            attachmentsById = allAttachmentsById,
                            onTapAttachment = { viewingAttachment = it },
                            largeImages = prefs.largeImages,
                            onToggleDone = { appViewModel.toggleNoteDone(note.id, context) },
                            onTrashNote = { appViewModel.trashNoteWithUndo(note.id, context) },
                            onClick = {
                                if (selectedIds.isNotEmpty()) appViewModel.toggleNoteSelection(note.id)
                                else onOpenNote(note.id)
                            },
                            onLongClick = { appViewModel.toggleNoteSelection(note.id) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteCardItem(
                            note = note,
                            layout = prefs.noteListLayout,
                            isSelected = note.id in selectedIds,
                            attachmentsById = allAttachmentsById,
                            onTapAttachment = { viewingAttachment = it },
                            largeImages = prefs.largeImages,
                            onToggleDone = { appViewModel.toggleNoteDone(note.id, context) },
                            onTrashNote = { appViewModel.trashNoteWithUndo(note.id, context) },
                            onClick = {
                                if (selectedIds.isNotEmpty()) appViewModel.toggleNoteSelection(note.id)
                                else onOpenNote(note.id)
                            },
                            onLongClick = {
                                if (selectedIds.isEmpty()) actionTargetNote = note
                                else appViewModel.toggleNoteSelection(note.id)
                            },
                        )
                    }
                }
            }
            pendingTrashedNoteUndo?.let { trashedNote ->
                NoteTrashedUndoBar(
                    noteTitle = trashedNote.title,
                    onUndo = { appViewModel.undoTrashNote(context) },
                    onDismiss = { appViewModel.dismissTrashUndo() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 84.dp),
                )
            }
        }
    }

    // S12: Sort & Filter Bottom Sheet
    viewingAttachment?.let { att ->
        FullSizeImageLightboxDialog(
            attachment = att,
            uploadState = if (att.syncStatus == com.personal.notes.data.model.SyncStatus.SYNCED) "SYNCED" else "PENDING",
            uploadError = null,
            onDismiss = { viewingAttachment = null },
            onRetryUpload = {
                appViewModel.triggerSync()
                viewingAttachment = null
            },
            onRemoveFromTask = {
                viewingAttachment = null
                att.noteId?.let(onOpenNote)
            },
        )
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = cs.surface,
        ) {
            Column(modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm)) {
                Text("Sort & View", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(NoteSpacing.md))

                Text("Layout", style = MaterialTheme.typography.labelSmall, color = LocalNoteColors.current.textMuted)
                Spacer(Modifier.height(NoteSpacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    NoteListLayout.entries.forEach { layout ->
                        FilterChip(
                            selected = prefs.noteListLayout == layout,
                            onClick = { appViewModel.updateListLayout(layout) },
                            label = { Text(layout.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }

                Spacer(Modifier.height(NoteSpacing.md))
                HorizontalDivider(color = LocalNoteColors.current.border)
                Spacer(Modifier.height(NoteSpacing.md))

                Text("Sort by", style = MaterialTheme.typography.labelSmall, color = LocalNoteColors.current.textMuted)
                val sortOptions = listOf(
                    Triple(SortField.UPDATED_AT, SortDirection.DESC, "Last updated (newest)"),
                    Triple(SortField.CREATED_AT, SortDirection.DESC, "Date created (newest)"),
                    Triple(SortField.TITLE, SortDirection.ASC, "Title (A–Z)"),
                    Triple(SortField.TITLE, SortDirection.DESC, "Title (Z–A)"),
                )
                sortOptions.forEach { (field, dir, label) ->
                    val isSelected = prefs.sortField == field && prefs.sortDirection == dir
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { appViewModel.updateSort(field, dir) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = isSelected, onClick = { appViewModel.updateSort(field, dir) })
                        Spacer(Modifier.width(NoteSpacing.sm))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(NoteSpacing.xl))
            }
        }
    }

    // S05: Note Actions Bottom Sheet (from long-press on list)
    actionTargetNote?.let { note ->
        NoteActionsSheet(
            note = note,
            onDismiss = { actionTargetNote = null },
            onTogglePin = {
                appViewModel.togglePin(note.id)
                actionTargetNote = null
            },
            onToggleQuickAccess = {
                appViewModel.toggleQuickAccess(note.id)
                actionTargetNote = null
            },
            onOpenNotebooks = {
                notebookPickerNoteId = note.id
                actionTargetNote = null
            },
            onDuplicate = {
                appViewModel.duplicateNote(note.id)
                actionTargetNote = null
            },
            onSelectMultiple = {
                appViewModel.toggleNoteSelection(note.id)
                actionTargetNote = null
            },
            onMoveToTrash = {
                appViewModel.moveNoteToTrash(note.id)
                actionTargetNote = null
            },
        )
    }

    notebookPickerNoteId?.let { noteId ->
        NotebookPickerSheet(
            noteId = noteId,
            repository = repository,
            appViewModel = appViewModel,
            onDismiss = { notebookPickerNoteId = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteActionsSheet(
    note: NoteEntity,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleQuickAccess: () -> Unit,
    onOpenNotebooks: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToTrash: () -> Unit,
    onSearchInNote: (() -> Unit)? = null,
    onCopyMarkdown: (() -> Unit)? = null,
    onPasteMarkdown: (() -> Unit)? = null,
    onToggleFocusMode: (() -> Unit)? = null,
    onSelectMultiple: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface) {
        Column(modifier = Modifier.padding(bottom = NoteSpacing.xl)) {
            Text(
                text = note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
            )
            HorizontalDivider(color = LocalNoteColors.current.border)
            SheetActionRow(if (note.isPinned) "Unpin from top" else "Pin to top", onTogglePin)
            SheetActionRow(if (note.isQuickAccess) "Remove from Quick Access" else "Add to Quick Access", onToggleQuickAccess)
            SheetActionRow("Assign notebooks", onOpenNotebooks)
            if (onSearchInNote != null) SheetActionRow("Search in this note", onSearchInNote)
            if (onToggleFocusMode != null) SheetActionRow("Toggle Focus Mode", onToggleFocusMode)
            if (onCopyMarkdown != null) SheetActionRow("Copy as Markdown", onCopyMarkdown)
            if (onPasteMarkdown != null) SheetActionRow("Paste from Markdown", onPasteMarkdown)
            SheetActionRow("Duplicate note", onDuplicate)
            if (onSelectMultiple != null) SheetActionRow("Select multiple notes", onSelectMultiple)
            HorizontalDivider(color = LocalNoteColors.current.border)
            SheetActionRow("Move to Trash", onMoveToTrash, isDanger = true)
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    onClick: () -> Unit,
    isDanger: Boolean = false,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = NoteSpacing.lg, vertical = 14.dp),
    )
}
