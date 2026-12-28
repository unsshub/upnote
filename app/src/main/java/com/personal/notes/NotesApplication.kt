package com.personal.notes

import android.app.Application
import androidx.work.Configuration
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.data.sync.AndroidSyncCoordinator
import com.personal.notes.data.sync.SyncWorker
import com.personal.notes.sync.ServerClockSync
import com.personal.notes.sync.SupabaseHttpSyncBackend
import com.personal.notes.sync.SupabaseSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant

class NotesApplication : Application(), Configuration.Provider {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: NotesRepository
        private set

    lateinit var syncCoordinator: AndroidSyncCoordinator
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        val database = NotesDatabase.getInstance(this)
        val prefs = PreferencesRepository(this)
        ServerClockSync.onSkewChanged = { newSkew ->
            appScope.launch {
                prefs.setServerClockSkewMs(newSkew)
                runCatching {
                    ReminderAlarmScheduler.rescheduleAll(this@NotesApplication, repository.getActiveRemindersOnce())
                }
            }
        }
        appScope.launch {
            ServerClockSync.setPersistedSkewMs(prefs.getServerClockSkewMs())
        }
        var backendRef: SupabaseHttpSyncBackend? = null
        val sessionProvider: suspend () -> SupabaseSession? = {
            val current = prefs.getSupabaseSession()
            if (current == null) {
                null
            } else {
                val nowSec = Instant.now().epochSecond
                if (current.expiresAtEpochSec > nowSec + 60L || current.refreshToken.isBlank()) {
                    current
                } else {
                    runCatching {
                        val refreshed = backendRef?.refreshSession(current.refreshToken, current.email)
                        if (refreshed != null) prefs.saveSupabaseSession(refreshed)
                        refreshed ?: current
                    }.getOrElse { current }
                }
            }
        }
        val remoteBackend = if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            SupabaseHttpSyncBackend(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
                sessionProvider = sessionProvider,
            ).also { backendRef = it }
        } else null
        repository = NotesRepository(
            dao = database.notesDao(),
            preferencesRepository = prefs,
            database = database,
            remoteSyncBackend = remoteBackend,
            deviceLabel = "Android",
            coversDir = java.io.File(filesDir, "covers"),
        )
        syncCoordinator = AndroidSyncCoordinator(
            appContext = this,
            repository = repository,
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            sessionProvider = sessionProvider,
        )
        repository.onLocalMutation = { syncCoordinator.scheduleDebouncedSync() }
        repository.onAuthChanged = { signedIn -> syncCoordinator.onAuthSessionChanged(signedIn) }

        appScope.launch {
            repository.seedInitialDataIfEmpty()
            runCatching {
                ReminderAlarmScheduler.rescheduleAll(this@NotesApplication, repository.getActiveRemindersOnce())
            }
        }
        syncCoordinator.start()
        runCatching { SyncWorker.schedulePeriodic(this) }
    }
}
