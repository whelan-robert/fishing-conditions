package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.fishingconditions.domain.model.DroppedPin
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.presentation.MapCameraTarget

@Composable
expect fun PlatformInteractiveMap(
    spots: List<SpotWithConditions>,
    focusedSpotId: String?,
    cameraTarget: MapCameraTarget?,
    droppedPin: DroppedPin? = null,
    showSeamarks: Boolean = true,
    onSelectSpot: (String) -> Unit,
    onDropPin: (Double, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
)
