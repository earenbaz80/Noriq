package com.nvgps.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.R
import com.nvgps.app.navigation.LaneGuide
import com.nvgps.app.navigation.NavigationGuidance
import com.nvgps.app.navigation.OsmLimitsState
import com.nvgps.app.navigation.TripStats
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.OverlayTextShadow
import com.nvgps.app.ui.theme.RetroMustard
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import kotlin.math.roundToInt

/**
 * Modo HUD: pantalla negra con textos grandes e invertidos en espejo para
 * reflejarlos en el parabrisas.
 */
@Composable
fun HudOverlay(
    speedKmh: Float,
    speedLimitKmh: Int?,
    metric: Boolean,
    guidance: NavigationGuidance?,
    destinationName: String,
    stats: TripStats,
    use24h: Boolean = true,
    limitsState: OsmLimitsState? = null,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    fun speedValue(valueKmh: Int): Int =
        if (metric) valueKmh else (valueKmh / 1.609344f).roundToInt()

    val speedUnit = if (metric) "km/h" else "mph"
    val speed = speedValue(speedKmh.roundToInt().coerceAtLeast(0))
    val mirrored = Modifier.graphicsLayer { scaleX = -1f }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(
            modifier = mirrored
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = destinationName,
                    color = RetroMustard,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = speed.toString(),
                        color = RetroCream,
                        fontSize = 118.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 118.sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.padding(bottom = 18.dp)) {
                        Text(
                            text = speedUnit,
                            color = RetroCream,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (speedLimitKmh != null) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(0.dp),
                                color = RetroMustard,
                            ) {
                                Text(
                                    text = speedValue(speedLimitKmh).toString(),
                                    color = RetroInk,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                if (guidance == null) {
                    Text(
                        text = stringResource(R.string.nav_preparing),
                        color = RetroCream,
                        fontSize = 26.sp,
                    )
                } else if (guidance.arrived) {
                    Text(
                        text = stringResource(R.string.nav_arrived_title),
                        color = RetroMustard,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = formatDistanceMeters(guidance.distanceToManeuverMeters),
                        color = RetroMustard,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = guidance.instruction,
                        color = RetroCream,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 36.sp,
                        maxLines = 3,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.hud_remaining_eta,
                            formatDuration(guidance.remainingDurationSeconds),
                            formatEta(guidance.remainingDurationSeconds, use24h),
                        ),
                        color = RetroCream,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    averageZoneWarningText(
                        active = guidance.averageZoneActive,
                        distanceMeters = guidance.averageZoneDistanceMeters,
                        speedLimitKmh = guidance.averageZoneSpeedLimitKmh,
                        metric = metric,
                    )?.let { zoneText ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = zoneText,
                            color = RetroMustard,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                    guidance.radarDistanceMeters?.let { distance ->
                        val radarLimit = guidance.radarSpeedLimitKmh
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = radarWarningText(
                                guidance.radarType,
                                distance,
                                radarLimit,
                                metric,
                            ),
                            color = Color(0xFFD6D6D5),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                    guidance.laneGuide?.let { guide ->
                        Spacer(Modifier.height(10.dp))
                        HudLaneArrows(guide = guide)
                    }
                    guidance.laneHint?.takeIf { it.isNotBlank() }?.let { hint ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = hint,
                            color = RetroCream,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                    guidance.signpost?.takeIf { it.isNotBlank() }?.let { sign ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = sign,
                            color = RetroCream,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val maxSpeed = stats.speedFor(metric)
                val altitude = stats.maxAltitudeMeters?.let { "${it.roundToInt()} m" } ?: "—"
                val slope = stats.slopePercent()?.let { "$it %" } ?: "—"
                Text(
                    text = stringResource(R.string.hud_stats_line, maxSpeed, speedUnit, altitude, slope),
                    color = RetroCream,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = destinationName,
                    color = RetroCream.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    maxLines = 1,
                )
                limitsState?.takeIf { it != OsmLimitsState.AVAILABLE }?.let { state ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (state == OsmLimitsState.LOADING) {
                                R.string.route_osm_limits_loading
                            } else {
                                R.string.route_osm_limits_unavailable
                            },
                        ),
                        color = RetroMustard,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(12.dp)
                .height(44.dp)
                .pressSink()
                .plainClickable(onClick = onExit)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.hud_exit),
                color = RetroCream,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = OverlayTextShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                ),
            )
        }
    }
}

/**
 * Flechas de carriles para el HUD: se dibujan dentro de la columna en espejo y
 * usan trazos grandes y colores de alto contraste sobre fondo negro. El carril
 * recomendado se marca con fondo mostaza.
 */
@Composable
private fun HudLaneArrows(
    guide: LaneGuide,
    modifier: Modifier = Modifier,
) {
    val lanes = guide.lanes
    if (lanes.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val count = lanes.size
        val gap = 6.dp
        val maxLaneWidth = (maxWidth - gap * (count - 1).coerceAtLeast(0)) / count.toFloat()
        val laneWidth = minOf(maxLaneWidth, 64.dp)
        val laneHeight = when {
            count >= 7 -> 46.dp
            count >= 5 -> 52.dp
            else -> 60.dp
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lanes.forEachIndexed { index, lane ->
                val recommended = index == guide.recommendedIndex
                val arrows = lane.arrows
                val iconSize = if (arrows.isEmpty()) {
                    24.dp
                } else {
                    val arrowsGap = 2.dp * (arrows.size - 1).coerceAtLeast(0)
                    minOf(
                        (laneWidth - 6.dp - arrowsGap) / arrows.size.toFloat(),
                        laneHeight - 8.dp,
                    ).coerceIn(8.dp, 34.dp)
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (recommended) RetroMustard else Color(0xFF141414),
                    border = if (recommended) null else BorderStroke(1.5.dp, RetroCream.copy(alpha = 0.70f)),
                    modifier = Modifier
                        .width(laneWidth)
                        .height(laneHeight),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (arrows.isEmpty()) {
                            Text(
                                text = "—",
                                color = if (recommended) RetroInk else RetroCream,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            arrows.forEach { direction ->
                                Icon(
                                    painter = painterResource(laneArrowIconRes(direction)),
                                    contentDescription = null,
                                    tint = if (recommended) RetroInk else RetroCream,
                                    modifier = Modifier.size(iconSize),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
