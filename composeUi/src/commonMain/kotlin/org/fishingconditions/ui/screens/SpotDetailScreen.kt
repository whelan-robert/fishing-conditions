package org.fishingconditions.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.fishingconditions.data.remote.NoaaNdbcClient
import org.fishingconditions.domain.model.AstronomyDay
import org.fishingconditions.domain.model.BuoyObservation
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.CurrentForecast
import org.fishingconditions.domain.model.CurrentType
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.HourlyMarinePoint
import org.fishingconditions.domain.model.HourlyWeatherPoint
import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.TideForecast
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.SpotDetailViewModel
import org.fishingconditions.ui.components.BuoyRelativeMapCard
import org.fishingconditions.ui.components.CurrentFlowArrow
import org.fishingconditions.ui.components.RainHourlyChart
import org.fishingconditions.ui.components.RatingBadge
import org.fishingconditions.ui.components.RiverHydrographChart
import org.fishingconditions.ui.components.SpotMapPreviewBanner
import org.fishingconditions.ui.components.TemperatureHourlyChart
import org.fishingconditions.ui.components.TideCurveChart
import org.fishingconditions.ui.components.WindFlowArrow
import org.fishingconditions.ui.components.WindHourlyChart
import org.fishingconditions.ui.theme.MaritimeColors
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotDetailScreen(
    spotId: String,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenMap: () -> Unit,
    refreshNonce: Int = 0,
    viewModel: SpotDetailViewModel = koinViewModel(key = spotId) { parametersOf(spotId) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spot = state.spot
    val snapshot = state.snapshot
    val prefs = state.preferences

    LaunchedEffect(refreshNonce) {
        if (refreshNonce > 0) {
            viewModel.refresh(force = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = spot?.name ?: "Spot Conditions",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (spot != null) {
                            Text(
                                text = "${spot.region} • ${spot.waterType.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (spot != null) {
                        IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                imageVector = if (spot.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (spot.isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (spot.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.refresh(force = true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit spot")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (spot == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (snapshot == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Loading forecast & local station data...")
                    }
                }
            } else {
                val nowMs = Clock.System.now().toEpochMilliseconds()
                val tz = runCatching { TimeZone.of(spot.timeZoneId) }.getOrElse { TimeZone.UTC }
                val todayDate = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz).date
                val selectedDate = todayDate.plus(state.selectedDayIndex, DateTimeUnit.DAY)
                val dayStartMs = selectedDate.atStartOfDayIn(tz).toEpochMilliseconds()
                val dayEndMs = selectedDate.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).toEpochMilliseconds()
                val dayMarine = snapshot.marine.filter { it.epochMs in dayStartMs until dayEndMs }
                val currentMarine = dayMarine.minByOrNull { abs(it.epochMs - nowMs) }
                val astroDay = snapshot.astronomy.getOrNull(state.selectedDayIndex)

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useTwoColumns = maxWidth >= 760.dp

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        state.errorBanner?.let { banner ->
                            item {
                                Surface(
                                    color = MaritimeColors.FairAmberContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            banner,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaritimeColors.FairAmber,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = viewModel::dismissError) { Text("OK") }
                                    }
                                }
                            }
                        }

                        if (useTwoColumns) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.weight(1.25f)) {
                                        AssessmentCard(spot = spot, snapshot = snapshot, nowMs = nowMs)
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        SpotMapPreviewBanner(
                                            latitude = spot.latitude,
                                            longitude = spot.longitude,
                                            rating = snapshot.assessment.rating,
                                            onClick = onOpenMap
                                        )
                                    }
                                }
                            }

                            item {
                                DaySelectorStrip(
                                    todayDate = todayDate,
                                    selectedIndex = state.selectedDayIndex,
                                    dayCount = snapshot.astronomy.size.coerceAtLeast(10),
                                    onSelect = viewModel::selectDay
                                )
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        WindAndWeatherCard(
                                            spot = spot,
                                            snapshot = snapshot,
                                            dayStartMs = dayStartMs,
                                            dayEndMs = dayEndMs,
                                            nowMs = nowMs,
                                            prefs = prefs
                                        )
                                        TemperatureAndRainCard(
                                            spot = spot,
                                            snapshot = snapshot,
                                            dayStartMs = dayStartMs,
                                            dayEndMs = dayEndMs,
                                            nowMs = nowMs,
                                            prefs = prefs
                                        )
                                        if (spot.notes.isNotBlank()) {
                                            DetailCard(title = "Spot Notes") {
                                                Text(spot.notes, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        if (snapshot.assessment.bestWindows.isNotEmpty()) {
                                            BestWindowsCard(spot = spot, snapshot = snapshot, prefs = prefs)
                                        }
                                        snapshot.tides?.let { tides ->
                                            TideCard(
                                                spot = spot,
                                                tides = tides,
                                                snapshot = snapshot,
                                                dayStartMs = dayStartMs,
                                                dayEndMs = dayEndMs,
                                                nowMs = nowMs,
                                                prefs = prefs
                                            )
                                        }
                                        snapshot.currents?.let { currents ->
                                            if (currents.events.isNotEmpty()) {
                                                CurrentsCard(
                                                    spot = spot,
                                                    currents = currents,
                                                    dayStartMs = dayStartMs,
                                                    dayEndMs = dayEndMs
                                                )
                                            }
                                        }
                                        val hasMarineModel = currentMarine != null &&
                                            (currentMarine.waveHeightFt != null || currentMarine.swellHeightFt != null)
                                        val showBuoy = state.selectedDayIndex == 0 && snapshot.buoy != null
                                        if (spot.isSaltwater && (snapshot.marine.isNotEmpty() || showBuoy)) {
                                            if (hasMarineModel || showBuoy) {
                                                MarineSwellCard(
                                                    spot = spot,
                                                    spotRating = snapshot.assessment.rating,
                                                    marine = currentMarine.takeIf { hasMarineModel },
                                                    buoy = snapshot.buoy.takeIf { showBuoy },
                                                    waterTempF = snapshot.waterTempF,
                                                    nowMs = nowMs,
                                                    prefs = prefs
                                                )
                                            } else if (state.selectedDayIndex >= 7) {
                                                DetailCard(title = "Waves, Swell & Live Buoy") {
                                                    Text(
                                                        text = "Wave & swell model data is available up to 8 days ahead.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        if (spot.waterType == WaterType.RIVER && snapshot.river != null) {
                                            RiverCard(
                                                spot = spot,
                                                river = snapshot.river!!,
                                                prefs = prefs
                                            )
                                        }
                                        if (astroDay != null) {
                                            AstronomyCard(spot = spot, day = astroDay)
                                        }
                                    }
                                }
                            }
                        } else {
                            // Single-column layout for compact widths
                            item {
                                AssessmentCard(spot = spot, snapshot = snapshot, nowMs = nowMs)
                            }
                            item {
                                SpotMapPreviewBanner(
                                    latitude = spot.latitude,
                                    longitude = spot.longitude,
                                    rating = snapshot.assessment.rating,
                                    onClick = onOpenMap
                                )
                            }
                            item {
                                DaySelectorStrip(
                                    todayDate = todayDate,
                                    selectedIndex = state.selectedDayIndex,
                                    dayCount = snapshot.astronomy.size.coerceAtLeast(10),
                                    onSelect = viewModel::selectDay
                                )
                            }
                            if (snapshot.assessment.bestWindows.isNotEmpty()) {
                                item {
                                    BestWindowsCard(spot = spot, snapshot = snapshot, prefs = prefs)
                                }
                            }
                            item {
                                WindAndWeatherCard(
                                    spot = spot,
                                    snapshot = snapshot,
                                    dayStartMs = dayStartMs,
                                    dayEndMs = dayEndMs,
                                    nowMs = nowMs,
                                    prefs = prefs
                                )
                            }
                            item {
                                TemperatureAndRainCard(
                                    spot = spot,
                                    snapshot = snapshot,
                                    dayStartMs = dayStartMs,
                                    dayEndMs = dayEndMs,
                                    nowMs = nowMs,
                                    prefs = prefs
                                )
                            }
                            snapshot.tides?.let { tides ->
                                item {
                                    TideCard(
                                        spot = spot,
                                        tides = tides,
                                        snapshot = snapshot,
                                        dayStartMs = dayStartMs,
                                        dayEndMs = dayEndMs,
                                        nowMs = nowMs,
                                        prefs = prefs
                                    )
                                }
                            }
                            snapshot.currents?.let { currents ->
                                if (currents.events.isNotEmpty()) {
                                    item {
                                        CurrentsCard(
                                            spot = spot,
                                            currents = currents,
                                            dayStartMs = dayStartMs,
                                            dayEndMs = dayEndMs
                                        )
                                    }
                                }
                            }
                            val hasMarineModel = currentMarine != null &&
                                (currentMarine.waveHeightFt != null || currentMarine.swellHeightFt != null)
                            val showBuoy = state.selectedDayIndex == 0 && snapshot.buoy != null
                            if (spot.isSaltwater && (snapshot.marine.isNotEmpty() || showBuoy)) {
                                if (hasMarineModel || showBuoy) {
                                    item {
                                        MarineSwellCard(
                                            spot = spot,
                                            spotRating = snapshot.assessment.rating,
                                            marine = currentMarine.takeIf { hasMarineModel },
                                            buoy = snapshot.buoy.takeIf { showBuoy },
                                            waterTempF = snapshot.waterTempF,
                                            nowMs = nowMs,
                                            prefs = prefs
                                        )
                                    }
                                } else if (state.selectedDayIndex >= 7) {
                                    item {
                                        DetailCard(title = "Waves, Swell & Live Buoy") {
                                            Text(
                                                text = "Wave & swell model data is available up to 8 days ahead.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (spot.waterType == WaterType.RIVER && snapshot.river != null) {
                                item {
                                    RiverCard(
                                        spot = spot,
                                        river = snapshot.river!!,
                                        prefs = prefs
                                    )
                                }
                            }
                            if (astroDay != null) {
                                item {
                                    AstronomyCard(spot = spot, day = astroDay)
                                }
                            }
                            if (spot.notes.isNotBlank()) {
                                item {
                                    DetailCard(title = "Spot Notes") {
                                        Text(spot.notes, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssessmentCard(
    spot: FishingSpot,
    snapshot: SpotConditionsSnapshot,
    nowMs: Long
) {
    val assessment = snapshot.assessment
    DetailCard(title = null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Current Outlook",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = UnitFormatter.formatRelativeAge(snapshot.fetchedAtEpochMs, nowMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${assessment.score}/100",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                RatingBadge(assessment.rating)
            }
        }

        Spacer(Modifier.height(10.dp))
        assessment.reasons.forEach { reason ->
            Text(
                text = "• $reason",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        assessment.windAgainstTideWarning?.let { wat ->
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaritimeColors.PoorRedContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaritimeColors.PoorRed)
                    Spacer(Modifier.width(8.dp))
                    Text(wat.message, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaritimeColors.PoorRed)
                }
            }
        }

        snapshot.alerts.forEach { alert ->
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaritimeColors.FairAmberContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${alert.event} (${alert.severity})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaritimeColors.FairAmber
                    )
                    if (alert.headline.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(alert.headline, style = MaterialTheme.typography.bodySmall, color = MaritimeColors.FairAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySelectorStrip(
    todayDate: LocalDate,
    selectedIndex: Int,
    dayCount: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in 0 until dayCount) {
            val d = todayDate.plus(i, DateTimeUnit.DAY)
            val label = if (i == 0) "Today" else "${d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${d.monthNumber}/${d.dayOfMonth}"
            FilterChip(
                selected = i == selectedIndex,
                onClick = { onSelect(i) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun BestWindowsCard(
    spot: FishingSpot,
    snapshot: SpotConditionsSnapshot,
    prefs: UserPreferences
) {
    DetailCard(title = "Best Upcoming Daylight Windows") {
        snapshot.assessment.bestWindows.forEach { w ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = UnitFormatter.formatDayLabel(w.startEpochMs, spot.timeZoneId),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${UnitFormatter.formatLocalTime(w.startEpochMs, spot.timeZoneId)} – ${UnitFormatter.formatLocalTime(w.endEpochMs, spot.timeZoneId)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${UnitFormatter.formatWind(w.avgWindKnots, prefs.windUnit)} avg",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaritimeColors.GoodGreen,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun WindAndWeatherCard(
    spot: FishingSpot,
    snapshot: SpotConditionsSnapshot,
    dayStartMs: Long,
    dayEndMs: Long,
    nowMs: Long,
    prefs: UserPreferences
) {
    val dayHours = snapshot.weather.filter { it.epochMs in dayStartMs until dayEndMs }
    val headline = dayHours.minByOrNull { abs(it.epochMs - nowMs) } ?: snapshot.weather.firstOrNull()

    DetailCard(title = "Wind & Weather") {
        if (headline != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WIND",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WindFlowArrow(windFromDeg = headline.windDirectionDeg)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${UnitFormatter.formatWind(headline.windKnots, prefs.windUnit)} ${UnitFormatter.compassCardinal(headline.windDirectionDeg)}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "Gusts ${UnitFormatter.formatWind(headline.windGustKnots, prefs.windUnit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "AIR / PRESSURE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = UnitFormatter.formatTemp(headline.tempF, prefs.tempUnit),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${UnitFormatter.formatPressure(headline.pressureHpa, prefs.pressureUnit)} ${snapshot.assessment.pressureTrend.symbol}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${UnitFormatter.weatherCodeSummary(headline.weatherCode)} • Precip ${headline.precipProbPct}% • Clouds ${headline.cloudCoverPct}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (dayHours.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            WindHourlyChart(
                hours = dayHours,
                maxWindKnots = spot.rules.maxWindKnots,
                windUnit = prefs.windUnit,
                nowEpochMs = nowMs,
                dayStartEpochMs = dayStartMs,
                dayEndEpochMs = dayEndMs,
                timeZoneId = spot.timeZoneId
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayHours.forEach { h ->
                    HourlyWindTile(h = h, timeZoneId = spot.timeZoneId, prefs = prefs)
                }
            }
        }
    }
}

@Composable
private fun TemperatureAndRainCard(
    spot: FishingSpot,
    snapshot: SpotConditionsSnapshot,
    dayStartMs: Long,
    dayEndMs: Long,
    nowMs: Long,
    prefs: UserPreferences
) {
    val dayHours = snapshot.weather.filter { it.epochMs in dayStartMs until dayEndMs }
    if (dayHours.isEmpty()) return
    val current = dayHours.minByOrNull { abs(it.epochMs - nowMs) } ?: dayHours.first()
    val highF = dayHours.maxOf { it.tempF }
    val lowF = dayHours.minOf { it.tempF }
    val totalRainIn = dayHours.sumOf { it.precipInches }
    val peakProb = dayHours.maxOf { it.precipProbPct }

    DetailCard(title = "Temperature, Rain & Atmosphere") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TEMPERATURE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${UnitFormatter.formatTemp(current.tempF, prefs.tempUnit)} (Feels ${UnitFormatter.formatTemp(current.feelsLikeF, prefs.tempUnit)})",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "H ${UnitFormatter.formatTemp(highF, prefs.tempUnit)} • L ${UnitFormatter.formatTemp(lowF, prefs.tempUnit)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "RAIN TODAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = UnitFormatter.formatPrecip(totalRainIn, prefs.heightUnit),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Peak $peakProb% chance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AtmosphereMetric(
                label = "Humidity",
                value = current.relativeHumidityPct?.let { "$it%" } ?: "—",
                modifier = Modifier.weight(1f)
            )
            AtmosphereMetric(
                label = "Dew Point",
                value = current.dewPointF?.let { UnitFormatter.formatTemp(it, prefs.tempUnit) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            AtmosphereMetric(
                label = "Visibility",
                value = current.visibilityMiles?.let { UnitFormatter.formatVisibility(it, prefs.heightUnit) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            AtmosphereMetric(
                label = "UV Index",
                value = current.uvIndex?.let { UnitFormatter.formatDecimal(it, 1) } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Hourly Temperature",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        TemperatureHourlyChart(
            hours = dayHours,
            tempUnit = prefs.tempUnit,
            nowEpochMs = nowMs,
            dayStartEpochMs = dayStartMs,
            dayEndEpochMs = dayEndMs,
            timeZoneId = spot.timeZoneId
        )

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Hourly Rain Chance & Rainfall",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        RainHourlyChart(
            hours = dayHours,
            heightUnit = prefs.heightUnit,
            nowEpochMs = nowMs,
            dayStartEpochMs = dayStartMs,
            dayEndEpochMs = dayEndMs,
            timeZoneId = spot.timeZoneId
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            dayHours.forEach { h ->
                HourlyWeatherBreakdownTile(h = h, timeZoneId = spot.timeZoneId, prefs = prefs)
            }
        }
    }
}

@Composable
private fun AtmosphereMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun HourlyWeatherBreakdownTile(
    h: HourlyWeatherPoint,
    timeZoneId: String,
    prefs: UserPreferences
) {
    val icon = when (h.weatherCode) {
        0 -> Icons.Rounded.WbSunny
        1, 2, 3 -> Icons.Rounded.Cloud
        45, 48 -> Icons.Rounded.Grain
        71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
        95, 96, 99 -> Icons.Rounded.Thunderstorm
        else -> Icons.Rounded.WaterDrop
    }
    val iconTint = when (h.weatherCode) {
        0 -> MaritimeColors.FairAmber
        95, 96, 99 -> MaritimeColors.PoorRed
        in 51..67, in 80..82 -> MaritimeColors.TideBlue
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 72.dp)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = UnitFormatter.formatLocalHourShort(h.epochMs, timeZoneId),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(4.dp))
        Icon(
            imageVector = icon,
            contentDescription = UnitFormatter.weatherCodeSummary(h.weatherCode),
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = UnitFormatter.formatTemp(h.tempF, prefs.tempUnit),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "${h.precipProbPct}% rain",
            style = MaterialTheme.typography.labelSmall,
            color = MaritimeColors.TideBlue,
            maxLines = 1,
            softWrap = false
        )
        if (h.precipInches > 0.0) {
            Text(
                text = UnitFormatter.formatPrecip(h.precipInches, prefs.heightUnit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun HourlyWindTile(
    h: HourlyWeatherPoint,
    timeZoneId: String,
    prefs: UserPreferences
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 70.dp)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = UnitFormatter.formatLocalHourShort(h.epochMs, timeZoneId),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(4.dp))
        WindFlowArrow(windFromDeg = h.windDirectionDeg)
        Spacer(Modifier.height(4.dp))
        Text(
            text = UnitFormatter.formatWind(h.windKnots, prefs.windUnit),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = UnitFormatter.compassCardinal(h.windDirectionDeg),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = UnitFormatter.formatTemp(h.tempF, prefs.tempUnit),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TideCard(
    spot: FishingSpot,
    tides: TideForecast,
    snapshot: SpotConditionsSnapshot,
    dayStartMs: Long,
    dayEndMs: Long,
    nowMs: Long,
    prefs: UserPreferences
) {
    val dayPoints = tides.hourlyPoints.filter { it.epochMs in dayStartMs..dayEndMs }
    val dayExtremes = tides.extremes.filter { it.epochMs in dayStartMs..dayEndMs }
    val exchangeFt = if (dayExtremes.size >= 2) {
        dayExtremes.maxOf { it.heightFt } - dayExtremes.minOf { it.heightFt }
    } else null

    DetailCard(title = "Tides (${tides.stationName})") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Phase: ${snapshot.assessment.currentTideState?.label ?: "—"}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (exchangeFt != null) "Exchange ${UnitFormatter.formatHeight(exchangeFt, prefs.heightUnit)}" else tides.source,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (dayPoints.size >= 2) {
            Spacer(Modifier.height(8.dp))
            TideCurveChart(
                points = dayPoints,
                extremes = dayExtremes,
                nowEpochMs = nowMs,
                dayStartEpochMs = dayStartMs,
                dayEndEpochMs = dayEndMs,
                heightUnit = prefs.heightUnit,
                timeZoneId = spot.timeZoneId
            )
        }

        Spacer(Modifier.height(8.dp))
        dayExtremes.forEach { ex ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (ex.isHigh) "High Tide" else "Low Tide",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${UnitFormatter.formatLocalTime(ex.epochMs, spot.timeZoneId)}  •  ${UnitFormatter.formatHeight(ex.heightFt, prefs.heightUnit)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CurrentsCard(
    spot: FishingSpot,
    currents: CurrentForecast,
    dayStartMs: Long,
    dayEndMs: Long
) {
    val dayEvents = currents.events.filter { it.epochMs in dayStartMs..dayEndMs }
        .ifEmpty { currents.events.take(6) }

    DetailCard(title = "Tidal Currents (${currents.stationName})") {
        dayEvents.forEach { ev ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ev.directionDeg != null && ev.type != CurrentType.SLACK) {
                        CurrentFlowArrow(towardDeg = ev.directionDeg!!)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Spacer(Modifier.width(24.dp))
                    }
                    Text(
                        text = ev.type.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val speedText = if (ev.type == CurrentType.SLACK) {
                    "Slack"
                } else {
                    val dir = ev.directionDeg?.let { " ${UnitFormatter.compassCardinal(it)}" }.orEmpty()
                    "${UnitFormatter.formatDecimal(abs(ev.speedKnots), 1)} kt$dir"
                }
                Text(
                    text = "${UnitFormatter.formatLocalTime(ev.epochMs, spot.timeZoneId)}  •  $speedText",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun MarineSwellCard(
    spot: FishingSpot,
    spotRating: ConditionRating?,
    marine: HourlyMarinePoint?,
    buoy: BuoyObservation?,
    waterTempF: Double?,
    nowMs: Long,
    prefs: UserPreferences
) {
    DetailCard(title = "Waves, Swell & Live Buoy") {
        if (marine != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Combined Wave", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = marine.waveHeightFt?.let { UnitFormatter.formatHeight(it, prefs.heightUnit) } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Primary Swell", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val swHt = marine.swellHeightFt?.let { UnitFormatter.formatHeight(it, prefs.heightUnit) } ?: "—"
                    val swPer = marine.swellPeriodSec?.let { " @ ${it.roundToInt()}s" }.orEmpty()
                    val swDir = marine.swellDirectionDeg?.let { " ${UnitFormatter.compassCardinal(it)}" }.orEmpty()
                    Text(
                        text = "$swHt$swPer$swDir",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Water Temp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = waterTempF?.let { UnitFormatter.formatTemp(it, prefs.tempUnit) } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (buoy != null) {
            if (marine != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE BUOY • NDBC ${buoy.stationId} — ${buoy.stationName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaritimeColors.MarineTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "${buoy.distanceKm.roundToInt()} km • ${UnitFormatter.formatRelativeAge(buoy.observedAtEpochMs, nowMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Measured Wave",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buoy.waveHeightFt?.let { UnitFormatter.formatHeight(it, prefs.heightUnit) } ?: "—",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    val waveSub = listOfNotNull(
                        buoy.dominantPeriodSec?.let { "${it.roundToInt()}s" },
                        buoy.waveDirectionDeg?.let { UnitFormatter.compassCardinal(it) }
                    ).joinToString(" ")
                    if (waveSub.isNotEmpty()) {
                        Text(
                            text = "@ $waveSub",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Buoy Wind",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buoy.windKnots?.let { UnitFormatter.formatWind(it, prefs.windUnit) } ?: "—",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    val windSub = listOfNotNull(
                        buoy.windGustKnots?.let { "G ${UnitFormatter.formatWind(it, prefs.windUnit)}" },
                        buoy.windDirectionDeg?.let { UnitFormatter.compassCardinal(it) }
                    ).joinToString(" • ")
                    if (windSub.isNotEmpty()) {
                        Text(
                            text = windSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Buoy SST",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buoy.waterTempF?.let { UnitFormatter.formatTemp(it, prefs.tempUnit) } ?: "—",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    buoy.airTempF?.let { airF ->
                        Text(
                            text = "Air ${UnitFormatter.formatTemp(airF, prefs.tempUnit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            val fallbackStation = NoaaNdbcClient.findStationById(buoy.stationId)
            val buoyLat = buoy.latitude ?: fallbackStation?.latitude
            val buoyLon = buoy.longitude ?: fallbackStation?.longitude
            if (buoyLat != null && buoyLon != null) {
                Spacer(Modifier.height(12.dp))
                BuoyRelativeMapCard(
                    spotLatitude = spot.latitude,
                    spotLongitude = spot.longitude,
                    spotRating = spotRating,
                    buoyLatitude = buoyLat,
                    buoyLongitude = buoyLon,
                    buoyId = buoy.stationId,
                    distanceKm = buoy.distanceKm,
                    heightUnit = prefs.heightUnit
                )
            }
        }
    }
}

@Composable
private fun RiverCard(
    spot: FishingSpot,
    river: RiverForecast,
    prefs: UserPreferences
) {
    val latest = river.latest
    DetailCard(title = "River Hydrology (${river.siteName})") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Discharge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = latest?.dischargeCfs?.let { UnitFormatter.formatCfs(it) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Gauge Height", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = latest?.gageHeightFt?.let { UnitFormatter.formatHeight(it, prefs.heightUnit, 2) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("12h Trend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${river.trend.label} ${river.trend.symbol}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        latest?.waterTempF?.let { wt ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Water Temp: ${UnitFormatter.formatTemp(wt, prefs.tempUnit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (river.history.size >= 2) {
            Spacer(Modifier.height(8.dp))
            RiverHydrographChart(
                history = river.history,
                minTargetCfs = spot.rules.minRiverCfs,
                maxTargetCfs = spot.rules.maxRiverCfs,
                heightUnit = prefs.heightUnit,
                timeZoneId = spot.timeZoneId
            )
        }
    }
}

@Composable
private fun AstronomyCard(
    spot: FishingSpot,
    day: AstronomyDay
) {
    DetailCard(title = "Sun, Moon & Solunar") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("First Light: ${UnitFormatter.formatLocalTime(day.firstLightEpochMs, spot.timeZoneId)}", style = MaterialTheme.typography.bodySmall)
                Text("Sunrise: ${UnitFormatter.formatLocalTime(day.sunriseEpochMs, spot.timeZoneId)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Sunset: ${UnitFormatter.formatLocalTime(day.sunsetEpochMs, spot.timeZoneId)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Last Light: ${UnitFormatter.formatLocalTime(day.lastLightEpochMs, spot.timeZoneId)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Moon: ${day.moonPhaseName} (${day.moonIlluminationPct}% illuminated)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        day.solunarWindows.forEach { sw ->
            Text(
                text = "${if (sw.isMajor) "Major" else "Minor"} Feed: ${UnitFormatter.formatLocalTime(sw.startEpochMs, spot.timeZoneId)} – ${UnitFormatter.formatLocalTime(sw.endEpochMs, spot.timeZoneId)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailCard(
    title: String?,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}
