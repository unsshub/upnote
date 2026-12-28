package com.personal.notes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.ui.screens.MainAppShell
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.FolioNotesTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicLong

data class PendingNoteOpen(
    val noteId: String,
    val requestSeq: Long,
)

class MainActivity : ComponentActivity() {
    private val pendingNoteOpen = MutableStateFlow<PendingNoteOpen?>(null)
    private val requestCounter = AtomicLong(1L)

    override fun onStart() {
        super.onStart()
        (application as? NotesApplication)?.syncCoordinator?.onAppForegrounded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        val repo = (application as NotesApplication).repository
        setContent {
            val appViewModel: NotesAppViewModel = viewModel(
                factory = NotesAppViewModel.factory(repo),
            )
            val prefs by appViewModel.preferences.collectAsState()
            val pendingOpen by pendingNoteOpen.collectAsState()
            FolioNotesTheme(preferences = prefs) {
                MainAppShell(
                    repository = repo,
                    appViewModel = appViewModel,
                    pendingNoteOpen = pendingOpen,
                    onConsumePendingNoteOpen = { pendingNoteOpen.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val noteId = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_NOTE_ID)
            ?.takeIf { it.isNotBlank() } ?: return
        pendingNoteOpen.value = PendingNoteOpen(
            noteId = noteId,
            requestSeq = requestCounter.getAndIncrement(),
        )
    }
}
