package org.fishingconditions.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.fishingconditions.domain.model.AppBackupBundle
import org.fishingconditions.domain.model.BackupImportMode
import org.fishingconditions.domain.model.BackupPreviewResult
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.WindUnit
import org.fishingconditions.presentation.SettingsViewModel
import org.fishingconditions.ui.platform.rememberBackupFileLauncher
import org.fishingconditions.ui.platform.rememberPlatformAlertController
import org.fishingconditions.ui.theme.MaritimeColors
import org.koin.compose.viewmodel.koinViewModel

private data class PendingImportConfirmation(
    val rawJson: String,
    val bundle: AppBackupBundle
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<PendingImportConfirmation?>(null) }
    val alertController = rememberPlatformAlertController()

    val fileLauncher = rememberBackupFileLauncher(
        onExportResult = { res ->
            res.fold(
                onSuccess = viewModel::reportExportSuccess,
                onFailure = { err -> viewModel.reportBackupError(err.message ?: "Export failed.") }
            )
        },
        onImportResult = { res ->
            res.fold(
                onSuccess = { rawJson ->
                    when (val preview = viewModel.previewBackupJson(rawJson)) {
                        is BackupPreviewResult.Valid -> {
                            pendingImport = PendingImportConfirmation(rawJson, preview.bundle)
                        }
                        is BackupPreviewResult.Invalid -> {
                            viewModel.reportBackupError(preview.message)
                        }
                    }
                },
                onFailure = { err ->
                    viewModel.reportBackupError(err.message ?: "Unable to read backup file.")
                }
            )
        }
    )

    pendingImport?.let { pending ->
        val favCount = pending.bundle.spots.count { it.isFavorite }
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import Backup") },
            text = {
                Text(
                    "Found ${pending.bundle.spots.size} fishing spot(s) ($favCount favorite(s)) and unit preferences. Choose how to apply them:"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importBackupJson(pending.rawJson, BackupImportMode.MERGE)
                        pendingImport = null
                    }
                ) {
                    Text("Merge")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { pendingImport = null }) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.importBackupJson(pending.rawJson, BackupImportMode.REPLACE_ALL)
                            pendingImport = null
                        }
                    ) {
                        Text("Replace All")
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Units & Storage", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                UnitSelectorSection(
                    title = "Wind Speed",
                    options = WindUnit.entries,
                    selected = prefs.windUnit,
                    labelFor = { it.label },
                    onSelect = viewModel::setWindUnit
                )

                UnitSelectorSection(
                    title = "Temperature",
                    options = TempUnit.entries,
                    selected = prefs.tempUnit,
                    labelFor = { it.label },
                    onSelect = viewModel::setTempUnit
                )

                UnitSelectorSection(
                    title = "Tide & Wave Height",
                    options = HeightUnit.entries,
                    selected = prefs.heightUnit,
                    labelFor = { it.label },
                    onSelect = viewModel::setHeightUnit
                )

                UnitSelectorSection(
                    title = "Barometric Pressure",
                    options = PressureUnit.entries,
                    selected = prefs.pressureUnit,
                    labelFor = { it.label },
                    onSelect = viewModel::setPressureUnit
                )

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Local Condition Alerts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Evaluate Favorites on-device for new GO daylight windows, NWS marine/weather advisories, and river blowouts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Enable Favorite Condition Alerts",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Switch(
                                checked = prefs.alertsEnabled,
                                onCheckedChange = { wantEnabled ->
                                    if (wantEnabled) {
                                        alertController.requestPermissionIfNeeded { granted ->
                                            if (granted) {
                                                viewModel.setAlertsEnabled(true)
                                                alertController.syncSchedule(prefs.copy(alertsEnabled = true))
                                            } else {
                                                viewModel.reportAlertStatus("Notification permission denied — enable it in system settings.")
                                            }
                                        }
                                    } else {
                                        viewModel.setAlertsEnabled(false)
                                        alertController.syncSchedule(prefs.copy(alertsEnabled = false))
                                    }
                                }
                            )
                        }

                        if (prefs.alertsEnabled) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(8.dp))

                            AlertToggleRow(
                                label = "New GO Daylight Windows",
                                checked = prefs.alertGoWindows,
                                onCheckedChange = viewModel::setAlertGoWindows
                            )
                            AlertToggleRow(
                                label = "NWS Weather & Marine Advisories",
                                checked = prefs.alertNwsAdvisories,
                                onCheckedChange = viewModel::setAlertNwsAdvisories
                            )
                            AlertToggleRow(
                                label = "River Blowout / Rapid Rise",
                                checked = prefs.alertRiverBlowout,
                                onCheckedChange = viewModel::setAlertRiverBlowout
                            )

                            Spacer(Modifier.height(8.dp))
                            val intervals = listOf(3, 6, 12)
                            UnitSelectorSection(
                                title = "Background Check Cadence",
                                options = intervals,
                                selected = prefs.alertCheckIntervalHours.let { if (it in intervals) it else 6 },
                                labelFor = { "${it}h" },
                                onSelect = { hours ->
                                    viewModel.setAlertCheckIntervalHours(hours)
                                    alertController.syncSchedule(prefs.copy(alertCheckIntervalHours = hours))
                                }
                            )

                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val triggered = viewModel.checkAlertsNow()
                                        if (triggered.isNotEmpty()) {
                                            alertController.postLocalAlerts(triggered)
                                        }
                                    }
                                },
                                enabled = !state.isCheckingAlerts,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isCheckingAlerts) "Checking Favorites..." else "Check Favorites Now")
                            }
                        }

                        state.alertStatusMessage?.let { msg ->
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::clearAlertBanner) {
                                        Text("OK")
                                    }
                                }
                            }
                        }

                        if (!alertController.supportsBackgroundNotifications) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Background notifications run on Android & iOS. On Desktop you can run on-demand checks here and sync alert settings via JSON backup.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Backup & Transfer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Export your spots, Favorites, custom rules, and unit preferences to a JSON file to back up locally or transfer across Android, iPhone, and Desktop.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        state.backupStatusMessage?.let { msg ->
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaritimeColors.GoodGreenContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaritimeColors.GoodGreen,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::clearBackupBanner) {
                                        Text("OK")
                                    }
                                }
                            }
                        }

                        state.backupErrorMessage?.let { err ->
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaritimeColors.PoorRedContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaritimeColors.PoorRed,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::clearBackupBanner) {
                                        Text("OK")
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { viewModel.exportBackup() }.fold(
                                            onSuccess = { exported ->
                                                fileLauncher.launchExport(
                                                    suggestedFileName = exported.suggestedFileName,
                                                    jsonContent = exported.jsonContent
                                                )
                                            },
                                            onFailure = { err ->
                                                viewModel.reportBackupError(err.message ?: "Export failed.")
                                            }
                                        )
                                    }
                                },
                                enabled = !state.isBackupBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Export (.json)")
                            }
                            Button(
                                onClick = { fileLauncher.launchImport() },
                                enabled = !state.isBackupBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Import (.json)")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Local-First Storage",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "All favorite spots, rules, preferences, and cached 10-day forecasts are stored locally on your device using Room + SQLite. No cloud account or backend server is used. Data is fetched directly from Open-Meteo, NOAA CO-OPS, USGS Water Services, and NWS, with offline harmonic tides for Cabo San Lucas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Marine & Weather Safety Notice",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Forecasts, tides, currents, river flows, and Go/No-Go ratings are informational aids only—not a substitute for official USCG/NOAA navigation charts, marine weather broadcasts, or sound on-water judgment. Privacy Policy & Support: fishingconditions.org/privacy • fishingconditions.org/support",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> UnitSelectorSection(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
                ) {
                    Text(labelFor(option))
                }
            }
        }
    }
}

@Composable
private fun AlertToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
