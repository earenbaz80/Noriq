package com.nvgps.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.navigation.ModeEstimate
import com.nvgps.app.navigation.TransitDeparture
import com.nvgps.app.navigation.TransitItinerary
import com.nvgps.app.navigation.TransitLeg
import com.nvgps.app.navigation.TransitStopRef
import com.nvgps.app.navigation.TransitStopUiState
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroTealSoft
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal fun formatTransitClock(epochMillis: Long, use24h: Boolean): String {
    val pattern = if (use24h) "HH:mm" else "h:mm a"
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}

private fun profileIconRes(key: String): Int = when (key) {
    AppSettings.PROFILE_MOTORCYCLE -> R.drawable.ic_profile_motorcycle
    AppSettings.PROFILE_BICYCLE -> R.drawable.ic_profile_bicycle
    AppSettings.PROFILE_PEDESTRIAN -> R.drawable.ic_profile_pedestrian
    AppSettings.PROFILE_HIKING -> R.drawable.ic_profile_hiking
    AppSettings.PROFILE_TRANSIT -> R.drawable.ic_profile_transit
    else -> R.drawable.ic_profile_car
}

private fun profileLabelRes(key: String): Int = when (key) {
    AppSettings.PROFILE_MOTORCYCLE -> R.string.profile_motorcycle
    AppSettings.PROFILE_BICYCLE -> R.string.profile_bicycle
    AppSettings.PROFILE_PEDESTRIAN -> R.string.profile_pedestrian
    AppSettings.PROFILE_HIKING -> R.string.profile_hiking
    AppSettings.PROFILE_TRANSIT -> R.string.profile_transit
    else -> R.string.profile_car
}

@Composable
internal fun transitConnectionsLabel(connections: Int): String = when {
    connections <= 0 -> stringResource(R.string.route_transit_direct)
    connections == 1 -> stringResource(R.string.route_transit_one_connection)
    else -> stringResource(R.string.route_transit_connections, connections)
}

internal fun transitModeIcon(mode: String): Int = when (mode.uppercase(Locale.US)) {
    "WALK" -> R.drawable.ic_profile_pedestrian
    "BIKE", "BICYCLE" -> R.drawable.ic_profile_bicycle
    else -> R.drawable.ic_profile_transit
}

@Composable
internal fun transitModeLabel(mode: String): String {
    val res = when (mode.uppercase(Locale.US)) {
        "WALK" -> R.string.transit_mode_walk
        "BIKE", "BICYCLE" -> R.string.transit_mode_bike
        "BUS", "COACH", "TROLLEYBUS" -> R.string.transit_mode_bus
        "TRAM", "LIGHT_RAIL" -> R.string.transit_mode_tram
        "SUBWAY", "METRO", "MONORAIL", "FUNICULAR" -> R.string.transit_mode_metro
        "FERRY", "FERRY_SERVICE" -> R.string.transit_mode_ferry
        "RAIL", "HIGHSPEED_RAIL", "LONG_DISTANCE", "NIGHT_RAIL", "REGIONAL_RAIL",
        "REGIONAL_FAST_RAIL", "SUBURBAN",
        -> R.string.transit_mode_train
        else -> R.string.transit_mode_other
    }
    return stringResource(res)
}

internal fun transitLineColor(hex: String?): Color {
    val clean = hex?.trim()?.removePrefix("#")
        ?.takeIf { value ->
            value.length == 6 && value.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        } ?: return RetroTeal
    val value = clean.toLong(16)
    return Color((0xFF000000L or value).toInt())
}

private fun transitLineTextColor(background: Color): Color {
    val luminance = 0.299f * background.red +
        0.587f * background.green +
        0.114f * background.blue
    return if (luminance > 0.62f) RetroInk else Color.White
}

