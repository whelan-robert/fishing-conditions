package org.fishingconditions.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.EditSpotViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditSpotScreen(
    spotId: String?,
    sessionNonce: Int = 0,
    initialLatitude: Double? = null,
    initialLongitude: Double? = null,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onSaved: ((String) -> Unit)? = null,
    viewModel: EditSpotViewModel = koinViewModel(key = "edit_${sessionNonce}_${spotId ?: "new"}") { parametersOf(spotId) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(spotId, sessionNonce, initialLatitude, initialLongitude) {
        if (spotId == null && initialLatitude != null && initialLongitude != null) {
            viewModel.applyDroppedPin(initialLatitude, initialLongitude)
        }
    }

    LaunchedEffect(state.savedSuccess) {
        if (state.savedSuccess) {
            val savedId = state.savedSpotId
            if (savedId != null && onSaved != null) {
                onSaved(savedId)
            } else {
                onBack()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.isEditing) "Edit Spot" else "Add Fishing Spot",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::save, enabled = !state.isSaving) {
                        Icon(Icons.Rounded.Check, contentDescription = "Save")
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.validationError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::updateName,
                    label = { Text("Spot Name") },
                    placeholder = { Text("e.g., Possession Bar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show in Favorites", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.isFavorite,
                        onCheckedChange = viewModel::updateIsFavorite
                    )
                }

                OutlinedTextField(
                    value = state.region,
                    onValueChange = viewModel::updateRegion,
                    label = { Text("Region") },
                    placeholder = { Text("Puget Sound, Washington, Idaho, Cabo San Lucas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Water Profile",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WaterType.entries.forEach { wt ->
                        FilterChip(
                            selected = state.waterType == wt,
                            onClick = { viewModel.updateWaterType(wt) },
                            label = { Text(wt.displayName) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.latitudeText,
                        onValueChange = viewModel::updateLatitude,
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.longitudeText,
                        onValueChange = viewModel::updateLongitude,
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedButton(
                    onClick = viewModel::autoPairNearestStations,
                    enabled = !state.isAutoPairing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.isAutoPairing) "Pairing Nearest Stations..." else "Auto-pair Nearest NOAA / USGS Stations"
                    )
                }

                if (state.isAutoPairing || state.autoPairingMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.isAutoPairing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                            Text(
                                text = state.autoPairingMessage ?: "Matching nearest stations...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.timeZoneId,
                    onValueChange = viewModel::updateTimeZone,
                    label = { Text("Time Zone ID") },
                    placeholder = { Text("America/Los_Angeles, America/Boise, America/Mazatlan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Linked Stations (Optional)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                if (state.waterType == WaterType.SALTWATER_INSHORE || state.waterType == WaterType.SALTWATER_OFFSHORE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.noaaTideStationId,
                            onValueChange = viewModel::updateNoaaTideStation,
                            label = { Text("Tide ID (NOAA or CHS:)") },
                            placeholder = { Text("9447130 or CHS:07120") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.noaaCurrentStationId,
                            onValueChange = viewModel::updateNoaaCurrentStation,
                            label = { Text("NOAA Current ID") },
                            placeholder = { Text("PUG1501") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = state.harmonicStationKey,
                        onValueChange = viewModel::updateHarmonicKey,
                        label = { Text("Offline Harmonic Key (Mexico / Intl)") },
                        placeholder = { Text("cabo_san_lucas, east_cape, loreto, magdalena_bay") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (state.waterType == WaterType.RIVER) {
                    OutlinedTextField(
                        value = state.usgsSiteId,
                        onValueChange = viewModel::updateUsgsSite,
                        label = { Text("USGS Gauge Site ID") },
                        placeholder = { Text("12134500") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Personal Go / No-Go Thresholds",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.maxWindKnotsText,
                        onValueChange = viewModel::updateMaxWind,
                        label = { Text("Max Wind (kt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.waterType == WaterType.SALTWATER_INSHORE || state.waterType == WaterType.SALTWATER_OFFSHORE) {
                        OutlinedTextField(
                            value = state.maxWaveFeetText,
                            onValueChange = viewModel::updateMaxWave,
                            label = { Text("Max Wave (ft)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (state.waterType == WaterType.SALTWATER_INSHORE) {
                    OutlinedTextField(
                        value = state.maxCurrentKnotsText,
                        onValueChange = viewModel::updateMaxCurrent,
                        label = { Text("Max Current Speed (kt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Warn on wind opposing tidal current", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.warnWindAgainstTide,
                            onCheckedChange = viewModel::updateWarnWindAgainstTide
                        )
                    }
                }

                if (state.waterType == WaterType.RIVER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.minRiverCfsText,
                            onValueChange = viewModel::updateMinRiverCfs,
                            label = { Text("Min Flow (CFS)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.maxRiverCfsText,
                            onValueChange = viewModel::updateMaxRiverCfs,
                            label = { Text("Max Flow (CFS)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.exposedArcStartText,
                        onValueChange = viewModel::updateExposedArcStart,
                        label = { Text("Exposed Wind From (°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.exposedArcEndText,
                        onValueChange = viewModel::updateExposedArcEnd,
                        label = { Text("Exposed Wind To (°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = state.notes,
                    onValueChange = viewModel::updateNotes,
                    label = { Text("Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = viewModel::save,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isSaving) "Saving..." else "Save Spot & Fetch Conditions")
                }
            }
        }
    }
}
