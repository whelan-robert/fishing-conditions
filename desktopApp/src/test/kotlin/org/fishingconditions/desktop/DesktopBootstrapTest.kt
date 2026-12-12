package org.fishingconditions.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.di.platformModule
import org.fishingconditions.di.sharedModule
import org.fishingconditions.domain.model.BackupImportMode
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.WindUnit
import org.fishingconditions.presentation.SpotListViewModel
import org.fishingconditions.presentation.SpotMapViewModel
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopBootstrapTest {
    private lateinit var tempDirPath: java.nio.file.Path
    private var previousDataDirProp: String? = null

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        tempDirPath = Files.createTempDirectory("fishing-desktop-test-")
        previousDataDirProp = System.getProperty("fishingconditions.dataDir")
        System.setProperty("fishingconditions.dataDir", tempDirPath.toAbsolutePath().toString())
        stopKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        if (previousDataDirProp == null) {
            System.clearProperty("fishingconditions.dataDir")
        } else {
            System.setProperty("fishingconditions.dataDir", previousDataDirProp)
        }
        tempDirPath.toFile().deleteRecursively()
        Dispatchers.resetMain()
    }

    @Test
    fun koinInitializesRoomAndSeedsCuratedSpotsOnDesktopJvm() = runBlocking {
        val koinApp = startKoin {
            modules(platformModule(), sharedModule)
        }
        val repository = koinApp.koin.get<FishingRepository>()
        repository.ensureSeeded()

        val spots = repository.observeSpotsWithCache().first { it.isNotEmpty() }
        assertTrue(spots.size >= 36, "Expected at least 36 seeded spots, found ${spots.size}")
        assertEquals(6, spots.count { it.spot.isFavorite })

        val listVm = koinApp.koin.get<SpotListViewModel>()
        val mapVm = SpotMapViewModel(repository, initialSpotId = spots.first().spot.id)
        val loadedList = withTimeout(5_000) { listVm.uiState.first { it.allSpots.size >= 36 } }
        assertTrue(loadedList.allSpots.size >= 36)
        assertEquals(spots.first().spot.id, mapVm.uiState.value.focusedSpotId)
    }

    @Test
    fun exportAndImportMergeVsReplaceWorksAgainstRoomDatabase() = runBlocking {
        val koinApp = startKoin {
            modules(platformModule(), sharedModule)
        }
        val repository = koinApp.koin.get<FishingRepository>()
        repository.ensureSeeded()

        repository.updatePreferences(UserPreferences(windUnit = WindUnit.MPH, tempUnit = TempUnit.CELSIUS))
        val exported = repository.exportBackup()
        assertTrue(exported.spotCount >= 36)

        // Mutate device state: add a local spot and reset units
        val localExtra = FishingSpot(
            id = "local_only_spot",
            name = "Local Only Jetty",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.65,
            longitude = -122.40,
            timeZoneId = "America/Los_Angeles",
            isFavorite = true
        )
        repository.saveSpot(localExtra)
        repository.updatePreferences(UserPreferences(windUnit = WindUnit.KNOTS, tempUnit = TempUnit.FAHRENHEIT))

        // MERGE keeps localExtra while restoring exported spots & preferences
        val mergeResult = repository.importBackupJson(exported.jsonContent, BackupImportMode.MERGE).getOrThrow()
        assertEquals(exported.spotCount, mergeResult.totalImported)
        assertEquals(0, mergeResult.removedCount)
        assertTrue(repository.getSpot("local_only_spot") != null)
        assertEquals(WindUnit.MPH, repository.observePreferences().first().windUnit)

        // REPLACE_ALL removes localExtra so spot list matches the backup exactly
        val replaceResult = repository.importBackupJson(exported.jsonContent, BackupImportMode.REPLACE_ALL).getOrThrow()
        assertEquals(exported.spotCount, replaceResult.totalImported)
        assertEquals(1, replaceResult.removedCount)
        assertEquals(null, repository.getSpot("local_only_spot"))
    }

    @Test
    fun reloadingEnsureSeededNeverResurrectsDeletedSpotsOrOverwritesUnstarredFavorites() = runBlocking {
        val koinApp = startKoin {
            modules(platformModule(), sharedModule)
        }
        val repository = koinApp.koin.get<FishingRepository>()
        repository.ensureSeeded()

        val initialSpots = repository.observeSpotsWithCache().first { it.isNotEmpty() }
        val starterFavIds = initialSpots.filter { it.spot.isFavorite }.map { it.spot.id }
        assertTrue(starterFavIds.isNotEmpty())

        // Unstar every favorite and delete a default spot
        starterFavIds.forEach { id -> repository.setFavorite(id, false) }
        val deletedDefaultId = starterFavIds.first()
        repository.deleteSpot(deletedDefaultId)

        // Reloading / restarting app calls ensureSeeded() again
        repository.ensureSeeded()

        val afterReload = repository.observeSpotsWithCache().first()
        assertEquals(0, afterReload.count { it.spot.isFavorite })
        assertEquals(null, repository.getSpot(deletedDefaultId))
    }

    @Test
    fun ensureSeededAfterReplaceAllBackupDoesNotReinjectDefaultSpots() = runBlocking {
        val koinApp = startKoin {
            modules(platformModule(), sharedModule)
        }
        val repository = koinApp.koin.get<FishingRepository>()
        repository.ensureSeeded()

        val minimalSpot = FishingSpot(
            id = "custom-only",
            name = "Custom Boathouse",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.31,
            longitude = -122.51,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9446375",
            isFavorite = true
        )
        repository.saveSpot(minimalSpot)
        val minimalBackupJson = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1797050000000,
              "preferences": {"windUnit":"KNOTS","tempUnit":"FAHRENHEIT","heightUnit":"FEET","pressureUnit":"INHG"},
              "spots": [
                {
                  "id": "custom-only",
                  "name": "Custom Boathouse",
                  "region": "Puget Sound",
                  "waterType": "SALTWATER_INSHORE",
                  "latitude": 47.31,
                  "longitude": -122.51,
                  "timeZoneId": "America/Los_Angeles",
                  "noaaTideStationId": "9446375",
                  "isFavorite": true
                }
              ]
            }
        """.trimIndent()

        repository.importBackupJson(minimalBackupJson, BackupImportMode.REPLACE_ALL).getOrThrow()
        repository.ensureSeeded()

        val remaining = repository.observeSpotsWithCache().first()
        assertEquals(listOf("custom-only"), remaining.map { it.spot.id })
        assertTrue(remaining.single().spot.isFavorite)
    }
}
