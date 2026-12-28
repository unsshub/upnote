package com.personal.notes.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.ui.components.EmptyStateView
import com.personal.notes.ui.components.FullSizeImageLightboxDialog
import com.personal.notes.ui.components.NoteCardItem
import com.personal.notes.ui.components.NoteTrashedUndoBar
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
    onOpenNote: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var titleOnly by remember { mutableStateOf(false) }

    val results by appViewModel.searchResults.collectAsState()
    val recentSearches by appViewModel.recentSearches.collectAsState()

    LaunchedEffect(query, titleOnly) {
        appViewModel.runSearch(query, titleOnly)
    }

    val cs = MaterialTheme.colorScheme
    val ext = LocalNoteColors.current

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search notes, \"exact\", #tag…") },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
            ) {
                FilterChip(
                    selected = titleOnly,
                    onClick = { titleOnly = !titleOnly },
                    label = { Text("Title only") },
                )
            }

            if (query.isBlank()) {
                if (recentSearches.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Search,
                        title = "Search all notes offline",
                        subtitle = "Combine keywords, \"exact phrases\", or #tags.",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = "RECENT SEARCHES",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
                    )
                    LazyColumn {
                        items(recentSearches) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { query = item }
                                    .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NoteSpacing.md),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = ext.textMuted)
                                Text(item, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            } else if (results.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.SearchOff,
                    title = "No matching notes",
                    subtitle = "Try fewer keywords or turn off Title only.",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = "${results.size} result${if (results.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.xs),
                )
                Spacer(Modifier.height(NoteSpacing.xs))
                val allAttachmentsById by appViewModel.allAttachmentsById.collectAsState()
                val prefs by appViewModel.preferences.collectAsState()
                val pendingTrashedNoteUndo by appViewModel.pendingTrashedNoteUndo.collectAsState()
                val context = LocalContext.current
                var viewingAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
                androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(results, key = { it.id }) { note ->
                            NoteCardItem(
                                note = note,
                                layout = NoteListLayout.LIST,
                                isSelected = false,
                                attachmentsById = allAttachmentsById,
                                onTapAttachment = { viewingAttachment = it },
                                largeImages = prefs.largeImages,
                                onToggleDone = { appViewModel.toggleNoteDone(note.id, context) },
                                onTrashNote = { appViewModel.trashNoteWithUndo(note.id, context) },
                                onClick = { onOpenNote(note.id) },
                                onLongClick = {},
                            )
                        }
                    }
                    pendingTrashedNoteUndo?.let { trashedNote ->
                        NoteTrashedUndoBar(
                            noteTitle = trashedNote.title,
                            onUndo = { appViewModel.undoTrashNote(context) },
                            onDismiss = { appViewModel.dismissTrashUndo() },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                viewingAttachment?.let { att ->
                    FullSizeImageLightboxDialog(
                        attachment = att,
                        uploadState = if (att.syncStatus == com.personal.notes.data.model.SyncStatus.SYNCED) "SYNCED" else "PENDING",
                        uploadError = null,
                        onDismiss = { viewingAttachment = null },
                        onRetryUpload = { viewingAttachment = null },
                        onRemoveFromTask = {
                            viewingAttachment = null
                            att.noteId?.let(onOpenNote)
                        },
                    )
                }
            }
        }
    }
}
