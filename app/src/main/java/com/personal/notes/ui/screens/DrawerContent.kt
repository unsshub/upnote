package com.personal.notes.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.TagEntity
import com.personal.notes.ui.components.NotebookCoverThumbnail
import com.personal.notes.ui.components.SyncStatusBadge
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerContent(
    appViewModel: NotesAppViewModel,
    onSelectScope: (NoteFilterScope) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenNotebooksGrid: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddNotebook: () -> Unit,
    onEditNotebook: (NotebookEntity) -> Unit,
    onManageTag: (TagEntity) -> Unit,
) {
    val activeScope by appViewModel.activeScope.collectAsState()
    val quickAccess by appViewModel.quickAccessNotes.collectAsState()
    val notebookTree by appViewModel.notebookTree.collectAsState()
    val collapsedIds by appViewModel.collapsedNotebookIds.collectAsState()
    val tags by appViewModel.tagsWithCounts.collectAsState()
    val trashed by appViewModel.trashedNotes.collectAsState()
    val allCount by appViewModel.allActiveNotesCount.collectAsState()
    val unsyncedCount by appViewModel.unsyncedCount.collectAsState()
    val prefs by appViewModel.preferences.collectAsState()
    val isSyncing by appViewModel.isSyncing.collectAsState()
    val lastSyncError by appViewModel.lastSyncError.collectAsState()

    var showHiddenTags by remember { mutableStateOf(false) }

    val ext = LocalNoteColors.current
    val cs = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize()) {
        // Header with app title & Settings icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Folio Notes",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                SyncStatusBadge(
                    isSignedIn = prefs.signedInEmail != null,
                    isSyncing = isSyncing,
                    unsyncedCount = unsyncedCount,
                )
                val syncErr = lastSyncError
                val syncedAt = prefs.lastSyncedAt
                if (syncErr != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sync error: $syncErr",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (syncedAt != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Last synced ${com.personal.notes.ui.components.formatShortTimestamp(syncedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = ext.textMuted,
                )
            }
        }
        HorizontalDivider(color = ext.border)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = NoteSpacing.sm),
        ) {
            // Quick Access section
            if (quickAccess.isNotEmpty()) {
                item { DrawerSectionHeader(title = "QUICK ACCESS") }
                items(quickAccess, key = { "qa_${it.id}" }) { note ->
                    DrawerRowItem(
                        icon = Icons.Rounded.Star,
                        iconTint = ext.warning,
                        label = note.title.ifBlank { "Untitled" },
                        selected = false,
                        onClick = { onOpenNote(note.id) },
                    )
                }
                item { Spacer(Modifier.height(NoteSpacing.sm)) }
            }

            // System Filters
            item {
                DrawerRowItem(
                    icon = Icons.Rounded.Description,
                    label = "All Notes",
                    count = allCount,
                    selected = activeScope == NoteFilterScope.AllNotes,
                    onClick = { onSelectScope(NoteFilterScope.AllNotes) },
                )
                DrawerRowItem(
                    icon = Icons.Rounded.FolderOff,
                    label = "Uncategorized",
                    selected = activeScope == NoteFilterScope.Uncategorized,
                    onClick = { onSelectScope(NoteFilterScope.Uncategorized) },
                )
                DrawerRowItem(
                    icon = Icons.Rounded.CheckBox,
                    label = "To-Do",
                    selected = activeScope == NoteFilterScope.ToDo,
                    onClick = { onSelectScope(NoteFilterScope.ToDo) },
                )
                if (unsyncedCount > 0) {
                    DrawerRowItem(
                        icon = Icons.Rounded.CloudQueue,
                        iconTint = ext.warning,
                        label = "Unsynced",
                        count = unsyncedCount,
                        selected = activeScope == NoteFilterScope.Unsynced,
                        onClick = { onSelectScope(NoteFilterScope.Unsynced) },
                    )
                }
            }

            // Notebooks Tree
            item {
                Spacer(Modifier.height(NoteSpacing.md))
                DrawerSectionHeader(
                    title = "Notebooks",
                    accentTitle = true,
                    onHeaderClick = onOpenNotebooksGrid,
                    trailingAction = {
                        IconButton(onClick = onAddNotebook, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New notebook",
                                tint = cs.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    },
                )
            }
            if (notebookTree.isEmpty()) {
                item {
                    Text(
                        text = "No notebooks yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                        modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
                    )
                }
            } else {
                items(notebookTree, key = { "nb_${it.notebook.id}" }) { node ->
                    val isSelected = (activeScope as? NoteFilterScope.Notebook)?.notebookId == node.notebook.id
                    val isCollapsed = node.notebook.id in collapsedIds

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NoteSpacing.sm, vertical = 2.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (isSelected) cs.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .combinedClickable(
                                onClick = {
                                    onSelectScope(NoteFilterScope.Notebook(node.notebook.id, node.notebook.name))
                                },
                                onLongClick = { onEditNotebook(node.notebook) },
                            )
                            .padding(
                                start = (12 + node.depth * 16).dp,
                                end = NoteSpacing.md,
                                top = 8.dp,
                                bottom = 8.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (node.hasChildren) {
                            Icon(
                                imageVector = if (isCollapsed) Icons.Rounded.ChevronRight else Icons.Rounded.ExpandMore,
                                contentDescription = if (isCollapsed) "Expand" else "Collapse",
                                tint = ext.textMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { appViewModel.toggleNotebookCollapsed(node.notebook.id) },
                            )
                            Spacer(Modifier.width(4.dp))
                        } else if (node.depth > 0) {
                            Spacer(Modifier.width(24.dp))
                        }
                        NotebookCoverThumbnail(
                            coverColorHex = node.notebook.coverColor,
                            coverImagePath = node.notebook.coverImagePath,
                            contentDescription = null,
                            shape = MaterialTheme.shapes.small,
                            iconSize = 15.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(NoteSpacing.md))
                        Text(
                            text = node.notebook.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isSelected) cs.primary else cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (node.noteCount > 0) {
                            Text(
                                text = node.noteCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted,
                            )
                        }
                    }
                }
            }

            // Tags Section
            val visibleTags = tags.filter { showHiddenTags || !it.tag.isHiddenInSidebar }
            val hiddenCount = tags.count { it.tag.isHiddenInSidebar }
            item {
                Spacer(Modifier.height(NoteSpacing.md))
                DrawerSectionHeader(
                    title = if (hiddenCount > 0 && !showHiddenTags) "TAGS ($hiddenCount hidden)" else "TAGS",
                    onHeaderClick = if (hiddenCount > 0) {
                        { showHiddenTags = !showHiddenTags }
                    } else null,
                )
            }
            if (visibleTags.isEmpty()) {
                item {
                    Text(
                        text = "Type #tag in any note",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                        modifier = Modifier.padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
                    )
                }
            } else {
                items(visibleTags, key = { "tag_${it.tag.id}" }) { item ->
                    val isSelected = (activeScope as? NoteFilterScope.Tag)?.tagId == item.tag.id
                    DrawerRowItem(
                        icon = Icons.Rounded.Tag,
                        label = item.tag.name,
                        count = item.noteCount,
                        selected = isSelected,
                        dimmed = item.tag.isHiddenInSidebar,
                        onClick = { onSelectScope(NoteFilterScope.Tag(item.tag.id, item.tag.name)) },
                        onLongClick = { onManageTag(item.tag) },
                    )
                }
            }

            // Trash
            item {
                Spacer(Modifier.height(NoteSpacing.md))
                HorizontalDivider(color = ext.border)
                Spacer(Modifier.height(NoteSpacing.sm))
                DrawerRowItem(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Trash",
                    count = trashed.size,
                    selected = false,
                    onClick = onOpenTrash,
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    accentTitle: Boolean = false,
    onHeaderClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onHeaderClick != null) Modifier.clickable(onClick = onHeaderClick) else Modifier)
            .padding(start = NoteSpacing.lg, end = NoteSpacing.sm, top = NoteSpacing.xs, bottom = NoteSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = if (accentTitle) {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            },
            color = if (accentTitle) MaterialTheme.colorScheme.primary else LocalNoteColors.current.textMuted,
            modifier = Modifier.weight(1f),
        )
        trailingAction?.invoke()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerRowItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    iconTint: Color? = null,
    count: Int? = null,
    dimmed: Boolean = false,
) {
    val ext = LocalNoteColors.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NoteSpacing.sm, vertical = 2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) cs.primary.copy(alpha = 0.12f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = NoteSpacing.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint ?: if (selected) cs.primary else ext.textMuted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(NoteSpacing.md))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                selected -> cs.primary
                dimmed -> ext.textMuted
                else -> cs.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
            )
        }
    }
}
