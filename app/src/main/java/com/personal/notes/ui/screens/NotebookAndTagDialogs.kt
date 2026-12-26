package com.personal.notes.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.TagEntity
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.ui.components.AccentColorSwatchPicker
import com.personal.notes.ui.components.NotebookCoverThumbnail
import com.personal.notes.ui.components.copyCoverImageToAppStorage
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.AccentPresets
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing
import kotlinx.coroutines.launch

/** S09: Multi-select Notebook Picker Sheet */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookPickerSheet(
    noteId: String,
    repository: NotesRepository,
    appViewModel: NotesAppViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val notebookTree by appViewModel.notebookTree.collectAsState()
    val assignedIds by repository.observeNotebookIdsForNote(noteId).collectAsState(initial = emptyList())
    var selected by remember(assignedIds) { mutableStateOf(assignedIds.toSet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Assign Notebooks", style = MaterialTheme.typography.titleMedium)
                Button(onClick = {
                    scope.launch {
                        repository.setNotebooksForNote(noteId, selected)
                        onDismiss()
                    }
                }) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(NoteSpacing.sm))
            HorizontalDivider(color = LocalNoteColors.current.border)

            if (notebookTree.isEmpty()) {
                Text(
                    text = "Create a notebook from the sidebar first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalNoteColors.current.textMuted,
                    modifier = Modifier.padding(vertical = NoteSpacing.xl),
                )
            } else {
                LazyColumn(modifier = Modifier.padding(vertical = NoteSpacing.sm)) {
                    items(notebookTree, key = { it.notebook.id }) { node ->
                        val isChecked = node.notebook.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (isChecked) selected - node.notebook.id else selected + node.notebook.id
                                }
                                .padding(start = (node.depth * 16).dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + node.notebook.id else selected - node.notebook.id
                                },
                            )
                            Spacer(Modifier.width(NoteSpacing.sm))
                            Text(node.notebook.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(NoteSpacing.lg))
        }
    }
}

/** S10: Create / Edit Notebook Dialog */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrEditNotebookDialog(
    existing: NotebookEntity?,
    allNotebooks: List<NotebookEntity>,
    onDismiss: () -> Unit,
    onSave: (name: String, parentId: String?, coverColor: String, coverImagePath: String?, onError: (String) -> Unit) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var parentId by remember(existing) { mutableStateOf(existing?.parentId) }
    var coverColor by remember(existing) { mutableStateOf(existing?.coverColor ?: AccentPresets.first().hex) }
    var coverImagePath by remember(existing) { mutableStateOf(existing?.coverImagePath) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var parentDropdownExpanded by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = copyCoverImageToAppStorage(context, uri)
                if (savedPath != null) coverImagePath = savedPath
            }
        }
    }

    val parentCandidates = allNotebooks.filter { it.id != existing?.id }
    val selectedParentName = parentCandidates.find { it.id == parentId }?.name ?: "None (Top level)"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Notebook" else "Edit Notebook") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.md)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.md),
                ) {
                    NotebookCoverThumbnail(
                        coverColorHex = coverColor,
                        coverImagePath = coverImagePath,
                        contentDescription = "Notebook cover preview",
                        shape = MaterialTheme.shapes.medium,
                        iconSize = 28.dp,
                        modifier = Modifier.size(64.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.xs)) {
                        OutlinedButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                            Text(if (coverImagePath == null) "Choose cover photo" else "Change photo")
                        }
                        if (coverImagePath != null) {
                            TextButton(onClick = { coverImagePath = null }) {
                                Text("Remove photo")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Notebook name") },
                    singleLine = true,
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )

                ExposedDropdownMenuBox(
                    expanded = parentDropdownExpanded,
                    onExpandedChange = { parentDropdownExpanded = it },
                ) {
                    OutlinedTextField(
                        value = selectedParentName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Parent notebook") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = parentDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = parentDropdownExpanded,
                        onDismissRequest = { parentDropdownExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("None (Top level)") },
                            onClick = {
                                parentId = null
                                parentDropdownExpanded = false
                            },
                        )
                        parentCandidates.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate.name) },
                                onClick = {
                                    parentId = candidate.id
                                    parentDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                Text("Cover color", style = MaterialTheme.typography.labelSmall, color = LocalNoteColors.current.textMuted)
                AccentColorSwatchPicker(
                    presets = AccentPresets,
                    selectedHex = coverColor,
                    onSelect = { coverColor = it.hex },
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, parentId, coverColor, coverImagePath) { errorMsg = it } }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

/** S11: Tag Management Sheet */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagManagementSheet(
    tag: TagEntity,
    onDismiss: () -> Unit,
    onRename: (String, (String) -> Unit) -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(tag) { mutableStateOf(tag.name) }
    var renameError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = NoteSpacing.xl)) {
            Text(
                text = "#${tag.name}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
            )
            HorizontalDivider(color = LocalNoteColors.current.border)
            Text(
                text = "Rename tag across notes",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRenameDialog = true }
                    .padding(horizontal = NoteSpacing.lg, vertical = 14.dp),
            )
            Text(
                text = if (tag.isHiddenInSidebar) "Show in sidebar" else "Hide from sidebar",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleHidden)
                    .padding(horizontal = NoteSpacing.lg, vertical = 14.dp),
            )
            HorizontalDivider(color = LocalNoteColors.current.border)
            Text(
                text = "Delete tag",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDelete)
                    .padding(horizontal = NoteSpacing.lg, vertical = 14.dp),
            )
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename #${tag.name}") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = {
                        renameText = it
                        renameError = null
                    },
                    label = { Text("New tag name") },
                    singleLine = true,
                    isError = renameError != null,
                    supportingText = renameError?.let { { Text(it) } },
                )
            },
            confirmButton = {
                Button(onClick = { onRename(renameText) { renameError = it } }) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }
}