@Composable
internal fun TransitLineBadge(
    text: String,
    colorHex: String?,
    mode: String,
    modifier: Modifier = Modifier,
) {
    val background = transitLineColor(colorHex)
    val foreground = transitLineTextColor(background)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = background,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .widthIn(max = 124.dp)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Icon(
                painter = painterResource(transitModeIcon(mode)),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = text,
                color = foreground,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Fila de modos: solo icono, tiempo estimado y conexiones del transporte público. */
@Composable
internal fun TransportModeRow(
    profile: String,
    estimates: Map<String, ModeEstimate>,
    currentDurationSeconds: Double?,
    selectedConnections: Int?,
    onSelectProfile: (String) -> Unit,
) {
    val currentProfile = AppSettings.normalizeProfile(profile)
    val modes = vehicleProfileOptions()
    val selectedIndex = modes.indexOfFirst { it.first == currentProfile }.coerceAtLeast(0)
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        listState.animateScrollToItem(selectedIndex)
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(modes) { _, mode ->
            val key = mode.first
            val isSelected = key == currentProfile
            val estimate = estimates[key]
            val label = stringResource(profileLabelRes(key))
            val timeText = when {
                isSelected && currentDurationSeconds != null ->
                    formatDuration(currentDurationSeconds)
                estimate?.durationSeconds != null ->
                    formatDuration(estimate.durationSeconds.toDouble())
                estimate?.failed == true -> "—"
                else -> "…"
            }
            val connections = if (key == AppSettings.PROFILE_TRANSIT) {
                if (isSelected && selectedConnections != null) {
                    selectedConnections
                } else {
                    estimate?.connections
                }
            } else {
                null
            }
            val connectionText = connections?.let { transitConnectionsLabel(it) }
            val description = buildString {
                append(label)
                append(", ")
                append(timeText)
                if (connectionText != null) {
                    append(", ")
                    append(connectionText)
                }
            }
            val contentColor = if (isSelected) Color.White else RetroTeal
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) RetroTeal else RetroTealSoft,
                shadowElevation = if (isSelected) 3.dp else 0.dp,
                modifier = Modifier
                    .pressSink()
                    .plainClickable { onSelectProfile(key) }
                    .semantics {
                        selected = isSelected
                        contentDescription = description
                    },
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(profileIconRes(key)),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = timeText,
                            color = contentColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    if (connectionText != null) {
                        Text(
                            text = connectionText,
                            color = contentColor.copy(alpha = 0.85f),
                            fontSize = 9.5.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Opciones de itinerario de transporte con hora de salida, llegada y conexiones. */
@Composable
internal fun TransitItineraryRow(
    itineraries: List<TransitItinerary>,
    selectedIndex: Int,
    use24h: Boolean,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itineraries.forEachIndexed { index, itinerary ->
            val isSelected = index == selectedIndex
            val contentColor = if (isSelected) Color.White else RetroInk
            val secondary = if (isSelected) Color.White.copy(alpha = 0.9f) else RetroMuted
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) RetroTeal else RetroTealSoft,
                shadowElevation = if (isSelected) 3.dp else 0.dp,
                modifier = Modifier
                    .pressSink()
                    .plainClickable { onSelect(index) }
                    .semantics { selected = isSelected },
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatTransitClock(itinerary.startEpochMillis, use24h),
                            color = contentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = " – ",
                            color = secondary,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = formatTransitClock(itinerary.endEpochMillis, use24h),
                            color = contentColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = formatDuration(itinerary.durationSeconds.toDouble()) + " · " +
                            transitConnectionsLabel(itinerary.connections),
                        color = secondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TransitDelayNote(actualEpochMillis: Long, scheduledEpochMillis: Long, use24h: Boolean): String? {
    val actual = formatTransitClock(actualEpochMillis, use24h)
    val scheduled = formatTransitClock(scheduledEpochMillis, use24h)
    if (actual == scheduled) return null
    val minutes = ((actualEpochMillis - scheduledEpochMillis) / 60_000.0).roundToInt()
    val delay = when {
        minutes > 0 -> "+$minutes min"
        minutes < 0 -> "$minutes min"
        else -> null
    }
    val scheduledText = stringResource(R.string.transit_scheduled, scheduled)
    return if (delay == null) scheduledText else "$scheduledText · $delay"
}

@Composable
private fun TransitStopRow(
    timeEpochMillis: Long?,
    label: String?,
    stop: TransitStopRef,
    use24h: Boolean,
    emphasized: Boolean,
    onSelectStop: ((TransitStopRef) -> Unit)?,
) {
    val clickable = if (stop.stopId != null && onSelectStop != null) {
        Modifier.plainClickable { onSelectStop(stop) }
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(clickable)
            .padding(vertical = 3.dp),
    ) {
        Text(
            text = timeEpochMillis?.let { formatTransitClock(it, use24h) }.orEmpty(),
            color = if (emphasized) RetroInk else RetroMuted,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 11.sp,
            maxLines = 1,
            modifier = Modifier.width(44.dp),
        )
        Box(
            modifier = Modifier.width(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(if (emphasized) 8.dp else 6.dp)
                    .background(if (emphasized) RetroTeal else RetroMuted, CircleShape),
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    color = RetroTeal,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stop.name,
                    color = if (emphasized) RetroInk else RetroMuted,
                    fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (stop.track != null) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.transit_platform, stop.track),
                        color = RetroMuted,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TransitLegTimeline(
    leg: TransitLeg,
    use24h: Boolean,
    onSelectStop: ((TransitStopRef) -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(44.dp),
            ) {
                Text(
                    text = formatTransitClock(leg.startEpochMillis, use24h),
                    color = RetroInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                )
                TransitDelayNote(
                    leg.startEpochMillis,
                    leg.scheduledStartEpochMillis,
                    use24h,
                )?.let { note ->
                    Text(
                        text = note,
                        color = RetroMuted,
                        fontSize = 8.5.sp,
                        maxLines = 2,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            TransitLineBadge(
                text = leg.line ?: transitModeLabel(leg.mode),
                colorHex = leg.routeColor,
                mode = leg.mode,
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = leg.headsign ?: leg.to.name,
                    color = RetroInk,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val agency = leg.agency
                Text(
                    text = transitModeLabel(leg.mode) +
                        if (agency != null) " · $agency" else "",
                    color = RetroMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatTransitClock(leg.endEpochMillis, use24h),
                    color = RetroInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                )
                Text(
                    text = formatDuration(leg.durationSeconds.toDouble()),
                    color = RetroMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        TransitStopRow(
            timeEpochMillis = leg.startEpochMillis,
            label = stringResource(R.string.transit_board),
            stop = leg.from,
            use24h = use24h,
            emphasized = true,
            onSelectStop = onSelectStop,
        )
        leg.intermediateStops.forEach { intermediate ->
            val time = intermediate.departureEpochMillis
                ?: intermediate.arrivalEpochMillis
                ?: intermediate.scheduledDepartureEpochMillis
                ?: intermediate.scheduledArrivalEpochMillis
            TransitStopRow(
                timeEpochMillis = time,
                label = null,
                stop = intermediate.stop,
                use24h = use24h,
                emphasized = false,
                onSelectStop = onSelectStop,
            )
        }
        TransitStopRow(
            timeEpochMillis = leg.endEpochMillis,
            label = stringResource(R.string.transit_alight),
            stop = leg.to,
            use24h = use24h,
            emphasized = true,
            onSelectStop = onSelectStop,
        )
    }
}

@Composable
private fun WalkLegTimeline(
    leg: TransitLeg,
    use24h: Boolean,
    onSelectStop: ((TransitStopRef) -> Unit)?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(44.dp),
        ) {
            Text(
                text = formatTransitClock(leg.startEpochMillis, use24h),
                color = RetroMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
            Text(
                text = formatTransitClock(leg.endEpochMillis, use24h),
                color = RetroMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = painterResource(transitModeIcon(leg.mode)),
            contentDescription = null,
            tint = RetroTeal,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        val targetClickable = if (leg.to.stopId != null && onSelectStop != null) {
            Modifier.plainClickable { onSelectStop(leg.to) }
        } else {
            Modifier
        }
        Column(modifier = Modifier.weight(1f).then(targetClickable)) {
            Text(
                text = stringResource(
                    R.string.transit_walk_leg,
                    formatDuration(leg.durationSeconds.toDouble()),
                ),
                color = RetroInk,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.transit_walk_to, leg.to.name),
                color = RetroMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Cronología exacta de la ruta: tramos, horas, conexiones y paradas. */
@Composable
internal fun TransitTimeline(
    itinerary: TransitItinerary,
    use24h: Boolean,
    onSelectStop: ((TransitStopRef) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        itinerary.legs.forEachIndexed { index, leg ->
            if (index > 0) {
                val previous = itinerary.legs[index - 1]
                val waitSeconds = (leg.startEpochMillis - previous.endEpochMillis) / 1000.0
                if (waitSeconds >= 30.0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        Spacer(Modifier.width(44.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(RetroCoral, CircleShape),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (waitSeconds >= 60.0) {
                                stringResource(
                                    R.string.transit_transfer,
                                    formatDuration(waitSeconds),
                                )
                            } else {
                                stringResource(R.string.transit_transfer_short)
                            },
                            color = RetroCoral,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
            if (leg.isTransit) {
                TransitLegTimeline(leg, use24h, onSelectStop)
            } else {
                WalkLegTimeline(leg, use24h, onSelectStop)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.transit_attribution),
            color = RetroMuted,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun TransitDepartureRow(
    departure: TransitDeparture,
    use24h: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.width(58.dp)) {
            Text(
                text = formatTransitClock(departure.departureEpochMillis, use24h),
                color = if (departure.cancelled) RetroMuted else RetroInk,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textDecoration = if (departure.cancelled) {
                    TextDecoration.LineThrough
                } else {
                    TextDecoration.None
                },
                maxLines = 1,
            )
            TransitDelayNote(
                departure.departureEpochMillis,
                departure.scheduledEpochMillis,
                use24h,
            )?.let { note ->
                Text(
                    text = note,
                    color = RetroMuted,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        TransitLineBadge(
            text = departure.line,
            colorHex = departure.color,
            mode = departure.mode,
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = departure.headsign ?: transitModeLabel(departure.mode),
                color = if (departure.cancelled) RetroMuted else RetroInk,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val platform = departure.platform?.let {
                stringResource(R.string.transit_platform, it)
            }
            val details = buildString {
                append(transitModeLabel(departure.mode))
                if (departure.agency != null) {
                    append(" · ")
                    append(departure.agency)
                }
                if (platform != null) {
                    append(" · ")
                    append(platform)
                }
            }
            Text(
                text = details,
                color = RetroMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Ficha de una parada con sus líneas y próximas salidas. */
@Composable
internal fun TransitStopCard(
    state: TransitStopUiState,
    use24h: Boolean,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        modifier = modifier.widthIn(max = RoutePanelMaxWidth),
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(RetroTealSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_profile_transit),
                        contentDescription = null,
                        tint = RetroTeal,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.transit_stop_title),
                        color = RetroMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = state.info?.name ?: state.name,
                        color = RetroInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.info != null) {
                    IconButton(onClick = onRetry, modifier = Modifier.pressSink()) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.transit_refresh),
                            tint = RetroMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.pressSink()) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cd_close_stop),
                        tint = RetroMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val info = state.info
            when {
                state.loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = RetroTeal,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.transit_stop_loading),
                            color = RetroMuted,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                state.error != null -> {
                    Text(
                        text = state.error,
                        color = RetroCoral,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                    )
                    TextButton(onClick = onRetry, modifier = Modifier.pressSink()) {
                        Text(
                            text = stringResource(R.string.retry),
                            color = RetroTeal,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                info != null -> {
                    if (info.lines.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.transit_stop_lines),
                            color = RetroMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            info.lines.forEach { line ->
                                TransitLineBadge(
                                    text = line.name,
                                    colorHex = line.color,
                                    mode = line.mode,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = stringResource(R.string.transit_stop_departures),
                        color = RetroMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    if (info.departures.isEmpty()) {
                        Text(
                            text = stringResource(R.string.transit_stop_empty),
                            color = RetroMuted,
                            fontSize = 12.5.sp,
                        )
                    } else {
                        info.departures.forEachIndexed { index, departure ->
                            if (index > 0) HorizontalDivider(color = RetroHairline)
                            TransitDepartureRow(departure, use24h)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.transit_attribution),
                        color = RetroMuted,
                        fontSize = 9.sp,
                    )
                }
            }
        }
    }
}
