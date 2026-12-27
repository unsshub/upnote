package com.personal.notes.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.personal.notes.desktop.ui.DesktopMainScreen
import org.jetbrains.skia.Image as SkiaImage
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener

fun main() = application {
    val controller = remember { DesktopAppController() }
    val windowIcon = remember {
        runCatching {
            val stream = object {}.javaClass.getResourceAsStream("/folio-notes-icon.png")
            stream?.use { bytes ->
                BitmapPainter(SkiaImage.makeFromEncoded(bytes.readBytes()).toComposeImageBitmap())
            }
        }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose { controller.close() }
    }

    Window(
        onCloseRequest = {
            controller.close()
            exitApplication()
        },
        title = "Folio Notes",
        icon = windowIcon,
        state = rememberWindowState(width = 1280.dp, height = 820.dp),
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                when (event.key) {
                    Key.N -> {
                        controller.createNewNote()
                        true
                    }
                    Key.S -> {
                        controller.syncNow()
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        },
    ) {
        DisposableEffect(window) {
            val listener = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) {
                    controller.onWindowFocused()
                }
                override fun windowLostFocus(e: WindowEvent?) = Unit
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        DesktopMainScreen(controller)
    }
}
