package org.fishingconditions.domain.engine

import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.SpotWithConditions
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

sealed interface MapPinItem {
    val latitude: Double
    val longitude: Double

    data class Single(
        val item: SpotWithConditions
    ) : MapPinItem {
        override val latitude: Double get() = item.spot.latitude
        override val longitude: Double get() = item.spot.longitude
    }

    data class Cluster(
        val id: String,
        val items: List<SpotWithConditions>,
        override val latitude: Double,
        override val longitude: Double,
        val minLatitude: Double,
        val maxLatitude: Double,
        val minLongitude: Double,
        val maxLongitude: Double,
        val bestRating: ConditionRating?,
        val hasFavorite: Boolean
    ) : MapPinItem {
        val count: Int get() = items.size
    }
}

data class ClusterZoomTarget(
    val centerLatitude: Double,
    val centerLongitude: Double,
    val targetZoom: Double,
    val latSpanDegrees: Double,
    val lonSpanDegrees: Double
)

object MapClusterEngine {
    const val DEFAULT_CLUSTER_RADIUS_PX: Double = 54.0
    const val DEFAULT_MAX_CLUSTER_ZOOM: Double = 10.5

    fun cluster(
        spots: List<SpotWithConditions>,
        zoom: Double,
        clusterRadiusPx: Double = DEFAULT_CLUSTER_RADIUS_PX,
        maxClusterZoom: Double = DEFAULT_MAX_CLUSTER_ZOOM,
        tileSize: Double = 256.0
    ): List<MapPinItem> {
        if (spots.isEmpty()) return emptyList()
        if (zoom >= maxClusterZoom) {
            return spots.map { MapPinItem.Single(it) }
        }

        val projected = spots.map { item ->
            val world = SlippyTileMath.latLonToWorldPixel(
                latitude = item.spot.latitude,
                longitude = item.spot.longitude,
                zoom = zoom,
                tileSize = tileSize
            )
            ProjectedSpot(item = item, px = world.x, py = world.y)
        }

        val used = BooleanArray(projected.size)
        val result = mutableListOf<MapPinItem>()

        for (i in projected.indices) {
            if (used[i]) continue
            used[i] = true
            val seed = projected[i]
            val group = mutableListOf(seed)

            for (j in i + 1 until projected.size) {
                if (used[j]) continue
                val candidate = projected[j]
                if (hypot(candidate.px - seed.px, candidate.py - seed.py) <= clusterRadiusPx) {
                    used[j] = true
                    group.add(candidate)
                }
            }

            if (group.size == 1) {
                result.add(MapPinItem.Single(seed.item))
            } else {
                val items = group.map { it.item }
                val minLat = items.minOf { it.spot.latitude }
                val maxLat = items.maxOf { it.spot.latitude }
                val minLon = items.minOf { it.spot.longitude }
                val maxLon = items.maxOf { it.spot.longitude }
                val avgLat = items.sumOf { it.spot.latitude } / items.size
                val avgLon = items.sumOf { it.spot.longitude } / items.size
                val bestRating = items.mapNotNull { it.snapshot?.assessment?.rating }.minByOrNull { ratingRank(it) }
                val hasFavorite = items.any { it.spot.isFavorite }
                val clusterId = items.joinToString(separator = "|") { it.spot.id }
                result.add(
                    MapPinItem.Cluster(
                        id = "cluster:$clusterId",
                        items = items,
                        latitude = avgLat,
                        longitude = avgLon,
                        minLatitude = minLat,
                        maxLatitude = maxLat,
                        minLongitude = minLon,
                        maxLongitude = maxLon,
                        bestRating = bestRating,
                        hasFavorite = hasFavorite
                    )
                )
            }
        }

        return result
    }

    fun zoomTargetForCluster(
        cluster: MapPinItem.Cluster,
        currentZoom: Double,
        maxZoom: Double = 15.0
    ): ClusterZoomTarget {
        val rawLatSpan = (cluster.maxLatitude - cluster.minLatitude) * 1.45
        val rawLonSpan = (cluster.maxLongitude - cluster.minLongitude) * 1.45
        val latSpan = max(rawLatSpan, 0.08)
        val lonSpan = max(rawLonSpan, 0.08)
        val desiredZoom = min(maxZoom, max(currentZoom + 2.2, DEFAULT_MAX_CLUSTER_ZOOM + 0.5))
        return ClusterZoomTarget(
            centerLatitude = (cluster.minLatitude + cluster.maxLatitude) / 2.0,
            centerLongitude = (cluster.minLongitude + cluster.maxLongitude) / 2.0,
            targetZoom = desiredZoom,
            latSpanDegrees = latSpan,
            lonSpanDegrees = lonSpan
        )
    }

    private data class ProjectedSpot(
        val item: SpotWithConditions,
        val px: Double,
        val py: Double
    )

    private fun ratingRank(rating: ConditionRating): Int = when (rating) {
        ConditionRating.GOOD -> 0
        ConditionRating.FAIR -> 1
        ConditionRating.POOR -> 2
    }
}
