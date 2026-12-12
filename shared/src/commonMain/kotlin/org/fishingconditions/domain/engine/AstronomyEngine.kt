package org.fishingconditions.domain.engine

import org.fishingconditions.domain.model.AstronomyDay
import org.fishingconditions.domain.model.SolunarWindow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

class AstronomyEngine {

    fun computeDays(
        latitude: Double,
        longitude: Double,
        timeZoneId: String,
        startEpochMs: Long,
        days: Int = 10
    ): List<AstronomyDay> {
        val tz = runCatching { TimeZone.of(timeZoneId) }.getOrElse { TimeZone.UTC }
        val startDate = Instant.fromEpochMilliseconds(startEpochMs).toLocalDateTime(tz).date
        return (0 until days).map { offset ->
            computeDay(latitude, longitude, tz, startDate.plus(offset, DateTimeUnit.DAY))
        }
    }

    fun computeDay(
        latitude: Double,
        longitude: Double,
        timeZone: TimeZone,
        date: LocalDate
    ): AstronomyDay {
        val dayNoonUtc = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() + 12 * 3_600_000L
        val jd = unixMsToJulianDay(dayNoonUtc)
        val t = (jd - 2451545.0) / 36525.0

        val geomMeanLongSunDeg = (280.46646 + t * (36000.76983 + t * 0.0003032)).modPositive(360.0)
        val geomMeanAnomSunDeg = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val anomRad = geomMeanAnomSunDeg.toRadians()
        val sunEqOfCtr = sin(anomRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2 * anomRad) * (0.019993 - 0.000101 * t) +
            sin(3 * anomRad) * 0.000289

        val sunTrueLongDeg = geomMeanLongSunDeg + sunEqOfCtr
        val sunAppLongDeg = sunTrueLongDeg - 0.00569 - 0.00478 * sin((125.04 - 1934.136 * t).toRadians())

        val meanObliqEclipticDeg = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliqCorrDeg = meanObliqEclipticDeg + 0.00256 * cos((125.04 - 1934.136 * t).toRadians())

        val sunDeclinRad = asin(sin(obliqCorrDeg.toRadians()) * sin(sunAppLongDeg.toRadians()))

        val varY = tan((obliqCorrDeg / 2.0).toRadians()).let { it * it }
        val longRad = geomMeanLongSunDeg.toRadians()
        val eqOfTimeMin = 4.0 * (
            varY * sin(2 * longRad) -
                2.0 * eccentEarthOrbit * sin(anomRad) +
                4.0 * eccentEarthOrbit * varY * sin(anomRad) * cos(2 * longRad) -
                0.5 * varY * varY * sin(4 * longRad) -
                1.25 * eccentEarthOrbit * eccentEarthOrbit * sin(2 * anomRad)
            ).toDegrees()

        val utcDayStartMs = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        val solarNoonMinUtc = 720.0 - 4.0 * longitude - eqOfTimeMin

        val sunriseHaDeg = hourAngleDeg(latitude, sunDeclinRad, zenithDeg = 90.833)
        val twilightHaDeg = hourAngleDeg(latitude, sunDeclinRad, zenithDeg = 96.0)

        val sunriseMs = utcDayStartMs + ((solarNoonMinUtc - 4.0 * sunriseHaDeg) * 60_000.0).toLong()
        val sunsetMs = utcDayStartMs + ((solarNoonMinUtc + 4.0 * sunriseHaDeg) * 60_000.0).toLong()
        val firstLightMs = utcDayStartMs + ((solarNoonMinUtc - 4.0 * twilightHaDeg) * 60_000.0).toLong()
        val lastLightMs = utcDayStartMs + ((solarNoonMinUtc + 4.0 * twilightHaDeg) * 60_000.0).toLong()

        // Lunar phase & approximate solunar windows relative to local solar noon
        val solarNoonEpochMs = utcDayStartMs + (solarNoonMinUtc * 60_000.0).toLong()
        val ageDays = lunarAgeDays(solarNoonEpochMs)
        val phaseFraction = ageDays / SYNODIC_MONTH_DAYS
        val illuminationPct = ((1.0 - cos(2.0 * PI * phaseFraction)) * 50.0).roundToInt().coerceIn(0, 100)
        val phaseName = moonPhaseName(phaseFraction)

        // Moon transits ~50 min later each day after solar noon at New Moon
        val localNoonMs = date.atStartOfDayIn(timeZone).toEpochMilliseconds() + 12 * 3_600_000L
        val lunarTransitOffsetMs = (phaseFraction * 24.0 * 3_600_000.0).toLong()
        val dayStartLocalMs = date.atStartOfDayIn(timeZone).toEpochMilliseconds()
        val dayEndLocalMs = dayStartLocalMs + 24 * 3_600_000L

        val major1Center = wrapIntoDay(localNoonMs + lunarTransitOffsetMs, dayStartLocalMs, dayEndLocalMs)
        val major2Center = wrapIntoDay(major1Center + 12 * 3_600_000L + 25 * 60_000L, dayStartLocalMs, dayEndLocalMs)
        val minor1Center = wrapIntoDay(major1Center - 6 * 3_600_000L, dayStartLocalMs, dayEndLocalMs)
        val minor2Center = wrapIntoDay(major1Center + 6 * 3_600_000L, dayStartLocalMs, dayEndLocalMs)

        val solunarWindows = listOf(
            SolunarWindow(major1Center - 60 * 60_000L, major1Center + 60 * 60_000L, isMajor = true),
            SolunarWindow(major2Center - 60 * 60_000L, major2Center + 60 * 60_000L, isMajor = true),
            SolunarWindow(minor1Center - 30 * 60_000L, minor1Center + 30 * 60_000L, isMajor = false),
            SolunarWindow(minor2Center - 30 * 60_000L, minor2Center + 30 * 60_000L, isMajor = false)
        ).sortedBy { it.startEpochMs }

        return AstronomyDay(
            dateIso = date.toString(),
            firstLightEpochMs = firstLightMs,
            sunriseEpochMs = sunriseMs,
            sunsetEpochMs = sunsetMs,
            lastLightEpochMs = lastLightMs,
            moonPhaseName = phaseName,
            moonIlluminationPct = illuminationPct,
            solunarWindows = solunarWindows
        )
    }

