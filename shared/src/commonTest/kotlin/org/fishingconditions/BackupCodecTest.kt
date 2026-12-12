package org.fishingconditions

import kotlinx.datetime.TimeZone
import org.fishingconditions.domain.model.AppBackupBundle
import org.fishingconditions.domain.model.BackupCodec
import org.fishingconditions.domain.model.CompassArc
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.WindUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackupCodecTest {

    private val sampleSpot = FishingSpot(
        id = "puget_custom_1",
        name = "Possession Pt",
        region = "Puget Sound",
        waterType = WaterType.SALTWATER_INSHORE,
        latitude = 47.902,
        longitude = -122.384,
        timeZoneId = "America/Los_Angeles",
        noaaTideStationId = "9447130",
        noaaCurrentStationId = "PUG1501",
        rules = SpotRules(
            maxWindKnots = 13.0,
            exposedWindArcs = listOf(CompassArc(120, 240)),
            maxWaveFeet = 3.0,
            maxCurrentKnots = 2.5,
            warnWindAgainstTide = true
        ),
        notes = "Ebb rips on south wind",
        sortOrder = 5,
        isFavorite = true
    )

    @Test
    fun roundTripPreservesSpotsRulesAndPreferences() {
        val prefs = UserPreferences(
            windUnit = WindUnit.MPH,
            tempUnit = TempUnit.CELSIUS,
            heightUnit = HeightUnit.METERS,
            pressureUnit = PressureUnit.HPA
        )
        val bundle = AppBackupBundle(
            exportedAtEpochMs = 1_797_000_000_000L,
            preferences = prefs,
            spots = listOf(sampleSpot)
        )

        val encoded = BackupCodec.encode(bundle)
        val decoded = BackupCodec.decodeAndValidate(encoded).getOrThrow()

        assertEquals(bundle.schemaVersion, decoded.schemaVersion)
        assertEquals(prefs, decoded.preferences)
        assertEquals(listOf(sampleSpot), decoded.spots)
    }

    @Test
    fun rejectsInvalidJsonAndUnsupportedSchemasAndBadCoords() {
        assertTrue(BackupCodec.decodeAndValidate("").isFailure)
        assertTrue(BackupCodec.decodeAndValidate("{not valid json").isFailure)

        val unsupportedVersion = BackupCodec.encode(
            AppBackupBundle(
                schemaVersion = 99,
                exportedAtEpochMs = 1_797_000_000_000L,
                spots = listOf(sampleSpot)
            )
        )
        assertTrue(BackupCodec.decodeAndValidate(unsupportedVersion).isFailure)

        val emptySpots = BackupCodec.encode(
            AppBackupBundle(
                exportedAtEpochMs = 1_797_000_000_000L,
                spots = emptyList()
            )
        )
        assertTrue(BackupCodec.decodeAndValidate(emptySpots).isFailure)

        val duplicateIds = BackupCodec.encode(
            AppBackupBundle(
                exportedAtEpochMs = 1_797_000_000_000L,
                spots = listOf(sampleSpot, sampleSpot.copy(name = "Duplicate"))
            )
        )
        assertTrue(BackupCodec.decodeAndValidate(duplicateIds).isFailure)

        val badLat = BackupCodec.encode(
            AppBackupBundle(
                exportedAtEpochMs = 1_797_000_000_000L,
                spots = listOf(sampleSpot.copy(latitude = 123.0))
            )
        )
        assertTrue(BackupCodec.decodeAndValidate(badLat).isFailure)
    }

    @Test
    fun suggestedFileNameFormatsUtcDate() {
        // 2026-12-12T00:00:00Z = 1797033600000L
        val name = BackupCodec.suggestedFileName(1_797_033_600_000L, TimeZone.UTC)
        assertEquals("fishing-conditions-backup-2026-12-12.json", name)
    }
}
