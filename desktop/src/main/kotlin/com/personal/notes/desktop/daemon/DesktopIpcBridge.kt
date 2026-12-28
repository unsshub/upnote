package com.personal.notes.desktop.daemon

import com.personal.notes.desktop.data.DesktopSessionStore
import java.io.Closeable
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Localhost loopback IPC between the background reminder daemon (or notification click handler)
 * and the running Compose Desktop GUI window.
 *
 * - If the GUI window is open, sends `OPEN_NOTE:<noteId>` over loopback to focus & open that note.
 * - If the GUI window is closed, launches `/opt/folio-notes/bin/folio-notes --open-note <noteId>`.
 */
class DesktopIpcServer(
    private val dataDir: File = DesktopSessionStore.defaultDataDir(),
    private val onOpenNote: (String) -> Unit,
) : Closeable {

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val portFile = File(dataDir, PORT_FILE_NAME)

    fun start() {
        if (!running.compareAndSet(false, true)) return
        dataDir.mkdirs()
        val ss = ServerSocket(0, 10, InetAddress.getLoopbackAddress())
        serverSocket = ss
        portFile.writeText(ss.localPort.toString())
        runCatching {
            Files.setPosixFilePermissions(portFile.toPath(), PosixFilePermissions.fromString("rw-------"))
        }
        acceptThread = Thread({
            while (running.get() && !ss.isClosed) {
                runCatching {
                    ss.accept().use { client ->
                        client.soTimeout = 2_000
                        val line = client.getInputStream().bufferedReader().readLine()?.trim().orEmpty()
                        if (line.startsWith(OPEN_NOTE_PREFIX)) {
                            val noteId = line.removePrefix(OPEN_NOTE_PREFIX).trim()
                            if (noteId.isNotEmpty()) onOpenNote(noteId)
                        }
                    }
                }
            }
        }, "folio-ipc-server").apply {
            isDaemon = true
            start()
        }
    }

    override fun close() {
        running.set(false)
        runCatching { serverSocket?.close() }
        runCatching { portFile.delete() }
    }

    companion object {
        const val PORT_FILE_NAME = "ui.port"
        const val OPEN_NOTE_PREFIX = "OPEN_NOTE:"

        fun requestOpenNote(
            noteId: String,
            dataDir: File = DesktopSessionStore.defaultDataDir(),
            appExecutable: String = defaultAppExecutable(),
        ): Boolean {
            if (trySendToRunningUi(noteId, dataDir)) return true
            return launchGuiForNote(noteId, appExecutable)
        }

        fun trySendToRunningUi(
            noteId: String,
            dataDir: File = DesktopSessionStore.defaultDataDir(),
        ): Boolean {
            val portFile = File(dataDir, PORT_FILE_NAME)
            if (!portFile.exists()) return false
            val port = portFile.readText().trim().toIntOrNull() ?: return false
            return runCatching {
                Socket(InetAddress.getLoopbackAddress(), port).use { sock ->
                    sock.soTimeout = 1_500
                    sock.getOutputStream().bufferedWriter().use { w ->
                        w.write("$OPEN_NOTE_PREFIX$noteId\n")
                        w.flush()
                    }
                }
                true
            }.getOrDefault(false)
        }

        private fun launchGuiForNote(noteId: String, appExecutable: String): Boolean {
            val exe = File(appExecutable)
            if (!exe.exists() || !exe.canExecute()) return false
            return runCatching {
                ProcessBuilder(exe.absolutePath, "--open-note", noteId)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
                true
            }.getOrDefault(false)
        }

        fun defaultAppExecutable(): String = "/opt/folio-notes/bin/folio-notes"
    }
}
