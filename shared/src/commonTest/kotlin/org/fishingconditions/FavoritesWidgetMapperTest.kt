package org.fishingconditions

import kotlinx.serialization.encodeToString
import org.fishingconditions.data.remote.createSharedJson
import org.fishingconditions.domain.model.ConditionAssessment
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.FavoritesWidgetMapper
import org.fishingconditions.domain.model.FavoritesWidgetSnapshot
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.HourlyWeatherPoint
import org.fishingconditions.domain.model.PressureTrend
import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.RiverReading
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.WindUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoritesWidgetMapperTest {

    private val json = createSharedJson()
    private val nowMs = 1_797_050_000_000L

    private fun makeSpot(id: String, name: String, order: Int, fav: Boolean, waterType: WaterType) = FishingSpot(
        id = id,
        name = name,
        region = if (waterType == WaterType.RIVER) "Washington" else "Puget Sound",
        waterType = waterType,
        latitude = 47.6,
        longitude = -122.3,
        timeZoneId = "America/Los_Angeles",
        sortOrder = order,
        isFavorite = fav
    )

    private fun makeSnapshot(spotId: String, windKnots: Double, rating: ConditionRating, waterType: WaterType): SpotConditionsSnapshot =
        SpotConditionsSnapshot(
            spotId = spotId,
            fetchedAtEpochMs = nowMs - 120_000L,
            weather = listOf(
                HourlyWeatherPoint(
                    epochMs = nowMs,
                    tempF = 50.0,
                    feelsLikeF = 47.0,
                    windKnots = windKnots,
                    windGustKnots = windKnots + 4.0,
                    windDirectionDeg = 225,
                    precipProbPct = 10,
                    precipInches = 0.0,
                    cloudCoverPct = 30,
                    pressureHpa = 1016.0,
                    weatherCode = 1
                )
            ),
            marine = emptyList(),
            tides = null,
            currents = null,
            river = if (waterType == WaterType.RIVER) {
                RiverForecast(
                    siteName = "Skykomish",
                    siteId = "12134500",
                    latest = RiverReading(nowMs, dischargeCfs = 3420.0, gageHeightFt = 6.2, waterTempF = 44.0),
                    trend = RiverTrend.STEADY,
                    history = emptyList()
                )
            } else null,
            alerts = emptyList(),
            waterTempF = 51.0,
            astronomy = emptyList(),
            assessment = ConditionAssessment(
                rating = rating,
                score = 88,
                reasons = emptyList(),
                windAgainstTideWarning = null,
                pressureTrend = PressureTrend.STEADY,
                currentTideState = null,
                nextTideExtreme = if (waterType != WaterType.RIVER) {
                    TideExtreme(epochMs = nowMs + 7_200_000L, heightFt = 10.5, isHigh = true)
                } else null,
                bestWindows = emptyList()
            )
        )

    @Test
    fun filtersFavoritesSortsCapsAndSerializesJson() {
        val spots = listOf(
            SpotWithConditions(
                makeSpot("non-fav", "Unstarred Spot", 0, fav = false, WaterType.SALTWATER_INSHORE),
                makeSnapshot("non-fav", 5.0, ConditionRating.GOOD, WaterType.SALTWATER_INSHORE)
            ),
            SpotWithConditions(
                makeSpot("fav-2", "Skykomish River", 20, fav = true, WaterType.RIVER),
                makeSnapshot("fav-2", 8.0, ConditionRating.FAIR, WaterType.RIVER)
            ),
            SpotWithConditions(
                makeSpot("fav-1", "Elliott Bay", 10, fav = true, WaterType.SALTWATER_INSHORE),
                makeSnapshot("fav-1", 10.0, ConditionRating.GOOD, WaterType.SALTWATER_INSHORE)
            ),
            SpotWithConditions(
                makeSpot("fav-3", "Point Wilson", 30, fav = true, WaterType.SALTWATER_INSHORE),
                null
            )
        )

        val prefs = UserPreferences(windUnit = WindUnit.MPH, heightUnit = HeightUnit.FEET)
        val built = FavoritesWidgetMapper.build(spots, prefs, nowMs, maxItems = 2)

        assertEquals(2, built.entries.size)
        assertEquals("fav-1", built.entries[0].spotId)
        assertEquals(ConditionRating.GOOD, built.entries[0].rating)
        assertTrue(built.entries[0].windSummary.contains("mph SW"))
        assertTrue(built.entries[0].tideOrFlowSummary.startsWith("H 10.5 ft @"))

        assertEquals("fav-2", built.entries[1].spotId)
        assertEquals("3,420 cfs →", built.entries[1].tideOrFlowSummary)

        val encoded = json.encodeToString(built)
        val decoded = json.decodeFromString<FavoritesWidgetSnapshot>(encoded)
        assertEquals(built, decoded)
    }
}
