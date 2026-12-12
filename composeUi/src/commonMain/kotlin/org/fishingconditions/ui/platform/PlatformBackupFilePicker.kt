package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable

interface BackupFileLauncher {
    fun launchExport(suggestedFileName: String, jsonContent: String)
    fun launchImport()
}

@Composable
expect fun rememberBackupFileLauncher(
    onExportResult: (Result<String>) -> Unit,
    onImportResult: (Result<String>) -> Unit
): BackupFileLauncher
