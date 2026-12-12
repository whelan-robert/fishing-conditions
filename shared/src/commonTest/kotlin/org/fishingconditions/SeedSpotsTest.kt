package org.fishingconditions

import org.fishingconditions.data.local.SeedSpots
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.SpotFilterMode
import org.fishingconditions.presentation.SpotListUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SeedSpotsTest {

    @Test
    fun catalogHasExpandedPugetSoundAndUniqueIds() {
        val spots = SeedSpots.defaults
        assertTrue(spots.size >= 30, "Expected at least 30 curated spots, got ${spots.size}")
        assertEquals(spots.size, spots.map { it.id }.distinct().size, "Spot IDs must be unique")

        val puget = spots.filter { it.region == "Puget Sound" }
        assertTrue(puget.size >= 15, "Expected at least 15 Puget Sound spots, got ${puget.size}")
        assertTrue(puget.all { !it.noaaTideStationId.isNullOrBlank() })

        val favorites = spots.filter { it.isFavorite }
        assertTrue(favorites.size >= 5, "Expected at least 5 default favorite spots")

        val rivers = spots.filter { it.waterType == WaterType.RIVER }
        assertTrue(rivers.all { !it.usgsSiteId.isNullOrBlank() })
    }

    @Test
    fun defaultUiStateStartsOnFavoritesFilter() {
        val initial = SpotListUiState()
        assertEquals(SpotFilterMode.FAVORITES, initial.filterMode)
    }
}
