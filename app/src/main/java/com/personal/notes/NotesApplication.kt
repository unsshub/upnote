package com.personal.notes

import android.app.Application
import androidx.work.Configuration
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.data.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotesApplication : Application(), Configuration.Provider {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: NotesRepository
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        val database = NotesDatabase.getInstance(this)
        val prefs = PreferencesRepository(this)
        repository = NotesRepository(database.notesDao(), prefs)
        appScope.launch {
            repository.seedInitialDataIfEmpty()
        }
        runCatching { SyncWorker.schedulePeriodic(this) }
    }
}
