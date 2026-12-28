package com.personal.notes.desktop.daemon

import java.io.File
import java.util.concurrent.Executors

data class DesktopNotificationPayload(
    val reminderId: String,
    val noteId: String?,
    val noteTitle: String?,
    val reminderTitle: String,
    val isMissed: Boolean,
)

fun interface NotificationDispatcher {
    fun show(payload: DesktopNotificationPayload, onOpenNote: (String) -> Unit)
}

/**
 * Native Linux Mint 22.1 Cinnamon notification sender using `notify-send` (libnotify 0.8+,
 * supporting `--action=default=Open Note --wait`), with automatic `gdbus` fallback.
 */
class CinnamonNotificationDispatcher(
    private val iconPath: String? = defaultIconPath(),
) : NotificationDispatcher {

    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "folio-notify-wait").apply { isDaemon = true }
    }

    override fun show(payload: DesktopNotificationPayload, onOpenNote: (String) -> Unit) {
        val summary = buildSummary(payload)
        val body = buildBody(payload)
        executor.submit {
            val clicked = sendViaNotifySend(summary, body, hasNote = !payload.noteId.isNullOrBlank())
                ?: sendViaGdbus(summary, body)
            if (clicked && !payload.noteId.isNullOrBlank()) {
                onOpenNote(payload.noteId)
            }
        }
    }

    private fun sendViaNotifySend(summary: String, body: String, hasNote: Boolean): Boolean? {
        return runCatching {
            val cmd = mutableListOf(
                "notify-send",
                "--app-name=Folio Notes",
                "--urgency=normal",
                "--category=reminder",
            )
            if (!iconPath.isNullOrBlank() && File(iconPath).exists()) {
                cmd += "--icon=$iconPath"
            }
            if (hasNote) {
                cmd += "--action=default=Open Note"
                cmd += "--wait"
            }
            cmd += summary
            cmd += body

            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = proc.waitFor()
            if (exitCode != 0) return null
            hasNote && output.lines().any { it.trim() == "default" }
        }.getOrNull()
    }

    private fun sendViaGdbus(summary: String, body: String): Boolean {
        runCatching {
            val icon = iconPath?.takeIf { File(it).exists() } ?: "appointment-soon"
            ProcessBuilder(
                "gdbus", "call", "--session",
                "--dest", "org.freedesktop.Notifications",
                "--object-path", "/org/freedesktop/Notifications",
                "--method", "org.freedesktop.Notifications.Notify",
                "Folio Notes",
                "0",
                icon,
                summary,
                body,
                "[]",
                "{}",
                "8000",
            ).start().waitFor()
        }
        return false
    }

    companion object {
        fun buildSummary(payload: DesktopNotificationPayload): String {
            val base = payload.noteTitle?.takeIf { it.isNotBlank() } ?: "Folio Notes Reminder"
            return if (payload.isMissed) "$base (Missed Reminder)" else base
        }

        fun buildBody(payload: DesktopNotificationPayload): String =
            payload.reminderTitle.ifBlank { "Reminder due" }

        fun defaultIconPath(): String? {
            val candidates = listOf(
                "/opt/folio-notes/lib/folio-notes.png",
                "/usr/share/icons/hicolor/512x512/apps/folio-notes.png",
            )
            return candidates.firstOrNull { File(it).exists() }
        }
    }
}
