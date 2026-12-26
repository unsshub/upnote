package com.personal.notes.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.ui.components.EmptyStateView
import com.personal.notes.ui.components.NotebookCoverThumbnail
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotebooksGridScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onAddNotebook: () -> Unit,
    onOpenNotebook: (NoteFilterScope.Notebook) -> Unit,
    onEditNotebook: (NotebookEntity) -> Unit,
) {
    val notebookTree by appViewModel.notebookTree.collectAsState()
    val cs = MaterialTheme.colorScheme

    Scaffold(
        containerColor = cs.background,
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = cs.background),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = "Notebooks",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search notes", tint = cs.primary)
                    }
                    IconButton(onClick = onAddNotebook) {
                        Icon(Icons.Rounded.Add, contentDescription = "New notebook", tint = cs.primary)
                    }
                },
            )
        },
    ) { padding ->
        if (notebookTree.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Book,
                title = "No notebooks yet",
                subtitle = "Create a notebook with a custom cover to organize your notes.",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                action = {
                    Button(onClick = onAddNotebook) { Text("New Notebook") }
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(NoteSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(NoteSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(NoteSpacing.lg),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                items(notebookTree, key = { it.notebook.id }) { node ->
                    val nb = node.notebook
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                            .clip(MaterialTheme.shapes.large)
                            .combinedClickable(
                                onClick = { onOpenNotebook(NoteFilterScope.Notebook(nb.id, nb.name)) },
                                onLongClick = { onEditNotebook(nb) },
                            ),
                    ) {
                        NotebookCoverThumbnail(
                            coverColorHex = nb.coverColor,
                            coverImagePath = nb.coverImagePath,
                            contentDescription = nb.name,
                            shape = MaterialTheme.shapes.large,
                            iconSize = 48.dp,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Bottom dark scrim bar with notebook title & note count
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.68f),
                                        ),
                                    ),
                                )
                                .padding(horizontal = NoteSpacing.md, vertical = NoteSpacing.sm + 2.dp),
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = NoteSpacing.xs),
                                )
                                Text(
                                    text = node.noteCount.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
