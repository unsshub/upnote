package com.personal.notes.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.notes.desktop.DesktopAppController
import com.personal.notes.desktop.DesktopScope
import com.personal.notes.desktop.DesktopUiState
import com.personal.notes.desktop.data.DesktopMarkdownUtils
import com.personal.notes.sync.NotebookCoverDefaults
import com.personal.notes.sync.ReminderScheduleParseResult
import com.personal.notes.sync.ReminderScheduleParser
import com.personal.notes.sync.ServerClockSync
import com.personal.notes.sync.SyncNoteRecord
import com.personal.notes.sync.SyncNotebookRecord
import com.personal.notes.sync.SyncReminderRecord
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm")
private val inputDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatEpoch(epochMs: Long): String =
    Instant.ofEpochMilli(ServerClockSync.trueUtcToDeviceRtcMs(epochMs)).atZone(ZoneId.systemDefault()).format(timeFormatter)

@Composable
fun DesktopMainScreen(controller: DesktopAppController) {
    val state by controller.state.collectAsState()
    var showAuthDialog by remember { mutableStateOf(false) }
    var showNotebookDialog by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<SyncNotebookRecord?>(null) }
    var editingReminder by remember { mutableStateOf<SyncReminderRecord?>(null) }
    var showRightInfoPanel by remember { mutableStateOf(false) }
    var showRightRemindersPanel by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(3500L)
            controller.clearStatusMessage()
        }
    }

    FolioDesktopTheme(darkTheme = state.darkMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // 1. Left Sidebar Pane
                    SidebarPane(
                        state = state,
                        onSelectScope = controller::selectScope,
                        onSyncNow = { controller.syncNow() },
                        onOpenCreateNotebook = {
                            editingNotebook = null
                            showNotebookDialog = true
                        },
                        onEditNotebook = { nb ->
                            editingNotebook = nb
                            showNotebookDialog = true
                        },
                        onDeleteNotebook = controller::deleteNotebook,
                        onOpenAuth = { showAuthDialog = true },
                        onToggleTheme = controller::toggleDarkMode,
                    )

                    VerticalDivider(color = LocalDesktopColors.current.border)

                    if (state.scope is DesktopScope.NotebooksGrid) {
                        // Notebooks Cover Grid matching Android's NotebooksGridScreen.kt
                        DesktopNotebooksGridPane(
                            state = state,
                            onOpenNotebook = { nb ->
                                controller.selectScope(DesktopScope.Notebook(nb.id, nb.name))
                            },
                            onEditNotebook = { nb ->
                                editingNotebook = nb
                                showNotebookDialog = true
                            },
                            onCreateNotebook = {
                                editingNotebook = null
                                showNotebookDialog = true
                            },
                        )
                    } else {
                        // 2. Middle Note List (or Reminders) Pane
                        MiddleListPane(
                            state = state,
                            onSearchChange = controller::setSearchQuery,
                            onCycleSort = controller::cycleSortMode,
                            onCreateNote = controller::createNewNote,
                            onSelectNote = controller::selectNote,
                            onToggleReminder = controller::toggleReminderCompleted,
                            onEditReminder = { editingReminder = it },
                            onSnoozeReminder = controller::snoozeReminder,
                            onDeleteReminder = controller::deleteReminder,
                            onAddStandaloneReminder = { title, triggerMs ->
                                controller.addReminder(null, title, triggerMs)
                            },
                        )

                        VerticalDivider(color = LocalDesktopColors.current.border)

                        // 3. Right Editor Pane
                        EditorPane(
                            state = state,
                            showInfoPanel = showRightInfoPanel,
                            showRemindersPanel = showRightRemindersPanel,
                            onToggleInfoPanel = {
                                showRightInfoPanel = !showRightInfoPanel
                                if (showRightInfoPanel) showRightRemindersPanel = false
                            },
                            onToggleRemindersPanel = {
                                showRightRemindersPanel = !showRightRemindersPanel
                                if (showRightRemindersPanel) showRightInfoPanel = false
                            },
                            onSaveContent = controller::saveNoteContent,
                            onTogglePin = controller::togglePin,
                            onToggleQuickAccess = controller::toggleQuickAccess,
                            onToggleNotebook = controller::toggleNoteNotebook,
                            onTrash = controller::trashNote,
                            onRestore = controller::restoreNote,
                            onDeleteForever = controller::deleteNotePermanently,
                            onAddReminder = controller::addReminder,
                            onEditReminder = { editingReminder = it },
                            onSnoozeReminder = controller::snoozeReminder,
                            onToggleReminder = controller::toggleReminderCompleted,
                            onDeleteReminder = controller::deleteReminder,
                            onOpenNote = controller::selectNote,
                        )
                    }
                }

                // Bottom Status Bar
                StatusBar(state = state, onSyncNow = { controller.syncNow() })
            }
        }

        if (showAuthDialog) {
            AuthDialog(
                state = state,
                onDismiss = { showAuthDialog = false },
                onSignIn = { email, pass, isSignUp ->
                    controller.signIn(email, pass, isSignUp) {
                        showAuthDialog = false
                    }
                },
                onSignOut = {
                    controller.signOut()
                    showAuthDialog = false
                },
            )
        }

        if (showNotebookDialog) {
            CreateOrEditNotebookDialog(
                existing = editingNotebook,
                existingCoverPath = editingNotebook?.let { state.notebookCoverPaths[it.id] },
                notebooks = state.rawNotebooks,
                onImportCoverFile = controller::importCoverImage,
                onDismiss = {
                    showNotebookDialog = false
                    editingNotebook = null
                },
                onSave = { id, name, parentId, color, coverPath ->
                    controller.createOrUpdateNotebook(id, name, parentId, color, coverPath)
                    showNotebookDialog = false
                    editingNotebook = null
                },
            )
        }

        editingReminder?.let { rem ->
            EditReminderDialog(
                reminder = rem,
                onDismiss = { editingReminder = null },
                onSave = { title, triggerMs ->
                    controller.updateReminder(rem.id, title, triggerMs)
                    editingReminder = null
                },
            )
        }
    }
}

