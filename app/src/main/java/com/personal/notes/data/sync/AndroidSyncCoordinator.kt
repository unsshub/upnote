package com.personal.notes.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.personal.notes.data.reminders.ReminderAlarmScheduler
import com.personal.notes.data.repository.NotesRepository
import com.personal.notes.sync.SupabaseRealtimeListener
import com.personal.notes.sync.SupabaseSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates all foreground & reactive sync triggers on Android:
 * - Debounced sync (2.5s) after any local change (notes, notebooks, covers, tags, reminders)
 * - Immediate sync on app start and return to foreground (Activity.onStart)
 * - Immediate sync + Realtime reconnect when internet connectivity returns
 * - Supabase Realtime (`public.sync_change_log`) signaling a 500ms-coalesced pull via SyncEngine
 * - 60s foreground periodic fallback (in addition to 15-min WorkManager background fallback)
 */
class AndroidSyncCoordinator(
    private val appContext: Context,
    private val repository: NotesRepository,
    supabaseUrl: String,
    supabaseAnonKey: String,
    sessionProvider: suspend () -> SupabaseSession?,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var debouncedSyncJob: Job? = null
    private var realtimeSyncJob: Job? = null
    private var foregroundPeriodicJob: Job? = null
    private var networkCallbackRegistered = false

    private val realtimeListener: SupabaseRealtimeListener? =
        if (supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()) {
            SupabaseRealtimeListener(
                supabaseUrl = supabaseUrl,
                supabaseAnonKey = supabaseAnonKey,
                sessionProvider = sessionProvider,
                onRemoteChange = { scheduleRealtimeSync() },
            )
        } else null

    fun start() {
        registerNetworkCallback()
        startForegroundPeriodicFallback()
        scope.launch {
            if (repository.preferencesRepository.getSupabaseSession() != null) {
                realtimeListener?.start()
                runSyncAndRescheduleReminders()
            }
        }
    }

    fun onAppForegrounded() {
        scope.launch {
            if (repository.preferencesRepository.getSupabaseSession() != null) {
                realtimeListener?.reconnectNow()
                runSyncAndRescheduleReminders()
            }
        }
    }

    fun onAuthSessionChanged(signedIn: Boolean) {
        if (signedIn) {
            realtimeListener?.reconnectNow()
            scheduleDebouncedSync(delayMs = 300L)
        } else {
            realtimeListener?.stop()
        }
    }

    fun scheduleDebouncedSync(delayMs: Long = 2_500L) {
        debouncedSyncJob?.cancel()
        debouncedSyncJob = scope.launch {
            delay(delayMs)
            if (repository.preferencesRepository.getSupabaseSession() != null) {
                runSyncAndRescheduleReminders()
            }
        }
    }

    private fun scheduleRealtimeSync() {
        realtimeSyncJob?.cancel()
        realtimeSyncJob = scope.launch {
            // Short 500ms coalesce window; Realtime only triggers the existing SyncEngine
            delay(500L)
            if (repository.preferencesRepository.getSupabaseSession() != null) {
                runSyncAndRescheduleReminders()
            }
        }
    }

    private fun startForegroundPeriodicFallback() {
        foregroundPeriodicJob?.cancel()
        foregroundPeriodicJob = scope.launch {
            while (isActive) {
                delay(60_000L)
                if (repository.preferencesRepository.getSupabaseSession() != null) {
                    runSyncAndRescheduleReminders()
                }
            }
        }
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        scope.launch {
                            if (repository.preferencesRepository.getSupabaseSession() != null) {
                                realtimeListener?.reconnectNow()
                                runSyncAndRescheduleReminders()
                            }
                        }
                    }
                },
            )
            networkCallbackRegistered = true
        }
    }

    private suspend fun runSyncAndRescheduleReminders() {
        val result = repository.runSync()
        if (result.error == null) {
            runCatching {
                ReminderAlarmScheduler.rescheduleAll(appContext, repository.getActiveRemindersOnce())
            }
        }
    }
}
