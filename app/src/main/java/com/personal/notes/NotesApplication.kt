package com.personal.notes

import android.app.Application
import androidx.work.Configuration
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.data.sync.SyncWorker
import com.personal.notes.sync.SupabaseHttpSyncBackend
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
        val remoteBackend = if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            SupabaseHttpSyncBackend(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
                sessionProvider = { prefs.getSupabaseSession() },
            )
        } else null
        repository = NotesRepository(
            dao = database.notesDao(),
            preferencesRepository = prefs,
            database = database,
            remoteSyncBackend = remoteBackend,
            deviceLabel = "Android",
        )
        appScope.launch {
            repository.seedInitialDataIfEmpty()
            runCatching {
                ReminderAlarmScheduler.rescheduleAll(this@NotesApplication, repository.getActiveRemindersOnce())
            }
        }
        runCatching { SyncWorker.schedulePeriodic(this) }
    }
}
