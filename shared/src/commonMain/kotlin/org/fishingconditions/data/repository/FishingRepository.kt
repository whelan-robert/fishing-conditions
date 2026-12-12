package org.fishingconditions.data.repository

import org.fishingconditions.data.local.AlertDispatchDao
import org.fishingconditions.data.local.AlertDispatchEntity
import org.fishingconditions.data.local.CachedConditionEntity
import org.fishingconditions.data.local.ConditionCacheDao
import org.fishingconditions.data.local.PreferencesDao
import org.fishingconditions.data.local.SeedSpots
import org.fishingconditions.data.local.SpotDao
import org.fishingconditions.data.local.toDomain
import org.fishingconditions.data.local.toEntity
import org.fishingconditions.data.remote.ChsIwlsClient
import org.fishingconditions.data.remote.NoaaCoopsClient
import org.fishingconditions.data.remote.NoaaNdbcClient
import org.fishingconditions.data.remote.NwsAlertsClient
import org.fishingconditions.data.remote.OpenMeteoClient
import org.fishingconditions.data.remote.UsgsWaterClient
import org.fishingconditions.domain.engine.AstronomyEngine
import org.fishingconditions.domain.engine.ConditionAlertEvaluator
import org.fishingconditions.domain.engine.ConditionEvaluator
import org.fishingconditions.domain.engine.HarmonicTidePredictor
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.AppBackupBundle
import org.fishingconditions.domain.model.BackupCodec
import org.fishingconditions.domain.model.BackupImportMode
import org.fishingconditions.domain.model.BackupImportResult
import org.fishingconditions.domain.model.DiscoveredStation
import org.fishingconditions.domain.model.DiscoverySource
import org.fishingconditions.domain.model.ExportedBackup
import org.fishingconditions.domain.model.FavoritesWidgetMapper
import org.fishingconditions.domain.model.FavoritesWidgetSnapshot
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.PinStationMatcher
import org.fishingconditions.domain.model.PinStationPairing
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.haversineKm
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FishingRepository(
    private val spotDao: SpotDao,
    private val cacheDao: ConditionCacheDao,
    private val preferencesDao: PreferencesDao,
    private val alertDispatchDao: AlertDispatchDao,
    private val openMeteoClient: OpenMeteoClient,
    private val noaaCoopsClient: NoaaCoopsClient,
    private val noaaNdbcClient: NoaaNdbcClient,
    private val chsIwlsClient: ChsIwlsClient,
    private val usgsWaterClient: UsgsWaterClient,
    private val nwsAlertsClient: NwsAlertsClient,
    private val astronomyEngine: AstronomyEngine,
    private val harmonicTidePredictor: HarmonicTidePredictor,
    private val conditionEvaluator: ConditionEvaluator,
    private val conditionAlertEvaluator: ConditionAlertEvaluator,
    private val json: Json,
    private val clock: Clock = Clock.System
) {
    private val discoveryCache = mutableMapOf<DiscoverySource, List<DiscoveredStation>>()

    suspend fun ensureSeeded() {
        val existingPreferences = preferencesDao.get()
        if (spotDao.count() == 0 && existingPreferences == null) {
            spotDao.insertMissing(SeedSpots.defaults.map { it.toEntity(json) })
        }
        if (existingPreferences == null) {
            preferencesDao.upsert(UserPreferences().toEntity())
        }
    }

    fun observeSpotsWithCache(): Flow<List<SpotWithConditions>> =
        combine(spotDao.observeAll(), cacheDao.observeAll()) { spotEntities, cacheEntities ->
            val cacheMap = cacheEntities.associateBy { it.spotId }
            spotEntities.map { entity ->
                val spot = entity.toDomain(json)
                val snapshot = cacheMap[spot.id]?.let { decodeSnapshot(it.payloadJson) }
                SpotWithConditions(spot = spot, snapshot = snapshot)
            }
        }

    fun observeSpotDetail(spotId: String): Flow<SpotWithConditions?> =
        combine(spotDao.observeById(spotId), cacheDao.observeBySpotId(spotId)) { spotEntity, cacheEntity ->
            spotEntity?.let {
                val spot = it.toDomain(json)
                val snapshot = cacheEntity?.let { c -> decodeSnapshot(c.payloadJson) }
                SpotWithConditions(spot = spot, snapshot = snapshot)
            }
        }

    suspend fun getSpot(spotId: String): FishingSpot? =
        spotDao.getById(spotId)?.toDomain(json)

    suspend fun saveSpot(spot: FishingSpot) {
        spotDao.upsert(spot.toEntity(json))
    }

    suspend fun setFavorite(spotId: String, isFavorite: Boolean) {
        spotDao.setFavorite(spotId, isFavorite)
    }

    suspend fun deleteSpot(spotId: String) {
        spotDao.deleteById(spotId)
    }

    suspend fun discoverStations(
        source: DiscoverySource,
        forceRefresh: Boolean = false
    ): Result<List<DiscoveredStation>> = runCatching {
        if (!forceRefresh) {
            discoveryCache[source]?.let { return@runCatching it }
        }

        val stations: List<DiscoveredStation> = when (source) {
            DiscoverySource.NOAA_TIDES_WA -> coroutineScope {
                val tidesDeferred = async { noaaCoopsClient.fetchTideStationsInRegion() }
                val currentsDeferred = async { runCatching { noaaCoopsClient.fetchCurrentStationsInRegion() }.getOrElse { emptyList() } }
                val tides = tidesDeferred.await()
                val currents = currentsDeferred.await()
                tides.map { t ->
                    val nearestCurrent = currents
                        .map { c -> c to haversineKm(t.latitude, t.longitude, c.latitude, c.longitude) }
                        .filter { it.second <= 25.0 }
                        .minByOrNull { it.second }
                        ?.first
                    val region = if (t.longitude > -124.2 && t.latitude > 46.9) "Puget Sound" else "Washington"
                    val isOffshore = t.longitude <= -124.3
                    DiscoveredStation(
                        stationId = t.id,
                        name = t.name,
                        source = source,
                        region = region,
                        waterType = if (isOffshore) WaterType.SALTWATER_OFFSHORE else WaterType.SALTWATER_INSHORE,
                        latitude = t.latitude,
                        longitude = t.longitude,
                        timeZoneId = "America/Los_Angeles",
                        pairedTideStationId = t.id,
                        pairedCurrentStationId = nearestCurrent?.id,
                        subtitle = buildString {
                            append("NOAA Tide ")
                            append(t.id)
                            if (nearestCurrent != null) {
                                append(" • Paired current ")
                                append(nearestCurrent.id)
                            }
                        }
                    )
                }
            }

            DiscoverySource.NOAA_CURRENTS_WA -> coroutineScope {
                val currentsDeferred = async { noaaCoopsClient.fetchCurrentStationsInRegion() }
                val tidesDeferred = async { runCatching { noaaCoopsClient.fetchTideStationsInRegion() }.getOrElse { emptyList() } }
                val currents = currentsDeferred.await()
                val tides = tidesDeferred.await()
                currents.map { c ->
                    val nearestTide = tides
                        .map { t -> t to haversineKm(c.latitude, c.longitude, t.latitude, t.longitude) }
                        .filter { it.second <= 40.0 }
                        .minByOrNull { it.second }
                        ?.first
                    val region = if (c.longitude > -124.2 && c.latitude > 46.9) "Puget Sound" else "Washington"
                    DiscoveredStation(
                        stationId = c.id,
                        name = c.name,
                        source = source,
                        region = region,
                        waterType = WaterType.SALTWATER_INSHORE,
                        latitude = c.latitude,
                        longitude = c.longitude,
                        timeZoneId = "America/Los_Angeles",
                        pairedTideStationId = nearestTide?.id,
                        pairedCurrentStationId = c.id,
                        subtitle = buildString {
                            append("NOAA Current ")
                            append(c.id)
                            if (nearestTide != null) {
                                append(" • Paired tide ")
                                append(nearestTide.id)
                            }
                        }
                    )
                }
            }

            DiscoverySource.USGS_RIVERS_WA -> {
                usgsWaterClient.fetchActiveRiverSites("WA").map { s ->
                    DiscoveredStation(
                        stationId = s.siteId,
                        name = s.name,
                        source = source,
                        region = "Washington",
                        waterType = WaterType.RIVER,
                        latitude = s.latitude,
                        longitude = s.longitude,
                        timeZoneId = "America/Los_Angeles",
                        usgsSiteId = s.siteId,
                        subtitle = "USGS Gauge ${s.siteId}"
                    )
                }
            }

            DiscoverySource.USGS_RIVERS_ID -> {
                usgsWaterClient.fetchActiveRiverSites("ID").map { s ->
                    val tz = if (s.longitude < -116.0 && s.latitude > 45.4) "America/Los_Angeles" else "America/Boise"
                    DiscoveredStation(
                        stationId = s.siteId,
                        name = s.name,
                        source = source,
                        region = "Idaho",
                        waterType = WaterType.RIVER,
                        latitude = s.latitude,
                        longitude = s.longitude,
                        timeZoneId = tz,
                        usgsSiteId = s.siteId,
                        subtitle = "USGS Gauge ${s.siteId}"
                    )
                }
            }

            DiscoverySource.CHS_TIDES_BC -> {
                chsIwlsClient.fetchPacificSalishStations().map { s ->
                    val prefixedId = "${ChsIwlsClient.PREFIX}${s.code}"
                    DiscoveredStation(
                        stationId = prefixedId,
                        name = s.name,
                        source = source,
                        region = "BC / Gulf Islands",
                        waterType = WaterType.SALTWATER_INSHORE,
                        latitude = s.latitude,
                        longitude = s.longitude,
                        timeZoneId = "America/Vancouver",
                        pairedTideStationId = prefixedId,
                        subtitle = "CHS Tide ${s.code}"
                    )
                }
            }
        }

        discoveryCache[source] = stations
        stations
    }

    suspend fun importDiscoveredStation(
        station: DiscoveredStation,
        addToFavorites: Boolean = true
    ): FishingSpot {
        val spotId = discoveredSpotId(station)
        val rules = when (station.waterType) {
            WaterType.SALTWATER_INSHORE -> SpotRules(
                maxWindKnots = 14.0,
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            )
            WaterType.SALTWATER_OFFSHORE -> SpotRules(
                maxWindKnots = 15.0,
                maxWaveFeet = 6.0,
                warnWindAgainstTide = false
            )
            WaterType.RIVER -> SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false
            )
            WaterType.LAKE -> SpotRules(
                maxWindKnots = 14.0,
                warnWindAgainstTide = false
            )
        }
        val spot = FishingSpot(
            id = spotId,
            name = station.name,
            region = station.region,
            waterType = station.waterType,
            latitude = station.latitude,
            longitude = station.longitude,
            timeZoneId = station.timeZoneId,
            noaaTideStationId = station.pairedTideStationId,
            noaaCurrentStationId = station.pairedCurrentStationId,
            usgsSiteId = station.usgsSiteId,
            rules = rules,
            notes = station.subtitle,
            sortOrder = 200,
            isFavorite = addToFavorites
        )
        saveSpot(spot)
        refreshSpot(spot.id, force = true)
        return spot
    }

    suspend fun resolvePinPairing(latitude: Double, longitude: Double): PinStationPairing = coroutineScope {
        val region = PinStationMatcher.inferRegion(latitude, longitude)
        val harmonicKey = PinStationMatcher.matchHarmonicKey(latitude, longitude)

        val fallbackSpots = spotDao.getAll().map { it.toDomain(json) }.ifEmpty { SeedSpots.defaults }

        if (harmonicKey != null) {
            return@coroutineScope PinStationMatcher.pairStations(
                latitude = latitude,
                longitude = longitude,
                tideCandidates = emptyList(),
                currentCandidates = emptyList(),
                riverCandidates = emptyList(),
                fallbackSpots = fallbackSpots
            )
        }

        val queryPugetOrCoast = region.region == "Puget Sound" ||
            (region.region == "Washington" && longitude <= -122.0)
        val queryChsTides = region.region == "BC / Gulf Islands" ||
            (latitude >= 48.2 && longitude in -124.5..-122.4)

        val tidesDeferred = if (queryPugetOrCoast) {
            async { discoverStations(DiscoverySource.NOAA_TIDES_WA, forceRefresh = false).getOrElse { emptyList() } }
        } else {
            null
        }
        val chsTidesDeferred = if (queryChsTides) {
            async { discoverStations(DiscoverySource.CHS_TIDES_BC, forceRefresh = false).getOrElse { emptyList() } }
        } else {
            null
        }
        val currentsDeferred = if (queryPugetOrCoast || region.region == "BC / Gulf Islands") {
            async { discoverStations(DiscoverySource.NOAA_CURRENTS_WA, forceRefresh = false).getOrElse { emptyList() } }
        } else {
            null
        }
        val riversDeferred = when {
            queryPugetOrCoast || region.region == "Washington" ->
                async { discoverStations(DiscoverySource.USGS_RIVERS_WA, forceRefresh = false).getOrElse { emptyList() } }
            region.region == "Idaho" ->
                async { discoverStations(DiscoverySource.USGS_RIVERS_ID, forceRefresh = false).getOrElse { emptyList() } }
            else -> null
        }

        PinStationMatcher.pairStations(
            latitude = latitude,
            longitude = longitude,
            tideCandidates = tidesDeferred?.await().orEmpty() + chsTidesDeferred?.await().orEmpty(),
            currentCandidates = currentsDeferred?.await().orEmpty(),
            riverCandidates = riversDeferred?.await().orEmpty(),
            fallbackSpots = fallbackSpots
        )
    }

    fun observePreferences(): Flow<UserPreferences> =
        preferencesDao.observe().map { it?.toDomain() ?: UserPreferences() }

    suspend fun getPreferences(): UserPreferences =
        preferencesDao.get()?.toDomain() ?: UserPreferences()

    suspend fun updatePreferences(preferences: UserPreferences) {
        preferencesDao.upsert(preferences.toEntity())
    }

    suspend fun checkFavoriteConditionAlerts(forceRefresh: Boolean = true): List<LocalConditionAlert> {
        ensureSeeded()
        val prefs = getPreferences()
        if (!prefs.alertsEnabled) return emptyList()

        val favorites = spotDao.getAll().map { it.toDomain(json) }.filter { it.isFavorite }
        if (favorites.isEmpty()) return emptyList()

        refreshSpots(favorites.map { it.id }, force = forceRefresh)

        val favoriteWithConditions = favorites.map { spot ->
            val snapshot = cacheDao.getBySpotId(spot.id)?.let { decodeSnapshot(it.payloadJson) }
            SpotWithConditions(spot = spot, snapshot = snapshot)
        }

        val nowMs = clock.now().toEpochMilliseconds()
        val dedupSince = nowMs - ALERT_DEDUP_WINDOW_MS
        val recentKeys = alertDispatchDao.getDispatchedKeysSince(dedupSince).toSet()

        val triggered = conditionAlertEvaluator.evaluate(
            spots = favoriteWithConditions,
            preferences = prefs,
            nowEpochMs = nowMs,
            alreadyDispatchedKeys = recentKeys
        )

        if (triggered.isNotEmpty()) {
            alertDispatchDao.upsertAll(
                triggered.map { alert ->
                    AlertDispatchEntity(
                        alertKey = alert.alertKey,
                        spotId = alert.spotId,
                        dispatchedAtEpochMs = nowMs
                    )
                }
            )
            alertDispatchDao.pruneOlderThan(dedupSince)
        }

        return triggered
    }

    suspend fun buildFavoritesWidgetSnapshot(
        maxItems: Int = 3,
        refreshIfStale: Boolean = false
    ): FavoritesWidgetSnapshot {
        ensureSeeded()
        val favorites = spotDao.getAll().map { it.toDomain(json) }.filter { it.isFavorite }
        if (refreshIfStale && favorites.isNotEmpty()) {
            refreshSpots(favorites.take(maxItems.coerceAtLeast(1)).map { it.id }, force = false)
        }
        val withConditions = favorites.map { spot ->
            val snapshot = cacheDao.getBySpotId(spot.id)?.let { decodeSnapshot(it.payloadJson) }
            SpotWithConditions(spot = spot, snapshot = snapshot)
        }
        val prefs = getPreferences()
        return FavoritesWidgetMapper.build(
            spots = withConditions,
            preferences = prefs,
            nowEpochMs = clock.now().toEpochMilliseconds(),
            maxItems = maxItems
        )
    }

    suspend fun buildFavoritesWidgetJson(maxItems: Int = 3): String =
        json.encodeToString(buildFavoritesWidgetSnapshot(maxItems = maxItems))

    suspend fun exportBackup(): ExportedBackup {
        ensureSeeded()
        val nowMs = clock.now().toEpochMilliseconds()
        val spots = spotDao.getAll().map { it.toDomain(json) }
        val prefs = preferencesDao.get()?.toDomain() ?: UserPreferences()
        val bundle = AppBackupBundle(
            exportedAtEpochMs = nowMs,
            preferences = prefs,
            spots = spots
        )
        return ExportedBackup(
            suggestedFileName = BackupCodec.suggestedFileName(nowMs),
            jsonContent = BackupCodec.encode(bundle),
            spotCount = spots.size
        )
    }

    suspend fun importBackupJson(
        rawJson: String,
        mode: BackupImportMode
    ): Result<BackupImportResult> {
        val bundle = BackupCodec.decodeAndValidate(rawJson).getOrElse { err ->
            return Result.failure(err)
        }
        val existingById = spotDao.getAll().map { it.toDomain(json) }.associateBy { it.id }
        val incomingIds = bundle.spots.mapTo(mutableSetOf()) { it.id }

        var addedCount = 0
        var updatedCount = 0
        bundle.spots.forEach { incoming ->
            val previous = existingById[incoming.id]
            if (previous == null) {
                addedCount++
            } else {
                updatedCount++
                if (spotNeedsForecastInvalidation(previous, incoming)) {
                    cacheDao.deleteBySpotId(incoming.id)
                }
            }
        }

        var removedCount = 0
        if (mode == BackupImportMode.REPLACE_ALL) {
            existingById.keys.forEach { existingId ->
                if (existingId !in incomingIds) {
                    spotDao.deleteById(existingId)
                    cacheDao.deleteBySpotId(existingId)
                    removedCount++
                }
            }
        }

        spotDao.upsertAll(bundle.spots.map { it.toEntity(json) })
        preferencesDao.upsert(bundle.preferences.toEntity())

        return Result.success(
            BackupImportResult(
                totalImported = bundle.spots.size,
                addedCount = addedCount,
                updatedCount = updatedCount,
                removedCount = removedCount
            )
        )
    }

    private fun spotNeedsForecastInvalidation(previous: FishingSpot, incoming: FishingSpot): Boolean =
        previous.latitude != incoming.latitude ||
            previous.longitude != incoming.longitude ||
            previous.waterType != incoming.waterType ||
            previous.timeZoneId != incoming.timeZoneId ||
            previous.noaaTideStationId != incoming.noaaTideStationId ||
            previous.noaaCurrentStationId != incoming.noaaCurrentStationId ||
            previous.usgsSiteId != incoming.usgsSiteId ||
            previous.harmonicStationKey != incoming.harmonicStationKey ||
            previous.rules != incoming.rules

    suspend fun refreshAll(force: Boolean = false): List<Result<SpotConditionsSnapshot>> {
        ensureSeeded()
        val ids = spotDao.getAll().map { it.id }
        return refreshSpots(ids, force = force)
    }

    suspend fun refreshSpots(
        spotIds: List<String>,
        force: Boolean = false
    ): List<Result<SpotConditionsSnapshot>> = coroutineScope {
        if (spotIds.isEmpty()) return@coroutineScope emptyList()
        val semaphore = Semaphore(permits = 4)
        spotIds.map { id ->
            async {
                semaphore.withPermit {
                    refreshSpot(id, force = force)
                }
            }
        }.awaitAll()
    }

    suspend fun refreshSpot(spotId: String, force: Boolean = false): Result<SpotConditionsSnapshot> = coroutineScope {
        val spot = spotDao.getById(spotId)?.toDomain(json)
            ?: return@coroutineScope Result.failure(IllegalArgumentException("Spot $spotId not found"))

        val nowMs = clock.now().toEpochMilliseconds()
        val existingCache = cacheDao.getBySpotId(spotId)?.let { decodeSnapshot(it.payloadJson) }

        if (!force &&
            existingCache != null &&
            existingCache.astronomy.size >= FORECAST_DAYS &&
            existingCache.weatherSchemaVersion >= CURRENT_WEATHER_SCHEMA_VERSION &&
            (nowMs - existingCache.fetchedAtEpochMs) < CACHE_TTL_MS
        ) {
            return@coroutineScope Result.success(existingCache)
        }

        val weatherDeferred = async { runCatching { openMeteoClient.fetchWeather(spot.latitude, spot.longitude) } }
        val marineDeferred = async {
            if (spot.isSaltwater) {
                runCatching { openMeteoClient.fetchMarine(spot.latitude, spot.longitude) }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }
        val tidesDeferred = async {
            when {
                ChsIwlsClient.isChsStationId(spot.noaaTideStationId) ->
                    runCatching {
                        chsIwlsClient.fetchTides(spot.noaaTideStationId!!, nowMs, days = FORECAST_DAYS + 1)
                    }.getOrNull()
                        ?: spot.harmonicStationKey?.let { harmonicTidePredictor.predict(it, nowMs, days = FORECAST_DAYS + 1) }
                !spot.noaaTideStationId.isNullOrBlank() ->
                    runCatching { noaaCoopsClient.fetchTides(spot.noaaTideStationId, nowMs) }.getOrNull()
                        ?: spot.harmonicStationKey?.let { harmonicTidePredictor.predict(it, nowMs, days = FORECAST_DAYS + 1) }
                !spot.harmonicStationKey.isNullOrBlank() ->
                    harmonicTidePredictor.predict(spot.harmonicStationKey, nowMs, days = FORECAST_DAYS + 1)
                else -> null
            }
        }
        val currentsDeferred = async {
            if (!spot.noaaCurrentStationId.isNullOrBlank()) {
                runCatching { noaaCoopsClient.fetchCurrents(spot.noaaCurrentStationId, nowMs) }.getOrNull()
            } else {
                null
            }
        }
        val waterTempDeferred = async {
            if (!spot.noaaTideStationId.isNullOrBlank() && !ChsIwlsClient.isChsStationId(spot.noaaTideStationId)) {
                noaaCoopsClient.fetchLatestWaterTemp(spot.noaaTideStationId)
            } else {
                null
            }
        }
        val riverDeferred = async {
            if (spot.waterType == WaterType.RIVER && !spot.usgsSiteId.isNullOrBlank()) {
                runCatching { usgsWaterClient.fetchRiverData(spot.usgsSiteId) }.getOrNull()
            } else {
                null
            }
        }
        val alertsDeferred = async { nwsAlertsClient.fetchAlerts(spot.latitude, spot.longitude) }
        val buoyDeferred = async {
            if (spot.isSaltwater) {
                runCatching { noaaNdbcClient.fetchNearestObservation(spot.latitude, spot.longitude, nowMs) }.getOrNull()
            } else {
                null
            }
        }

        val weatherResult = weatherDeferred.await()
        val marine = marineDeferred.await()
        val tides = tidesDeferred.await() ?: existingCache?.tides
        val currents = currentsDeferred.await() ?: existingCache?.currents
        val noaaWaterTemp = waterTempDeferred.await()
        val river = riverDeferred.await() ?: existingCache?.river
        val alerts = alertsDeferred.await()
        val buoy = buoyDeferred.await() ?: existingCache?.buoy

        val weather = weatherResult.getOrElse { err ->
            if (existingCache != null) {
                return@coroutineScope Result.success(existingCache)
            }
            val offlineAstro = astronomyEngine.computeDays(
                latitude = spot.latitude,
                longitude = spot.longitude,
                timeZoneId = spot.timeZoneId,
                startEpochMs = nowMs,
                days = FORECAST_DAYS
            )
            if (tides != null) {
                val offlineAssessment = conditionEvaluator.evaluate(
                    spot = spot,
                    nowEpochMs = nowMs,
                    weather = emptyList(),
                    marine = emptyList(),
                    tides = tides,
                    currents = currents,
                    river = river,
                    alerts = emptyList(),
                    astronomy = offlineAstro
                )
                val offlineSnapshot = SpotConditionsSnapshot(
                    spotId = spot.id,
                    fetchedAtEpochMs = nowMs,
                    weather = emptyList(),
                    marine = emptyList(),
                    tides = tides,
                    currents = currents,
                    river = river,
                    alerts = emptyList(),
                    waterTempF = buoy?.waterTempF,
                    astronomy = offlineAstro,
                    assessment = offlineAssessment,
                    buoy = buoy
                )
                return@coroutineScope Result.success(offlineSnapshot)
            }
            return@coroutineScope Result.failure(err)
        }

        val resolvedWaterTempF = noaaWaterTemp
            ?: buoy?.waterTempF
            ?: river?.latest?.waterTempF
            ?: marine.firstOrNull { it.seaSurfaceTempF != null }?.seaSurfaceTempF

        val astronomy = astronomyEngine.computeDays(
            latitude = spot.latitude,
            longitude = spot.longitude,
            timeZoneId = spot.timeZoneId,
            startEpochMs = nowMs,
            days = FORECAST_DAYS
        )

        val assessment = conditionEvaluator.evaluate(
            spot = spot,
            nowEpochMs = nowMs,
            weather = weather,
            marine = marine,
            tides = tides,
            currents = currents,
            river = river,
            alerts = alerts,
            astronomy = astronomy
        )

        val snapshot = SpotConditionsSnapshot(
            spotId = spot.id,
            fetchedAtEpochMs = nowMs,
            weather = weather,
            marine = marine,
            tides = tides,
            currents = currents,
            river = river,
            alerts = alerts,
            waterTempF = resolvedWaterTempF,
            astronomy = astronomy,
            assessment = assessment,
            weatherSchemaVersion = CURRENT_WEATHER_SCHEMA_VERSION,
            buoy = buoy
        )

        cacheDao.upsert(
            CachedConditionEntity(
                spotId = spot.id,
                fetchedAtEpochMs = nowMs,
                payloadJson = json.encodeToString(snapshot)
            )
        )

        Result.success(snapshot)
    }

    private fun decodeSnapshot(raw: String): SpotConditionsSnapshot? =
        runCatching { json.decodeFromString<SpotConditionsSnapshot>(raw) }.getOrNull()

    companion object {
        private const val CACHE_TTL_MS = 30 * 60_000L
        private const val ALERT_DEDUP_WINDOW_MS = 7L * 24 * 60 * 60_000L
        private const val FORECAST_DAYS = 10
        private const val CURRENT_WEATHER_SCHEMA_VERSION = 3

        fun discoveredSpotId(station: DiscoveredStation): String = when (station.source) {
            DiscoverySource.NOAA_TIDES_WA -> "noaa-tide-${station.stationId}"
            DiscoverySource.NOAA_CURRENTS_WA -> "noaa-curr-${station.stationId}"
            DiscoverySource.USGS_RIVERS_WA, DiscoverySource.USGS_RIVERS_ID -> "usgs-${station.stationId}"
            DiscoverySource.CHS_TIDES_BC -> "chs-tide-${station.stationId.removePrefix(ChsIwlsClient.PREFIX)}"
        }
    }
}
