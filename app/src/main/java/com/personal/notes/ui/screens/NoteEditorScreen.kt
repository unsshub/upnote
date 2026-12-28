package com.personal.notes.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.personal.notes.data.attachments.ImageProcessor
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.CompletedTodoStyle
import com.personal.notes.data.model.NoteEntity
import com.personal.notes.sync.ChecklistEditorLogic
import kotlin.math.roundToInt
import com.personal.notes.data.model.ReminderEntity
import com.personal.notes.data.parser.MarkdownParser
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.data.sync.SyncWorker
import com.personal.notes.sync.ReminderScheduleParseResult
import com.personal.notes.sync.ReminderScheduleParser
import com.personal.notes.sync.ServerClockSync
import com.personal.notes.sync.TaskAttachmentParser
import com.personal.notes.ui.components.EditorFormattingToolbar
import com.personal.notes.ui.components.FormatAction
import com.personal.notes.ui.components.FullSizeImageLightboxDialog
import com.personal.notes.ui.components.HighlightSwatch
import com.personal.notes.ui.components.MarkdownVisualTransformation
import com.personal.notes.ui.components.TaskImageThumbnailRow
import com.personal.notes.ui.components.TaskLinksColumn
import com.personal.notes.ui.components.formatShortTimestamp
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    noteId: String,
    repository: NotesRepository,
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToNote: (String) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var isEditing by remember { mutableStateOf(false) }

    val note by repository.observeNoteById(noteId).collectAsState(initial = null)
    val backlinks by repository.observeBacklinks(noteId).collectAsState(initial = emptyList())
    val noteReminders by repository.observeRemindersForNote(noteId).collectAsState(initial = emptyList())
    val noteAttachments by repository.observeAttachmentsForNote(noteId).collectAsState(initial = emptyList())
    val attachmentUploadStates by repository.attachmentUploadStates.collectAsState()
    val prefs by appViewModel.preferences.collectAsState()

    val attachmentsById = remember(noteAttachments) { noteAttachments.associateBy { it.id } }
    var activeTaskLineForImage by remember(noteId) { mutableStateOf<Int?>(null) }
    var pendingCameraFile by remember(noteId) { mutableStateOf<java.io.File?>(null) }
    var viewingAttachment by remember(noteId) { mutableStateOf<Pair<Int, AttachmentEntity>?>(null) }

    var initialized by remember(noteId) { mutableStateOf(false) }
    var title by remember(noteId) { mutableStateOf("") }
    var bodyValue by remember(noteId) { mutableStateOf(TextFieldValue("")) }
    var lastSyncedLocalTitle by remember(noteId) { mutableStateOf("") }
    var lastSyncedLocalBody by remember(noteId) { mutableStateOf("") }

    val undoStack = remember(noteId) { mutableStateListOf<String>() }
    val redoStack = remember(noteId) { mutableStateListOf<String>() }

    var isFocusMode by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showRemindersSheet by remember { mutableStateOf(false) }
    var showNotebookPicker by remember { mutableStateOf(false) }
    var showHighlightPicker by remember { mutableStateOf(false) }

    // S07: In-note search state
    var showInNoteSearch by remember { mutableStateOf(false) }
    var inNoteQuery by remember { mutableStateOf("") }
    var activeMatchIndex by remember { mutableIntStateOf(0) }

    // [[ Wikilink autocomplete candidates
    var allActiveNotes by remember { mutableStateOf<List<NoteEntity>>(emptyList()) }
    LaunchedEffect(noteId) {
        allActiveNotes = repository.getAllActiveNotesOnce()
    }

    LaunchedEffect(note?.id, note?.version, note?.updatedAt) {
        val loaded = note ?: return@LaunchedEffect
        if (!initialized) {
            title = loaded.title
            bodyValue = TextFieldValue(loaded.contentMarkdown, TextRange(loaded.contentMarkdown.length))
            lastSyncedLocalTitle = loaded.title
            lastSyncedLocalBody = loaded.contentMarkdown
            initialized = true
        } else {
            // Refresh live when a remote pull updates the note, ONLY if the user is not currently typing unsaved edits
            val hasUnsavedLocalTyping = title != lastSyncedLocalTitle || bodyValue.text != lastSyncedLocalBody
            if (!hasUnsavedLocalTyping && (loaded.title != title || loaded.contentMarkdown != bodyValue.text)) {
                title = loaded.title
                val clampedCursor = bodyValue.selection.start.coerceIn(0, loaded.contentMarkdown.length)
                bodyValue = TextFieldValue(loaded.contentMarkdown, TextRange(clampedCursor))
                lastSyncedLocalTitle = loaded.title
                lastSyncedLocalBody = loaded.contentMarkdown
            }
        }
    }

    // Debounced local auto-save to Room
    LaunchedEffect(title, bodyValue.text, initialized) {
        if (!initialized) return@LaunchedEffect
        if (title == lastSyncedLocalTitle && bodyValue.text == lastSyncedLocalBody) return@LaunchedEffect
        delay(350)
        repository.saveNoteContent(noteId, title, bodyValue.text)
        lastSyncedLocalTitle = title
        lastSyncedLocalBody = bodyValue.text
    }

    // Flush save when leaving editor
    DisposableEffect(noteId) {
        onDispose {
            if (initialized) {
                scope.launch {
                    repository.saveNoteContent(noteId, title, bodyValue.text)
                }
            }
        }
    }

    val matchOffsets = remember(bodyValue.text, inNoteQuery) {
        MarkdownParser.findAllMatchOffsets(bodyValue.text, inNoteQuery)
    }

    // Detect active `[[query` trigger at cursor for wikilink autocomplete
    val wikiTriggerQuery = remember(bodyValue) {
        val cursor = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
        val before = bodyValue.text.substring(0, cursor)
        val openIdx = before.lastIndexOf("[[")
        val closeIdx = before.lastIndexOf("]]")
        if (openIdx >= 0 && openIdx > closeIdx) {
            val fragment = before.substring(openIdx + 2)
            if (!fragment.contains('\n')) fragment else null
        } else null
    }

    val wikiSuggestions = remember(wikiTriggerQuery, allActiveNotes) {
        if (wikiTriggerQuery == null) emptyList()
        else allActiveNotes
            .filter { it.id != noteId && it.title.contains(wikiTriggerQuery, ignoreCase = true) }
            .take(5)
    }

    fun applyBodyChange(newText: String, newCursor: Int, newSelectionEnd: Int = newCursor) {
        if (newText != bodyValue.text) {
            undoStack.add(bodyValue.text)
            if (undoStack.size > 50) undoStack.removeAt(0)
            redoStack.clear()
        }
        bodyValue = TextFieldValue(
            newText,
            TextRange(
                newCursor.coerceIn(0, newText.length),
                newSelectionEnd.coerceIn(0, newText.length),
            ),
        )
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        val lineIdx = activeTaskLineForImage ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val processed = ImageProcessor.processUriToAttachment(context, uri, "gallery.jpg")
            if (processed == null) {
                snackbarHostState.showSnackbar("Could not read selected image")
                return@launch
            }
            val savedAtt = repository.createImageAttachment(noteId, processed)
            val updatedBody = TaskAttachmentParser.appendImageToTaskLine(bodyValue.text, lineIdx, savedAtt.id, "photo")
            applyBodyChange(updatedBody, bodyValue.selection.start)
            repository.saveNoteContent(noteId, title, updatedBody)
            lastSyncedLocalBody = updatedBody
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok ->
        val lineIdx = activeTaskLineForImage
        val tmpFile = pendingCameraFile
        pendingCameraFile = null
        if (!ok || lineIdx == null || tmpFile == null || !tmpFile.exists()) return@rememberLauncherForActivityResult
        scope.launch {
            val processed = ImageProcessor.processBytesToAttachment(
                attachmentsDir = java.io.File(context.filesDir, "attachments"),
                rawBytes = tmpFile.readBytes(),
                fileNameHint = "camera.jpg",
            )
            if (processed == null) {
                snackbarHostState.showSnackbar("Could not save camera photo")
                return@launch
            }
            val savedAtt = repository.createImageAttachment(noteId, processed)
            val updatedBody = TaskAttachmentParser.appendImageToTaskLine(bodyValue.text, lineIdx, savedAtt.id, "camera")
            applyBodyChange(updatedBody, bodyValue.selection.start)
            repository.saveNoteContent(noteId, title, updatedBody)
            lastSyncedLocalBody = updatedBody
        }
    }

    fun handleFormatAction(action: FormatAction) {
        if (action == FormatAction.HIGHLIGHT) {
            showHighlightPicker = !showHighlightPicker
            return
        }
        if (action == FormatAction.CHECKLIST) {
            showHighlightPicker = false
            val res = ChecklistEditorLogic.toggleChecklistOnSelection(
                text = bodyValue.text,
                selectionStart = bodyValue.selection.start,
                selectionEnd = bodyValue.selection.end,
            )
            applyBodyChange(res.text, res.selectionStart, res.selectionEnd)
            return
        }
        showHighlightPicker = false
        val text = bodyValue.text
        val start = bodyValue.selection.min
        val end = bodyValue.selection.max
        val (updated, cursor) = when (action) {
            FormatAction.HEADING -> MarkdownParser.prefixCurrentLine(text, start, "## ")
            FormatAction.BOLD -> MarkdownParser.wrapSelection(text, start, end, "**", "**", "bold")
            FormatAction.ITALIC -> MarkdownParser.wrapSelection(text, start, end, "*", "*", "italic")
            FormatAction.UNDERLINE -> MarkdownParser.wrapSelection(text, start, end, "<u>", "</u>", "text")
            FormatAction.STRIKE -> MarkdownParser.wrapSelection(text, start, end, "~~", "~~", "text")
            FormatAction.HIGHLIGHT -> text to start
            FormatAction.CHECKLIST -> MarkdownParser.toggleOrInsertChecklistAtCursor(text, start)
            FormatAction.BULLET -> MarkdownParser.prefixCurrentLine(text, start, "- ")
            FormatAction.NUMBERED -> MarkdownParser.prefixCurrentLine(text, start, "1. ")
            FormatAction.QUOTE -> MarkdownParser.prefixCurrentLine(text, start, "> ")
            FormatAction.CODE -> MarkdownParser.wrapSelection(text, start, end, "\n```\n", "\n```\n", "code")
            FormatAction.WIKILINK -> MarkdownParser.wrapSelection(text, start, end, "[[", "]]", "")
            FormatAction.DIVIDER -> {
                val inserted = text.replaceRange(start, end, "\n---\n")
                inserted to (start + 5)
            }
        }
        applyBodyChange(updated, cursor)
    }

    fun applyHighlightSwatch(swatch: HighlightSwatch) {
        val text = bodyValue.text
        val start = bodyValue.selection.min
        val end = bodyValue.selection.max
        val prefix = if (swatch == HighlightSwatch.YELLOW) "==" else "==${swatch.key}:"
        val (updated, cursor) = MarkdownParser.wrapSelection(text, start, end, prefix, "==", "highlight")
        showHighlightPicker = false
        applyBodyChange(updated, cursor)
    }

    val cs = MaterialTheme.colorScheme
    val ext = LocalNoteColors.current
    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!isFocusMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                    navigationIcon = {
                        if (isEditing) {
                            TextButton(
                                onClick = {
                                    isEditing = false
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    scope.launch {
                                        repository.saveNoteContent(noteId, title, bodyValue.text)
                                        onNavigateBack()
                                    }
                                },
                            ) {
                                Text(
                                    text = "Done",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = cs.primary,
                                )
                            }
                        } else {
                            IconButton(onClick = {
                                scope.launch {
                                    repository.saveNoteContent(noteId, title, bodyValue.text)
                                    onNavigateBack()
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    title = {},
                    actions = {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    val prev = undoStack.removeAt(undoStack.lastIndex)
                                    redoStack.add(bodyValue.text)
                                    bodyValue = TextFieldValue(prev, TextRange(prev.length))
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    val next = redoStack.removeAt(redoStack.lastIndex)
                                    undoStack.add(bodyValue.text)
                                    bodyValue = TextFieldValue(next, TextRange(next.length))
                                }
                            },
                            enabled = redoStack.isNotEmpty(),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                        }
                        IconButton(onClick = { showRemindersSheet = true }) {
                            Icon(
                                Icons.Rounded.Notifications,
                                contentDescription = "Note reminders",
                                tint = if (noteReminders.any { !it.isCompleted }) cs.primary else cs.onBackground,
                            )
                        }
                        IconButton(onClick = { showInfoSheet = true }) {
                            Icon(Icons.Rounded.Info, contentDescription = "Note info and table of contents")
                        }
                        IconButton(onClick = { showActionsSheet = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Note actions")
                        }
                    },
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .navigationBarsPadding(),
            ) {
                if (wikiSuggestions.isNotEmpty()) {
                    Surface(
                        color = cs.surface,
                        tonalElevation = 4.dp,
                        modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) isEditing = true },
                    ) {
                        Column {
                            HorizontalDivider(color = ext.border)
                            wikiSuggestions.forEach { target ->
                                Text(
                                    text = "[[${target.title}]]",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val cursor = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
                                            val openIdx = bodyValue.text.lastIndexOf("[[", cursor)
                                            if (openIdx >= 0) {
                                                val inserted = "[[${target.title}]]"
                                                val updated = bodyValue.text.replaceRange(openIdx, cursor, inserted)
                                                applyBodyChange(updated, openIdx + inserted.length)
                                            }
                                        }
                                        .padding(horizontal = NoteSpacing.lg, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
                EditorFormattingToolbar(
                    onAction = ::handleFormatAction,
                    showHighlightPicker = showHighlightPicker,
                    onSelectHighlight = ::applyHighlightSwatch,
                    onDismissKeyboard = {
                        isEditing = false
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        scope.launch {
                            repository.saveNoteContent(noteId, title, bodyValue.text)
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = NoteSpacing.xl, vertical = NoteSpacing.md),
            ) {
                // S07: In-Note Search Bar
                if (showInNoteSearch) {
                    Surface(
                        color = cs.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = NoteSpacing.md),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = NoteSpacing.sm, vertical = 4.dp),
                        ) {
                            OutlinedTextField(
                                value = inNoteQuery,
                                onValueChange = {
                                    inNoteQuery = it
                                    activeMatchIndex = 0
                                },
                                placeholder = { Text("Find in note…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (matchOffsets.isEmpty()) "0/0" else "${activeMatchIndex + 1}/${matchOffsets.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (matchOffsets.isNotEmpty()) {
                                        activeMatchIndex = (activeMatchIndex - 1 + matchOffsets.size) % matchOffsets.size
                                        val range = matchOffsets[activeMatchIndex]
                                        bodyValue = bodyValue.copy(selection = TextRange(range.first, range.last + 1))
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                            }
                            IconButton(
                                onClick = {
                                    if (matchOffsets.isNotEmpty()) {
                                        activeMatchIndex = (activeMatchIndex + 1) % matchOffsets.size
                                        val range = matchOffsets[activeMatchIndex]
                                        bodyValue = bodyValue.copy(selection = TextRange(range.first, range.last + 1))
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                            }
                            IconButton(onClick = {
                                showInNoteSearch = false
                                inNoteQuery = ""
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close search")
                            }
                        }
                    }
                }

                // Title field
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.displaySmall.copy(color = cs.onBackground),
                    cursorBrush = SolidColor(cs.primary),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title",
                                style = MaterialTheme.typography.displaySmall,
                                color = ext.textMuted.copy(alpha = 0.6f),
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) isEditing = true },
                )

                Spacer(Modifier.height(NoteSpacing.md))

                // Interactive 1-tap checklist strip when note has to-do items
                val checklistItems = remember(bodyValue.text) {
                    MarkdownParser.extractChecklistItems(bodyValue.text)
                }
                var tasksExpanded by remember(noteId) { mutableStateOf(false) }
                var anyTaskOverflows by remember(noteId, checklistItems) { mutableStateOf(false) }
                if (checklistItems.isNotEmpty() && !isFocusMode) {
                    val doneCount = checklistItems.count { it.checked }
                    Surface(
                        color = cs.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = NoteSpacing.md),
                    ) {
                        Column(modifier = Modifier.padding(NoteSpacing.md)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Tasks ($doneCount/${checklistItems.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.textMuted,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
                                ) {
                                    if (noteAttachments.any { !it.isDeleted }) {
                                        Text(
                                            text = if (prefs.largeImages) "Large images: On" else "Large images",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (prefs.largeImages) cs.primary else ext.textMuted,
                                            modifier = Modifier
                                                .clickable { appViewModel.updateLargeImages(!prefs.largeImages) }
                                                .padding(horizontal = NoteSpacing.xs, vertical = 2.dp),
                                        )
                                    }
                                    if (anyTaskOverflows || tasksExpanded) {
                                        Text(
                                            text = if (tasksExpanded) "Show less" else "Show more",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = cs.primary,
                                            modifier = Modifier
                                                .clickable { tasksExpanded = !tasksExpanded }
                                                .padding(horizontal = NoteSpacing.xs, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            checklistItems.forEach { item ->
                                val parsedRefs = remember(item.text) { TaskAttachmentParser.parseTaskLine(item.text) }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = if (tasksExpanded) Alignment.Top else Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val toggled = MarkdownParser.toggleChecklistLine(bodyValue.text, item.lineIndex)
                                                applyBodyChange(toggled, bodyValue.selection.start)
                                            },
                                    ) {
                                        Checkbox(
                                            checked = item.checked,
                                            onCheckedChange = {
                                                val toggled = MarkdownParser.toggleChecklistLine(bodyValue.text, item.lineIndex)
                                                applyBodyChange(toggled, bodyValue.selection.start)
                                            },
                                        )
                                        val todoDecoration = if (item.checked && prefs.completedTodoStyle == CompletedTodoStyle.STRIKETHROUGH) {
                                            TextDecoration.LineThrough
                                        } else TextDecoration.None
                                        val todoColor = if (item.checked && prefs.completedTodoStyle != CompletedTodoStyle.NORMAL) {
                                            ext.textMuted
                                        } else cs.onSurface
                                        Text(
                                            text = parsedRefs.displayText.ifBlank { "(task)" },
                                            style = MaterialTheme.typography.bodyMedium.copy(textDecoration = todoDecoration),
                                            color = todoColor,
                                            maxLines = if (tasksExpanded) Int.MAX_VALUE else 1,
                                            overflow = TextOverflow.Ellipsis,
                                            onTextLayout = { result ->
                                                if (!tasksExpanded && result.hasVisualOverflow) {
                                                    anyTaskOverflows = true
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .then(
                                                    if (tasksExpanded) Modifier.padding(top = 12.dp, bottom = 8.dp)
                                                    else Modifier,
                                                ),
                                        )
                                        IconButton(
                                            onClick = {
                                                activeTaskLineForImage = item.lineIndex
                                                galleryLauncher.launch("image/*")
                                            },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = "Add image from gallery",
                                                tint = ext.textMuted,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                activeTaskLineForImage = item.lineIndex
                                                val tmp = ImageProcessor.createCameraTempFile(context)
                                                pendingCameraFile = tmp
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    tmp,
                                                )
                                                cameraLauncher.launch(uri)
                                            },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhotoCamera,
                                                contentDescription = "Take photo with camera",
                                                tint = ext.textMuted,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    TaskImageThumbnailRow(
                                        attachmentIds = parsedRefs.attachmentIds,
                                        attachmentsById = attachmentsById,
                                        uploadStates = attachmentUploadStates,
                                        onTapImage = { att -> viewingAttachment = item.lineIndex to att },
                                        onRetryUpload = { appViewModel.triggerSync() },
                                        largeImages = prefs.largeImages,
                                    )
                                    TaskLinksColumn(links = parsedRefs.links)
                                }
                            }
                        }
                    }
                }

                // Clickable links found elsewhere in the note body (keeps URL text editable in editor)
                val bodyOnlyLinks = remember(bodyValue.text, checklistItems) {
                    val taskUrls = checklistItems.flatMap { TaskAttachmentParser.parseTaskLine(it.text).links }
                        .map { it.url }
                        .toSet()
                    TaskAttachmentParser.extractSafeWebUrls(bodyValue.text).filterNot { it.url in taskUrls }
                }
                if (bodyOnlyLinks.isNotEmpty() && !isFocusMode) {
                    TaskLinksColumn(
                        links = bodyOnlyLinks,
                        startPadding = 0.dp,
                    )
                    Spacer(Modifier.height(NoteSpacing.sm))
                }

                // Body Markdown / Rich-text canvas with live VisualTransformation styling
                val bodyFontSize = prefs.fontSizeSp.sp
                val bodyLineHeight = (prefs.fontSizeSp * prefs.lineSpacing).sp
                val markdownVisualTransformation = remember(cs.primary, cs.surfaceVariant, ext, prefs.completedTodoStyle) {
                    MarkdownVisualTransformation(
                        primaryColor = cs.primary,
                        codeBgColor = cs.surfaceVariant,
                        ext = ext,
                        completedTodoStyle = prefs.completedTodoStyle,
                    )
                }
                val checklistPrefixes = remember(bodyValue.text) {
                    ChecklistEditorLogic.findChecklistPrefixes(bodyValue.text)
                }
                var bodyTextLayout by remember(noteId) { mutableStateOf<TextLayoutResult?>(null) }
                val density = LocalDensity.current
                val checkboxBoxSizePx = with(density) { 26.dp.roundToPx() }

                Box(modifier = Modifier.fillMaxWidth()) {
                    BasicTextField(
                        value = bodyValue,
                        onValueChange = { updated ->
                            val smartResult = if (updated.selection.collapsed) {
                                ChecklistEditorLogic.handleTextChange(
                                    oldText = bodyValue.text,
                                    newText = updated.text,
                                    newCursor = updated.selection.start,
                                )
                            } else {
                                null
                            }
                            val finalValue = if (smartResult != null) {
                                TextFieldValue(
                                    text = smartResult.text,
                                    selection = TextRange(smartResult.selectionStart, smartResult.selectionEnd),
                                )
                            } else {
                                updated
                            }
                            if (finalValue.text != bodyValue.text) {
                                undoStack.add(bodyValue.text)
                                if (undoStack.size > 50) undoStack.removeAt(0)
                                redoStack.clear()
                            }
                            bodyValue = finalValue
                        },
                        onTextLayout = { bodyTextLayout = it },
                        visualTransformation = markdownVisualTransformation,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = cs.onBackground,
                            fontSize = bodyFontSize,
                            lineHeight = bodyLineHeight,
                        ),
                        cursorBrush = SolidColor(cs.primary),
                        decorationBox = { inner ->
                            if (bodyValue.text.isEmpty()) {
                                Text(
                                    text = "Start writing… (supports # headings, **bold**, [] checklists, #tags, [[links]])",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = bodyFontSize,
                                        lineHeight = bodyLineHeight,
                                    ),
                                    color = ext.textMuted.copy(alpha = 0.6f),
                                )
                            }
                            inner()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused) isEditing = true }
                            .padding(bottom = if (prefs.typewriterMode) 280.dp else 120.dp),
                    )

                    val layout = bodyTextLayout
                    if (layout != null && layout.layoutInput.text.text == bodyValue.text) {
                        checklistPrefixes.forEach { span ->
                            if (span.prefixStart < layout.layoutInput.text.length) {
                                val box = layout.getBoundingBox(span.prefixStart)
                                val layoutLine = layout.getLineForOffset(span.prefixStart)
                                val lineCenterY = (layout.getLineTop(layoutLine) + layout.getLineBottom(layoutLine)) / 2f
                                val xPx = box.left.roundToInt()
                                val yPx = (lineCenterY - checkboxBoxSizePx / 2f).roundToInt().coerceAtLeast(0)
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .offset { IntOffset(xPx, yPx) }
                                        .size(26.dp)
                                        .clickable {
                                            val toggled = ChecklistEditorLogic.toggleTaskChecked(bodyValue.text, span.lineIndex)
                                            applyBodyChange(toggled, bodyValue.selection.start, bodyValue.selection.end)
                                        },
                                ) {
                                    Icon(
                                        imageVector = if (span.checked) {
                                            Icons.Rounded.CheckBox
                                        } else {
                                            Icons.Rounded.CheckBoxOutlineBlank
                                        },
                                        contentDescription = if (span.checked) "Uncheck task" else "Check task",
                                        tint = if (span.checked) cs.primary else ext.textMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating exit Focus Mode button
            if (isFocusMode) {
                IconButton(
                    onClick = { isFocusMode = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(NoteSpacing.sm)
                        .background(cs.surface.copy(alpha = 0.85f), MaterialTheme.shapes.small),
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit Focus Mode")
                }
            }
        }
    }

    // S05: Note Actions Sheet
    val currentNote = note
    if (showActionsSheet && currentNote != null) {
        NoteActionsSheet(
            note = currentNote,
            onDismiss = { showActionsSheet = false },
            onTogglePin = {
                appViewModel.togglePin(noteId)
                showActionsSheet = false
            },
            onToggleQuickAccess = {
                appViewModel.toggleQuickAccess(noteId)
                showActionsSheet = false
            },
            onOpenNotebooks = {
                showActionsSheet = false
                showNotebookPicker = true
            },
            onSearchInNote = {
                showActionsSheet = false
                showInNoteSearch = true
            },
            onToggleFocusMode = {
                isFocusMode = !isFocusMode
                showActionsSheet = false
            },
            onCopyMarkdown = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val fullMd = if (title.isBlank()) bodyValue.text else "# $title\n\n${bodyValue.text}"
                cm.setPrimaryClip(ClipData.newPlainText("Markdown", fullMd))
                showActionsSheet = false
                scope.launch { snackbarHostState.showSnackbar("Copied as Markdown") }
            },
            onPasteMarkdown = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (clip.isNotEmpty()) {
                    val start = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                    val end = bodyValue.selection.max.coerceIn(start, bodyValue.text.length)
                    val updated = bodyValue.text.replaceRange(start, end, clip)
                    applyBodyChange(updated, start + clip.length)
                    scope.launch { snackbarHostState.showSnackbar("Pasted Markdown") }
                }
                showActionsSheet = false
            },
            onDuplicate = {
                appViewModel.duplicateNote(noteId)
                showActionsSheet = false
            },
            onMoveToTrash = {
                appViewModel.moveNoteToTrash(noteId)
                showActionsSheet = false
                onNavigateBack()
            },
        )
    }

    // S06: Note Info, Word Count, Heading TOC & Backlinks Sheet
    if (showInfoSheet && currentNote != null) {
        val stats = remember(title, bodyValue.text) { MarkdownParser.computeStats(title, bodyValue.text) }
        val headings = remember(bodyValue.text) { MarkdownParser.extractHeadings(bodyValue.text) }

        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            containerColor = cs.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = NoteSpacing.lg, vertical = NoteSpacing.sm),
            ) {
                Text("Note Info", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(NoteSpacing.md))

                InfoRow("Created", formatShortTimestamp(currentNote.createdAt))
                InfoRow("Updated", formatShortTimestamp(currentNote.updatedAt))
                InfoRow("Words", stats.words.toString())
                InfoRow("Characters", stats.characters.toString())
                InfoRow("Sentences", stats.sentences.toString())
                InfoRow("Paragraphs", stats.paragraphs.toString())

                Spacer(Modifier.height(NoteSpacing.md))
                HorizontalDivider(color = ext.border)
                Spacer(Modifier.height(NoteSpacing.md))

                Text("Table of Contents", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                Spacer(Modifier.height(NoteSpacing.xs))
                if (headings.isEmpty()) {
                    Text("Add # headings to build a table of contents.", style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
                } else {
                    headings.forEach { h ->
                        Text(
                            text = h.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (h.level <= 2) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    bodyValue = bodyValue.copy(selection = TextRange(h.charOffset.coerceAtMost(bodyValue.text.length)))
                                    showInfoSheet = false
                                }
                                .padding(start = ((h.level - 1) * 12).dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                }

                Spacer(Modifier.height(NoteSpacing.md))
                HorizontalDivider(color = ext.border)
                Spacer(Modifier.height(NoteSpacing.md))

                Text("Links to This Note (${backlinks.size})", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                Spacer(Modifier.height(NoteSpacing.xs))
                if (backlinks.isEmpty()) {
                    Text("No incoming [[links]] yet.", style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
                } else {
                    backlinks.forEach { source ->
                        Text(
                            text = source.title.ifBlank { "Untitled" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showInfoSheet = false
                                    onNavigateToNote(source.id)
                                }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(NoteSpacing.xl))
            }
        }
    }

    if (showNotebookPicker) {
        NotebookPickerSheet(
            noteId = noteId,
            repository = repository,
            appViewModel = appViewModel,
            onDismiss = { showNotebookPicker = false },
        )
    }

    viewingAttachment?.let { (taskLineIdx, att) ->
        val stPair = attachmentUploadStates[att.id]
        val state = stPair?.first ?: if (att.syncStatus == com.personal.notes.data.model.SyncStatus.SYNCED) "SYNCED" else "PENDING"
        FullSizeImageLightboxDialog(
            attachment = att,
            uploadState = state,
            uploadError = stPair?.second,
            onDismiss = { viewingAttachment = null },
            onRetryUpload = {
                appViewModel.triggerSync()
                viewingAttachment = null
            },
            onRemoveFromTask = {
                viewingAttachment = null
                val previousBody = bodyValue.text
                val updatedBody = TaskAttachmentParser.removeImageFromTaskLine(previousBody, taskLineIdx, att.id)
                applyBodyChange(updatedBody, bodyValue.selection.start)
                scope.launch {
                    repository.softDeleteAttachment(att.id)
                    repository.saveNoteContent(noteId, title, updatedBody)
                    lastSyncedLocalBody = updatedBody
                    val res = snackbarHostState.showSnackbar(
                        message = "Image removed from task",
                        actionLabel = "Undo",
                    )
                    if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                        repository.restoreAttachment(att.id)
                        applyBodyChange(previousBody, bodyValue.selection.start)
                        repository.saveNoteContent(noteId, title, previousBody)
                        lastSyncedLocalBody = previousBody
                    }
                }
            },
        )
    }

    if (showRemindersSheet) {
        var reminderTitle by remember(noteId) { mutableStateOf(title.ifBlank { "Note reminder" }) }
        var customDateTime by remember(noteId) { mutableStateOf(ReminderScheduleParser.defaultInputText()) }
        var parseError by remember { mutableStateOf<String?>(null) }
        var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

        var hasNotifPerm by remember { mutableStateOf(ReminderAlarmScheduler.hasNotificationPermission(context)) }
        var canExactAlarm by remember { mutableStateOf(ReminderAlarmScheduler.canScheduleExactAlarms(context)) }

        val notifPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            hasNotifPerm = granted
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showRemindersSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = NoteSpacing.xl, vertical = NoteSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(NoteSpacing.md),
            ) {
                Text("Note Reminders", style = MaterialTheme.typography.titleLarge)

                // Notification permission prompt (Android 13+)
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = NoteSpacing.md, vertical = NoteSpacing.xs),
                        ) {
                            Text(
                                text = "Notifications are disabled for reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Allow")
                            }
                        }
                    }
                }

                // Exact alarm permission prompt (Android 12+)
                if (!canExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = NoteSpacing.md, vertical = NoteSpacing.xs),
                        ) {
                            Text(
                                text = "Allow exact alarms so reminders fire on time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                ReminderAlarmScheduler.openExactAlarmSettings(context)
                                canExactAlarm = ReminderAlarmScheduler.canScheduleExactAlarms(context)
                            }) {
                                Text("Settings")
                            }
                        }
                    }
                }

                // 1. Reminder title (same order as Desktop)
                OutlinedTextField(
                    value = reminderTitle,
                    onValueChange = { reminderTitle = it },
                    label = { Text("Reminder title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 2. Quick shortcuts (+15m, +1h, +1d) — large touch targets, wraps cleanly on small screens / large fonts
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(
                        "+15m" to 15 * 60_000L,
                        "+1h" to 60 * 60_000L,
                        "+1d" to 24 * 60 * 60_000L,
                    ).forEach { (label, offsetMs) ->
                        OutlinedButton(
                            onClick = {
                                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                scope.launch {
                                    val triggerAt = ServerClockSync.nowTrueUtcMs() + offsetMs
                                    val saved = repository.createOrUpdateReminder(
                                        noteId = noteId,
                                        title = reminderTitle.ifBlank { title.ifBlank { "Reminder" } },
                                        triggerAt = triggerAt,
                                    )
                                    ReminderAlarmScheduler.schedule(context, saved)
                                    runCatching { SyncWorker.enqueueImmediate(context) }
                                    snackbarHostState.showSnackbar("Reminder set ($label)")
                                }
                            },
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                // 3. Date & time field (same YYYY-MM-DD HH:mm format as Desktop, no clock dial)
                OutlinedTextField(
                    value = customDateTime,
                    onValueChange = {
                        customDateTime = it
                        parseError = null
                    },
                    label = { Text(ReminderScheduleParser.INPUT_LABEL) },
                    singleLine = true,
                    isError = parseError != null,
                    supportingText = parseError?.let { msg ->
                        { Text(msg, color = MaterialTheme.colorScheme.error) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // 4. Primary Schedule button (large touch target)
                Button(
                    onClick = {
                        when (val res = ReminderScheduleParser.parseAndValidateFuture(customDateTime)) {
                            is ReminderScheduleParseResult.Invalid -> parseError = res.message
                            is ReminderScheduleParseResult.Valid -> {
                                parseError = null
                                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                scope.launch {
                                    val saved = repository.createOrUpdateReminder(
                                        noteId = noteId,
                                        title = reminderTitle.ifBlank { title.ifBlank { "Reminder" } },
                                        triggerAt = res.epochMs,
                                    )
                                    ReminderAlarmScheduler.schedule(context, saved)
                                    runCatching { SyncWorker.enqueueImmediate(context) }
                                    customDateTime = ReminderScheduleParser.defaultInputText()
                                    snackbarHostState.showSnackbar(
                                        "Reminder set for ${formatShortTimestamp(ServerClockSync.trueUtcToDeviceRtcMs(res.epochMs))}",
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Schedule Reminder")
                }

                if (noteReminders.isEmpty()) {
                    Text(
                        text = "No reminders on this note yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                    )
                } else {
                    HorizontalDivider(color = ext.border)
                    noteReminders.forEach { rem ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Checkbox(
                                checked = rem.isCompleted,
                                onCheckedChange = { checked ->
                                    scope.launch {
                                        val updated = repository.setReminderCompleted(rem.id, checked)
                                        if (checked) {
                                            ReminderAlarmScheduler.cancel(context, rem.id)
                                        } else if (updated != null) {
                                            ReminderAlarmScheduler.schedule(context, updated)
                                        }
                                        runCatching { SyncWorker.enqueueImmediate(context) }
                                    }
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                )
                                Text(
                                    text = formatShortTimestamp(
                                        ServerClockSync.trueUtcToDeviceRtcMs(rem.snoozedUntil ?: rem.triggerAt),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted,
                                )
                            }
                            IconButton(onClick = { editingReminder = rem }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit reminder")
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    repository.deleteReminder(rem.id)
                                    ReminderAlarmScheduler.cancel(context, rem.id)
                                    runCatching { SyncWorker.enqueueImmediate(context) }
                                }
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(NoteSpacing.xl))
            }
        }

        // Edit Reminder Dialog — exact match to Desktop's EditReminderDialog (scrollable for touch & large fonts)
        editingReminder?.let { target ->
            var editTitle by remember(target.id) { mutableStateOf(target.title) }
            var editDateTime by remember(target.id) {
                mutableStateOf(ReminderScheduleParser.formatForInput(target.snoozedUntil ?: target.triggerAt))
            }
            var editError by remember(target.id) { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { editingReminder = null },
                title = { Text("Edit Reminder") },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(NoteSpacing.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("Reminder title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editDateTime,
                            onValueChange = {
                                editDateTime = it
                                editError = null
                            },
                            label = { Text(ReminderScheduleParser.INPUT_LABEL) },
                            singleLine = true,
                            isError = editError != null,
                            supportingText = editError?.let { msg ->
                                { Text(msg, color = MaterialTheme.colorScheme.error) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = editTitle.isNotBlank(),
                        onClick = {
                            when (val res = ReminderScheduleParser.parseAndValidateFuture(editDateTime)) {
                                is ReminderScheduleParseResult.Invalid -> editError = res.message
                                is ReminderScheduleParseResult.Valid -> {
                                    editingReminder = null
                                    scope.launch {
                                        ReminderAlarmScheduler.cancel(context, target.id)
                                        val saved = repository.createOrUpdateReminder(
                                            id = target.id,
                                            noteId = noteId,
                                            title = editTitle.trim(),
                                            triggerAt = res.epochMs,
                                        )
                                        ReminderAlarmScheduler.schedule(context, saved)
                                        runCatching { SyncWorker.enqueueImmediate(context) }
                                        snackbarHostState.showSnackbar(
                                            "Reminder updated to ${formatShortTimestamp(ServerClockSync.trueUtcToDeviceRtcMs(res.epochMs))}",
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(
                        onClick = { editingReminder = null },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalNoteColors.current.textMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
