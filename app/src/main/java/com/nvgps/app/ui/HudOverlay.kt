package com.nvgps.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.R
import com.nvgps.app.navigation.NavigationGuidance
import com.nvgps.app.navigation.TripStats
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMustard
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
                                shape = RoundedCornerShape(12.dp),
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
                    guidance.radarDistanceMeters?.let { distance ->
                        val radarLimit = guidance.radarSpeedLimitKmh
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (radarLimit != null && radarLimit > 0) {
                                stringResource(
                                    R.string.nav_radar,
                                    formatDistanceMeters(distance),
                                    formatSpeedLimit(radarLimit, metric),
                                )
                            } else {
                                stringResource(R.string.nav_radar_no_limit, formatDistanceMeters(distance))
                            },
                            color = RetroCoral,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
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
                Text(
                    text = stringResource(R.string.hud_stats_line, maxSpeed, speedUnit, altitude),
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
            }
        }

        Surface(
            onClick = onExit,
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF2A2A2A),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(12.dp),
        ) {
            Text(
                text = stringResource(R.string.hud_exit),
                color = RetroCream,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
