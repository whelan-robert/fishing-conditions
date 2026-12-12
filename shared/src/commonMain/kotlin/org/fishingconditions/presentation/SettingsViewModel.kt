package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WindUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences()
)

class SettingsViewModel(
    private val repository: FishingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observePreferences().collect { prefs ->
                _uiState.value = SettingsUiState(preferences = prefs)
            }
        }
    }

    fun setWindUnit(unit: WindUnit) = update { it.copy(windUnit = unit) }
    fun setTempUnit(unit: TempUnit) = update { it.copy(tempUnit = unit) }
    fun setHeightUnit(unit: HeightUnit) = update { it.copy(heightUnit = unit) }
    fun setPressureUnit(unit: PressureUnit) = update { it.copy(pressureUnit = unit) }

    private fun update(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            repository.updatePreferences(transform(_uiState.value.preferences))
        }
    }
}
