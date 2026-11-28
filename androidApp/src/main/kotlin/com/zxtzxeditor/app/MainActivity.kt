package com.zxtzxeditor.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {

    private val permissionFlags =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    private data class DocumentEntry(
        val id: String,
        val name: String,
        val mimeType: String
    )

    private data class PendingSave(
        val source: Uri,
        val name: String,
        val data: ByteArray,
        val callback: (Result<Unit>) -> Unit
    )

    private data class SaveAsRequest(
        val data: ByteArray,
        val callback: (Result<Unit>) -> Unit
    )

    private fun saveAsDocument(
        tree: Uri, name: String, data: ByteArray, expectedId: String?
    ) {
        val matches = getDirectoryEntries(tree).filter {
            it.name.equals(name, ignoreCase = true)
        }
        require(matches.size <= 1) { "Multiple files have that name" }
        val existing = matches.firstOrNull()
        require(existing?.id == expectedId) {
            "The folder contents have changed. Please try again."
        }
        val target = if (existing != null) {
            require(existing.mimeType != DocumentsContract.Document.MIME_TYPE_DIR) {
                "A folder with that name already exists"
            }
            DocumentsContract.buildDocumentUriUsingTree(tree, existing.id)
        } else {
            val parent = DocumentsContract.buildDocumentUriUsingTree(
                tree, DocumentsContract.getTreeDocumentId(tree)
            )
            val created = DocumentsContract.createDocument(
                contentResolver, parent, "application/octet-stream", name
            ) ?: error("Could not create the file")
            if (getDocumentName(created) != name) {
                runCatching { DocumentsContract.deleteDocument(contentResolver, created) }
                error("Android assigned a different name to the file")
            }
            created
        }
        writeDocument(target, data)
    }

    private fun getDocumentName(uri: Uri): String {

        contentResolver.query(
            uri, null, null, null, null
        )?.use { cursor ->

            val index = cursor.getColumnIndex(
                OpenableColumns.DISPLAY_NAME
            )

            if (index >= 0 && cursor.moveToFirst()) {
                return cursor.getString(index)
                    ?: "archivo.tzx"
            }
        }

        return "archivo.tzx"
    }

    private fun getDirectoryEntries(
        treeUri: Uri
    ): List<DocumentEntry> {

        val treeId =
            DocumentsContract.getTreeDocumentId(treeUri)

        val childrenUri =
            DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                treeId
            )

        val entries = mutableListOf<DocumentEntry>()

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        contentResolver.query(
            childrenUri,
            projection,
            null,
            null,
            null
        )?.use { cursor ->

            while (cursor.moveToNext()) {

                entries.add(
                    DocumentEntry(
                        id = cursor.getString(0),
                        name = cursor.getString(1),
                        mimeType = cursor.getString(2)
                    )
                )
            }

        } ?: error("Could not list the folder contents")

        return entries
    }

    private fun containsOriginal(
        treeUri: Uri,
        sourceUri: Uri
    ): Boolean {

        if (treeUri.authority != sourceUri.authority) {
            return false
        }

        val sourceId =
            DocumentsContract.getDocumentId(sourceUri)

        return getDirectoryEntries(treeUri).any {
            it.id == sourceId
        }
    }

    private fun findAuthorizedDirectory(
        sourceUri: Uri
    ): Uri? {

        for (permission in contentResolver.persistedUriPermissions) {

            if (!permission.isReadPermission ||
                !permission.isWritePermission
            ) {
                continue
            }

            val uri = permission.uri

            if (!DocumentsContract.isTreeUri(uri)) {
                continue
            }

            val matches = runCatching {
                containsOriginal(uri, sourceUri)
            }.getOrDefault(false)

            if (matches) {
                return uri
            }
        }

        return null
    }

    private fun writeDocument(
        uri: Uri,
        data: ByteArray
    ) {

        contentResolver.openOutputStream(uri, "wt")
            ?.use { output ->
                output.write(data)
            }
            ?: error("Could not write the file")
    }

    private fun saveInDirectory(
        treeUri: Uri,
        request: PendingSave
    ) {

        val result = runCatching {

            val entries = getDirectoryEntries(treeUri)

            val sourceId =
                DocumentsContract.getDocumentId(request.source)

            require(
                treeUri.authority == request.source.authority &&
                        entries.any { it.id == sourceId }
            ) {
                "You must select the folder containing the original TZX file"
            }

            val existing = entries.firstOrNull {
                it.name == request.name
            }

            val targetUri = if (existing != null) {

                require(
                    existing.mimeType !=
                            DocumentsContract.Document.MIME_TYPE_DIR
                ) {
                    "A folder with that name already exists"
                }

                DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    existing.id
                )

            } else {

                val parentUri =
                    DocumentsContract.buildDocumentUriUsingTree(
                        treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri)
                    )

                DocumentsContract.createDocument(
                    contentResolver,
                    parentUri,
                    "application/octet-stream",
                    request.name
                ) ?: error("Could not create the TZX file")
            }

            require(getDocumentName(targetUri) == request.name) {
                "Android assigned a different name to the file"
            }

            writeDocument(targetUri, request.data)
        }

        request.callback(result)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {

            var onFileOpened by remember {
                mutableStateOf<((TzxOpenedFile) -> Unit)?>(null)
            }

            var pendingSaveData by remember {
                mutableStateOf<ByteArray?>(null)
            }

            var onSaveResult by remember {
                mutableStateOf<((Result<Unit>) -> Unit)?>(null)
            }

            var pendingQuickSave by remember {
                mutableStateOf<PendingSave?>(null)
            }

            var saveAsRequest by remember { mutableStateOf<SaveAsRequest?>(null) }
            var saveAsFolder by remember { mutableStateOf<Uri?>(null) }
            var saveAsName by remember { mutableStateOf("") }
            var saveAsError by remember { mutableStateOf<String?>(null) }
            var overwriteEntry by remember { mutableStateOf<DocumentEntry?>(null) }

            fun normalizedName(): String {
                val name = saveAsName.trim()
                require(name.isNotEmpty() && name != "." && name != ".." &&
                        name.none { it == '/' || it == '\\' || it.isISOControl() }
                ) { "Enter a valid file name" }
                return if (name.endsWith(".tzx", ignoreCase = true)) name else "$name.tzx"
            }

            fun finishSaveAs(expectedId: String?) {
                val request = saveAsRequest ?: return
                val result = runCatching {
                    saveAsDocument(
                        saveAsFolder ?: error("Select a folder"),
                        normalizedName(), request.data, expectedId
                    )
                }
                overwriteEntry = null
                if (result.isSuccess) {
                    saveAsRequest = null
                    request.callback(result)
                } else {
                    saveAsError = result.exceptionOrNull()?.message ?: "Error saving the file"
                }
            }

            // ==========================================
            // ABRIR ARCHIVO TZX
            // ==========================================

            val openLauncher =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->

                    if (uri != null) {

                        try {

                            val data = contentResolver
                                .openInputStream(uri)
                                ?.use { it.readBytes() }
                                ?: error("Could not read the file")

                            val name = getDocumentName(uri)

                            onFileOpened?.invoke(
                                TzxOpenedFile(
                                    name = name,
                                    data = data,
                                    location = uri.toString()
                                )
                            )

                        } catch (e: Exception) {
                            android.util.Log.e("ZXTZXEditor", "Error opening TZX", e)
                        }
                    }
                }

            // ==========================================
            // GUARDAR COMO
            // ==========================================

            val saveLauncher =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument(
                        "application/octet-stream"
                    )
                ) { uri ->

                    if (uri != null) {

                        val result = runCatching {

                            val data = pendingSaveData
                                ?: error("No data to save")

                            writeDocument(uri, data)
                        }

                        onSaveResult?.invoke(result)
                    }

                    pendingSaveData = null
                    onSaveResult = null
                }

            // ==========================================
            // AUTORIZAR DIRECTORIO
            // ==========================================

            val directoryLauncher =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree()
                ) { treeUri ->

                    val request = pendingQuickSave

                    pendingQuickSave = null

                    if (treeUri != null && request != null) {

                        val permissionResult = runCatching {

                            require(
                                containsOriginal(
                                    treeUri,
                                    request.source
                                )
                            ) {
                                "Select the folder containing the original TZX file"
                            }

                            contentResolver
                                .takePersistableUriPermission(
                                    treeUri,
                                    permissionFlags
                                )
                        }

                        permissionResult.onSuccess {

                            saveInDirectory(
                                treeUri,
                                request
                            )
                        }

                        permissionResult.onFailure {

                            request.callback(
                                Result.failure(it)
                            )
                        }
                    }
                }

            val saveAsDirectoryLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { tree ->
                if (tree != null && saveAsRequest != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(tree, permissionFlags)
                        getDirectoryEntries(tree)
                    }.onSuccess {
                        saveAsFolder = tree
                        saveAsError = null
                    }.onFailure {
                        saveAsError = it.message ?: "Could not grant access to the folder"
                    }
                }
            }

            App(

                // ======================================
                // ABRIR
                // ======================================

                onOpenTzx = { callback ->

                    onFileOpened = callback

                    openLauncher.launch(
                        arrayOf("*/*")
                    )
                },

                // ======================================
                // GUARDAR COMO
                // ======================================

                onSaveAsWithLocation = { location, name, data, callback ->
                    saveAsName = name
                    saveAsError = null
                    overwriteEntry = null
                    saveAsFolder = location?.let {
                        runCatching { findAuthorizedDirectory(Uri.parse(it)) }.getOrNull()
                    }
                    saveAsRequest = SaveAsRequest(data, callback)
                },

                // ======================================
                // GUARDAR AUTOMÁTICAMENTE
                // ======================================

                onQuickSaveTzx = {
                        location, name, data, callback ->

                    try {

                        val sourceUri = Uri.parse(
                            location ?: error(
                                "The original file location is unknown"
                            )
                        )

                        val request = PendingSave(
                            source = sourceUri,
                            name = name,
                            data = data,
                            callback = callback
                        )

                        val directory =
                            findAuthorizedDirectory(sourceUri)

                        if (directory != null) {

                            saveInDirectory(
                                directory,
                                request
                            )

                        } else {

                            pendingQuickSave = request

                            directoryLauncher.launch(null)
                        }

                    } catch (e: Exception) {

                        pendingQuickSave = null

                        callback(Result.failure(e))
                    }
                }
            )

            if (saveAsRequest != null) {
                MaterialTheme(
                    colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
                ) {
                    AlertDialog(
                        onDismissRequest = { saveAsRequest = null; overwriteEntry = null },
                        title = { Text("Save as") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(saveAsFolder?.let {
                                    DocumentsContract.getTreeDocumentId(it)
                                } ?: "No folder selected")
                                TextButton(onClick = {
                                    saveAsDirectoryLauncher.launch(saveAsFolder)
                                }) { Text("Change folder") }
                                OutlinedTextField(
                                    value = saveAsName,
                                    onValueChange = { saveAsName = it; saveAsError = null },
                                    label = { Text("File name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                saveAsError?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(onClick = {
                                    val request = saveAsRequest
                                    if (request != null) {
                                        runCatching { normalizedName() }.onSuccess { name ->
                                            pendingSaveData = request.data
                                            onSaveResult = request.callback
                                            saveAsRequest = null
                                            saveLauncher.launch(name)
                                        }.onFailure { saveAsError = it.message }
                                    }
                                }) { Text("Use Android file picker") }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = saveAsFolder != null && overwriteEntry == null,
                                onClick = {
                                    runCatching {
                                        val name = normalizedName()
                                        val matches = getDirectoryEntries(
                                            saveAsFolder ?: error("Select a folder")
                                        ).filter { it.name.equals(name, ignoreCase = true) }
                                        require(matches.size <= 1) { "Multiple files have that name" }
                                        matches.firstOrNull()?.also {
                                            require(it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR) {
                                                "A folder with that name already exists"
                                            }
                                        }
                                    }.onSuccess { existing ->
                                        if (existing == null) finishSaveAs(null)
                                        else overwriteEntry = existing
                                    }.onFailure { saveAsError = it.message }
                                }
                            ) { Text("Save") }
                        },
                        dismissButton = {
                            TextButton(onClick = { saveAsRequest = null; overwriteEntry = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                    overwriteEntry?.let { entry ->
                        AlertDialog(
                            onDismissRequest = { overwriteEntry = null },
                            title = { Text("Confirm overwrite") },
                            text = { Text("Do you want to replace the file \"${entry.name}\"?") },
                            confirmButton = {
                                TextButton(onClick = { finishSaveAs(entry.id) }) { Text("Overwrite") }
                            },
                            dismissButton = {
                                TextButton(onClick = { overwriteEntry = null }) { Text("Cancel") }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}