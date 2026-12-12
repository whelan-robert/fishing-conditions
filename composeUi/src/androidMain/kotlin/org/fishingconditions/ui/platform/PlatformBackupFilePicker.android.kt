package org.fishingconditions.ui.platform

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberBackupFileLauncher(
    onExportResult: (Result<String>) -> Unit,
    onImportResult: (Result<String>) -> Unit
): BackupFileLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnExport by rememberUpdatedState(onExportResult)
    val currentOnImport by rememberUpdatedState(onImportResult)

    var pendingJson by remember { mutableStateOf<String?>(null) }
    var pendingFileName by remember { mutableStateOf("fishing-conditions-backup.json") }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJson
        val name = pendingFileName
        pendingJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open destination file.")
                    out.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                    "Exported backup to $name."
                }
            }
            currentOnExport(result)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Unable to read selected file.")
                    input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            }
            currentOnImport(result)
        }
    }

    return remember(createDocLauncher, openDocLauncher) {
        object : BackupFileLauncher {
            override fun launchExport(suggestedFileName: String, jsonContent: String) {
                pendingFileName = suggestedFileName
                pendingJson = jsonContent
                createDocLauncher.launch(suggestedFileName)
            }

            override fun launchImport() {
                openDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }
    }
}
