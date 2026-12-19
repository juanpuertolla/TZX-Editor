package com.zxtzxeditor.app

import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.*
import androidx.compose.ui.graphics.Color
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import java.net.URI
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.res.painterResource
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
fun main() = application {

    Window(
        onCloseRequest = ::exitApplication,
        title = "TZX Editor",
        icon = painterResource("icon.png"),
        state = rememberWindowState(width = 1100.dp, height = 800.dp)
    ) {
        val lastDirectory = remember {
            arrayOfNulls<java.io.File>(1)
        }
        var externalOpenRequest by remember {
            mutableStateOf<Result<TzxOpenedFile>?>(null)
        }
        var isDraggingFile by remember { mutableStateOf(false) }

        // Register on the Compose root instead of the Swing top-level window.
        val fileDropTarget = remember {
            object : DragAndDropTarget {
                override fun onStarted(event: DragAndDropEvent) {
                    println("[TZX DragDrop] Drag started")
                }

                override fun onEntered(event: DragAndDropEvent) {
                    isDraggingFile = true
                    println("[TZX DragDrop] Drag entered")
                }

                override fun onExited(event: DragAndDropEvent) {
                    isDraggingFile = false
                }

                override fun onEnded(event: DragAndDropEvent) {
                    isDraggingFile = false
                }

                override fun onDrop(event: DragAndDropEvent): Boolean {
                    isDraggingFile = false
                    println("[TZX DragDrop] Drop received: action=${event.action}")

                    // Never acknowledge a move: the source file must be preserved.
                    if (event.action != DragAndDropTransferAction.Copy) {
                        externalOpenRequest = Result.failure(
                            IllegalArgumentException(
                                "Only copy operations are supported. Hold Ctrl while dragging the file."
                            )
                        )
                        return false
                    }

                    val result = runCatching {
                        val transferable = event.awtTransferable
                        require(supportsFileDrop(transferable.transferDataFlavors)) {
                            "Please drop a local .tzx file."
                        }

                        val files = readDroppedFiles(transferable)
                        require(files.size == 1) {
                            "Drop one TZX file at a time."
                        }

                        val file = files.single()
                        require(file.isFile && file.extension.equals("tzx", ignoreCase = true)) {
                            "Please drop a valid .tzx file."
                        }

                        TzxOpenedFile(
                            name = file.name,
                            data = file.readBytes(),
                            location = file.absolutePath
                        ).also {
                            lastDirectory[0] = file.absoluteFile.parentFile
                        }
                    }

                    externalOpenRequest = result
                    println("[TZX DragDrop] File read: ${result.isSuccess}")
                    return result.isSuccess
                }
            }
        }

        Box(
            Modifier.fillMaxSize()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { true },
                    target = fileDropTarget
                )
        ) {
            App(
                externalOpenRequest = externalOpenRequest,
                onExternalOpenRequestHandled = { externalOpenRequest = null },
                onOpenTzx = { onResult ->

                    val chooser = JFileChooser()

                    lastDirectory[0]?.let {
                        chooser.currentDirectory = it
                    }

                    chooser.dialogTitle = "Open TZX file"

                    chooser.fileFilter =
                        FileNameExtensionFilter(
                            "TZX files (*.tzx)",
                            "tzx"
                        )

                    if (
                        chooser.showOpenDialog(null) ==
                        JFileChooser.APPROVE_OPTION
                    ) {

                        val file = chooser.selectedFile
                        lastDirectory[0] = file.parentFile

                        onResult(
                            TzxOpenedFile(
                                name = file.name,
                                data = file.readBytes(),
                                location = file.absolutePath
                            )
                        )
                    }
                },
                onQuickSaveTzx = { location, suggestedName, data, onResult ->

                    try {

                        val originalFile = java.io.File(
                            location ?: error(
                                "The original file location is unknown"
                            )
                        )

                        val directory = originalFile.parentFile
                            ?: error("The original folder could not be found")

                        val editedFile = java.io.File(
                            directory,
                            suggestedName
                        )

                        editedFile.writeBytes(data)

                        onResult(Result.success(Unit))

                    } catch (e: Exception) {

                        onResult(Result.failure(e))
                    }
                },
                onSaveTzx = { suggestedName, data, onResult ->

                    try {
                        val chooser = JFileChooser()

                        chooser.dialogTitle = "Save TZX file"

                        chooser.fileFilter =
                            FileNameExtensionFilter(
                                "TZX files (*.tzx)",
                                "tzx"
                            )

                        lastDirectory[0]?.let {
                            chooser.currentDirectory = it
                        }

                        chooser.selectedFile =
                            java.io.File(
                                chooser.currentDirectory,
                                suggestedName
                            )

                        if (
                            chooser.showSaveDialog(null) ==
                            JFileChooser.APPROVE_OPTION
                        ) {

                            var file = chooser.selectedFile

                            if (!file.name.endsWith(
                                    ".tzx",
                                    ignoreCase = true
                                )
                            ) {
                                file = java.io.File(
                                    file.parentFile,
                                    file.name + ".tzx"
                                )
                            }

                            var save = true

                            if (file.exists()) {

                                val answer =
                                    javax.swing.JOptionPane.showConfirmDialog(
                                        null,
                                        "The file already exists. " +
                                                "Do you want to replace it?",
                                        "Confirm overwrite",
                                        javax.swing.JOptionPane.YES_NO_OPTION
                                    )

                                save = answer ==
                                        javax.swing.JOptionPane.YES_OPTION
                            }

                            if (save) {
                                file.writeBytes(data)
                                onResult(Result.success(Unit))
                            }
                        }

                    } catch (e: Exception) {
                        onResult(Result.failure(e))
                    }
                }
            )

            if (isDraggingFile) {
                Box(
                    Modifier.matchParentSize()
                        .border(3.dp, Color(0xFFE53935))
                )
            }
        }
    }
}

// Java file lists are native on Windows; text/uri-list is also used on Linux.
private fun supportsFileDrop(flavors: Array<DataFlavor>): Boolean =
    flavors.any { it == DataFlavor.javaFileListFlavor || it.isMimeTypeEqual("text/uri-list") }

private fun readDroppedFiles(transferable: Transferable): List<File> {
    if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
        val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
            ?: error("Could not read the dropped files.")
        return files.map { it as? File ?: error("Only local files are supported.") }
    }

    val uriFlavor = DataFlavor.selectBestTextFlavor(
        transferable.transferDataFlavors.filter { it.isMimeTypeEqual("text/uri-list") }.toTypedArray()
    ) ?: error("Could not read the dropped files.")

    return uriFlavor.getReaderForText(transferable).buffered().useLines { lines ->
        lines.map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { File(URI(it)) }
            .toList()
    }
}
