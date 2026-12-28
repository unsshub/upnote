package com.personal.notes.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.ui.components.EmptyStateView
import com.personal.notes.ui.components.FullSizeImageLightboxDialog
import com.personal.notes.ui.components.NoteCardItem
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
) {
    val trashedNotes by appViewModel.trashedNotes.collectAsState()
    var previewNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    val cs = MaterialTheme.colorScheme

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
                title = { Text("Trash") },
                actions = {
                    if (trashedNotes.isNotEmpty()) {
                        TextButton(onClick = { showEmptyConfirm = true }) {
                            Text("Empty", color = cs.error)
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (trashedNotes.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.DeleteOutline,
                title = "Trash is empty",
                subtitle = "Deleted notes appear here so you can restore them anytime.",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        } else {
            val allAttachmentsById by appViewModel.allAttachmentsById.collectAsState()
            val prefs by appViewModel.preferences.collectAsState()
            var viewingAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                items(trashedNotes, key = { it.id }) { note ->
                    NoteCardItem(
                        note = note,
                        layout = NoteListLayout.LIST,
                        isSelected = false,
                        attachmentsById = allAttachmentsById,
                        onTapAttachment = { viewingAttachment = it },
                        largeImages = prefs.largeImages,
                        onClick = { previewNote = note },
                        onLongClick = { previewNote = note },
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
                    onRemoveFromTask = { viewingAttachment = null },
                )
            }
        }
    }

    previewNote?.let { note ->
        ModalBottomSheet(
            onDismissRequest = { previewNote = null },
            containerColor = cs.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
            ) {
                Text(note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(NoteSpacing.sm))
                HorizontalDivider(color = LocalNoteColors.current.border)
                Spacer(Modifier.height(NoteSpacing.md))
                Text(
                    text = note.contentMarkdown.ifBlank { "(Empty note)" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalNoteColors.current.textMuted,
                    modifier = Modifier
                        .height(200.dp)
                        .verticalScroll(rememberScrollState()),
                )
                Spacer(Modifier.height(NoteSpacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.md),
                ) {
                    TextButton(
                        onClick = {
                            appViewModel.permanentlyDelete(note.id)
                            previewNote = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Delete permanently", color = cs.error)
                    }
                    Button(
                        onClick = {
                            appViewModel.restoreFromTrash(note.id)
                            previewNote = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Restore")
                    }
                }
                Spacer(Modifier.height(NoteSpacing.xl))
            }
        }
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text("Empty Trash?") },
            text = { Text("All ${trashedNotes.size} notes in Trash will be permanently deleted.") },
            confirmButton = {
                Button(onClick = {
                    appViewModel.emptyTrash()
                    showEmptyConfirm = false
                }) {
                    Text("Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) { Text("Cancel") }
            },
        )
    }
}
