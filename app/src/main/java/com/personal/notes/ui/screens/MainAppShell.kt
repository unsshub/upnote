package com.personal.notes.ui.screens

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personal.notes.PendingNoteOpen
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.TagEntity
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.ui.state.NotesAppViewModel
import kotlinx.coroutines.launch

object Routes {
    const val NOTES = "notes"
    const val NOTEBOOKS = "notebooks"
    const val EDITOR = "note/{noteId}"
    const val SEARCH = "search"
    const val TRASH = "trash"
    const val AUTH = "auth"
    const val SETTINGS = "settings"
    const val SETTINGS_THEME = "settings/theme"
    const val SETTINGS_EDITOR = "settings/editor"

    fun editor(noteId: String) = "note/$noteId"
}

@Composable
fun MainAppShell(
    repository: NotesRepository,
    appViewModel: NotesAppViewModel,
    pendingNoteOpen: PendingNoteOpen? = null,
    onConsumePendingNoteOpen: () -> Unit = {},
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val snackbarMsg by appViewModel.snackbarMessage.collectAsState()
    LaunchedEffect(snackbarMsg) {
        if (snackbarMsg != null) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            appViewModel.consumeSnackbar()
        }
    }

    // Open target note directly when launched or resumed from a reminder notification tap.
    // Keeps Routes.NOTES on the back stack so pressing Back returns to the note list.
    LaunchedEffect(pendingNoteOpen?.requestSeq) {
        val req = pendingNoteOpen ?: return@LaunchedEffect
        val targetNote = repository.getNoteById(req.noteId)
        onConsumePendingNoteOpen()
        if (targetNote == null || targetNote.isDeleted) {
            navController.popBackStack(Routes.NOTES, inclusive = false)
            snackbarHostState.showSnackbar("This note was deleted.")
        } else {
            navController.navigate(Routes.editor(targetNote.id)) {
                popUpTo(Routes.NOTES) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    var editingNotebook by remember { mutableStateOf<NotebookEntity?>(null) }
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    var managingTag by remember { mutableStateOf<TagEntity?>(null) }

    val allNotebooks by appViewModel.allNotebooks.collectAsState()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
            ) {
                DrawerContent(
                    appViewModel = appViewModel,
                    onSelectScope = { filterScope ->
                        appViewModel.selectScope(filterScope)
                        scope.launch { drawerState.close() }
                        navController.navigate(Routes.NOTES) {
                            popUpTo(Routes.NOTES) { inclusive = true }
                        }
                    },
                    onOpenNote = { noteId ->
                        scope.launch { drawerState.close() }
                        navController.navigate(Routes.editor(noteId))
                    },
                    onOpenNotebooksGrid = {
                        scope.launch { drawerState.close() }
                        navController.navigate(Routes.NOTEBOOKS)
                    },
                    onOpenTrash = {
                        scope.launch { drawerState.close() }
                        navController.navigate(Routes.TRASH)
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        navController.navigate(Routes.SETTINGS)
                    },
                    onAddNotebook = {
                        editingNotebook = null
                        showCreateNotebookDialog = true
                    },
                    onEditNotebook = { nb ->
                        editingNotebook = nb
                        showCreateNotebookDialog = true
                    },
                    onManageTag = { tag ->
                        managingTag = tag
                    },
                )
            }
        },
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.NOTES,
        ) {
            composable(Routes.NOTES) {
                NoteListScreen(
                    appViewModel = appViewModel,
                    repository = repository,
                    snackbarHostState = snackbarHostState,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId)) },
                )
            }
            composable(Routes.NOTEBOOKS) {
                NotebooksGridScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onAddNotebook = {
                        editingNotebook = null
                        showCreateNotebookDialog = true
                    },
                    onOpenNotebook = { nbScope ->
                        appViewModel.selectScope(nbScope)
                        navController.navigate(Routes.NOTES) {
                            popUpTo(Routes.NOTES) { inclusive = true }
                        }
                    },
                    onEditNotebook = { nb ->
                        editingNotebook = nb
                        showCreateNotebookDialog = true
                    },
                )
            }
            composable(
                route = Routes.EDITOR,
                arguments = listOf(navArgument("noteId") { type = NavType.StringType }),
            ) { entry ->
                val noteId = entry.arguments?.getString("noteId") ?: return@composable
                NoteEditorScreen(
                    noteId = noteId,
                    repository = repository,
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToNote = { targetId -> navController.navigate(Routes.editor(targetId)) },
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId)) },
                )
            }
            composable(Routes.TRASH) {
                TrashScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
            composable(Routes.AUTH) {
                AuthScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsHomeScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onOpenTheme = { navController.navigate(Routes.SETTINGS_THEME) },
                    onOpenEditor = { navController.navigate(Routes.SETTINGS_EDITOR) },
                )
            }
            composable(Routes.SETTINGS_THEME) {
                AppearanceSettingsScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
            composable(Routes.SETTINGS_EDITOR) {
                EditorSettingsScreen(
                    appViewModel = appViewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }
    }

    if (showCreateNotebookDialog) {
        CreateOrEditNotebookDialog(
            existing = editingNotebook,
            allNotebooks = allNotebooks,
            onDismiss = { showCreateNotebookDialog = false },
            onSave = { name, parentId, color, coverImagePath, onError ->
                appViewModel.saveNotebook(
                    id = editingNotebook?.id,
                    name = name,
                    parentId = parentId,
                    coverColor = color,
                    coverImagePath = coverImagePath,
                    onError = onError,
                    onDone = { showCreateNotebookDialog = false },
                )
            },
            onDelete = editingNotebook?.let { nb ->
                {
                    appViewModel.deleteNotebook(nb.id)
                    showCreateNotebookDialog = false
                }
            },
        )
    }

    managingTag?.let { tag ->
        TagManagementSheet(
            tag = tag,
            onDismiss = { managingTag = null },
            onRename = { newName, onError ->
                appViewModel.renameTag(tag.id, newName, onError) {
                    managingTag = null
                }
            },
            onToggleHidden = {
                appViewModel.toggleTagHidden(tag.id)
                managingTag = null
            },
            onDelete = {
                appViewModel.deleteTag(tag.id)
                managingTag = null
            },
        )
    }
}
