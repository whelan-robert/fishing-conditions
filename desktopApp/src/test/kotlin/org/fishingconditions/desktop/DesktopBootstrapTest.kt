package org.fishingconditions.desktop

import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.di.platformModule
import org.fishingconditions.di.sharedModule
import org.fishingconditions.presentation.SpotListViewModel
import org.fishingconditions.presentation.SpotMapViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
        assertTrue(listVm.uiState.value.allSpots.size >= 36)
        assertEquals(spots.first().spot.id, mapVm.uiState.value.focusedSpotId)
    }
}
