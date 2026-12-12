package org.fishingconditions.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fishingconditions.domain.engine.ChartScrubMath
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.HourlyWeatherPoint
import org.fishingconditions.domain.model.RiverReading
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.TidePoint
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.WindUnit
import org.fishingconditions.ui.theme.MaritimeColors
import org.fishingconditions.ui.theme.ratingColors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun RatingBadge(
    rating: ConditionRating,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = ratingColors(rating)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = rating.label.uppercase(),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Displays wind flow direction: meteorological windDirectionDeg is where wind comes FROM,
 * so rotating the up-pointing arrow by (deg + 180) shows where the wind blows TOWARD.
 */
@Composable
fun WindFlowArrow(
    windFromDeg: Int,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Icon(
        imageVector = Icons.Rounded.Navigation,
        contentDescription = "Wind direction ${UnitFormatter.compassCardinal(windFromDeg)}",
        tint = tint,
        modifier = modifier
            .size(18.dp)
            .rotate(((windFromDeg + 180) % 360).toFloat())
    )
}

@Composable
fun CurrentFlowArrow(
    towardDeg: Int,
    modifier: Modifier = Modifier,
    tint: Color = MaritimeColors.TideBlue
) {
    Icon(
        imageVector = Icons.Rounded.Navigation,
        contentDescription = "Current direction ${UnitFormatter.compassCardinal(towardDeg)}",
        tint = tint,
        modifier = modifier
            .size(18.dp)
            .rotate((towardDeg % 360).toFloat())
    )
}

@Composable
private fun ChartYAxisLabels(
    top: String,
    mid: String,
    bottom: String,
    height: Dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(height)
            .widthIn(min = 38.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = horizontalAlignment
    ) {
        Text(
            text = top,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = mid,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = bottom,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun DrawScope.drawHorizontalGridlines(gridColor: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
    listOf(0f, size.height * 0.5f, size.height).forEach { y ->
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.2f,
            pathEffect = dash
        )
    }
}

@Composable
private fun Modifier.chartScrubPointer(
    key: Any?,
    currentScrubFraction: Float?,
    onScrubFractionChange: (Float?) -> Unit
): Modifier {
    val latestOnChange by rememberUpdatedState(onScrubFractionChange)
    val latestFraction by rememberUpdatedState(currentScrubFraction)
    return this
        .pointerInput(key) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    when (event.type) {
                        PointerEventType.Move -> {
                            val change = event.changes.firstOrNull()
                            if (change != null && change.type == PointerType.Mouse && size.width > 0) {
                                latestOnChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        PointerEventType.Exit -> latestOnChange(null)
                    }
                }
            }
        }
        .pointerInput(key) {
            detectHorizontalDragGestures(
                onDragStart = { offset ->
                    if (size.width > 0) {
                        latestOnChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        latestOnChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                },
                onDragEnd = { latestOnChange(null) },
                onDragCancel = { latestOnChange(null) }
            )
        }
        .pointerInput(key) {
            detectTapGestures(
                onTap = { offset ->
                    if (size.width > 0) {
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val existing = latestFraction
                        if (existing != null && abs(existing - frac) < 0.04f) {
                            latestOnChange(null)
                        } else {
                            latestOnChange(frac)
                        }
                    }
                }
            )
        }
}

private fun DrawScope.drawScrubCrosshair(
    x: Float,
    markerYs: List<Pair<Float, Color>>,
    crosshairColor: Color
) {
    drawLine(
        color = crosshairColor,
        start = Offset(x, 0f),
        end = Offset(x, size.height),
        strokeWidth = 2.5f
    )
    markerYs.forEach { (y, color) ->
        drawCircle(color = Color.White, radius = 8f, center = Offset(x, y))
        drawCircle(color = color, radius = 5f, center = Offset(x, y))
    }
}

@Composable
private fun ChartScrubHeader(
    scrubText: String?,
    defaultLeft: String,
    defaultRight: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (scrubText != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = scrubText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = defaultLeft,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = defaultRight,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun TideCurveChart(
    points: List<TidePoint>,
    extremes: List<TideExtreme>,
    nowEpochMs: Long,
    dayStartEpochMs: Long,
    dayEndEpochMs: Long,
    heightUnit: HeightUnit,
    timeZoneId: String = "America/Los_Angeles",
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return

    val minH = floor(min(-2.0, points.minOf { it.heightFt } - 0.5))
    val maxH = ceil(max(8.0, points.maxOf { it.heightFt } + 0.5))
    val midH = (minH + maxH) / 2.0
    val rangeH = (maxH - minH).coerceAtLeast(1.0)
    val spanMs = (dayEndEpochMs - dayStartEpochMs).coerceAtLeast(1L)

    var scrubFraction by remember(dayStartEpochMs, points) { mutableStateOf<Float?>(null) }
    val scrubbed = scrubFraction?.let {
        ChartScrubMath.findNearestByEpoch(points, it, dayStartEpochMs, dayEndEpochMs) { p -> p.epochMs }
    }
    val scrubText = scrubbed?.let { pt ->
        "${UnitFormatter.formatLocalTime(pt.epochMs, timeZoneId)} • ${UnitFormatter.formatHeight(pt.heightFt, heightUnit)}"
    }

    val lineColor = MaritimeColors.TideBlue
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val nowColor = MaritimeColors.WarningCoral
    val chartHeight = 160.dp

    Column(modifier = modifier.fillMaxWidth()) {
        ChartScrubHeader(
            scrubText = scrubText,
            defaultLeft = "Drag or hover to inspect",
            defaultRight = "MLLW"
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ChartYAxisLabels(
                top = UnitFormatter.formatHeight(maxH, heightUnit, decimals = 0),
                mid = UnitFormatter.formatHeight(midH, heightUnit, decimals = 0),
                bottom = UnitFormatter.formatHeight(minH, heightUnit, decimals = 0),
                height = chartHeight
            )
            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(vertical = 4.dp)
                        .chartScrubPointer(dayStartEpochMs to points.size, scrubFraction) { scrubFraction = it }
                ) {
                    val w = size.width
                    val h = size.height

                    fun xFor(epochMs: Long): Float =
                        ((epochMs - dayStartEpochMs).toDouble() / spanMs.toDouble() * w).toFloat().coerceIn(0f, w)

                    fun yFor(heightFt: Double): Float =
                        (h - ((heightFt - minH) / rangeH * h)).toFloat().coerceIn(0f, h)

                    drawHorizontalGridlines(gridColor)

                    val zeroY = yFor(0.0)
                    drawLine(
                        color = zeroLineColor,
                        start = Offset(0f, zeroY),
                        end = Offset(w, zeroY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )

                    val coords = points.map { Offset(xFor(it.epochMs), yFor(it.heightFt)) }
                    val linePath = buildSmoothPath(coords, h)

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    extremes.filter { it.epochMs in dayStartEpochMs..dayEndEpochMs }.forEach { ex ->
                        val cx = xFor(ex.epochMs)
                        val cy = yFor(ex.heightFt)
                        drawCircle(
                            color = if (ex.isHigh) MaritimeColors.MarineTeal else MaritimeColors.FairAmber,
                            radius = 7f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3f,
                            center = Offset(cx, cy)
                        )
                    }

                    if (nowEpochMs in dayStartEpochMs..dayEndEpochMs) {
                        val nx = xFor(nowEpochMs)
                        drawLine(
                            color = nowColor,
                            start = Offset(nx, 0f),
                            end = Offset(nx, h),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    scrubbed?.let { pt ->
                        drawScrubCrosshair(
                            x = xFor(pt.epochMs),
                            markerYs = listOf(yFor(pt.heightFt) to lineColor),
                            crosshairColor = crosshairColor
                        )
                    }
                }
                HourlyAxisLabels()
            }
        }
    }
}

@Composable
fun RiverHydrographChart(
    history: List<RiverReading>,
    minTargetCfs: Double?,
    maxTargetCfs: Double?,
    heightUnit: HeightUnit = HeightUnit.FEET,
    timeZoneId: String = "America/Los_Angeles",
    modifier: Modifier = Modifier
) {
    val cfsReadings = history.filter { it.dischargeCfs != null }
    val cfsPoints = cfsReadings.map { it.epochMs to it.dischargeCfs!! }
    if (cfsPoints.size < 2) return

    val minEpoch = cfsPoints.first().first
    val maxEpoch = cfsPoints.last().first
    val spanMs = (maxEpoch - minEpoch).coerceAtLeast(1L)

    val rawMin = cfsPoints.minOf { it.second }
    val rawMax = cfsPoints.maxOf { it.second }
    val chartMin = floor(min(rawMin, minTargetCfs ?: rawMin) * 0.85)
    val chartMax = ceil(max(rawMax, maxTargetCfs ?: rawMax) * 1.15)
    val chartMid = (chartMin + chartMax) / 2.0
    val range = (chartMax - chartMin).coerceAtLeast(1.0)

    var scrubFraction by remember(history) { mutableStateOf<Float?>(null) }
    val scrubbed = scrubFraction?.let {
        ChartScrubMath.findNearestByEpoch(cfsReadings, it, minEpoch, maxEpoch) { r -> r.epochMs }
    }
    val scrubText = scrubbed?.let { r ->
        val dayTime = "${UnitFormatter.formatDayLabel(r.epochMs, timeZoneId)} ${UnitFormatter.formatLocalTime(r.epochMs, timeZoneId)}"
        val flow = UnitFormatter.formatCfs(r.dischargeCfs!!)
        val gage = r.gageHeightFt?.let { " • ${UnitFormatter.formatHeight(it, heightUnit, decimals = 2)}" }.orEmpty()
        "$dayTime • $flow$gage"
    }

    val lineColor = MaritimeColors.RiverTeal
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val chartHeight = 140.dp

    Column(modifier = modifier.fillMaxWidth()) {
        ChartScrubHeader(
            scrubText = scrubText,
            defaultLeft = "Drag or hover to inspect",
            defaultRight = "CFS"
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ChartYAxisLabels(
                top = "${chartMax.roundToInt()}",
                mid = "${chartMid.roundToInt()}",
                bottom = "${chartMin.roundToInt()}",
                height = chartHeight
            )
            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(vertical = 4.dp)
                        .chartScrubPointer(history.size to minEpoch, scrubFraction) { scrubFraction = it }
                ) {
                val w = size.width
                val h = size.height

                fun xFor(t: Long) = ((t - minEpoch).toDouble() / spanMs.toDouble() * w).toFloat().coerceIn(0f, w)
                fun yFor(cfs: Double) = (h - ((cfs - chartMin) / range * h)).toFloat().coerceIn(0f, h)

                drawHorizontalGridlines(gridColor)

                maxTargetCfs?.let { targetMax ->
                    val y = yFor(targetMax)
                    drawLine(
                        color = MaritimeColors.PoorRed.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }
                minTargetCfs?.let { targetMin ->
                    val y = yFor(targetMin)
                    drawLine(
                        color = MaritimeColors.FairAmber.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }

                val coords = cfsPoints.map { (t, cfs) -> Offset(xFor(t), yFor(cfs)) }
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }

                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.25f), lineColor.copy(alpha = 0.02f))
                    )
                )
                drawPath(path = path, color = lineColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round))

                val last = coords.last()
                drawCircle(color = lineColor, radius = 7f, center = last)
                drawCircle(color = Color.White, radius = 3f, center = last)

                scrubbed?.let { pt ->
                    drawScrubCrosshair(
                        x = xFor(pt.epochMs),
                        markerYs = listOf(yFor(pt.dischargeCfs!!) to lineColor),
                        crosshairColor = crosshairColor
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("48h ago", "24h ago", "Now").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    }
}

private fun buildSmoothPath(coords: List<Offset>, maxHeight: Float): Path = Path().apply {
    if (coords.isEmpty()) return@apply
    moveTo(coords.first().x, coords.first().y)
    for (i in 0 until coords.lastIndex) {
        val p0 = coords[(i - 1).coerceAtLeast(0)]
        val p1 = coords[i]
        val p2 = coords[i + 1]
        val p3 = coords[(i + 2).coerceAtMost(coords.lastIndex)]
        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = (p1.y + (p2.y - p0.y) / 6f).coerceIn(0f, maxHeight)
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = (p2.y - (p3.y - p1.y) / 6f).coerceIn(0f, maxHeight)
        cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }
}

@Composable
fun TemperatureHourlyChart(
    hours: List<HourlyWeatherPoint>,
    tempUnit: TempUnit,
    nowEpochMs: Long,
    dayStartEpochMs: Long,
    dayEndEpochMs: Long,
    timeZoneId: String = "America/Los_Angeles",
    modifier: Modifier = Modifier
) {
    if (hours.size < 2) return

    val airValues = hours.map { UnitFormatter.convertTemp(it.tempF, tempUnit) }
    val feelsValues = hours.map { UnitFormatter.convertTemp(it.feelsLikeF, tempUnit) }
    val rawMin = min(airValues.min(), feelsValues.min())
    val rawMax = max(airValues.max(), feelsValues.max())

    val axisMin = (floor((rawMin - 2.0) / 2.0) * 2.0)
    val axisMax = max(axisMin + 6.0, ceil((rawMax + 2.0) / 2.0) * 2.0)
    val axisMid = (axisMin + axisMax) / 2.0
    val range = (axisMax - axisMin).coerceAtLeast(1.0)
    val spanMs = (dayEndEpochMs - dayStartEpochMs).coerceAtLeast(1L)

    var scrubFraction by remember(dayStartEpochMs, hours) { mutableStateOf<Float?>(null) }
    val scrubbed = scrubFraction?.let {
        ChartScrubMath.findNearestByEpoch(hours, it, dayStartEpochMs, dayEndEpochMs) { h -> h.epochMs }
    }
    val scrubText = scrubbed?.let { pt ->
        "${UnitFormatter.formatLocalTime(pt.epochMs, timeZoneId)} • Air ${UnitFormatter.formatTemp(pt.tempF, tempUnit)} • Feels ${UnitFormatter.formatTemp(pt.feelsLikeF, tempUnit)}"
    }

    val highF = hours.maxOf { it.tempF }
    val lowF = hours.minOf { it.tempF }
    val airColor = MaritimeColors.FairAmber
    val feelsColor = MaritimeColors.TideBlue
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val nowColor = MaritimeColors.WarningCoral
    val chartHeight = 120.dp

    Column(modifier = modifier.fillMaxWidth()) {
        ChartScrubHeader(
            scrubText = scrubText,
            defaultLeft = "High ${UnitFormatter.formatTemp(highF, tempUnit)} • Low ${UnitFormatter.formatTemp(lowF, tempUnit)}",
            defaultRight = "— Air   -- Feels like"
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ChartYAxisLabels(
                top = "${axisMax.roundToInt()}${tempUnit.label}",
                mid = "${axisMid.roundToInt()}${tempUnit.label}",
                bottom = "${axisMin.roundToInt()}${tempUnit.label}",
                height = chartHeight
            )
            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(vertical = 4.dp)
                        .chartScrubPointer(dayStartEpochMs to hours.size, scrubFraction) { scrubFraction = it }
                ) {
                    val w = size.width
                    val h = size.height

                    fun xFor(t: Long) = ((t - dayStartEpochMs).toDouble() / spanMs.toDouble() * w).toFloat().coerceIn(0f, w)
                    fun yFor(tempDisp: Double) = (h - ((tempDisp - axisMin) / range * h)).toFloat().coerceIn(0f, h)

                    drawHorizontalGridlines(gridColor)

                    val airCoords = hours.mapIndexed { idx, pt -> Offset(xFor(pt.epochMs), yFor(airValues[idx])) }
                    val feelsCoords = hours.mapIndexed { idx, pt -> Offset(xFor(pt.epochMs), yFor(feelsValues[idx])) }

                    val airPath = buildSmoothPath(airCoords, h)
                    val fillPath = Path().apply {
                        addPath(airPath)
                        lineTo(airCoords.last().x, h)
                        lineTo(airCoords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(airColor.copy(alpha = 0.25f), airColor.copy(alpha = 0.02f))
                        )
                    )
                    drawPath(
                        path = buildSmoothPath(feelsCoords, h),
                        color = feelsColor.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 3f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    )
                    drawPath(
                        path = airPath,
                        color = airColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )

                    if (nowEpochMs in dayStartEpochMs..dayEndEpochMs) {
                        val nx = xFor(nowEpochMs)
                        drawLine(
                            color = nowColor,
                            start = Offset(nx, 0f),
                            end = Offset(nx, h),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    scrubbed?.let { pt ->
                        val airDisp = UnitFormatter.convertTemp(pt.tempF, tempUnit)
                        val feelsDisp = UnitFormatter.convertTemp(pt.feelsLikeF, tempUnit)
                        drawScrubCrosshair(
                            x = xFor(pt.epochMs),
                            markerYs = listOf(yFor(airDisp) to airColor, yFor(feelsDisp) to feelsColor),
                            crosshairColor = crosshairColor
                        )
                    }
                }
                HourlyAxisLabels()
            }
        }
    }
}

@Composable
fun RainHourlyChart(
    hours: List<HourlyWeatherPoint>,
    heightUnit: HeightUnit,
    nowEpochMs: Long,
    dayStartEpochMs: Long,
    dayEndEpochMs: Long,
    timeZoneId: String = "America/Los_Angeles",
    modifier: Modifier = Modifier
) {
    if (hours.size < 2) return

    val spanMs = (dayEndEpochMs - dayStartEpochMs).coerceAtLeast(1L)
    val peakProb = hours.maxOf { it.precipProbPct }
    val peakRainIn = max(0.20, hours.maxOf { it.precipInches })
    val totalRainIn = hours.sumOf { it.precipInches }

    var scrubFraction by remember(dayStartEpochMs, hours) { mutableStateOf<Float?>(null) }
    val scrubbed = scrubFraction?.let {
        ChartScrubMath.findNearestByEpoch(hours, it, dayStartEpochMs, dayEndEpochMs) { h -> h.epochMs }
    }
    val scrubText = scrubbed?.let { pt ->
        "${UnitFormatter.formatLocalTime(pt.epochMs, timeZoneId)} • ${pt.precipProbPct}% chance • ${UnitFormatter.formatPrecip(pt.precipInches, heightUnit)}/hr"
    }

    val rightTopLabel = if (heightUnit == HeightUnit.FEET) {
        "${UnitFormatter.formatDecimal(peakRainIn, 2)}\""
    } else {
        "${UnitFormatter.formatDecimal(peakRainIn * 25.4, 1)}mm"
    }
    val rightMidLabel = if (heightUnit == HeightUnit.FEET) {
        "${UnitFormatter.formatDecimal(peakRainIn / 2.0, 2)}\""
    } else {
        "${UnitFormatter.formatDecimal(peakRainIn * 12.7, 1)}mm"
    }
    val rightBotLabel = if (heightUnit == HeightUnit.FEET) "0\"" else "0mm"

    val probColor = Color(0xFF6366F1)
    val barColor = Color(0xFF38BDF8)
    val nowColor = MaritimeColors.WarningCoral
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val chartHeight = 115.dp

    Column(modifier = modifier.fillMaxWidth()) {
        ChartScrubHeader(
            scrubText = scrubText,
            defaultLeft = "Peak $peakProb% • Total ${UnitFormatter.formatPrecip(totalRainIn, heightUnit)}",
            defaultRight = "— Chance   ▌ Rain/hr"
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ChartYAxisLabels(
                top = "100%",
                mid = "50%",
                bottom = "0%",
                height = chartHeight,
                horizontalAlignment = Alignment.End
            )
            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(vertical = 4.dp)
                        .chartScrubPointer(dayStartEpochMs to hours.size, scrubFraction) { scrubFraction = it }
                ) {
                    val w = size.width
                    val h = size.height

                    fun xFor(t: Long) = ((t - dayStartEpochMs).toDouble() / spanMs.toDouble() * w).toFloat().coerceIn(0f, w)
                    fun yProb(pct: Int) = (h - (pct.coerceIn(0, 100) / 100f * h)).coerceIn(0f, h)

                    drawHorizontalGridlines(gridColor)

                    val barW = (w / 24f * 0.55f).coerceIn(6f, 18f)
                    hours.forEach { pt ->
                        if (pt.precipInches > 0.0) {
                            val bx = xFor(pt.epochMs)
                            val bh = ((pt.precipInches / peakRainIn) * h).toFloat().coerceIn(4f, h)
                            drawRoundRect(
                                color = barColor.copy(alpha = 0.55f),
                                topLeft = Offset((bx - barW / 2f).coerceIn(0f, w - barW), h - bh),
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }

                    val probCoords = hours.map { Offset(xFor(it.epochMs), yProb(it.precipProbPct)) }
                    val probPath = buildSmoothPath(probCoords, h)
                    drawPath(
                        path = probPath,
                        color = probColor,
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                    hours.forEachIndexed { idx, pt ->
                        if (pt.precipProbPct >= 20) {
                            drawCircle(color = probColor, radius = 4.5f, center = probCoords[idx])
                        }
                    }

                    if (nowEpochMs in dayStartEpochMs..dayEndEpochMs) {
                        val nx = xFor(nowEpochMs)
                        drawLine(
                            color = nowColor,
                            start = Offset(nx, 0f),
                            end = Offset(nx, h),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    scrubbed?.let { pt ->
                        drawScrubCrosshair(
                            x = xFor(pt.epochMs),
                            markerYs = listOf(yProb(pt.precipProbPct) to probColor),
                            crosshairColor = crosshairColor
                        )
                    }
                }
                HourlyAxisLabels()
            }
            ChartYAxisLabels(
                top = rightTopLabel,
                mid = rightMidLabel,
                bottom = rightBotLabel,
                height = chartHeight,
                horizontalAlignment = Alignment.Start
            )
        }
    }
}

@Composable
fun WindHourlyChart(
    hours: List<HourlyWeatherPoint>,
    maxWindKnots: Double,
    windUnit: WindUnit,
    nowEpochMs: Long,
    dayStartEpochMs: Long,
    dayEndEpochMs: Long,
    timeZoneId: String = "America/Los_Angeles",
    modifier: Modifier = Modifier
) {
    if (hours.size < 2) return

    val limitDisp = UnitFormatter.convertWind(maxWindKnots, windUnit)
    val windDisp = hours.map { UnitFormatter.convertWind(it.windKnots, windUnit) }
    val gustDisp = hours.map { UnitFormatter.convertWind(it.windGustKnots, windUnit) }
    val rawMax = max(limitDisp * 1.15, max(windDisp.max(), gustDisp.max()) + 2.0)
    val axisMax = max(10.0, ceil(rawMax / 5.0) * 5.0)
    val axisMid = axisMax / 2.0
    val spanMs = (dayEndEpochMs - dayStartEpochMs).coerceAtLeast(1L)

    var scrubFraction by remember(dayStartEpochMs, hours) { mutableStateOf<Float?>(null) }
    val scrubbed = scrubFraction?.let {
        ChartScrubMath.findNearestByEpoch(hours, it, dayStartEpochMs, dayEndEpochMs) { h -> h.epochMs }
    }
    val scrubText = scrubbed?.let { pt ->
        "${UnitFormatter.formatLocalTime(pt.epochMs, timeZoneId)} • Wind ${UnitFormatter.formatWind(pt.windKnots, windUnit)} (G ${UnitFormatter.formatWind(pt.windGustKnots, windUnit)}) ${UnitFormatter.compassCardinal(pt.windDirectionDeg)}"
    }

    val windColor = MaritimeColors.MarineTeal
    val gustColor = MaritimeColors.FairAmber
    val limitColor = MaritimeColors.PoorRed.copy(alpha = 0.65f)
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val nowColor = MaritimeColors.WarningCoral
    val chartHeight = 110.dp

    Column(modifier = modifier.fillMaxWidth()) {
        ChartScrubHeader(
            scrubText = scrubText,
            defaultLeft = "Limit ${UnitFormatter.formatWind(maxWindKnots, windUnit)}",
            defaultRight = "— Wind   -- Gusts"
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ChartYAxisLabels(
                top = "${axisMax.roundToInt()} ${windUnit.label}",
                mid = "${axisMid.roundToInt()} ${windUnit.label}",
                bottom = "0 ${windUnit.label}",
                height = chartHeight
            )
            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(vertical = 4.dp)
                        .chartScrubPointer(dayStartEpochMs to hours.size, scrubFraction) { scrubFraction = it }
                ) {
                    val w = size.width
                    val h = size.height

                    fun xFor(t: Long) = ((t - dayStartEpochMs).toDouble() / spanMs.toDouble() * w).toFloat().coerceIn(0f, w)
                    fun yFor(spd: Double) = (h - (spd / axisMax * h)).toFloat().coerceIn(0f, h)

                    drawHorizontalGridlines(gridColor)

                    val limitY = yFor(limitDisp)
                    drawLine(
                        color = limitColor,
                        start = Offset(0f, limitY),
                        end = Offset(w, limitY),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )

                    val windCoords = hours.mapIndexed { idx, pt -> Offset(xFor(pt.epochMs), yFor(windDisp[idx])) }
                    val gustCoords = hours.mapIndexed { idx, pt -> Offset(xFor(pt.epochMs), yFor(gustDisp[idx])) }
                    val windPath = buildSmoothPath(windCoords, h)

                    val fill = Path().apply {
                        addPath(windPath)
                        lineTo(windCoords.last().x, h)
                        lineTo(windCoords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fill,
                        brush = Brush.verticalGradient(
                            colors = listOf(windColor.copy(alpha = 0.25f), windColor.copy(alpha = 0.02f))
                        )
                    )
                    drawPath(
                        path = buildSmoothPath(gustCoords, h),
                        color = gustColor.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 3f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    )
                    drawPath(
                        path = windPath,
                        color = windColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )

                    if (nowEpochMs in dayStartEpochMs..dayEndEpochMs) {
                        val nx = xFor(nowEpochMs)
                        drawLine(
                            color = nowColor,
                            start = Offset(nx, 0f),
                            end = Offset(nx, h),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    scrubbed?.let { pt ->
                        val windVal = UnitFormatter.convertWind(pt.windKnots, windUnit)
                        val gustVal = UnitFormatter.convertWind(pt.windGustKnots, windUnit)
                        drawScrubCrosshair(
                            x = xFor(pt.epochMs),
                            markerYs = listOf(yFor(windVal) to windColor, yFor(gustVal) to gustColor),
                            crosshairColor = crosshairColor
                        )
                    }
                }
                HourlyAxisLabels()
            }
        }
    }
}

@Composable
private fun HourlyAxisLabels() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        listOf("12a", "6a", "12p", "6p", "12a").forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
