package com.zxtzxeditor.app

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.res.painterResource
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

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
        App(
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
    }
}
