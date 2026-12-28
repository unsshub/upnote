package com.personal.notes.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.personal.notes.desktop.daemon.DesktopDaemon
import com.personal.notes.desktop.daemon.DesktopIpcServer
import com.personal.notes.desktop.ui.DesktopMainScreen
import org.jetbrains.skia.Image as SkiaImage
import java.awt.EventQueue
import java.awt.Frame
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.io.File
import java.util.concurrent.atomic.AtomicReference

fun main(args: Array<String>) {
    // Headless systemd --user daemon mode: zero GUI / AWT initialization
    if (args.any { it == "--daemon" }) {
        DesktopDaemon.runHeadlessMain()
        return
    }

    val openNoteArg = args.indexOf("--open-note")
        .takeIf { it >= 0 && it + 1 < args.size }
        ?.let { args[it + 1] }
        ?.takeIf { it.isNotBlank() }

    // If a GUI window is already running and we were launched with --open-note, focus it and exit
    if (openNoteArg != null && DesktopIpcServer.trySendToRunningUi(openNoteArg)) {
        return
    }

    application {
        val windowRef = remember { AtomicReference<ComposeWindow?>(null) }
        val focusWindow = remember {
            {
                EventQueue.invokeLater {
                    windowRef.get()?.let { w ->
                        if (w.extendedState and Frame.ICONIFIED != 0) {
                            w.extendedState = w.extendedState and Frame.ICONIFIED.inv()
                        }
                        w.isVisible = true
                        w.toFront()
                        w.requestFocus()
                    }
                }
            }
        }

        val controller = remember {
            DesktopAppController(
                initialOpenNoteId = openNoteArg,
                onRequestFocusWindow = focusWindow,
            )
        }
        val ipcServer = remember {
            DesktopIpcServer(onOpenNote = { noteId ->
                controller.openNoteFromNotification(noteId)
            }).apply { start() }
        }
        val windowIcon = remember {
            runCatching {
                val stream = object {}.javaClass.getResourceAsStream("/folio-notes-icon.png")
                stream?.use { bytes ->
                    BitmapPainter(SkiaImage.makeFromEncoded(bytes.readBytes()).toComposeImageBitmap())
                }
            }.getOrNull()
        }

        var checklistToggleTrigger by remember { mutableIntStateOf(0) }

        DisposableEffect(Unit) {
            onDispose {
                ipcServer.close()
                controller.close()
            }
        }

        Window(
            onCloseRequest = {
                ipcServer.close()
                controller.close()
                exitApplication()
            },
            title = "Folio Notes",
            icon = windowIcon,
            state = rememberWindowState(width = 1280.dp, height = 820.dp),
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                    if (event.isShiftPressed && event.key == Key.C) {
                        checklistToggleTrigger += 1
                        true
                    } else {
                        when (event.key) {
                            Key.N -> {
                                controller.createNewNote()
                                true
                            }
                            Key.S -> {
                                controller.syncNow()
                                true
                            }
                            Key.V -> {
                                // Paste screenshot into active task if clipboard holds an image; otherwise let text paste proceed
                                controller.pasteClipboardImageToTask()
                            }
                            else -> false
                        }
                    }
                } else {
                    false
                }
            },
        ) {
            DisposableEffect(window) {
                windowRef.set(window)
                val listener = object : WindowFocusListener {
                    override fun windowGainedFocus(e: WindowEvent?) {
                        controller.onWindowFocused()
                    }
                    override fun windowLostFocus(e: WindowEvent?) = Unit
                }
                window.addWindowFocusListener(listener)
                val dropTarget = DropTarget(window, object : DropTargetAdapter() {
                    override fun drop(dtde: DropTargetDropEvent) {
                        runCatching {
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            if (dtde.transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                @Suppress("UNCHECKED_CAST")
                                val files = dtde.transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                                val noteId = controller.state.value.selectedNoteId
                                if (noteId != null && !files.isNullOrEmpty()) {
                                    files.filter { f ->
                                        val n = f.name.lowercase()
                                        n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp")
                                    }.forEach { imgFile ->
                                        controller.attachImageFileToTask(noteId, null, imgFile)
                                    }
                                }
                            }
                            dtde.dropComplete(true)
                        }.onFailure { dtde.dropComplete(false) }
                    }
                })
                window.dropTarget = dropTarget
                onDispose {
                    window.removeWindowFocusListener(listener)
                    window.dropTarget = null
                    windowRef.compareAndSet(window, null)
                }
            }
            DesktopMainScreen(
                controller = controller,
                checklistToggleTrigger = checklistToggleTrigger,
            )
        }
    }
}
