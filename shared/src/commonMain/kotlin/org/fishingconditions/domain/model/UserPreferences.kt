package org.fishingconditions.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
enum class WindUnit(val label: String) {
    KNOTS("kt"),
    MPH("mph"),
    KMH("km/h")
}

@Serializable
enum class TempUnit(val label: String) {
    FAHRENHEIT("°F"),
    CELSIUS("°C")
}

@Serializable
enum class HeightUnit(val label: String) {
    FEET("ft"),
    METERS("m")
}

@Serializable
enum class PressureUnit(val label: String) {
    INHG("inHg"),
    HPA("hPa")
}

@Serializable
data class UserPreferences(
    val windUnit: WindUnit = WindUnit.KNOTS,
    val tempUnit: TempUnit = TempUnit.FAHRENHEIT,
    val heightUnit: HeightUnit = HeightUnit.FEET,
    val pressureUnit: PressureUnit = PressureUnit.INHG,
    val alertsEnabled: Boolean = false,
    val alertGoWindows: Boolean = true,
    val alertNwsAdvisories: Boolean = true,
    val alertRiverBlowout: Boolean = true,
    val alertCheckIntervalHours: Int = 6
)

object UnitFormatter {
    private val cardinals = listOf(
        "N", "NNE", "NE", "ENE",
        "E", "ESE", "SE", "SSE",
        "S", "SSW", "SW", "WSW",
        "W", "WNW", "NW", "NNW"
    )

    fun compassCardinal(deg: Int): String {
        val norm = ((deg % 360) + 360) % 360
        val idx = ((norm + 11.25) / 22.5).toInt() % 16
        return cardinals[idx]
    }

    fun formatWind(knots: Double, unit: WindUnit): String {
        val converted = when (unit) {
            WindUnit.KNOTS -> knots
            WindUnit.MPH -> knots * 1.15078
            WindUnit.KMH -> knots * 1.852
        }
        return "${converted.roundToInt()} ${unit.label}"
    }

    fun formatWindValue(knots: Double, unit: WindUnit): Int {
        return when (unit) {
            WindUnit.KNOTS -> knots.roundToInt()
            WindUnit.MPH -> (knots * 1.15078).roundToInt()
            WindUnit.KMH -> (knots * 1.852).roundToInt()
        }
    }

    fun formatTemp(tempF: Double, unit: TempUnit): String {
        val converted = when (unit) {
            TempUnit.FAHRENHEIT -> tempF
            TempUnit.CELSIUS -> (tempF - 32.0) * 5.0 / 9.0
        }
        return "${converted.roundToInt()}${unit.label}"
    }

    fun formatHeight(feet: Double, unit: HeightUnit, decimals: Int = 1): String {
        val converted = when (unit) {
            HeightUnit.FEET -> feet
            HeightUnit.METERS -> feet * 0.3048
        }
        val formatted = if (decimals <= 0) converted.roundToInt().toString() else formatDecimal(converted, decimals)
        return "$formatted ${unit.label}"
    }

    fun convertWind(knots: Double, unit: WindUnit): Double = when (unit) {
        WindUnit.KNOTS -> knots
        WindUnit.MPH -> knots * 1.15078
        WindUnit.KMH -> knots * 1.852
    }

    fun convertTemp(tempF: Double, unit: TempUnit): Double = when (unit) {
        TempUnit.FAHRENHEIT -> tempF
        TempUnit.CELSIUS -> (tempF - 32.0) * 5.0 / 9.0
    }

    fun convertPrecip(inches: Double, heightUnit: HeightUnit): Double = when (heightUnit) {
        HeightUnit.FEET -> inches
        HeightUnit.METERS -> inches * 25.4
    }

    fun formatPrecip(inches: Double, heightUnit: HeightUnit): String = when (heightUnit) {
        HeightUnit.FEET -> "${formatDecimal(inches, 2)} in"
        HeightUnit.METERS -> "${formatDecimal(inches * 25.4, 1)} mm"
    }

    fun formatVisibility(miles: Double, heightUnit: HeightUnit): String = when (heightUnit) {
        HeightUnit.FEET -> "${formatDecimal(miles, 1)} mi"
        HeightUnit.METERS -> "${formatDecimal(miles * 1.60934, 1)} km"
    }

    fun formatPressure(hpa: Double, unit: PressureUnit): String {
        return when (unit) {
            PressureUnit.INHG -> "${formatDecimal(hpa * 0.02952998, 2)} inHg"
            PressureUnit.HPA -> "${hpa.roundToInt()} hPa"
        }
    }

    fun formatCfs(cfs: Double): String {
        val rounded = cfs.roundToInt()
        return if (rounded >= 1000) {
            val thousands = rounded / 1000
            val remainder = (rounded % 1000).toString().padStart(3, '0')
            "$thousands,$remainder cfs"
        } else {
            "$rounded cfs"
        }
    }

    fun formatDecimal(value: Double, decimals: Int): String {
        val factor = when (decimals) {
            1 -> 10.0
            2 -> 100.0
            else -> 1.0
        }
        val scaled = (value * factor).roundToInt()
        if (decimals <= 0) return scaled.toString()
        val sign = if (scaled < 0) "-" else ""
        val absScaled = abs(scaled)
        val whole = absScaled / factor.toInt()
        val frac = (absScaled % factor.toInt()).toString().padStart(decimals, '0')
        return "$sign$whole.$frac"
    }

    fun formatLocalTime(epochMs: Long, timeZoneId: String): String {
        val tz = runCatching { TimeZone.of(timeZoneId) }.getOrElse { TimeZone.UTC }
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(tz)
        val hour24 = dt.hour
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val min = dt.minute.toString().padStart(2, '0')
        return "$hour12:$min $amPm"
    }

    fun formatLocalHourShort(epochMs: Long, timeZoneId: String): String {
        val tz = runCatching { TimeZone.of(timeZoneId) }.getOrElse { TimeZone.UTC }
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(tz)
        val hour24 = dt.hour
        val amPm = if (hour24 < 12) "a" else "p"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "$hour12$amPm"
    }

    fun formatDayLabel(epochMs: Long, timeZoneId: String): String {
        val tz = runCatching { TimeZone.of(timeZoneId) }.getOrElse { TimeZone.UTC }
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(tz)
        val dow = dt.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        return "$dow ${dt.monthNumber}/${dt.dayOfMonth}"
    }

    fun formatRelativeAge(fetchedAtEpochMs: Long, nowEpochMs: Long): String {
        val diffMin = ((nowEpochMs - fetchedAtEpochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "Updated just now"
            diffMin < 60 -> "Updated ${diffMin}m ago"
            diffMin < 1440 -> "Updated ${diffMin / 60}h ago"
            else -> "Updated ${diffMin / 1440}d ago"
        }
    }

    fun weatherCodeSummary(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mixed"
    }
}
