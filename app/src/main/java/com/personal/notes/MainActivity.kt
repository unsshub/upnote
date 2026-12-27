package com.personal.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.notes.ui.screens.MainAppShell
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.FolioNotesTheme

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        (application as? NotesApplication)?.syncCoordinator?.onAppForegrounded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as NotesApplication).repository
        setContent {
            val appViewModel: NotesAppViewModel = viewModel(
                factory = NotesAppViewModel.factory(repo),
            )
            val prefs by appViewModel.preferences.collectAsState()
            FolioNotesTheme(preferences = prefs) {
                MainAppShell(
                    repository = repo,
                    appViewModel = appViewModel,
                )
            }
        }
    }
}
