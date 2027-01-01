package com.nvgps.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.R
import com.nvgps.app.navigation.LaneGuide
import com.nvgps.app.navigation.RouteElevationProfile
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroSand
import com.nvgps.app.ui.theme.RetroTeal
import kotlin.math.roundToInt

/**
 * Gráfico del perfil de elevación de la ruta: área rellena, línea y marca
 * vertical de progreso cuando se conoce la distancia recorrida.
 */
@Composable
fun ElevationProfileChart(
    profile: RouteElevationProfile,
    progressMeters: Double? = null,
    modifier: Modifier = Modifier,
) {
    val points = profile.points
    if (points.size < 2) return
    val range = (profile.maxElevationMeters - profile.minElevationMeters).coerceAtLeast(1.0)
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
        ) {
            val width = size.width
            val height = size.height
            val total = profile.totalDistanceMeters.coerceAtLeast(1.0)
            val padTop = 6.dp.toPx()
            val padBottom = 4.dp.toPx()
            val plotHeight = (height - padTop - padBottom).coerceAtLeast(1f)
            fun xOf(distance: Double): Float =
                (distance / total).coerceIn(0.0, 1.0).toFloat() * width
            fun yOf(elevation: Double): Float =
                padTop + (1.0 - ((elevation - profile.minElevationMeters) / range)).toFloat() * plotHeight

            val line = Path()
            points.forEachIndexed { index, point ->
                val x = xOf(point.distanceMeters)
                val y = yOf(point.elevationMeters)
                if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            val area = Path().apply {
                addPath(line)
                lineTo(xOf(points.last().distanceMeters), height)
                lineTo(xOf(points.first().distanceMeters), height)
                close()
            }
            drawPath(
                path = area,
                brush = Brush.verticalGradient(
                    colors = listOf(RetroTeal.copy(alpha = 0.38f), RetroTeal.copy(alpha = 0.04f)),
                    startY = padTop,
                    endY = height,
                ),
            )
            drawPath(
                path = line,
                color = RetroTeal,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            progressMeters?.let { progress ->
                val x = xOf(progress)
                drawLine(
                    color = RetroCoral,
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1.5.dp.toPx(),
                )
                val elevation = elevationAtProgress(profile, progress)
                if (elevation != null) {
                    drawCircle(color = RetroCoral, radius = 3.5.dp.toPx(), center = Offset(x, yOf(elevation)))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.route_elevation_min_max,
                    formatElevationMeters(profile.minElevationMeters),
                    formatElevationMeters(profile.maxElevationMeters),
                ),
                color = RetroMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = stringResource(
                    R.string.route_elevation_gain,
                    formatElevationMeters(profile.gainMeters),
                    formatElevationMeters(profile.lossMeters),
                ),
                color = RetroMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun formatElevationMeters(meters: Double): String = "${meters.roundToInt()} m"

private fun elevationAtProgress(profile: RouteElevationProfile, progressMeters: Double): Double? {
    val points = profile.points
    if (points.isEmpty()) return null
    if (progressMeters <= points.first().distanceMeters) return points.first().elevationMeters
    if (progressMeters >= points.last().distanceMeters) return points.last().elevationMeters
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        if (progressMeters <= current.distanceMeters) {
            val span = current.distanceMeters - previous.distanceMeters
            if (span <= 0.0) return current.elevationMeters
            val fraction = (progressMeters - previous.distanceMeters) / span
            return previous.elevationMeters + (current.elevationMeters - previous.elevationMeters) * fraction
        }
    }
    return points.last().elevationMeters
}

private enum class JunctionDirection {
    STRAIGHT,
    LEFT,
    RIGHT,
    UTURN,
}

private fun junctionDirection(maneuverType: Int): JunctionDirection = when (maneuverType) {
    10, 11, 23 -> JunctionDirection.RIGHT
    14, 15, 24 -> JunctionDirection.LEFT
    12, 13 -> JunctionDirection.UTURN
    else -> JunctionDirection.STRAIGHT
}

/**
 * Vista de cruces compacta: muestra los carriles de la maniobra próxima o un
 * diagrama simple de la intersección con una flecha según el tipo de maniobra.
 */
@Composable
fun JunctionViewCard(
    laneGuide: LaneGuide?,
    maneuverType: Int,
    streetName: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RetroCream,
        border = BorderStroke(1.dp, RetroBorder),
        shadowElevation = 8.dp,
        modifier = modifier.widthIn(max = 320.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.nav_junction_title),
                    color = RetroMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                streetName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
                    Text(
                        text = name,
                        color = RetroInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            if (laneGuide != null && laneGuide.lanes.isNotEmpty()) {
                JunctionLaneRow(guide = laneGuide)
            } else {
                JunctionArrowDiagram(direction = junctionDirection(maneuverType))
            }
        }
    }
}

@Composable
private fun JunctionLaneRow(guide: LaneGuide) {
    val lanes = guide.lanes
    val count = lanes.size
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val laneWidth = if (count >= 6) 28.dp else 34.dp
        lanes.forEachIndexed { index, lane ->
            val recommended = index == guide.recommendedIndex
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (recommended) RetroTeal else RetroSand,
                border = if (recommended) null else BorderStroke(1.dp, RetroBorder),
                modifier = Modifier
                    .width(laneWidth)
                    .height(30.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val iconSize = when {
                        lane.arrows.size >= 3 -> 8.dp
                        lane.arrows.size == 2 -> 11.dp
                        else -> 17.dp
                    }
                    lane.arrows.forEach { direction ->
                        Icon(
                            painter = painterResource(laneArrowIconRes(direction)),
                            contentDescription = null,
                            tint = if (recommended) RetroOnAccent else RetroInk,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JunctionArrowDiagram(direction: JunctionDirection) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        val roadColor = RetroSand
        val lineColor = RetroMuted.copy(alpha = 0.55f)
        val arrowColor = RetroTeal
        val centerX = size.width / 2f
        val stemWidth = 26.dp.toPx()
        val roadStroke = Stroke(width = 1.dp.toPx())
        val arrowStroke = Stroke(
            width = 4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        // Vía principal horizontal y acceso vertical.
        drawRect(
            color = roadColor,
            topLeft = Offset(8.dp.toPx(), size.height / 2f - stemWidth / 2f),
            size = Size(size.width - 16.dp.toPx(), stemWidth),
        )
        drawRect(
            color = roadColor,
            topLeft = Offset(centerX - stemWidth / 2f, size.height / 2f),
            size = Size(stemWidth, size.height / 2f),
        )
        drawRect(
            color = lineColor,
            topLeft = Offset(8.dp.toPx(), size.height / 2f - stemWidth / 2f),
            size = Size(size.width - 16.dp.toPx(), stemWidth),
            style = roadStroke,
        )
        drawRect(
            color = lineColor,
            topLeft = Offset(centerX - stemWidth / 2f, size.height / 2f),
            size = Size(stemWidth, size.height / 2f),
            style = roadStroke,
        )
        val start = Offset(centerX, size.height - 8.dp.toPx())
        val center = Offset(centerX, size.height / 2f)
        val arrow = Path().apply {
            moveTo(start.x, start.y)
            when (direction) {
                JunctionDirection.STRAIGHT -> {
                    lineTo(centerX, 6.dp.toPx())
                }
                JunctionDirection.LEFT -> {
                    lineTo(center.x, center.y)
                    quadraticTo(center.x, center.y - 6.dp.toPx(), center.x - 10.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(centerX - 46.dp.toPx(), center.y - 6.dp.toPx())
                }
                JunctionDirection.RIGHT -> {
                    lineTo(center.x, center.y)
                    quadraticTo(center.x, center.y - 6.dp.toPx(), center.x + 10.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(centerX + 46.dp.toPx(), center.y - 6.dp.toPx())
                }
                JunctionDirection.UTURN -> {
                    lineTo(centerX, center.y)
                    cubicTo(
                        centerX - 34.dp.toPx(), center.y - 10.dp.toPx(),
                        centerX - 30.dp.toPx(), center.y + 24.dp.toPx(),
                        centerX, center.y + 24.dp.toPx(),
                    )
                }
            }
        }
        drawPath(path = arrow, color = arrowColor, style = arrowStroke)
        // Punta de flecha sencilla al final del trazado.
        val tip = when (direction) {
            JunctionDirection.STRAIGHT -> Offset(centerX, 6.dp.toPx())
            JunctionDirection.LEFT -> Offset(centerX - 46.dp.toPx(), center.y - 6.dp.toPx())
            JunctionDirection.RIGHT -> Offset(centerX + 46.dp.toPx(), center.y - 6.dp.toPx())
            JunctionDirection.UTURN -> Offset(centerX, center.y + 24.dp.toPx())
        }
        val head = 7.dp.toPx()
        val headPath = Path().apply {
            when (direction) {
                JunctionDirection.STRAIGHT -> {
                    moveTo(tip.x - head, tip.y + head)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x + head, tip.y + head)
                }
                JunctionDirection.LEFT -> {
                    moveTo(tip.x + head, tip.y - head)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x + head, tip.y + head)
                }
                JunctionDirection.RIGHT -> {
                    moveTo(tip.x - head, tip.y - head)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x - head, tip.y + head)
                }
                JunctionDirection.UTURN -> {
                    moveTo(tip.x - head, tip.y - head)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x + head, tip.y - head)
                }
            }
        }
        drawPath(path = headPath, color = arrowColor, style = arrowStroke)
    }
}
