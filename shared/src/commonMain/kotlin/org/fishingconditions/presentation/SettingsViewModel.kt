package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.BackupCodec
import org.fishingconditions.domain.model.BackupImportMode
import org.fishingconditions.domain.model.BackupPreviewResult
import org.fishingconditions.domain.model.ExportedBackup
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WindUnit

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val isBackupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
    val backupErrorMessage: String? = null,
    val isCheckingAlerts: Boolean = false,
    val alertStatusMessage: String? = null
)

class SettingsViewModel(
    private val repository: FishingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observePreferences().collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun setWindUnit(unit: WindUnit) = updatePreferences { it.copy(windUnit = unit) }
    fun setTempUnit(unit: TempUnit) = updatePreferences { it.copy(tempUnit = unit) }
    fun setHeightUnit(unit: HeightUnit) = updatePreferences { it.copy(heightUnit = unit) }
    fun setPressureUnit(unit: PressureUnit) = updatePreferences { it.copy(pressureUnit = unit) }

    fun setAlertsEnabled(enabled: Boolean) = updatePreferences { it.copy(alertsEnabled = enabled) }
    fun setAlertGoWindows(enabled: Boolean) = updatePreferences { it.copy(alertGoWindows = enabled) }
    fun setAlertNwsAdvisories(enabled: Boolean) = updatePreferences { it.copy(alertNwsAdvisories = enabled) }
    fun setAlertRiverBlowout(enabled: Boolean) = updatePreferences { it.copy(alertRiverBlowout = enabled) }
    fun setAlertCheckIntervalHours(hours: Int) = updatePreferences {
        it.copy(alertCheckIntervalHours = hours.coerceIn(1, 24))
    }

    suspend fun checkAlertsNow(): List<LocalConditionAlert> {
        _uiState.update { it.copy(isCheckingAlerts = true, alertStatusMessage = null) }
        val result = runCatching { repository.checkFavoriteConditionAlerts(forceRefresh = true) }
        return result.fold(
            onSuccess = { alerts ->
                val message = if (alerts.isNotEmpty()) {
                    "Checked favorites: ${alerts.size} new alert(s) triggered."
                } else {
                    "Checked favorites: no new alerts right now."
                }
                _uiState.update { it.copy(isCheckingAlerts = false, alertStatusMessage = message) }
                alerts
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        isCheckingAlerts = false,
                        alertStatusMessage = err.message ?: "Unable to check condition alerts."
                    )
                }
                emptyList()
            }
        )
    }

    fun reportAlertStatus(message: String) {
        _uiState.update { it.copy(isCheckingAlerts = false, alertStatusMessage = message) }
    }

    fun clearAlertBanner() {
        _uiState.update { it.copy(alertStatusMessage = null) }
    }

    suspend fun exportBackup(): ExportedBackup {
        _uiState.update {
            it.copy(isBackupBusy = true, backupStatusMessage = null, backupErrorMessage = null)
        }
        return repository.exportBackup().also {
            _uiState.update { state -> state.copy(isBackupBusy = false) }
        }
    }

    fun previewBackupJson(rawJson: String): BackupPreviewResult =
        BackupCodec.decodeAndValidate(rawJson).fold(
            onSuccess = { BackupPreviewResult.Valid(it) },
            onFailure = { err ->
                BackupPreviewResult.Invalid(err.message ?: "Unable to read backup file.")
            }
        )

    fun importBackupJson(rawJson: String, mode: BackupImportMode) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isBackupBusy = true, backupStatusMessage = null, backupErrorMessage = null)
            }
            repository.importBackupJson(rawJson, mode).fold(
                onSuccess = { summary ->
                    val detail = buildString {
                        append("Imported ${summary.totalImported} spot(s)")
                        append(" (${summary.addedCount} added, ${summary.updatedCount} updated")
                        if (summary.removedCount > 0) {
                            append(", ${summary.removedCount} removed")
                        }
                        append(") and preferences.")
                    }
                    _uiState.update {
                        it.copy(isBackupBusy = false, backupStatusMessage = detail, backupErrorMessage = null)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            backupStatusMessage = null,
                            backupErrorMessage = err.message ?: "Backup import failed."
                        )
                    }
                }
            )
        }
    }

    fun reportExportSuccess(detail: String) {
        _uiState.update {
            it.copy(isBackupBusy = false, backupStatusMessage = detail, backupErrorMessage = null)
        }
    }

    fun reportBackupError(message: String) {
        _uiState.update {
            it.copy(isBackupBusy = false, backupStatusMessage = null, backupErrorMessage = message)
        }
    }

    fun clearBackupBanner() {
        _uiState.update {
            it.copy(backupStatusMessage = null, backupErrorMessage = null)
        }
    }

    private fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            repository.updatePreferences(transform(_uiState.value.preferences))
        }
    }
}
