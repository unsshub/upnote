package com.personal.notes.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.Closeable
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure JVM + Android Supabase Realtime WebSocket listener (Phoenix v1 protocol).
 *
 * Subscribes to `public.sync_change_log` INSERT events (RLS-filtered by the user's JWT).
 * Treats every Realtime event strictly as a signal to run the existing [SyncEngine],
 * so all conflict resolution, idempotency, and cursor guarantees still apply.
 */
class SupabaseRealtimeListener(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
    private val sessionProvider: suspend () -> SupabaseSession?,
    private val onRemoteChange: () -> Unit,
    private val onConnectionStateChanged: (Boolean) -> Unit = {},
) : Closeable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val running = AtomicBoolean(false)
    private val refCounter = AtomicInteger(1)

    @Volatile
    private var activeSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var backoffMs: Long = 2_000L

    fun start() {
        if (!running.compareAndSet(false, true)) return
        backoffMs = 2_000L
        scope.launch { connectInternal() }
    }

    fun reconnectNow() {
        if (!running.get()) {
            start()
            return
        }
        backoffMs = 2_000L
        reconnectJob?.cancel()
        closeSocketOnly()
        scope.launch { connectInternal() }
    }

    fun stop() {
        running.set(false)
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        closeSocketOnly()
        onConnectionStateChanged(false)
    }

    override fun close() {
        stop()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun closeSocketOnly() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        activeSocket?.close(1000, "Client closing")
        activeSocket = null
    }

    private suspend fun connectInternal() {
        if (!running.get()) return
        val session = runCatching { sessionProvider() }.getOrNull()
        if (session == null || supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
            onConnectionStateChanged(false)
            return
        }

        val wsUrl = buildRealtimeWsUrl(supabaseUrl, supabaseAnonKey)
        val request = Request.Builder().url(wsUrl).build()

        activeSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                backoffMs = 2_000L
                val joinMsg = buildJoinPayload(
                    accessToken = session.accessToken,
                    ref = refCounter.getAndIncrement().toString(),
                )
                webSocket.send(joinMsg)
                startHeartbeat(webSocket)
                onConnectionStateChanged(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (isChangeNotification(text, json)) {
                    onRemoteChange()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                }
                heartbeatJob?.cancel()
                onConnectionStateChanged(false)
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                }
                heartbeatJob?.cancel()
                onConnectionStateChanged(false)
                scheduleReconnect()
            }
        })
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && running.get() && activeSocket === webSocket) {
                delay(25_000L)
                val hb = buildJsonObject {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", buildJsonObject {})
                    put("ref", refCounter.getAndIncrement().toString())
                }.toString()
                if (!webSocket.send(hb)) break
            }
        }
    }

    private fun scheduleReconnect() {
        if (!running.get()) return
        reconnectJob?.cancel()
        val delayMs = backoffMs
        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
        reconnectJob = scope.launch {
            delay(delayMs)
            if (running.get()) connectInternal()
        }
    }

    companion object {
        internal const val CHANNEL_TOPIC = "realtime:public:sync_change_log"

        fun buildRealtimeWsUrl(supabaseUrl: String, anonKey: String): String {
            val trimmed = supabaseUrl.trimEnd('/')
            val wsBase = when {
                trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
                trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
                else -> "wss://$trimmed"
            }
            return "$wsBase/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"
        }

        fun buildJoinPayload(accessToken: String, ref: String): String = buildJsonObject {
            put("topic", CHANNEL_TOPIC)
            put("event", "phx_join")
            put("payload", buildJsonObject {
                put("config", buildJsonObject {
                    put("broadcast", buildJsonObject { put("self", false) })
                    put("presence", buildJsonObject { put("key", "") })
                    put("postgres_changes", buildJsonArray {
                        add(buildJsonObject {
                            put("event", "INSERT")
                            put("schema", "public")
                            put("table", "sync_change_log")
                        })
                    })
                })
                put("access_token", accessToken)
            })
            put("ref", ref)
        }.toString()

        fun isChangeNotification(rawMessage: String, json: Json = Json { ignoreUnknownKeys = true }): Boolean {
            val obj = runCatching { json.parseToJsonElement(rawMessage).jsonObject }.getOrNull() ?: return false
            val event = obj["event"]?.jsonPrimitive?.contentOrNull ?: return false
            if (event == "postgres_changes") return true
            if (event == "INSERT") return true
            val payload = obj["payload"] as? JsonObject ?: return false
            return payload["data"] != null && obj["topic"]?.jsonPrimitive?.contentOrNull == CHANNEL_TOPIC
        }
    }
}
