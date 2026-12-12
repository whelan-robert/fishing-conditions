package org.fishingconditions.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.WindUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "spots")
data class SpotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String,
    val waterType: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val noaaTideStationId: String?,
    val noaaCurrentStationId: String?,
    val usgsSiteId: String?,
    val harmonicStationKey: String?,
    val rulesJson: String,
    val notes: String,
    val sortOrder: Int,
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "cached_conditions",
    foreignKeys = [
        ForeignKey(
            entity = SpotEntity::class,
            parentColumns = ["id"],
            childColumns = ["spotId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CachedConditionEntity(
    @PrimaryKey val spotId: String,
    val fetchedAtEpochMs: Long,
    val payloadJson: String
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val windUnit: String,
    val tempUnit: String,
    val heightUnit: String,
    val pressureUnit: String,
    val alertsEnabled: Boolean = false,
    val alertGoWindows: Boolean = true,
    val alertNwsAdvisories: Boolean = true,
    val alertRiverBlowout: Boolean = true,
    val alertCheckIntervalHours: Int = 6
)

@Entity(tableName = "alert_dispatch_log")
data class AlertDispatchEntity(
    @PrimaryKey val alertKey: String,
    val spotId: String,
    val dispatchedAtEpochMs: Long
)

fun SpotEntity.toDomain(json: Json): FishingSpot {
    val type = WaterType.entries.firstOrNull { it.name == waterType } ?: WaterType.SALTWATER_INSHORE
    val parsedRules = runCatching { json.decodeFromString<SpotRules>(rulesJson) }.getOrElse { SpotRules() }
    return FishingSpot(
        id = id,
        name = name,
        region = region,
        waterType = type,
        latitude = latitude,
        longitude = longitude,
        timeZoneId = timeZoneId,
        noaaTideStationId = noaaTideStationId,
        noaaCurrentStationId = noaaCurrentStationId,
        usgsSiteId = usgsSiteId,
        harmonicStationKey = harmonicStationKey,
        rules = parsedRules,
        notes = notes,
        sortOrder = sortOrder,
        isFavorite = isFavorite
    )
}

fun FishingSpot.toEntity(json: Json): SpotEntity = SpotEntity(
    id = id,
    name = name,
    region = region,
    waterType = waterType.name,
    latitude = latitude,
    longitude = longitude,
    timeZoneId = timeZoneId,
    noaaTideStationId = noaaTideStationId,
    noaaCurrentStationId = noaaCurrentStationId,
    usgsSiteId = usgsSiteId,
    harmonicStationKey = harmonicStationKey,
    rulesJson = json.encodeToString(rules),
    notes = notes,
    sortOrder = sortOrder,
    isFavorite = isFavorite
)

fun UserPreferencesEntity.toDomain(): UserPreferences = UserPreferences(
    windUnit = WindUnit.entries.firstOrNull { it.name == windUnit } ?: WindUnit.KNOTS,
    tempUnit = TempUnit.entries.firstOrNull { it.name == tempUnit } ?: TempUnit.FAHRENHEIT,
    heightUnit = HeightUnit.entries.firstOrNull { it.name == heightUnit } ?: HeightUnit.FEET,
    pressureUnit = PressureUnit.entries.firstOrNull { it.name == pressureUnit } ?: PressureUnit.INHG,
    alertsEnabled = alertsEnabled,
    alertGoWindows = alertGoWindows,
    alertNwsAdvisories = alertNwsAdvisories,
    alertRiverBlowout = alertRiverBlowout,
    alertCheckIntervalHours = alertCheckIntervalHours
)

fun UserPreferences.toEntity(): UserPreferencesEntity = UserPreferencesEntity(
    id = 1,
    windUnit = windUnit.name,
    tempUnit = tempUnit.name,
    heightUnit = heightUnit.name,
    pressureUnit = pressureUnit.name,
    alertsEnabled = alertsEnabled,
    alertGoWindows = alertGoWindows,
    alertNwsAdvisories = alertNwsAdvisories,
    alertRiverBlowout = alertRiverBlowout,
    alertCheckIntervalHours = alertCheckIntervalHours
)
