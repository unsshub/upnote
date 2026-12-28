package com.personal.notes.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.notes.data.model.CompletedTodoStyle
import com.personal.notes.data.model.DefaultHeadingStyle
import com.personal.notes.data.model.FontFamilyChoice
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.ThemeMode
import com.personal.notes.ui.components.AccentColorSwatchPicker
import com.personal.notes.ui.components.SyncStatusBadge
import com.personal.notes.ui.components.formatShortTimestamp
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.AccentPresets
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** S14: Settings Home */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHomeScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenEditor: () -> Unit,
) {
    val prefs by appViewModel.preferences.collectAsState()
    val isSyncing by appViewModel.isSyncing.collectAsState()
    val lastSyncError by appViewModel.lastSyncError.collectAsState()
    val unsyncedCount by appViewModel.unsyncedCount.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val cs = MaterialTheme.colorScheme
    val ext = LocalNoteColors.current

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                appViewModel.exportExternalBackup(out) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val input = context.contentResolver.openInputStream(uri)
            if (input != null) {
                appViewModel.restoreExternalBackup(input) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        }
    }

    Scaffold(
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Account & Sync card
            Surface(
                color = cs.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NoteSpacing.lg),
            ) {
                Column(modifier = Modifier.padding(NoteSpacing.lg)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = prefs.signedInEmail ?: "Offline Mode",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        SyncStatusBadge(
                            isSignedIn = prefs.signedInEmail != null,
                            isSyncing = isSyncing,
                            unsyncedCount = unsyncedCount,
                        )
                    }
                    Spacer(Modifier.height(NoteSpacing.xs))
                    Text(
                        text = prefs.lastSyncedAt?.let { "Last synced ${formatShortTimestamp(it)}" }
                            ?: "Notes are stored locally in SQLite.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                    )
                    if (lastSyncError != null) {
                        Spacer(Modifier.height(NoteSpacing.xs))
                        Text(
                            text = "Sync error: $lastSyncError",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(NoteSpacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                        if (prefs.signedInEmail == null) {
                            Button(onClick = onOpenAuth) { Text("Sign in to sync") }
                        } else {
                            Button(onClick = { appViewModel.triggerSync() }) { Text("Sync now") }
                            TextButton(onClick = { appViewModel.signOut() }) { Text("Sign out") }
                        }
                    }
                }
            }

            SettingsNavRow("Appearance & Themes", "Light/Dark mode, accent colors, list density", onOpenTheme)
            HorizontalDivider(color = ext.border)
            SettingsNavRow("Editor", "Fonts, size, line spacing, Typewriter mode", onOpenEditor)
            HorizontalDivider(color = ext.border)
            SettingsNavRow(
                title = "Export backup file (outside app)",
                subtitle = "Save a restorable JSON backup to Downloads or external storage",
                onClick = {
                    val fileName = "folio-notes-backup-${System.currentTimeMillis()}.json"
                    exportBackupLauncher.launch(fileName)
                },
            )
            HorizontalDivider(color = ext.border)
            SettingsNavRow(
                title = "Restore from backup file",
                subtitle = "Import notes, notebooks, tags, and reminders from a backup file",
                onClick = {
                    restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                },
            )
            HorizontalDivider(color = ext.border)
            SettingsNavRow(
                title = "Export all notes as Markdown",
                subtitle = "Copy a clean Markdown backup bundle to clipboard",
                onClick = {
                    appViewModel.exportMarkdownBundle { bundle ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Folio Notes Backup", bundle))
                        scope.launch { snackbarHostState.showSnackbar("Markdown backup copied to clipboard") }
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LocalNoteColors.current.textMuted)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = LocalNoteColors.current.textMuted)
    }
}

/** S15: Appearance & Theme Settings */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
) {
    val prefs by appViewModel.preferences.collectAsState()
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
                title = { Text("Appearance & Themes") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(NoteSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NoteSpacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { appViewModel.updateThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Accent color", style = MaterialTheme.typography.titleMedium)
                AccentColorSwatchPicker(
                    presets = AccentPresets,
                    selectedHex = prefs.accentHex,
                    onSelect = { appViewModel.updateAccentHex(it.hex) },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Note list layout", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    NoteListLayout.entries.forEach { layout ->
                        FilterChip(
                            selected = prefs.noteListLayout == layout,
                            onClick = { appViewModel.updateListLayout(layout) },
                            label = { Text(layout.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = NoteSpacing.md)) {
                    Text("Large images", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Show images and screenshots at original size (shrunk to fit width, never upscaled). Remembered on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                    )
                }
                Switch(
                    checked = prefs.largeImages,
                    onCheckedChange = { appViewModel.updateLargeImages(it) },
                )
            }

            Surface(
                color = cs.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(NoteSpacing.lg)) {
                    Text("Live Preview", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    Spacer(Modifier.height(NoteSpacing.xs))
                    Text("Clean, distraction-free notes", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Your theme and accent tokens update immediately across every screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                    )
                }
            }
        }
    }
}

/** S16: Editor Settings */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSettingsScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
) {
    val prefs by appViewModel.preferences.collectAsState()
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
                title = { Text("Editor Settings") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(NoteSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NoteSpacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Font family", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    FontFamilyChoice.entries.forEach { family ->
                        FilterChip(
                            selected = prefs.fontFamily == family,
                            onClick = { appViewModel.updateFontFamily(family) },
                            label = { Text(family.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Column {
                Text("Font size: ${prefs.fontSizeSp} sp", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = prefs.fontSizeSp.toFloat(),
                    onValueChange = { appViewModel.updateFontSize(it.roundToInt()) },
                    valueRange = 12f..26f,
                )
            }

            Column {
                Text("Line spacing: ${"%.1f".format(prefs.lineSpacing)}x", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = prefs.lineSpacing,
                    onValueChange = { appViewModel.updateLineSpacing((it * 10).roundToInt() / 10f) },
                    valueRange = 1.1f..2.2f,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Default heading style", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    DefaultHeadingStyle.entries.forEach { style ->
                        FilterChip(
                            selected = prefs.defaultHeadingStyle == style,
                            onClick = { appViewModel.updateDefaultHeading(style) },
                            label = { Text(style.name) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                Text("Completed to-do style", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm)) {
                    CompletedTodoStyle.entries.forEach { style ->
                        FilterChip(
                            selected = prefs.completedTodoStyle == style,
                            onClick = { appViewModel.updateCompletedTodoStyle(style) },
                            label = { Text(style.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Typewriter mode", style = MaterialTheme.typography.bodyLarge)
                    Text("Keep extra breathing room below the cursor", style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
                }
                Switch(
                    checked = prefs.typewriterMode,
                    onCheckedChange = { appViewModel.updateTypewriterMode(it) },
                )
            }

            Surface(
                color = cs.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "The quick brown fox jumps over the lazy dog.\nFocus on clarity, rhythm, and calm typography.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = prefs.fontSizeSp.sp,
                        lineHeight = (prefs.fontSizeSp * prefs.lineSpacing).sp,
                    ),
                    modifier = Modifier.padding(NoteSpacing.lg),
                )
            }
        }
    }
}
