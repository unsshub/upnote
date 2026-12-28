package com.personal.notes.desktop.daemon

import com.personal.notes.desktop.data.DesktopSessionStore
import com.personal.notes.desktop.data.DesktopSqliteStore
import com.personal.notes.sync.SupabaseHttpSyncBackend
import com.personal.notes.sync.SupabaseRealtimeListener
import com.personal.notes.sync.SupabaseSession
import com.personal.notes.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import java.io.Closeable
import java.io.File
import java.time.Instant
import java.util.concurrent.CountDownLatch

/**
 * Headless background daemon (`folio-notes --daemon`) launched by `systemd --user` at login.
 *
 * - Reuses the user's `~/.local/share/folio-notes/folio_notes.db` (SQLite WAL) and
 *   `~/.config/folio-notes/session.json` safely.
 * - Subscribes to Supabase Realtime (`public.sync_change_log`) + 60s periodic fallback sync
 *   so reminders created on the phone arrive within seconds even when the window is closed.
 * - Runs [DesktopReminderScheduler] with OS file lock + atomic DB claim so missed and due
 *   reminders fire once and never duplicate when the GUI window is also open.
 */
class DesktopDaemon(
    private val store: DesktopSqliteStore = DesktopSqliteStore(),
    private val sessionStore: DesktopSessionStore = DesktopSessionStore(),
    private val dataDir: File = DesktopSessionStore.defaultDataDir(),
    private val dispatcher: NotificationDispatcher = CinnamonNotificationDispatcher(),
) : Closeable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val endpoint = DesktopSessionStore.resolveSupabaseConfig()
    private val syncMutex = Mutex()

    @Volatile
    private var trailingSyncRequested = false
    private var realtimeSyncJob: Job? = null
    private var periodicJob: Job? = null
    private var sessionWatchJob: Job? = null

    private val backend: SupabaseHttpSyncBackend? = if (endpoint.isConfigured) {
        SupabaseHttpSyncBackend(
            supabaseUrl = endpoint.url,
            supabaseAnonKey = endpoint.anonKey,
            sessionProvider = { getValidSession() },
        )
    } else null

    private val syncEngine: SyncEngine? = backend?.let {
        SyncEngine(store = store, remote = it, deviceLabel = "Linux-Daemon")
    }

    private val realtimeListener: SupabaseRealtimeListener? = if (endpoint.isConfigured) {
        SupabaseRealtimeListener(
            supabaseUrl = endpoint.url,
            supabaseAnonKey = endpoint.anonKey,
            sessionProvider = { getValidSession() },
            onRemoteChange = { scheduleRealtimeSync() },
        )
    } else null

    val scheduler = DesktopReminderScheduler(
        store = store,
        lockFile = File(dataDir, "reminder-scheduler.lock"),
        dispatcher = dispatcher,
        onOpenNote = { noteId -> DesktopIpcServer.requestOpenNote(noteId, dataDir = dataDir) },
        onReminderFired = { scheduleDebouncedSync(1_500L) },
    )

    fun start() {
        scheduler.start()
        // Immediate catch-up check for offline / missed reminders on login or wake
        scope.launch {
            scheduler.checkDueRemindersOnce()
            if (sessionStore.getSession() != null) {
                realtimeListener?.start()
                syncAndCheckReminders()
            }
        }
        startPeriodicFallback()
        startSessionWatcher()
    }

    fun runUntilShutdown() {
        val latch = CountDownLatch(1)
        Runtime.getRuntime().addShutdownHook(Thread {
            close()
            latch.countDown()
        })
        start()
        latch.await()
    }

    private suspend fun getValidSession(): SupabaseSession? {
        val current = sessionStore.getSession() ?: return null
        val nowSec = Instant.now().epochSecond
        if (current.expiresAtEpochSec > nowSec + 60L || current.refreshToken.isBlank()) {
            return current
        }
        val b = backend ?: return current
        return runCatching {
            val refreshed = b.refreshSession(current.refreshToken, current.email)
            sessionStore.saveSession(refreshed)
            refreshed
        }.getOrElse { current }
    }

    private fun scheduleRealtimeSync() {
        scheduleDebouncedSync(500L)
    }

    private fun scheduleDebouncedSync(delayMs: Long) {
        realtimeSyncJob?.cancel()
        realtimeSyncJob = scope.launch {
            delay(delayMs)
            syncAndCheckReminders()
        }
    }

    private fun startPeriodicFallback() {
        periodicJob?.cancel()
        periodicJob = scope.launch {
            while (isActive) {
                delay(60_000L)
                syncAndCheckReminders()
            }
        }
    }

    private fun startSessionWatcher() {
        sessionWatchJob?.cancel()
        sessionWatchJob = scope.launch {
            var lastUserId: String? = sessionStore.getSession()?.userId
            while (isActive) {
                delay(10_000L)
                val currentUserId = sessionStore.getSession()?.userId
                if (currentUserId != lastUserId) {
                    lastUserId = currentUserId
                    if (currentUserId != null) {
                        realtimeListener?.reconnectNow()
                        syncAndCheckReminders()
                    } else {
                        realtimeListener?.stop()
                    }
                }
            }
        }
    }

    suspend fun syncAndCheckReminders() {
        val engine = syncEngine ?: return
        val session = getValidSession() ?: return
        if (!syncMutex.tryLock()) {
            trailingSyncRequested = true
            return
        }
        try {
            do {
                trailingSyncRequested = false
                val summary = engine.sync(session.userId)
                if (summary.error == null) {
                    sessionStore.setLastSyncedAt(System.currentTimeMillis())
                }
                scheduler.checkDueRemindersOnce()
            } while (trailingSyncRequested)
        } finally {
            syncMutex.unlock()
        }
    }

    override fun close() {
        periodicJob?.cancel()
        realtimeSyncJob?.cancel()
        sessionWatchJob?.cancel()
        realtimeListener?.close()
        scheduler.close()
        store.close()
    }

    companion object {
        fun runHeadlessMain() {
            val daemon = DesktopDaemon()
            daemon.runUntilShutdown()
        }
    }
}
