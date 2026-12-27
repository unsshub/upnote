package com.personal.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.parser.MarkdownParser
import com.personal.notes.ui.theme.AccentPreset
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatShortTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCardItem(
    note: NoteEntity,
    layout: NoteListLayout,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNoteColors.current
    val cs = MaterialTheme.colorScheme
    val borderColor = if (isSelected) cs.primary else ext.border
    val containerColor = when {
        isSelected -> cs.primary.copy(alpha = 0.08f)
        layout == NoteListLayout.GRID -> cs.surface
        else -> cs.background
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = if (layout == NoteListLayout.GRID || isSelected) {
            BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
        } else null,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (layout == NoteListLayout.GRID) NoteSpacing.md else NoteSpacing.lg,
                vertical = if (layout == NoteListLayout.COMPACT) NoteSpacing.md else NoteSpacing.md + 2.dp,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NoteSpacing.xs),
            ) {
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = cs.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (note.isQuickAccess) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Quick Access",
                        tint = ext.warning,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.syncStatus != SyncStatus.SYNCED) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ext.warning)
                            .semantics { contentDescription = "Pending sync" },
                    )
                }
            }

            val fullPreview = remember(note.id, note.contentMarkdown, note.excerpt) {
                MarkdownParser.formatPlainPreview(note.contentMarkdown).ifBlank { note.excerpt }
            }
            var isExpanded by remember(note.id) { mutableStateOf(false) }
            var hasOverflow by remember(note.id, fullPreview, layout) { mutableStateOf(false) }
            val collapsedMaxLines = if (layout == NoteListLayout.GRID) 4 else 2

            if (layout != NoteListLayout.COMPACT && fullPreview.isNotBlank()) {
                Spacer(Modifier.height(NoteSpacing.xs))
                Text(
                    text = fullPreview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted,
                    maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!isExpanded) {
                            hasOverflow = result.hasVisualOverflow
                        }
                    },
                )
                if (hasOverflow || isExpanded) {
                    Text(
                        text = if (isExpanded) "Show less" else "Show more",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        modifier = Modifier
                            .padding(top = NoteSpacing.xs)
                            .clickable { isExpanded = !isExpanded },
                    )
                }
            }

            Spacer(Modifier.height(NoteSpacing.xs + 2.dp))
            Text(
                text = formatShortTimestamp(note.trashedAt ?: note.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
            )
        }
    }
    if (layout != NoteListLayout.GRID) {
        HorizontalDivider(color = ext.border, thickness = 0.5.dp)
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val ext = LocalNoteColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(NoteSpacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ext.textMuted,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(NoteSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(NoteSpacing.xs))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textMuted,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(NoteSpacing.lg))
            action()
        }
    }
}

@Composable
fun SyncStatusBadge(
    isSignedIn: Boolean,
    isSyncing: Boolean,
    unsyncedCount: Int,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNoteColors.current
    val cs = MaterialTheme.colorScheme
    val (icon, tint, label) = when {
        isSyncing -> Triple(Icons.Rounded.CloudSync, cs.primary, "Syncing…")
        !isSignedIn -> Triple(Icons.Rounded.CloudOff, ext.textMuted, "Local only")
        unsyncedCount > 0 -> Triple(Icons.Rounded.CloudQueue, ext.warning, "$unsyncedCount pending")
        else -> Triple(Icons.Rounded.CloudDone, ext.success, "Synced")
    }
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Sync status: $label"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NoteSpacing.xs),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
fun AccentColorSwatchPicker(
    presets: List<AccentPreset>,
    selectedHex: String,
    onSelect: (AccentPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(NoteSpacing.md),
    ) {
        presets.forEach { preset ->
            val selected = preset.hex.equals(selectedHex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(preset.light)
                    .then(
                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                        else Modifier
                    )
                    .clickable(role = Role.RadioButton) { onSelect(preset) }
                    .semantics { contentDescription = "${preset.name}${if (selected) ", selected" else ""}" },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = preset.onLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

enum class FormatAction(val label: String, val icon: ImageVector) {
    HEADING("Heading", Icons.Rounded.Title),
    BOLD("Bold", Icons.Rounded.FormatBold),
    ITALIC("Italic", Icons.Rounded.FormatItalic),
    UNDERLINE("Underline", Icons.Rounded.FormatUnderlined),
    STRIKE("Strikethrough", Icons.Rounded.FormatStrikethrough),
    HIGHLIGHT("Highlight", Icons.Rounded.Highlight),
    CHECKLIST("Checklist", Icons.Rounded.CheckBox),
    BULLET("Bullet list", Icons.Rounded.FormatListBulleted),
    NUMBERED("Numbered list", Icons.Rounded.FormatListNumbered),
    QUOTE("Quote", Icons.Rounded.FormatQuote),
    CODE("Code block", Icons.Rounded.Code),
    WIKILINK("Link note", Icons.Rounded.Link),
    DIVIDER("Divider", Icons.Rounded.HorizontalRule),
}

enum class HighlightSwatch(val key: String, val label: String) {
    YELLOW("yellow", "Yellow"),
    GREEN("green", "Green"),
    BLUE("blue", "Blue"),
    PINK("pink", "Pink"),
}

@Composable
fun EditorFormattingToolbar(
    onAction: (FormatAction) -> Unit,
    showHighlightPicker: Boolean = false,
    onSelectHighlight: (HighlightSwatch) -> Unit = {},
    onDismissKeyboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNoteColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column {
            if (showHighlightPicker) {
                HorizontalDivider(color = ext.border, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.md),
                ) {
                    Text(
                        text = "Highlight:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                    )
                    HighlightSwatch.entries.forEach { swatch ->
                        val color = when (swatch) {
                            HighlightSwatch.YELLOW -> ext.highlightYellow
                            HighlightSwatch.GREEN -> ext.highlightGreen
                            HighlightSwatch.BLUE -> ext.highlightBlue
                            HighlightSwatch.PINK -> ext.highlightPink
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(1.dp, ext.borderInput, CircleShape)
                                .clickable(role = Role.Button) { onSelectHighlight(swatch) }
                                .semantics { contentDescription = "Highlight ${swatch.label}" },
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = NoteSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FormatAction.entries.forEach { action ->
                        val isHighlightActive = action == FormatAction.HIGHLIGHT && showHighlightPicker
                        IconButton(onClick = { onAction(action) }) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = if (isHighlightActive) MaterialTheme.colorScheme.primary else ext.textMuted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                if (onDismissKeyboard != null) {
                    IconButton(onClick = onDismissKeyboard) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Hide keyboard",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
