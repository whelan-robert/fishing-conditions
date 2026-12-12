package org.fishingconditions

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.fishingconditions.data.local.buildAppDatabase
import org.fishingconditions.data.local.createJvmDatabaseBuilder
import org.fishingconditions.data.remote.ChsIwlsClient
import org.fishingconditions.data.remote.NoaaCoopsClient
import org.fishingconditions.data.remote.NoaaNdbcClient
import org.fishingconditions.data.remote.NwsAlertsClient
import org.fishingconditions.data.remote.OpenMeteoClient
import org.fishingconditions.data.remote.UsgsWaterClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.engine.AstronomyEngine
import org.fishingconditions.domain.engine.ConditionAlertEvaluator
import org.fishingconditions.domain.engine.ConditionEvaluator
import org.fishingconditions.domain.engine.HarmonicTidePredictor
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.StationDiscoveryViewModel
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StationDiscoveryViewModelTest {

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createTestRepository(tempDir: java.io.File): Pair<org.fishingconditions.data.local.AppDatabase, FishingRepository> {
        val json = createSharedJson()
        val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
        val mockEngine = MockEngine { request ->
            val type = request.url.parameters["type"]
            val body = if (type == "tidepredictions") {
                """
                {
                  "stations": [
                    {"id": "9446375", "name": "Tahlequah, Neil Pt., Dalco Passage, Vashon I.", "state": "WA", "lat": 47.333, "lng": -122.507, "type": "S"}
                  ]
                }
                """.trimIndent()
            } else {
                """{"stations": []}"""
            }
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }
        val http = createHttpClient(json, mockEngine)
        val db = buildAppDatabase(createJvmDatabaseBuilder(tempDir))
        val repo = FishingRepository(
            spotDao = db.spotDao(),
            cacheDao = db.conditionCacheDao(),
            preferencesDao = db.preferencesDao(),
            alertDispatchDao = db.alertDispatchDao(),
            openMeteoClient = OpenMeteoClient(http),
            noaaCoopsClient = NoaaCoopsClient(http),
            noaaNdbcClient = NoaaNdbcClient(http),
            chsIwlsClient = ChsIwlsClient(http),
            usgsWaterClient = UsgsWaterClient(http),
            nwsAlertsClient = NwsAlertsClient(http),
            astronomyEngine = AstronomyEngine(),
            harmonicTidePredictor = HarmonicTidePredictor(),
            conditionEvaluator = ConditionEvaluator(),
            conditionAlertEvaluator = ConditionAlertEvaluator(),
            json = json
        )
        return db to repo
    }

    @Test
    fun customSpotSharingTideGaugeDoesNotBlockDiscoverImportAndSavedNonFavoriteCanBeFavorited() = runBlocking {
        val tempDir = Files.createTempDirectory("fc_discovery_vm_test").toFile()
        val (db, repo) = createTestRepository(tempDir)
        try {
            repo.saveSpot(
                FishingSpot(
                    id = "spot-custom-boathouse",
                    name = "Point Defiance Boat House",
                    region = "Puget Sound",
                    waterType = WaterType.SALTWATER_INSHORE,
                    latitude = 47.306,
                    longitude = -122.515,
                    timeZoneId = "America/Los_Angeles",
                    noaaTideStationId = "9446375",
                    isFavorite = true
                )
            )

            val vm = StationDiscoveryViewModel(repo)
            val initialState = withTimeout(5_000) {
                vm.uiState.first { it.items.isNotEmpty() }
            }
            val itemBefore = initialState.items.single()
            assertEquals("9446375", itemBefore.station.stationId)
            assertFalse(itemBefore.isAlreadySaved)
            assertFalse(itemBefore.isFavorite)
            assertNull(itemBefore.savedSpotId)

            // Import adds station cleanly as a favorite
            vm.importStation(itemBefore.station)
            val afterImport = withTimeout(5_000) {
                vm.uiState.first { it.items.single().isAlreadySaved && it.items.single().isFavorite }
            }
            assertEquals("noaa-tide-9446375", afterImport.items.single().savedSpotId)

            // Unfavoriting keeps it saved in directory but allows re-favoriting directly
            repo.setFavorite("noaa-tide-9446375", false)
            val afterUnfav = withTimeout(5_000) {
                vm.uiState.first { it.items.single().isAlreadySaved && !it.items.single().isFavorite }
            }
            val nonFavItem = afterUnfav.items.single()
            assertEquals("noaa-tide-9446375", nonFavItem.savedSpotId)

            vm.addSavedToFavorites(nonFavItem.savedSpotId!!, nonFavItem.station.name)
            val afterRefav = withTimeout(5_000) {
                vm.uiState.first { it.items.single().isFavorite }
            }
            assertTrue(afterRefav.items.single().isFavorite)
            assertTrue(repo.getSpot("noaa-tide-9446375")?.isFavorite == true)
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }
}