    private fun hourAngleDeg(latitudeDeg: Double, sunDeclinRad: Double, zenithDeg: Double): Double {
        val latRad = latitudeDeg.toRadians()
        val cosHa = (cos(zenithDeg.toRadians()) / (cos(latRad) * cos(sunDeclinRad))) -
            tan(latRad) * tan(sunDeclinRad)
        val clamped = cosHa.coerceIn(-0.9999, 0.9999)
        return acos(clamped).toDegrees()
    }

    private fun lunarAgeDays(epochMs: Long): Double {
        val daysSinceRef = (epochMs - REF_NEW_MOON_EPOCH_MS) / 86_400_000.0
        return daysSinceRef.modPositive(SYNODIC_MONTH_DAYS)
    }

    private fun moonPhaseName(fraction: Double): String = when {
        fraction < 0.03 || fraction >= 0.97 -> "New Moon"
        fraction < 0.22 -> "Waxing Crescent"
        fraction < 0.28 -> "First Quarter"
        fraction < 0.47 -> "Waxing Gibbous"
        fraction < 0.53 -> "Full Moon"
        fraction < 0.72 -> "Waning Gibbous"
        fraction < 0.78 -> "Last Quarter"
        else -> "Waning Crescent"
    }

    private fun wrapIntoDay(epochMs: Long, dayStartMs: Long, dayEndMs: Long): Long {
        var t = epochMs
        val dayMs = 24 * 3_600_000L
        while (t < dayStartMs) t += dayMs
        while (t >= dayEndMs) t -= dayMs
        return t
    }

    private fun unixMsToJulianDay(epochMs: Long): Double = (epochMs / 86_400_000.0) + 2440587.5
    private fun Double.toRadians(): Double = this * PI / 180.0
    private fun Double.toDegrees(): Double = this * 180.0 / PI
    private fun Double.modPositive(modulus: Double): Double = ((this % modulus) + modulus) % modulus

    @Suppress("unused")
    private fun atan2Safe(y: Double, x: Double): Double = atan2(y, x)

    companion object {
        // Known New Moon: 2000-01-06T18:14:00Z
        private const val REF_NEW_MOON_EPOCH_MS = 947_182_440_000L
        private const val SYNODIC_MONTH_DAYS = 29.53058867
    }
}
