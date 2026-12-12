package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter

@Composable
actual fun rememberBackupFileLauncher(
    onExportResult: (Result<String>) -> Unit,
    onImportResult: (Result<String>) -> Unit
): BackupFileLauncher {
    val scope = rememberCoroutineScope()
    val currentOnExport by rememberUpdatedState(onExportResult)
    val currentOnImport by rememberUpdatedState(onImportResult)

    return remember {
        object : BackupFileLauncher {
            override fun launchExport(suggestedFileName: String, jsonContent: String) {
                scope.launch {
                    val selected = withContext(Dispatchers.Main) {
                        val dialog = FileDialog(null as Frame?, "Export Fishing Conditions Backup", FileDialog.SAVE).apply {
                            file = suggestedFileName
                            filenameFilter = FilenameFilter { _, name -> name.endsWith(".json", ignoreCase = true) }
                            isVisible = true
                        }
                        val dir = dialog.directory
                        val file = dialog.file
                        if (dir != null && file != null) {
                            val normalizedName = if (file.contains('.')) file else "$file.json"
                            File(dir, normalizedName)
                        } else {
                            null
                        }
                    } ?: return@launch

                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            selected.writeText(jsonContent, Charsets.UTF_8)
                            "Exported backup to ${selected.name}."
                        }
                    }
                    currentOnExport(result)
                }
            }

            override fun launchImport() {
                scope.launch {
                    val selected = withContext(Dispatchers.Main) {
                        val dialog = FileDialog(null as Frame?, "Import Fishing Conditions Backup", FileDialog.LOAD).apply {
                            filenameFilter = FilenameFilter { _, name -> name.endsWith(".json", ignoreCase = true) }
                            isVisible = true
                        }
                        val dir = dialog.directory
                        val file = dialog.file
                        if (dir != null && file != null) File(dir, file) else null
                    } ?: return@launch

                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            selected.readText(Charsets.UTF_8)
                        }
                    }
                    currentOnImport(result)
                }
            }
        }
    }
}
