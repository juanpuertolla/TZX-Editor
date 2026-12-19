package com.zxtzxeditor.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException

private const val EDITOR_REPOSITORY =
    "https://github.com/juanpuertolla/TZX-Editor"

@Composable
fun TzxHelpButton(
    version: String? = null,
    readmeLoader: suspend () -> String
) {
    var showHelp by remember { mutableStateOf(false) }

    IconButton(
        onClick = { showHelp = true },
        modifier = Modifier.size(40.dp)
            .semantics { contentDescription = "Help" }
    ) {
        Text(
            text = "?",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }

    if (showHelp) {
        TzxHelpDialog(
            version = version,
            readmeLoader = readmeLoader,
            onClose = { showHelp = false }
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun TzxHelpDialog(
    version: String?,
    readmeLoader: suspend () -> String,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var readme by remember { mutableStateOf<String?>(null) }
    var readmeError by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val tabs = listOf("README", "About", "GitHub")

    LaunchedEffect(Unit) {
        try {
            readme = readmeLoader()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            readmeError = true
        }
    }

    fun openLink(url: String) {
        linkError = false
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
            linkError = true
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 850.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Help", style = MaterialTheme.typography.headlineSmall)

                TabRow(selectedTabIndex = tab) {
                    tabs.forEachIndexed { index, label ->
                        Tab(
                            selected = tab == index,
                            onClick = { tab = index },
                            text = { Text(label, maxLines = 1, fontSize = 12.sp) }
                        )
                    }
                }

                key(tab) {
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .tzxScrollIndicator(scrollState)
                            .verticalScroll(scrollState)
                            .padding(top = 8.dp, end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (tab) {
                            0 -> {
                                val markdown = readme
                                when {
                                    readmeError -> {
                                        Text("README.md could not be loaded.")
                                        TextButton(onClick = {
                                            openLink("$EDITOR_REPOSITORY#readme")
                                        }) {
                                            Text("Open README online")
                                        }
                                    }
                                    markdown == null -> Text("Loading README...")
                                    else -> TzxReadmeContent(markdown, ::openLink)
                                }
                            }
                            1 -> {
                                Text(
                                    "ZX TZX Editor",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (!version.isNullOrBlank()) {
                                    Text("Version $version")
                                }
                                Text("A multiplatform editor for ZX Spectrum TZX tape image files.")
                                Text("Android · Windows · Linux")
                                Text("Project: juanpuertolla")
                                Text("Kotlin · Compose Multiplatform")
                                Text("Thanks to the authors of the TZX specification and the ZX Spectrum preservation community.")
                            }
                            2 -> {
                                TextButton(onClick = { openLink(EDITOR_REPOSITORY) }) {
                                    Text("Project repository")
                                }
                                TextButton(onClick = {
                                    openLink("$EDITOR_REPOSITORY/releases")
                                }) {
                                    Text("Latest releases")
                                }
                                TextButton(onClick = {
                                    openLink("$EDITOR_REPOSITORY/issues")
                                }) {
                                    Text("Report an issue")
                                }
                            }
                        }
                    }
                }

                if (linkError) {
                    Text("No browser available or the link could not be opened.",
                        color = MaterialTheme.colorScheme.error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onClose) { Text("Close") }
                }
            }
        }
    }
}

// Lightweight renderer, adapted from the Tape Player's README dialog.
@Composable
private fun TzxReadmeContent(markdown: String, onOpenLink: (String) -> Unit) {
    val lines = remember(markdown) { markdown.lines() }
    val linkPattern = remember { Regex("\\[([^\\]]+)\\]\\((https?://[^)]+)\\)") }

    var inCode = false
    for (raw in lines) {
        val line = raw.trim()
        if (line.startsWith("```")) {
            inCode = !inCode
            continue
        }
        if (inCode) {
            Text(raw, fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall)
            continue
        }
        if (line.isBlank() || line.startsWith("![") || line == "---") continue

        val plain = line.replace("**", "").replace("`", "")
        val readable = linkPattern.replace(plain) { it.groupValues[1] }

        when {
            readable.startsWith("# ") ->
                Text(readable.removePrefix("# "), style = MaterialTheme.typography.titleLarge)
            readable.startsWith("## ") ->
                Text(readable.removePrefix("## "), style = MaterialTheme.typography.titleMedium)
            readable.startsWith("### ") ->
                Text(readable.removePrefix("### "), style = MaterialTheme.typography.titleMedium)
            readable.startsWith("|") -> {
                val cells = readable.trim('|').split('|').map { it.trim() }
                if (!cells.all { cell -> cell.all { it == '-' || it == ':' || it == ' ' } }) {
                    Text(cells.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
            }
            else -> Text(
                if (readable.startsWith("- ") || readable.startsWith("* "))
                    "• " + readable.drop(2) else readable,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        linkPattern.findAll(plain).forEach { match ->
            TextButton(onClick = { onOpenLink(match.groupValues[2]) }) {
                Text(match.groupValues[1])
            }
        }
    }
}