@Composable
private fun SidebarPane(
    state: DesktopUiState,
    onSelectScope: (DesktopScope) -> Unit,
    onSyncNow: () -> Unit,
    onOpenCreateNotebook: () -> Unit,
    onEditNotebook: (SyncNotebookRecord) -> Unit,
    onDeleteNotebook: (String) -> Unit,
    onOpenAuth: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    Column(
        modifier = Modifier
            .width(240.dp)
            .fillMaxHeight()
            .background(ext.sidebarBg)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Folio Notes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onSyncNow, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = when {
                        state.isSyncing -> Icons.Rounded.CloudSync
                        state.session != null -> Icons.Rounded.CloudDone
                        else -> Icons.Rounded.CloudOff
                    },
                    contentDescription = "Sync now",
                    tint = if (state.session != null) MaterialTheme.colorScheme.primary else ext.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            item {
                SidebarNavItem("All Notes", Icons.Rounded.Description, state.scope is DesktopScope.AllNotes) {
                    onSelectScope(DesktopScope.AllNotes)
                }
                SidebarNavItem("Quick Access", Icons.Rounded.Star, state.scope is DesktopScope.QuickAccess) {
                    onSelectScope(DesktopScope.QuickAccess)
                }
                SidebarNavItem("Todo", Icons.Rounded.CheckBox, state.scope is DesktopScope.Todos) {
                    onSelectScope(DesktopScope.Todos)
                }
                SidebarNavItem(
                    label = if (state.pendingCount > 0) "Unsynced (${state.pendingCount})" else "Unsynced",
                    icon = Icons.Rounded.CloudSync,
                    selected = state.scope is DesktopScope.Unsynced,
                ) {
                    onSelectScope(DesktopScope.Unsynced)
                }
                val openReminders = state.reminders.count { !it.isCompleted }
                SidebarNavItem(
                    label = if (openReminders > 0) "Reminders ($openReminders)" else "Reminders",
                    icon = Icons.Rounded.Alarm,
                    selected = state.scope is DesktopScope.Reminders,
                ) {
                    onSelectScope(DesktopScope.Reminders)
                }
                SidebarNavItem("Trash", Icons.Rounded.Delete, state.scope is DesktopScope.Trash) {
                    onSelectScope(DesktopScope.Trash)
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (state.scope is DesktopScope.NotebooksGrid) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else Color.Transparent
                        )
                        .clickable { onSelectScope(DesktopScope.NotebooksGrid) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(14.dp), tint = ext.textMuted)
                        Text(
                            "NOTEBOOKS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(onClick = onOpenCreateNotebook, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "New notebook", modifier = Modifier.size(16.dp))
                    }
                }
            }

            items(state.notebooks, key = { it.notebook.id }) { node ->
                val selected = (state.scope as? DesktopScope.Notebook)?.id == node.notebook.id
                val coverPath = state.notebookCoverPaths[node.notebook.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onSelectScope(DesktopScope.Notebook(node.notebook.id, node.notebook.name)) }
                        .padding(start = (8 + node.depth * 14).dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DesktopNotebookCoverThumbnail(
                        coverColorHex = node.notebook.coverColor,
                        coverImagePath = coverPath,
                        contentDescription = null,
                        shape = RoundedCornerShape(NotebookCoverDefaults.SIDEBAR_CORNER_RADIUS_DP.dp),
                        iconSize = NotebookCoverDefaults.SIDEBAR_ICON_SIZE_DP.dp,
                        modifier = Modifier.size(NotebookCoverDefaults.SIDEBAR_SIZE_DP.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = node.notebook.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (node.noteCount > 0) {
                        Text(
                            text = node.noteCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            modifier = Modifier.padding(end = 2.dp),
                        )
                    }
                    IconButton(
                        onClick = { onEditNotebook(node.notebook) },
                        modifier = Modifier.size(22.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit notebook cover",
                            tint = ext.textMuted.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    IconButton(
                        onClick = { onDeleteNotebook(node.notebook.id) },
                        modifier = Modifier.size(22.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete notebook",
                            tint = ext.textMuted.copy(alpha = 0.6f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            if (state.tags.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "TAGS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
                items(state.tags.filter { !it.isHiddenInSidebar }, key = { it.id }) { tag ->
                    val selected = (state.scope as? DesktopScope.Tag)?.name.equals(tag.name, ignoreCase = true)
                    SidebarNavItem("#${tag.name}", Icons.Rounded.Tag, selected) {
                        onSelectScope(DesktopScope.Tag(tag.name))
                    }
                }
            }
        }

        HorizontalDivider(color = ext.border, modifier = Modifier.padding(vertical = 8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAuth)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp), tint = ext.textMuted)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.session?.email ?: "Sign in to Sync",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onToggleTheme, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (state.darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle theme",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else LocalDesktopColors.current.textMuted,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MiddleListPane(
    state: DesktopUiState,
    onSearchChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onCreateNote: () -> Unit,
    onSelectNote: (String) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onEditReminder: (SyncReminderRecord) -> Unit,
    onSnoozeReminder: (String, Long) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAddStandaloneReminder: (String, Long) -> Unit,
) {
    val ext = LocalDesktopColors.current
    Column(
        modifier = Modifier
            .width(310.dp)
            .fillMaxHeight()
            .background(ext.listBg),
    ) {
        // Header + actions
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = when (val s = state.scope) {
                    DesktopScope.AllNotes -> "All Notes"
                    DesktopScope.QuickAccess -> "Quick Access"
                    DesktopScope.Todos -> "Todo"
                    DesktopScope.Unsynced -> "Unsynced"
                    DesktopScope.Reminders -> "Reminders"
                    DesktopScope.NotebooksGrid -> "Notebooks"
                    DesktopScope.Trash -> "Trash"
                    is DesktopScope.Notebook -> s.name
                    is DesktopScope.Tag -> "#${s.name}"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCycleSort, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Sort, contentDescription = "Sort: ${state.sortMode.label}", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCreateNote, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "New note", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }

        if (state.scope is DesktopScope.Reminders) {
            RemindersScopeList(
                reminders = state.reminders,
                onToggleReminder = onToggleReminder,
                onEditReminder = onEditReminder,
                onSnoozeReminder = onSnoozeReminder,
                onDeleteReminder = onDeleteReminder,
                onAddReminder = onAddStandaloneReminder,
                onOpenNote = onSelectNote,
            )
            return
        }

        // Offline FTS5 Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, ext.border, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.textMuted)
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.searchQuery.isEmpty()) {
                    Text("Search notes…", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (state.notes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No notes here", style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onCreateNote) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Note")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(state.notes, key = { it.id }) { note ->
                    val isSelected = note.id == state.selectedNoteId
                    NoteListCard(
                        note = note,
                        selected = isSelected,
                        onClick = { onSelectNote(note.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteListCard(
    note: SyncNoteRecord,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.border.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (note.isPinned) {
                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = note.title.ifBlank { "Untitled Note" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (note.isPending) {
                Box(
                    modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.warning),
                )
            }
        }
        if (note.excerpt.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = note.excerpt,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = formatEpoch(note.updatedAtEpochMs),
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
            )
            if (note.hasTodos) {
                Text("• Tasks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RemindersScopeList(
    reminders: List<SyncReminderRecord>,
    onToggleReminder: (String, Boolean) -> Unit,
    onEditReminder: (SyncReminderRecord) -> Unit,
    onSnoozeReminder: (String, Long) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAddReminder: (String, Long) -> Unit,
    onOpenNote: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Quick reminder") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onAddReminder(title.trim(), System.currentTimeMillis() + 15 * 60_000L)
                        title = ""
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("+15m") }
            OutlinedButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onAddReminder(title.trim(), System.currentTimeMillis() + 60 * 60_000L)
                        title = ""
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("+1h") }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(reminders, key = { it.id }) { rem ->
                ReminderRow(
                    reminder = rem,
                    onToggle = { onToggleReminder(rem.id, !rem.isCompleted) },
                    onEdit = { onEditReminder(rem) },
                    onSnooze = { untilMs -> onSnoozeReminder(rem.id, untilMs) },
                    onDelete = { onDeleteReminder(rem.id) },
                    onOpenNote = rem.noteId?.let { nid -> { onOpenNote(nid) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorPane(
    state: DesktopUiState,
    showInfoPanel: Boolean,
    showRemindersPanel: Boolean,
    onToggleInfoPanel: () -> Unit,
    onToggleRemindersPanel: () -> Unit,
    onSaveContent: (String, String, String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleQuickAccess: (String) -> Unit,
    onToggleNotebook: (String, String) -> Unit,
    onTrash: (String) -> Unit,
    onRestore: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onAddReminder: (String?, String, Long) -> Unit,
    onEditReminder: (SyncReminderRecord) -> Unit,
    onSnoozeReminder: (String, Long) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onOpenNote: (String) -> Unit,
) {
    val note = state.selectedNote
    val ext = LocalDesktopColors.current

    if (note == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select or create a note to start writing", color = ext.textMuted)
        }
        return
    }

    var titleText by remember(note.id) { mutableStateOf(note.title) }
    var bodyText by remember(note.id) { mutableStateOf(note.contentMarkdown) }
    var lastSavedTitle by remember(note.id) { mutableStateOf(note.title) }
    var lastSavedBody by remember(note.id) { mutableStateOf(note.contentMarkdown) }
    var notebookMenuExpanded by remember { mutableStateOf(false) }

    // Refresh editor when a remote pull updates this note, ONLY if the user has no unsaved typing
    LaunchedEffect(note.id, note.version, note.updatedAtEpochMs) {
        val hasUnsavedLocalTyping = titleText != lastSavedTitle || bodyText != lastSavedBody
        if (!hasUnsavedLocalTyping && (titleText != note.title || bodyText != note.contentMarkdown)) {
            titleText = note.title
            bodyText = note.contentMarkdown
            lastSavedTitle = note.title
            lastSavedBody = note.contentMarkdown
        }
    }

    // 350ms debounced auto-save
    LaunchedEffect(note.id, titleText, bodyText) {
        if (titleText != lastSavedTitle || bodyText != lastSavedBody) {
            delay(350L)
            onSaveContent(note.id, titleText, bodyText)
            lastSavedTitle = titleText
            lastSavedBody = bodyText
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Editor Top Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        OutlinedButton(onClick = { notebookMenuExpanded = true }) {
                            Icon(Icons.Rounded.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            val assignedNames = state.rawNotebooks
                                .filter { it.id in state.selectedNoteNotebookIds }
                                .joinToString(", ") { it.name }
                            Text(assignedNames.ifBlank { "Add to Notebook" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = notebookMenuExpanded, onDismissRequest = { notebookMenuExpanded = false }) {
                            if (state.rawNotebooks.isEmpty()) {
                                DropdownMenuItem(text = { Text("No notebooks yet") }, onClick = { notebookMenuExpanded = false })
                            }
                            state.rawNotebooks.forEach { nb ->
                                val assigned = nb.id in state.selectedNoteNotebookIds
                                DropdownMenuItem(
                                    text = { Text(if (assigned) "✓ ${nb.name}" else nb.name) },
                                    onClick = { onToggleNotebook(note.id, nb.id) },
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onTogglePin(note.id) }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else ext.textMuted,
                        )
                    }
                    IconButton(onClick = { onToggleQuickAccess(note.id) }) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = "Quick Access",
                            tint = if (note.isQuickAccess) ext.warning else ext.textMuted,
                        )
                    }
                    IconButton(onClick = onToggleRemindersPanel) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = "Reminders",
                            tint = if (showRemindersPanel || state.selectedNoteReminders.isNotEmpty()) MaterialTheme.colorScheme.primary else ext.textMuted,
                        )
                    }
                    IconButton(onClick = onToggleInfoPanel) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = "Info / TOC / Backlinks",
                            tint = if (showInfoPanel) MaterialTheme.colorScheme.primary else ext.textMuted,
                        )
                    }
                    if (note.isTrashed) {
                        IconButton(onClick = { onRestore(note.id) }) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = ext.success)
                        }
                        IconButton(onClick = { onDeleteForever(note.id) }) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete permanently", tint = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        IconButton(onClick = { onTrash(note.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Move to Trash", tint = ext.textMuted)
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.border)

            // Markdown Formatting Toolbar
            if (!note.isTrashed) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolbarChip("H1") { bodyText = appendSnippet(bodyText, "# ") }
                    ToolbarChip("H2") { bodyText = appendSnippet(bodyText, "## ") }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "**bold**") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.FormatBold, contentDescription = "Bold", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "*italic*") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "- [ ] ") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.CheckBox, contentDescription = "Checklist", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "- ") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "List", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "> ") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.FormatQuote, contentDescription = "Quote", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "```\n\n```") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Code, contentDescription = "Code block", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { bodyText = appendSnippet(bodyText, "[[Note Title]]") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Link, contentDescription = "Wikilink", modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = ext.border.copy(alpha = 0.6f))
            }

            // Editor Scroll Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 20.dp),
            ) {
                if (note.isTrashed) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Text(
                            "This note is in Trash (read-only). Restore it to edit.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                // Title Field
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (titleText.isEmpty()) {
                        Text(
                            "Note title",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ext.textMuted.copy(alpha = 0.6f),
                        )
                    }
                    BasicTextField(
                        value = titleText,
                        onValueChange = { if (!note.isTrashed) titleText = it },
                        readOnly = note.isTrashed,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Interactive 1-tap Checklist Strip
                val checklist = remember(bodyText) { DesktopMarkdownUtils.extractChecklistItems(bodyText) }
                if (checklist.isNotEmpty() && !note.isTrashed) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "Tasks (${checklist.count { it.checked }}/${checklist.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            checklist.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            bodyText = DesktopMarkdownUtils.toggleChecklistLine(bodyText, item.lineIndex)
                                        }
                                        .padding(vertical = 2.dp),
                                ) {
                                    Checkbox(
                                        checked = item.checked,
                                        onCheckedChange = {
                                            bodyText = DesktopMarkdownUtils.toggleChecklistLine(bodyText, item.lineIndex)
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (item.checked) ext.textMuted else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Markdown Body Field
                Box(modifier = Modifier.fillMaxWidth().height(520.dp)) {
                    if (bodyText.isEmpty()) {
                        Text(
                            "Start writing in Markdown… Use #tags, [[backlinks]], and - [ ] tasks.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.textMuted.copy(alpha = 0.6f),
                        )
                    }
                    BasicTextField(
                        value = bodyText,
                        onValueChange = { if (!note.isTrashed) bodyText = it },
                        readOnly = note.isTrashed,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                            fontFamily = FontFamily.SansSerif,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Collapsible Right Info / TOC / Backlinks Panel
        if (showInfoPanel) {
            VerticalDivider(color = ext.border)
            NoteInfoPanel(
                note = note,
                bodyText = bodyText,
                backlinks = state.selectedNoteBacklinks,
                onOpenNote = onOpenNote,
            )
        }

        // Collapsible Right Reminders Panel
        if (showRemindersPanel) {
            VerticalDivider(color = ext.border)
            NoteRemindersPanel(
                noteId = note.id,
                noteTitle = titleText.ifBlank { "Note Reminder" },
                reminders = state.selectedNoteReminders,
                onAddReminder = onAddReminder,
                onEditReminder = onEditReminder,
                onSnoozeReminder = onSnoozeReminder,
                onToggleReminder = onToggleReminder,
                onDeleteReminder = onDeleteReminder,
            )
        }
    }
}

@Composable
private fun ToolbarChip(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.height(32.dp)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

private fun appendSnippet(body: String, snippet: String): String =
    if (body.isEmpty() || body.endsWith("\n")) body + snippet else "$body\n$snippet"

@Composable
private fun NoteInfoPanel(
    note: SyncNoteRecord,
    bodyText: String,
    backlinks: List<SyncNoteRecord>,
    onOpenNote: (String) -> Unit,
) {
    val ext = LocalDesktopColors.current
    val words = remember(bodyText) { bodyText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size }
    val headings = remember(bodyText) { DesktopMarkdownUtils.extractHeadings(bodyText) }
    val tags = remember(bodyText) { DesktopMarkdownUtils.extractInlineTags(bodyText) }

    Column(
        modifier = Modifier
            .width(260.dp)
            .fillMaxHeight()
            .background(ext.sidebarBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Note Info", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Words: $words  •  Chars: ${bodyText.length}", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        Text("Updated: ${formatEpoch(note.updatedAtEpochMs)}", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        Text("Sync version: v${note.version} (${if (note.isPending) "Pending" else "Synced"})", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)

        if (tags.isNotEmpty()) {
            HorizontalDivider(color = ext.border)
            Text("Inline Tags", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        HorizontalDivider(color = ext.border)
        Text("Table of Contents", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        if (headings.isEmpty()) {
            Text("No headings yet", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        } else {
            headings.forEach { h ->
                Text(
                    text = h.text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = ((h.level - 1) * 10).dp),
                )
            }
        }

        HorizontalDivider(color = ext.border)
        Text("Backlinks (${backlinks.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        if (backlinks.isEmpty()) {
            Text("No incoming [[links]]", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        } else {
            backlinks.forEach { bl ->
                Text(
                    text = "• ${bl.title.ifBlank { "Untitled" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onOpenNote(bl.id) }.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun NoteRemindersPanel(
    noteId: String,
    noteTitle: String,
    reminders: List<SyncReminderRecord>,
    onAddReminder: (String?, String, Long) -> Unit,
    onEditReminder: (SyncReminderRecord) -> Unit,
    onSnoozeReminder: (String, Long) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
) {
    val ext = LocalDesktopColors.current
    var remTitle by remember(noteId) { mutableStateOf(noteTitle) }
    var customDateTime by remember(noteId) { mutableStateOf(ReminderScheduleParser.defaultInputText()) }
    var parseError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .width(280.dp)
            .fillMaxHeight()
            .background(ext.sidebarBg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Note Reminders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = remTitle,
            onValueChange = { remTitle = it },
            label = { Text("Reminder title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { onAddReminder(noteId, remTitle, ServerClockSync.nowTrueUtcMs() + 15 * 60_000L) },
                modifier = Modifier.weight(1f),
            ) { Text("+15m") }
            OutlinedButton(
                onClick = { onAddReminder(noteId, remTitle, ServerClockSync.nowTrueUtcMs() + 60 * 60_000L) },
                modifier = Modifier.weight(1f),
            ) { Text("+1h") }
        }
        OutlinedTextField(
            value = customDateTime,
            onValueChange = { customDateTime = it; parseError = null },
            label = { Text("YYYY-MM-DD HH:mm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (parseError != null) {
            Text(parseError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
        Button(
            onClick = {
                when (val res = ReminderScheduleParser.parseAndValidateFuture(customDateTime)) {
                    is ReminderScheduleParseResult.Invalid -> parseError = res.message
                    is ReminderScheduleParseResult.Valid -> {
                        parseError = null
                        onAddReminder(noteId, remTitle, res.epochMs)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Schedule Reminder") }

        HorizontalDivider(color = ext.border)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(reminders, key = { it.id }) { rem ->
                ReminderRow(
                    reminder = rem,
                    onToggle = { onToggleReminder(rem.id, !rem.isCompleted) },
                    onEdit = { onEditReminder(rem) },
                    onSnooze = { untilMs -> onSnoozeReminder(rem.id, untilMs) },
                    onDelete = { onDeleteReminder(rem.id) },
                    onOpenNote = null,
                )
            }
        }
    }
}

@Composable
private fun ReminderRow(
    reminder: SyncReminderRecord,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onSnooze: (Long) -> Unit,
    onDelete: () -> Unit,
    onOpenNote: (() -> Unit)?,
) {
    val ext = LocalDesktopColors.current
    var snoozeMenuOpen by remember { mutableStateOf(false) }
    val effectiveTrigger = reminder.snoozedUntilEpochMs ?: reminder.triggerAtEpochMs

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.border, RoundedCornerShape(8.dp)),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = reminder.isCompleted, onCheckedChange = { onToggle() }, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            Column(
                modifier = Modifier.weight(1f).let { m -> if (onOpenNote != null) m.clickable(onClick = onOpenNote) else m },
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (reminder.snoozedUntilEpochMs != null) {
                        "Snoozed • ${formatEpoch(effectiveTrigger)}"
                    } else {
                        formatEpoch(effectiveTrigger)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                )
            }
            Box {
                IconButton(onClick = { snoozeMenuOpen = true }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Snooze, contentDescription = "Snooze reminder", modifier = Modifier.size(15.dp), tint = ext.textMuted)
                }
                DropdownMenu(expanded = snoozeMenuOpen, onDismissRequest = { snoozeMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Snooze +15 min") },
                        onClick = {
                            snoozeMenuOpen = false
                            onSnooze(System.currentTimeMillis() + 15 * 60_000L)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Snooze +1 hour") },
                        onClick = {
                            snoozeMenuOpen = false
                            onSnooze(System.currentTimeMillis() + 60 * 60_000L)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Tomorrow 9:00 AM") },
                        onClick = {
                            snoozeMenuOpen = false
                            val tomorrow9 = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0)
                                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            onSnooze(tomorrow9)
                        },
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit reminder", modifier = Modifier.size(14.dp), tint = ext.textMuted)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder", modifier = Modifier.size(15.dp), tint = ext.textMuted)
            }
        }
    }
}

@Composable
private fun EditReminderDialog(
    reminder: SyncReminderRecord,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
) {
    var title by remember(reminder.id) { mutableStateOf(reminder.title) }
    var dateTimeText by remember(reminder.id) {
        mutableStateOf(ReminderScheduleParser.formatForInput(reminder.snoozedUntilEpochMs ?: reminder.triggerAtEpochMs))
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dateTimeText,
                    onValueChange = { dateTimeText = it; error = null },
                    label = { Text("YYYY-MM-DD HH:mm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    when (val res = ReminderScheduleParser.parseAndValidateFuture(dateTimeText)) {
                        is ReminderScheduleParseResult.Invalid -> error = res.message
                        is ReminderScheduleParseResult.Valid -> onSave(title.trim(), res.epochMs)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun StatusBar(
    state: DesktopUiState,
    onSyncNow: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    HorizontalDivider(color = ext.border)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .background(ext.sidebarBg)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val hasError = state.lastSyncError != null
        Text(
            text = when {
                state.isSyncing -> "Syncing with Supabase…"
                hasError -> "Sync error: ${state.lastSyncError}"
                state.statusMessage != null -> state.statusMessage
                state.session != null && state.lastSyncedAtEpochMs != null ->
                    "Last synced ${formatEpoch(state.lastSyncedAtEpochMs)}"
                state.session != null -> "Signed in • Ready to sync"
                else -> "Offline mode (sign in to sync)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (hasError) MaterialTheme.colorScheme.error else ext.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            text = "Sort: ${state.sortMode.label}  •  Ctrl+N New  •  Ctrl+S Sync",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted,
            modifier = Modifier.clickable(onClick = onSyncNow),
        )
    }
}

@Composable
private fun AuthDialog(
    state: DesktopUiState,
    onDismiss: () -> Unit,
    onSignIn: (String, String, Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    var email by remember { mutableStateOf(state.session?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.session != null) "Supabase Sync Account" else if (isSignUp) "Create Account" else "Sign In to Supabase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.session != null) {
                    Text("Signed in as ${state.session.email}")
                    Text("Pending local changes: ${state.pendingCount}", style = MaterialTheme.typography.bodySmall)
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.authError != null) {
                        Text(state.authError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { isSignUp = !isSignUp }) {
                        Text(if (isSignUp) "Already have an account? Sign in" else "Need an account? Sign up")
                    }
                }
            }
        },
        confirmButton = {
            if (state.session != null) {
                Button(onClick = onSignOut) { Text("Sign Out") }
            } else {
                Button(
                    enabled = !state.isAuthBusy && email.isNotBlank() && password.length >= 6,
                    onClick = { onSignIn(email, password, isSignUp) },
                ) { Text(if (state.isAuthBusy) "Working…" else if (isSignUp) "Sign Up" else "Sign In") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun DesktopNotebooksGridPane(
    state: DesktopUiState,
    onOpenNotebook: (SyncNotebookRecord) -> Unit,
    onEditNotebook: (SyncNotebookRecord) -> Unit,
    onCreateNotebook: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Notebooks (${state.notebooks.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Button(onClick = onCreateNotebook) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Notebook")
            }
        }

        if (state.notebooks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No notebooks yet. Create one to get started.", color = ext.textMuted)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(state.notebooks, key = { it.notebook.id }) { node ->
                    val nb = node.notebook
                    val coverPath = state.notebookCoverPaths[nb.id]
                    val cardShape = RoundedCornerShape(NotebookCoverDefaults.GRID_CORNER_RADIUS_DP.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(NotebookCoverDefaults.GRID_ASPECT_RATIO)
                            .clip(cardShape)
                            .clickable { onOpenNotebook(nb) },
                    ) {
                        DesktopNotebookCoverThumbnail(
                            coverColorHex = nb.coverColor,
                            coverImagePath = coverPath,
                            contentDescription = nb.name,
                            shape = cardShape,
                            iconSize = NotebookCoverDefaults.GRID_ICON_SIZE_DP.dp,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Edit cover button in top-right corner
                        IconButton(
                            onClick = { onEditNotebook(nb) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f)),
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Edit cover",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Bottom dark scrim bar matching Android's NotebooksGridScreen.kt
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = NotebookCoverDefaults.SCRIM_BOTTOM_ALPHA),
                                        ),
                                    ),
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = nb.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                )
                                Text(
                                    text = node.noteCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateOrEditNotebookDialog(
    existing: SyncNotebookRecord?,
    existingCoverPath: String?,
    notebooks: List<SyncNotebookRecord>,
    onImportCoverFile: (java.io.File) -> String?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String?, String, String?) -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var selectedParentId by remember(existing?.id) { mutableStateOf(existing?.parentId) }
    var selectedColor by remember(existing?.id) { mutableStateOf(existing?.coverColor ?: DesktopAccentHexes.first().second) }
    var selectedCoverPath by remember(existing?.id) { mutableStateOf(existingCoverPath) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Notebook" else "Edit Notebook") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cover Preview + Add/Change/Remove controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val previewShape = RoundedCornerShape(NotebookCoverDefaults.GRID_CORNER_RADIUS_DP.dp)
                    DesktopNotebookCoverThumbnail(
                        coverColorHex = selectedColor,
                        coverImagePath = selectedCoverPath,
                        contentDescription = name.ifBlank { "Notebook cover preview" },
                        shape = previewShape,
                        iconSize = 32.dp,
                        modifier = Modifier
                            .width(82.dp)
                            .aspectRatio(NotebookCoverDefaults.GRID_ASPECT_RATIO),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val chosen = pickNotebookCoverFile()
                                if (chosen != null) {
                                    val cached = onImportCoverFile(chosen)
                                    if (cached != null) selectedCoverPath = cached
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (selectedCoverPath == null) "Add Cover Image" else "Change Cover")
                        }
                        if (selectedCoverPath != null) {
                            TextButton(onClick = { selectedCoverPath = null }) {
                                Text("Remove Cover", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Notebook name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Cover Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DesktopAccentHexes.forEach { (_, hex) ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (selectedColor.equals(hex, ignoreCase = true)) 3.dp else 1.dp,
                                    color = if (selectedColor.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { selectedColor = hex },
                        )
                    }
                }
                val eligibleParents = notebooks.filter { it.id != existing?.id }
                if (eligibleParents.isNotEmpty()) {
                    Text("Parent Notebook (optional)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedParentId == null,
                            onClick = { selectedParentId = null },
                            label = { Text("None") },
                        )
                        eligibleParents.take(8).forEach { nb ->
                            FilterChip(
                                selected = selectedParentId == nb.id,
                                onClick = { selectedParentId = nb.id },
                                label = { Text(nb.name) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(existing?.id, name.trim(), selectedParentId, selectedColor, selectedCoverPath) },
            ) { Text(if (existing == null) "Create" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
