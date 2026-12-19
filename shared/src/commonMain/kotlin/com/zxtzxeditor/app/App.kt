
package com.zxtzxeditor.app

import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import tzxeditor.shared.generated.resources.Res


@Composable
fun App(
    onOpenTzx: ((TzxOpenedFile) -> Unit) -> Unit = {},
    onSaveTzx: (
        fileName: String,
        data: ByteArray,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, _, _ -> },
    onQuickSaveTzx: (
        location: String?,
        fileName: String,
        data: ByteArray,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, name, data, callback ->
        onSaveTzx(name, data, callback)
    },
    onSaveAsWithLocation: (
        location: String?,
        fileName: String,
        data: ByteArray,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, name, data, callback ->
        onSaveTzx(name, data, callback)
    },
    externalOpenRequest: Result<TzxOpenedFile>? = null,
    onExternalOpenRequestHandled: () -> Unit = {}
) {

    var blocks by remember {
        mutableStateOf<List<TzxBlock>>(emptyList())
    }

    var selectedBlock by remember {
        mutableIntStateOf(-1)
    }

    var multiSelect by remember { mutableStateOf(false) }
    var selectedBlocks by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectionAnchor by remember { mutableIntStateOf(-1) }

    fun clearSelection() {
        multiSelect = false
        selectedBlocks = emptySet()
        selectedBlock = -1
        selectionAnchor = -1
    }

    fun startMultiSelection() {
        if (!multiSelect) {
            selectedBlocks = if (selectedBlock in blocks.indices)
                setOf(selectedBlock) else emptySet()
            selectionAnchor = selectedBlock
            multiSelect = true
        }
    }

    fun selectRow(index: Int, ctrl: Boolean = false, shift: Boolean = false) {
        if (index !in blocks.indices) return
        if (shift) {
            startMultiSelection()
            val anchor = selectionAnchor.takeIf { it in blocks.indices } ?: index
            selectionAnchor = anchor
            val range = (minOf(anchor, index)..maxOf(anchor, index)).toSet()
            selectedBlocks = if (ctrl) selectedBlocks + range else range
        } else if (ctrl || multiSelect) {
            startMultiSelection()
            selectedBlocks = if (index in selectedBlocks)
                selectedBlocks - index else selectedBlocks + index
            selectionAnchor = index
        } else {
            selectedBlock = index
            selectionAnchor = index
        }
    }

    val deletionSelection = if (multiSelect) selectedBlocks
    else if (selectedBlock in blocks.indices) setOf(selectedBlock) else emptySet()

    var fileName by remember {
        mutableStateOf("No file opened")
    }
    var fileLocation by remember {
        mutableStateOf<String?>(null)
    }

    var originalHeader by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var tzxVersion by remember {
        mutableStateOf("")
    }

    var modified by remember {
        mutableStateOf(false)
    }

    var pendingOpenFile by remember {
        mutableStateOf<TzxOpenedFile?>(null)
    }

    var showAddDialog by remember {
        mutableStateOf(false)
    }

    var newBlockType by remember {
        mutableStateOf(0x20)
    }

    var newBlockValue by remember {
        mutableStateOf("1000")
    }

    var newBlockText by remember {
        mutableStateOf("")
    }

    var selectOptions by remember {
        mutableStateOf<List<TzxSelectOption>>(emptyList())
    }

    var archiveEntries by remember {
        mutableStateOf<List<TzxArchiveEntry>>(emptyList())
    }

    var optionOffset by remember {
        mutableStateOf("1")
    }

    var optionText by remember {
        mutableStateOf("")
    }

    var archiveType by remember {
        mutableStateOf("0")
    }

    var archiveText by remember {
        mutableStateOf("")
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var infoMessage by remember {
        mutableStateOf<String?>(null)
    }

    var confirmDelete by remember {
        mutableStateOf(false)
    }

    var importBlocks by remember {
        mutableStateOf<List<TzxBlock>>(emptyList())
    }

    var importFileName by remember {
        mutableStateOf("")
    }

    var selectedImportBlocks by remember {
        mutableStateOf<Set<Int>>(emptySet())
    }

    var showImportDialog by remember {
        mutableStateOf(false)
    }

    var showEditDialog by remember {
        mutableStateOf(false)
    }

    var editSelectOptions by remember {
        mutableStateOf<List<Pair<String, String>>>(emptyList())
    }

    var editBlockIndex by remember {
        mutableIntStateOf(-1)
    }

    var editValue by remember {
        mutableStateOf("")
    }

    var editArchiveEntries by remember {
        mutableStateOf<List<TzxArchiveEntry>>(emptyList())
    }

    var editArchiveType by remember {
        mutableStateOf("0")
    }

    var editArchiveText by remember {
        mutableStateOf("")
    }

    var editText by remember {
        mutableStateOf("")
    }



    val systemDarkMode = isSystemInDarkTheme()

    var manualDarkMode by remember {
        mutableStateOf<Boolean?>(null)
    }

    val darkMode = manualDarkMode ?: systemDarkMode

    val parser = remember { TzxParser() }
    val writer = remember { TzxWriter() }

    fun loadFile(file: TzxOpenedFile) {

        try {
            val parsed = parser.parse(file.data)

            val header = file.data.copyOfRange(0, 10)

            val major = header[8].toInt() and 0xFF
            val minor = header[9].toInt() and 0xFF

            blocks = parsed
            clearSelection()
            fileName = file.name
            fileLocation = file.location
            originalHeader = header
            tzxVersion = "$major.${
                minor.toString().padStart(2, '0')
            }"
            modified = false

        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Error opening the TZX file"
        }
    }

    fun requestOpenFile(file: TzxOpenedFile) {
        if (pendingOpenFile != null) return

        if (modified) {
            pendingOpenFile = file
        } else {
            loadFile(file)
        }
    }

    // Desktop drag & drop uses the same opening flow as the Open button.
    LaunchedEffect(externalOpenRequest) {
        externalOpenRequest?.let { request ->
            onExternalOpenRequestHandled()
            request.fold(
                onSuccess = { file -> requestOpenFile(file) },
                onFailure = { error ->
                    errorMessage = error.message ?: "Error opening the TZX file"
                }
            )
        }
    }

    fun deleteSelectedBlocks() {
        val targets = if (multiSelect) selectedBlocks
        else if (selectedBlock in blocks.indices) setOf(selectedBlock) else emptySet()
        if (targets.isEmpty()) return
        blocks = blocks.filterIndexed { index, _ -> index !in targets }
        clearSelection()
        modified = true
    }


    fun moveSelectedBlock(direction: Int) {

        if (selectedBlock !in blocks.indices) return

        val newIndex = selectedBlock + direction

        if (newIndex !in blocks.indices) return

        blocks = blocks.toMutableList().apply {

            val temp = this[selectedBlock]

            this[selectedBlock] = this[newIndex]

            this[newIndex] = temp
        }

        selectedBlock = newIndex

        modified = true
    }


    fun duplicateSelectedBlock() {

        if (selectedBlock !in blocks.indices) return

        val original = blocks[selectedBlock]

        val duplicate = TzxBlock(
            id = original.id,
            rawData = original.rawData.copyOf(),
            description = original.description
        )

        val insertIndex = selectedBlock + 1

        blocks = blocks.toMutableList().apply {
            add(insertIndex, duplicate)
        }

        selectedBlock = insertIndex

        modified = true
    }


    fun addNewBlock() {

        if (originalHeader == null) return

        try {

            val newBlock = when (newBlockType) {

                0x20 -> {

                    val milliseconds =
                        newBlockValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid duration"
                            )

                    TzxBlockFactory.createPause(milliseconds)
                }

                0x23 -> {

                    val offset =
                        newBlockValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid offset"
                            )

                    TzxBlockFactory.createJump(offset)
                }

                0x2A -> {
                    TzxBlockFactory.createStop48K()
                }

                0x30 -> {

                    TzxBlockFactory.createTextDescription(
                        text = newBlockText
                    )
                }

                0x31 -> {

                    val seconds =
                        newBlockValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid duration"
                            )

                    TzxBlockFactory.createMessage(
                        seconds = seconds,
                        text = newBlockText
                    )
                }

                0x28 -> {

                    TzxBlockFactory.createSelectBlock(
                        options = selectOptions
                    )
                }

                0x32 -> {

                    TzxBlockFactory.createArchiveInfo(
                        entries = archiveEntries.filter {
                            it.text.isNotBlank()
                        }
                    )
                }

                else -> {
                    throw IllegalArgumentException(
                        "Unsupported block type"
                    )
                }
            }

            val insertIndex =
                if (selectedBlock in blocks.indices) {
                    selectedBlock + 1
                } else {
                    blocks.size
                }

            blocks = blocks.toMutableList().apply {
                add(insertIndex, newBlock)
            }

            selectedBlock = insertIndex

            modified = true

            showAddDialog = false

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Could not create the block"
        }
    }

    fun openEditDialog(index: Int = selectedBlock) {

        if (index !in blocks.indices) return

        val block = blocks[index]
        val data = block.rawData

        editBlockIndex = index
        editValue = ""
        editText = ""
        editArchiveEntries = emptyList()
        editArchiveType = "0"
        editArchiveText = ""
        when (block.id) {

            0x10, 0x11, 0x14, 0x15, 0x18, 0x19, 0x20 -> {

                editValue = TzxBlockEditor
                    .readPause(block)
                    .toString()
            }

            0x23 -> {
                editValue = TzxBlockEditor
                    .readSigned16(data, 1)
                    .toString()
            }

            0x30 -> {
                val length = data[1].toInt() and 0xFF

                editText = TzxBlockEditor.readText(
                    data.copyOfRange(0, 2 + length),
                    2
                )
            }

            0x31 -> {
                editValue =
                    (data[1].toInt() and 0xFF).toString()

                val length = data[2].toInt() and 0xFF

                editText = TzxBlockEditor.readText(
                    data.copyOfRange(0, 3 + length),
                    3
                )
            }

            0x28 -> {
                try {
                    editSelectOptions = TzxBlockEditor.readSelectOptions(block)
                        .map { it.offset.toString() to it.text }
                } catch (e: Exception) {
                    errorMessage = e.message ?: "Error reading Select block"
                    return
                }
            }

            0x32 -> {
                try {

                    val originalEntries =
                        TzxArchiveEditor.readEntries(block)

                    val standardTypes = listOf(
                        0x00, 0x01, 0x02, 0x03, 0x04,
                        0x05, 0x06, 0x07, 0x08, 0xFF
                    )

                    val remainingEntries =
                        originalEntries.toMutableList()

                    val standardEntries = standardTypes.map { type ->

                        val index = remainingEntries.indexOfFirst {
                            it.type == type
                        }

                        if (index >= 0) {

                            remainingEntries.removeAt(index)

                        } else {

                            TzxArchiveEntry(
                                type = type,
                                text = ""
                            )
                        }
                    }

                    editArchiveEntries =
                        standardEntries + remainingEntries

                } catch (e: Exception) {
                    errorMessage = e.message
                        ?: "Error reading Archive Info"
                    return
                }
            }

            else -> return
        }

        showEditDialog = true
    }

    fun saveEditedBlock() {

        if (editBlockIndex !in blocks.indices) return

        try {

            val original = blocks[editBlockIndex]

            val updated = when (original.id) {

                0x10, 0x11, 0x14, 0x15, 0x18, 0x19, 0x20 -> {

                    val milliseconds =
                        editValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid pause"
                            )

                    TzxBlockEditor.updatePause(
                        original,
                        milliseconds
                    )
                }

                0x23 -> {

                    val offset =
                        editValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid offset"
                            )

                    TzxBlockEditor.updateJump(
                        original,
                        offset
                    )
                }

                0x30 -> {
                    TzxBlockEditor.updateText(
                        original,
                        editText
                    )
                }

                0x31 -> {

                    val seconds =
                        editValue.toIntOrNull()
                            ?: throw IllegalArgumentException(
                                "Enter a valid duration"
                            )

                    TzxBlockEditor.updateMessage(
                        original,
                        seconds,
                        editText
                    )
                }

                0x28 -> {
                    val options = editSelectOptions.mapIndexed { index, (offset, text) ->
                        val value = offset.toIntOrNull()
                        require(value != null && value in -32768..32767) {
                            "Invalid offset in option ${index + 1}"
                        }
                        TzxSelectOption(value, text)
                    }
                    TzxBlockFactory.createSelectBlock(options)
                }

                0x32 -> {
                    TzxBlockFactory.createArchiveInfo(
                        entries = editArchiveEntries.filter {
                            it.text.isNotBlank()
                        }
                    )
                }

                else -> return
            }

            if (!original.rawData.contentEquals(updated.rawData)) {

                blocks = blocks.toMutableList().apply {
                    this[editBlockIndex] = updated
                }

                modified = true
            }

            showEditDialog = false
            editBlockIndex = -1

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Could not edit the block"
        }
    }

    fun prepareImport(file: TzxOpenedFile) {

        try {
            val parsed = parser.parse(file.data)

            importBlocks = parsed
            importFileName = file.name

            selectedImportBlocks = emptySet()

            showImportDialog = true

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Error reading the source TZX file"
        }
    }

    fun importSelectedBlocks() {

        if (selectedImportBlocks.isEmpty()) return

        val selected = selectedImportBlocks
            .sorted()
            .mapNotNull { index ->
                importBlocks.getOrNull(index)
            }
            .map { original ->

                TzxBlock(
                    id = original.id,
                    rawData = original.rawData.copyOf(),
                    description = original.description
                )
            }

        if (selected.isEmpty()) return

        val insertIndex =
            if (selectedBlock in blocks.indices) {
                selectedBlock + 1
            } else {
                blocks.size
            }

        blocks = blocks.toMutableList().apply {
            addAll(insertIndex, selected)
        }

        selectedBlock = insertIndex

        modified = true

        showImportDialog = false

        importBlocks = emptyList()
        selectedImportBlocks = emptySet()
        importFileName = ""
    }

    fun getEditedFileName(name: String): String {

        val baseName = name.substringBeforeLast('.', name)

        return if (
            baseName.endsWith("_edited", ignoreCase = true)
        ) {
            "${baseName}.tzx"
        } else {
            "${baseName}_edited.tzx"
        }
    }
    fun saveFile(saveAs: Boolean = false) {

        val header = originalHeader ?: return

        try {
            val data = writer.write(
                blocks = blocks,
                originalHeader = header
            )

            val suggestedName = getEditedFileName(fileName)

            val onResult: (Result<Unit>) -> Unit = { result ->

                result.onSuccess {
                    modified = false

                    infoMessage = if (saveAs) {
                        "TZX file saved successfully"
                    } else {
                        "File \"$suggestedName\" saved successfully"
                    }
                }

                result.onFailure { error ->
                    errorMessage = error.message
                        ?: "Could not save the file"
                }
            }

            if (saveAs) {

                onSaveAsWithLocation(
                    fileLocation,
                    suggestedName,
                    data,
                    onResult
                )

            } else {

                onQuickSaveTzx(
                    fileLocation,
                    suggestedName,
                    data,
                    onResult
                )
            }

        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Error generating the TZX file"
        }
    }


    val sinclairScheme = if (darkMode) darkColorScheme(
        primary = Color(0xFFE48689), onPrimary = Color(0xFF481015),
        primaryContainer = Color(0xFF642329), onPrimaryContainer = Color(0xFFFFDADB),
        secondary = Color(0xFFE4B5B6), onSecondary = Color(0xFF4A2023),
        secondaryContainer = Color(0xFF50272A), onSecondaryContainer = Color(0xFFF5DCDD),
        tertiary = Color(0xFFDCA4A8), onTertiary = Color(0xFF482024),
        tertiaryContainer = Color(0xFF5A292D), onTertiaryContainer = Color(0xFFF8D9DB),
        surfaceTint = Color(0xFFE48689), inversePrimary = Color(0xFF8C2026),
        surfaceVariant = Color(0xFF4D3D3E), onSurfaceVariant = Color(0xFFDEC4C5)
    ) else lightColorScheme(
        primary = Color(0xFF8C2026), onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDADB), onPrimaryContainer = Color(0xFF481015),
        secondary = Color(0xFF85464A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFF1D9DA), onSecondaryContainer = Color(0xFF4A2023),
        tertiary = Color(0xFF88484D), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF4DADB), onTertiaryContainer = Color(0xFF482024),
        surfaceTint = Color(0xFF8C2026), inversePrimary = Color(0xFFE48689),
        surfaceVariant = Color(0xFFF0E2E2), onSurfaceVariant = Color(0xFF4D3D3E),
        background = Color.White, surface = Color.White
    )

    MaterialTheme(
        colorScheme = sinclairScheme,
        typography = Typography(
            headlineMedium = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 19.sp
            ),
            titleMedium = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp
            ),
            bodyLarge = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 12.sp
            ),
            bodyMedium = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 11.sp
            ),
            bodySmall = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.sp
            ),
            labelLarge = MaterialTheme.typography.labelLarge.copy(
                fontSize = 11.sp
            )
        )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {


            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .safeContentPadding()
                    .padding(6.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "TZX Editor",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { manualDarkMode = !darkMode }) {
                            Text(if (darkMode) "☀ Light mode" else "☾ Dark mode")
                        }

                        TzxHelpButton(version = "1.1.0") {
                            Res.readBytes("files/README.md").decodeToString()
                        }
                    }
                }

                Spacer(Modifier.height(5.dp))

                Text(
                    fileName + if (modified) " *" else "",
                    style = MaterialTheme.typography.titleMedium
                )

                if (tzxVersion.isNotEmpty()) {
                    Text("TZX version: $tzxVersion")
                }

                Spacer(Modifier.height(5.dp))


                CompactButtons(
                    onOpen = {
                        onOpenTzx { file -> requestOpenFile(file) }
                    },
                    onSave = { saveFile(saveAs = false) },
                    onSaveAs = { saveFile(saveAs = true) },
                    onAdd = {
                        newBlockType = 0x20
                        newBlockValue = "1000"
                        newBlockText = ""
                        selectOptions = emptyList()
                        archiveEntries = listOf(
                            0x00, 0x01, 0x02, 0x03, 0x04,
                            0x05, 0x06, 0x07, 0x08, 0xFF
                        ).map { type ->
                            TzxArchiveEntry(
                                type = type,
                                text = ""
                            )
                        }
                        optionOffset = "1"
                        optionText = ""
                        archiveType = "0"
                        archiveText = ""
                        showAddDialog = true
                    },
                    onDelete = { confirmDelete = true },
                    onDuplicate = { duplicateSelectedBlock() },
                    onEdit = { openEditDialog() },
                    onImport = {
                        onOpenTzx { file -> prepareImport(file) }
                    },
                    onUp = { moveSelectedBlock(-1) },
                    onDown = { moveSelectedBlock(1) },
                    hasFile = originalHeader != null,
                    hasSelection = !multiSelect && selectedBlock in blocks.indices,
                    canDelete = deletionSelection.isNotEmpty(),
                    canInsert = originalHeader != null && !multiSelect,

                    canEdit = !multiSelect && selectedBlock in blocks.indices &&
                            TzxBlockEditor.canEdit(
                                blocks[selectedBlock].id
                            ),

                    canUp = !multiSelect && selectedBlock > 0,
                    canDown = !multiSelect && selectedBlock in blocks.indices &&
                            selectedBlock < blocks.lastIndex
                )


                Spacer(Modifier.height(6.dp))

                Text(
                    "File blocks",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    if (multiSelect) {
                        TextButton(
                            onClick = {
                                selectedBlocks = blocks.indices.toSet()
                            }
                        ) {
                            Text("All", fontSize = 14.sp)
                        }

                        TextButton(
                            onClick = {
                                selectedBlocks = emptySet()
                                selectionAnchor = -1
                            }
                        ) {
                            Text("None", fontSize = 14.sp)
                        }

                        TextButton(
                            onClick = { clearSelection() }
                        ) {
                            Text("Done", fontSize = 14.sp)
                        }
                    } else {
                        TextButton(
                            onClick = { startMultiSelection() },
                            enabled = blocks.isNotEmpty()
                        ) {
                            Text("Select multiple", fontSize = 14.sp)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline
                    )
                ) {
                    val blockListState = rememberLazyListState()

                    LazyColumn(
                        state = blockListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .tzxLazyScrollIndicator(blockListState),
                        contentPadding = PaddingValues(3.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(2.dp)
                    ) {


                        itemsIndexed(blocks) { index, block ->

                            val selected = if (multiSelect) index in selectedBlocks else index == selectedBlock

                            Surface(
                                color = if (selected)
                                    MaterialTheme.colorScheme.primaryContainer
                                else
                                    MaterialTheme.colorScheme.surfaceVariant,


                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(index, block.id) {
                                        coroutineScope {
                                            var ctrl = false
                                            var shift = false
                                            launch(start = CoroutineStart.UNDISPATCHED) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                                                            ctrl = event.keyboardModifiers.isCtrlPressed
                                                            shift = event.keyboardModifiers.isShiftPressed
                                                        }
                                                    }
                                                }
                                            }
                                            detectTapGestures(
                                                onTap = { selectRow(index, ctrl, shift) },
                                                onLongPress = {
                                                    if (multiSelect) selectRow(index)
                                                    else {
                                                        startMultiSelection()
                                                        selectedBlocks = selectedBlocks + index
                                                        selectionAnchor = index
                                                    }
                                                },
                                                onDoubleTap = {
                                                    if (multiSelect || ctrl || shift) {
                                                        selectRow(index, ctrl, shift)
                                                    } else {
                                                        selectedBlock = index
                                                        selectionAnchor = index
                                                        if (TzxBlockEditor.canEdit(block.id)) openEditDialog(index)
                                                    }
                                                }
                                            )
                                        }
                                    }

                            ) {

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = 6.dp,
                                            vertical = 3.dp
                                        ),

                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp),

                                    verticalAlignment =
                                        androidx.compose.ui.Alignment.CenterVertically
                                ) {

                                    if (multiSelect) {
                                        Checkbox(checked = selected, onCheckedChange = null,
                                            modifier = Modifier.size(24.dp))
                                    }
                                    Text(
                                        "${index + 1}.",
                                        fontSize = 11.sp
                                    )

                                    Text(
                                        block.hexId,
                                        fontSize = 11.sp
                                    )


                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {

                                        val headerName = TzxHeaderName.getName(block)

                                        if (block.id == 0x10 && headerName != null) {

                                            Text(
                                                text = headerName,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                        } else {

                                            Text(
                                                text = block.description,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )

                                            if (headerName != null) {
                                                Text(
                                                    text = "\"$headerName\"",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }




                                    Text(
                                        "${block.size} B",
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )

                                    val pauseMs = when (block.id) {
                                        0x10, 0x11, 0x14, 0x15, 0x18, 0x19, 0x20 ->
                                            runCatching {
                                                TzxBlockEditor.readPause(block)
                                            }.getOrNull()

                                        // 0x4B: ID + DWORD length + WORD pause.
                                        0x4B -> if (block.rawData.size >= 7) {
                                            (block.rawData[5].toInt() and 0xFF) or
                                                    ((block.rawData[6].toInt() and 0xFF) shl 8)
                                        } else null

                                        else -> null
                                    }

                                    Text(
                                        text = pauseMs?.let { "$it ms" } ?: "",
                                        modifier = Modifier.width(60.dp),
                                        fontSize = 10.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                    }
                }

                Spacer(Modifier.height(5.dp))

                HorizontalDivider()

                Spacer(Modifier.height(4.dp))

                if (multiSelect) {
                    Text("Selected blocks: ${selectedBlocks.size}")
                } else if (selectedBlock in blocks.indices) {

                    val block = blocks[selectedBlock]

                    Text(
                        "Selected block: ${selectedBlock + 1}"
                    )

                    Text("Type: ${block.description}")
                    Text("ID: ${block.hexId}")
                    Text("Size: ${block.size} bytes")

                } else {
                    Text("No block selected")
                }

                Text(
                    "Total blocks: ${blocks.size}",
                    style = MaterialTheme.typography.bodySmall
                )
            }


            if (showEditDialog && editBlockIndex in blocks.indices) {

                val block = blocks[editBlockIndex]

                WideTzxDialog(

                    onDismissRequest = {
                        showEditDialog = false
                    },

                    title = {
                        Text("Edit ${block.hexId}")
                    },

                    text = {
                        val editScrollState = rememberScrollState()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 650.dp)
                                .tzxScrollIndicator(editScrollState)
                                .verticalScroll(editScrollState),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            Text(block.description)

                            when (block.id) {


                                0x10, 0x11, 0x14, 0x15, 0x18, 0x19, 0x20 -> {

                                    val focusRequester = remember {
                                        FocusRequester()
                                    }

                                    var pauseField by remember(editBlockIndex) {
                                        mutableStateOf(
                                            TextFieldValue(
                                                text = editValue,
                                                selection = TextRange(0, editValue.length)
                                            )
                                        )
                                    }

                                    OutlinedTextField(
                                        value = pauseField,

                                        onValueChange = {
                                            pauseField = it
                                            editValue = it.text
                                        },

                                        label = {
                                            Text("Pause (ms)")
                                        },

                                        supportingText = {
                                            Text("Range: 0 to 65535")
                                        },

                                        singleLine = true,

                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(focusRequester)
                                    )

                                    LaunchedEffect(Unit) {
                                        focusRequester.requestFocus()
                                    }
                                }


                                0x23 -> {

                                    OutlinedTextField(
                                        value = editValue,
                                        onValueChange = {
                                            editValue = it
                                        },
                                        label = {
                                            Text("Relative offset")
                                        },
                                        supportingText = {
                                            Text("Range: -32768 to 32767")
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x30 -> {

                                    OutlinedTextField(
                                        value = editText,
                                        onValueChange = {
                                            editText = it
                                        },
                                        label = {
                                            Text("Description")
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x31 -> {

                                    OutlinedTextField(
                                        value = editValue,
                                        onValueChange = {
                                            editValue = it
                                        },
                                        label = {
                                            Text("Duration (seconds)")
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = editText,
                                        onValueChange = {
                                            editText = it
                                        },
                                        label = {
                                            Text("Message")
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x28 -> {
                                    Text("Selection options: ${editSelectOptions.size}")
                                    Text("Relative offset: -32768 to 32767", style = MaterialTheme.typography.bodySmall)
                                    editSelectOptions.forEachIndexed { index, option ->
                                        Text("Option ${index + 1}")
                                        OutlinedTextField(
                                            value = option.first,
                                            onValueChange = { value ->
                                                editSelectOptions = editSelectOptions.toMutableList().apply {
                                                    this[index] = value to this[index].second
                                                }
                                            },
                                            label = { Text("Relative offset") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = option.second,
                                            onValueChange = { value ->
                                                editSelectOptions = editSelectOptions.toMutableList().apply {
                                                    this[index] = this[index].first to value
                                                }
                                            },
                                            label = { Text("Option text") },
                                            supportingText = { Text("Maximum 255 bytes of text") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        TextButton(onClick = {
                                            editSelectOptions = editSelectOptions.filterIndexed { i, _ -> i != index }
                                        }) { Text("Remove option") }
                                        HorizontalDivider()
                                    }
                                    Button(
                                        enabled = editSelectOptions.size < 255,
                                        onClick = { editSelectOptions = editSelectOptions + ("1" to "") }
                                    ) { Text("Add option") }
                                }

                                0x32 -> {

                                    Text("Archive entries")


                                    editArchiveEntries.forEachIndexed { index, entry ->

                                        OutlinedTextField(
                                            value = entry.text,

                                            onValueChange = { newText ->

                                                editArchiveEntries =
                                                    editArchiveEntries.toMutableList().apply {
                                                        this[index] = entry.copy(
                                                            text = newText
                                                        )
                                                    }
                                            },

                                            label = {
                                                Text(
                                                    TzxArchiveEditor.fieldName(entry.type)
                                                )
                                            },

                                            modifier = Modifier.fillMaxWidth(),

                                            singleLine = entry.type != 0xFF,

                                            minLines = if (entry.type == 0xFF) 3 else 1,

                                            maxLines = if (entry.type == 0xFF) 6 else 1
                                        )

                                        if (index >= 10) {

                                            TextButton(
                                                onClick = {
                                                    editArchiveEntries =
                                                        editArchiveEntries.filterIndexed { i, _ ->
                                                            i != index
                                                        }
                                                }
                                            ) {
                                                Text("Remove extra entry")
                                            }
                                        }
                                    }


                                    HorizontalDivider()

                                    Text("Add entry")

                                    OutlinedTextField(
                                        value = editArchiveType,
                                        onValueChange = { editArchiveType = it },
                                        label = { Text("Field type (0-255)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val selectedType = editArchiveType.toIntOrNull()

                                    if (selectedType != null && selectedType in 0..255) {
                                        Text(
                                            TzxArchiveEditor.fieldName(selectedType),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    OutlinedTextField(
                                        value = editArchiveText,
                                        onValueChange = { editArchiveText = it },
                                        label = { Text("Value") },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 1,
                                        maxLines = 3
                                    )

                                    Button(
                                        onClick = {

                                            val type = editArchiveType.toIntOrNull()

                                            when {
                                                type == null || type !in 0..255 -> {
                                                    errorMessage = "Invalid field type"
                                                }

                                                editArchiveText.length > 255 ||
                                                        editArchiveText.any { it.code > 255 } -> {
                                                    errorMessage =
                                                        "Text must contain at most 255 8-bit characters"
                                                }

                                                editArchiveEntries.size >= 255 -> {
                                                    errorMessage = "Maximum 255 entries"
                                                }

                                                else -> {
                                                    editArchiveEntries =
                                                        editArchiveEntries + TzxArchiveEntry(
                                                            type = type,
                                                            text = editArchiveText
                                                        )

                                                    editArchiveType = "0"
                                                    editArchiveText = ""
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Add entry")
                                    }
                                }

                            }
                        }
                    },

                    confirmButton = {

                        TextButton(
                            onClick = {
                                saveEditedBlock()
                            }
                        ) {
                            Text("Save changes")
                        }
                    },

                    dismissButton = {

                        TextButton(
                            onClick = {
                                showEditDialog = false
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (showAddDialog) {

                WideTzxDialog(

                    onDismissRequest = {
                        showAddDialog = false
                    },

                    title = {
                        Text("Add TZX block")
                    },

                    text = {
                        val addScrollState = rememberScrollState()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 650.dp)
                                .tzxScrollIndicator(addScrollState)
                                .verticalScroll(addScrollState),

                            verticalArrangement =
                                Arrangement.spacedBy(5.dp)
                        ) {

                            Text("Block type")




                            listOf(
                                0x20 to "0x20 - Pause / Stop",
                                0x23 to "0x23 - Jump",
                                0x2A to "0x2A - Stop Tape (48K)",
                                0x30 to "0x30 - Text Description",
                                0x31 to "0x31 - Message",
                                0x28 to "0x28 - Select Block",
                                0x32 to "0x32 - Archive Info"
                            ).forEach { (id, name) ->

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clickable {
                                            newBlockType = id

                                            newBlockValue = when (id) {
                                                0x20 -> "1000"
                                                0x23 -> "1"
                                                0x31 -> "5"
                                                else -> ""
                                            }

                                            newBlockText = ""
                                        },
                                    verticalAlignment =
                                        androidx.compose.ui.Alignment.CenterVertically
                                ) {

                                    RadioButton(
                                        selected = newBlockType == id,
                                        onClick = {
                                            newBlockType = id

                                            newBlockValue = when (id) {
                                                0x20 -> "1000"
                                                0x23 -> "1"
                                                0x31 -> "5"
                                                else -> ""
                                            }

                                            newBlockText = ""
                                        },
                                        modifier = Modifier.size(32.dp)
                                    )

                                    Spacer(Modifier.width(6.dp))

                                    Text(
                                        text = name,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }


                            HorizontalDivider()

                            when (newBlockType) {

                                0x20 -> {

                                    OutlinedTextField(
                                        value = newBlockValue,
                                        onValueChange = {
                                            newBlockValue = it
                                        },
                                        label = {
                                            Text("Duration (ms)")
                                        },
                                        supportingText = {
                                            Text(
                                                "0 = Stop. Range: 0 to 65535"
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x23 -> {

                                    OutlinedTextField(
                                        value = newBlockValue,
                                        onValueChange = {
                                            newBlockValue = it
                                        },
                                        label = {
                                            Text("Relative offset")
                                        },
                                        supportingText = {
                                            Text(
                                                "Range: -32768 to 32767"
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x2A -> {

                                    Text(
                                        "This block requires no parameters."
                                    )
                                }

                                0x30 -> {

                                    OutlinedTextField(
                                        value = newBlockText,
                                        onValueChange = {
                                            newBlockText = it
                                        },
                                        label = {
                                            Text("Description")
                                        },
                                        supportingText = {
                                            Text(
                                                "Maximum 255 bytes of text"
                                            )
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x31 -> {

                                    OutlinedTextField(
                                        value = newBlockValue,
                                        onValueChange = {
                                            newBlockValue = it
                                        },
                                        label = {
                                            Text("Duration (seconds)")
                                        },
                                        supportingText = {
                                            Text(
                                                "Range: 0 to 255 seconds"
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = newBlockText,
                                        onValueChange = {
                                            newBlockText = it
                                        },
                                        label = {
                                            Text("Message")
                                        },
                                        supportingText = {
                                            Text(
                                                "Maximum 255 bytes of text"
                                            )
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                0x28 -> {

                                    Text("Selection options")

                                    OutlinedTextField(
                                        value = optionOffset,
                                        onValueChange = { optionOffset = it },
                                        label = { Text("Relative offset") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = optionText,
                                        onValueChange = { optionText = it },
                                        label = { Text("Option text") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {

                                            val offset = optionOffset.toIntOrNull()

                                            if (offset == null ||
                                                offset !in -32768..32767
                                            ) {
                                                errorMessage =
                                                    "Invalid offset"
                                            } else if (
                                                optionText.length > 255 ||
                                                optionText.any { it.code > 255 }
                                            ) {
                                                errorMessage =
                                                    "Text must contain at most " +
                                                            "255 8-bit characters"
                                            } else if (selectOptions.size >= 255) {
                                                errorMessage =
                                                    "Maximum 255 options"
                                            } else {

                                                selectOptions = selectOptions +
                                                        TzxSelectOption(
                                                            offset = offset,
                                                            text = optionText
                                                        )

                                                optionOffset = "1"
                                                optionText = ""
                                            }
                                        }
                                    ) {
                                        Text("Add option")
                                    }

                                    selectOptions.forEachIndexed { index, option ->

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement =
                                                Arrangement.SpaceBetween,
                                            verticalAlignment =
                                                androidx.compose.ui.Alignment.CenterVertically
                                        ) {

                                            Text(
                                                "${index + 1}. " +
                                                        "${option.offset}: ${option.text}",
                                                modifier = Modifier.weight(1f)
                                            )

                                            TextButton(
                                                onClick = {
                                                    selectOptions =
                                                        selectOptions.filterIndexed { i, _ ->
                                                            i != index
                                                        }
                                                }
                                            ) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }


                                0x32 -> {

                                    Text("Archive entries")

                                    archiveEntries.forEachIndexed { index, entry ->

                                        OutlinedTextField(
                                            value = entry.text,

                                            onValueChange = { newText ->

                                                archiveEntries =
                                                    archiveEntries.toMutableList().apply {
                                                        this[index] = entry.copy(
                                                            text = newText
                                                        )
                                                    }
                                            },

                                            label = {
                                                Text(
                                                    TzxArchiveEditor.fieldName(entry.type)
                                                )
                                            },

                                            modifier = Modifier.fillMaxWidth(),

                                            singleLine = entry.type != 0xFF,

                                            minLines = if (entry.type == 0xFF) 3 else 1,

                                            maxLines = if (entry.type == 0xFF) 6 else 1
                                        )

                                        if (index >= 10) {

                                            TextButton(
                                                onClick = {
                                                    archiveEntries =
                                                        archiveEntries.filterIndexed { i, _ ->
                                                            i != index
                                                        }
                                                }
                                            ) {
                                                Text("Remove extra entry")
                                            }
                                        }
                                    }

                                    HorizontalDivider()

                                    Text("Add extra entry")

                                    OutlinedTextField(
                                        value = archiveType,
                                        onValueChange = { archiveType = it },
                                        label = { Text("Field type (0-255)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val selectedType = archiveType.toIntOrNull()

                                    if (selectedType != null && selectedType in 0..255) {

                                        Text(
                                            TzxArchiveEditor.fieldName(selectedType),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    OutlinedTextField(
                                        value = archiveText,
                                        onValueChange = { archiveText = it },
                                        label = { Text("Text") },
                                        minLines = 1,
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {

                                            val type = archiveType.toIntOrNull()

                                            when {

                                                type == null || type !in 0..255 -> {
                                                    errorMessage =
                                                        "Invalid field type"
                                                }

                                                archiveText.length > 255 ||
                                                        archiveText.any { it.code > 255 } -> {

                                                    errorMessage =
                                                        "Text must contain at most " +
                                                                "255 8-bit characters"
                                                }

                                                archiveText.isBlank() -> {
                                                    errorMessage = "Enter some text"
                                                }

                                                archiveEntries.size >= 255 -> {
                                                    errorMessage = "Maximum 255 entries"
                                                }

                                                else -> {

                                                    archiveEntries =
                                                        archiveEntries + TzxArchiveEntry(
                                                            type = type,
                                                            text = archiveText
                                                        )

                                                    archiveType = "0"
                                                    archiveText = ""
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Add entry")
                                    }
                                }


                            }
                        }
                    },

                    confirmButton = {

                        TextButton(
                            onClick = {
                                addNewBlock()
                            }
                        ) {
                            Text("Add")
                        }
                    },

                    dismissButton = {

                        TextButton(
                            onClick = {
                                showAddDialog = false
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (showImportDialog) {

                AlertDialog(
                    onDismissRequest = {
                        showImportDialog = false
                    },

                    title = {
                        Column {

                            Text("Import blocks")

                            Text(
                                importFileName,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    },

                    text = {

                        Column {

                            Text(
                                "Selected: " +
                                        "${selectedImportBlocks.size} / " +
                                        "${importBlocks.size}"
                            )

                            Spacer(Modifier.height(8.dp))

                            val allSelected = importBlocks.isNotEmpty() &&
                                    selectedImportBlocks.size == importBlocks.size

                            TextButton(
                                onClick = {
                                    selectedImportBlocks = if (allSelected) {
                                        emptySet()
                                    } else {
                                        importBlocks.indices.toSet()
                                    }
                                },
                                enabled = importBlocks.isNotEmpty()
                            ) {
                                Text(if (allSelected) "Deselect all" else "Select all")
                            }

                            Spacer(Modifier.height(8.dp))

                            HorizontalDivider()

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 400.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(4.dp)
                            ) {

                                itemsIndexed(importBlocks) { index, block ->

                                    val checked =
                                        index in selectedImportBlocks

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {

                                                selectedImportBlocks =
                                                    if (checked) {
                                                        selectedImportBlocks - index
                                                    } else {
                                                        selectedImportBlocks + index
                                                    }
                                            }
                                            .padding(vertical = 4.dp),

                                        verticalAlignment =
                                            androidx.compose.ui.Alignment.CenterVertically
                                    ) {

                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->

                                                selectedImportBlocks =
                                                    if (isChecked) {
                                                        selectedImportBlocks + index
                                                    } else {
                                                        selectedImportBlocks - index
                                                    }
                                            }
                                        )

                                        Column {

                                            Text(
                                                "${index + 1}. " +
                                                        "${block.hexId} - " +
                                                        block.description
                                            )

                                            Text(
                                                "${block.size} bytes",
                                                style = MaterialTheme
                                                    .typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },

                    confirmButton = {

                        TextButton(
                            onClick = {
                                importSelectedBlocks()
                            },
                            enabled = selectedImportBlocks.isNotEmpty()
                        ) {
                            Text("Import selected")
                        }
                    },

                    dismissButton = {

                        TextButton(
                            onClick = {
                                showImportDialog = false
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }


            pendingOpenFile?.let { file ->
                AlertDialog(
                    onDismissRequest = { pendingOpenFile = null },
                    title = { Text("Unsaved changes") },
                    text = {
                        Text(
                            "There are unsaved changes in the current file. " +
                                "Discard them and open ${file.name}?"
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingOpenFile = null
                            loadFile(file)
                        }) {
                            Text("Discard and open")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingOpenFile = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (confirmDelete) {

                AlertDialog(
                    onDismissRequest = {
                        confirmDelete = false
                    },
                    title = {
                        Text(if (deletionSelection.size == 1) "Delete block" else "Delete blocks")
                    },
                    text = {
                        Text(
                            if (deletionSelection.size == 1)
                                "Do you want to delete block ${deletionSelection.first() + 1}?"
                            else "Do you want to delete ${deletionSelection.size} selected blocks?"
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                deleteSelectedBlocks()
                                confirmDelete = false
                            }
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                confirmDelete = false
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (errorMessage != null) {

                AlertDialog(
                    onDismissRequest = {
                        errorMessage = null
                    },
                    title = {
                        Text("Error")
                    },
                    text = {
                        Text(errorMessage ?: "")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                errorMessage = null
                            }
                        ) {
                            Text("OK")
                        }
                    }
                )
            }

            if (infoMessage != null) {

                AlertDialog(
                    onDismissRequest = {
                        infoMessage = null
                    },
                    title = {
                        Text("TZX Editor")
                    },
                    text = {
                        Text(infoMessage ?: "")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                infoMessage = null
                            }
                        ) {
                            Text("OK")
                        }
                    }
                )
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactButtons(
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onSaveAs: () -> Unit,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onImport: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    hasFile: Boolean,
    hasSelection: Boolean,
    canDelete: Boolean = hasSelection,
    canInsert: Boolean = hasFile,
    canEdit: Boolean,
    canUp: Boolean,
    canDown: Boolean
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        @Composable
        fun compactButton(
            text: String,
            enabled: Boolean = true,
            action: () -> Unit
        ) {
            Button(
                onClick = action,
                enabled = enabled,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB52B32),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(
                    horizontal = 8.dp,
                    vertical = 2.dp
                ),
                modifier = Modifier.height(32.dp)
            ) {
                Text(
                    text,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        compactButton("Open", action = onOpen)
        compactButton("Save", hasFile, onSave)
        compactButton("Save as", hasFile, onSaveAs)
        compactButton("Add", canInsert, onAdd)
        compactButton("Delete", canDelete, onDelete)
        compactButton("Duplicate", hasSelection, onDuplicate)
        compactButton("Edit", canEdit, onEdit)
        compactButton("Import", canInsert, onImport)
        compactButton("Move up", canUp, onUp)
        compactButton("Move down", canDown, onDown)
    }
}


/** Diálogo amplio compartido por Añadir y Editar, compatible con Android y Desktop. */
@Composable
private fun WideTzxDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 850.dp)
                .fillMaxHeight(0.90f),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                    title()
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        text()
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
}
