package com.nvgps.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.navigation.CountryRules
import com.nvgps.app.navigation.NavigationGuidance
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.TripStats
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCoralSoft
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroError
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMint
import com.nvgps.app.ui.theme.RetroMustard
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroNavy
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroPlum
import com.nvgps.app.ui.theme.RetroPlumSoft
import com.nvgps.app.ui.theme.RetroRose
import com.nvgps.app.ui.theme.RetroSand
import com.nvgps.app.ui.theme.RetroSky
import com.nvgps.app.ui.theme.RetroSkySoft
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroTealSoft
import com.nvgps.app.ui.theme.OverlayTextShadow
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val UiBlue = RetroTeal
private val UiSoftBlue = RetroTealSoft
private val UiTextPrimary = RetroInk
private val UiTextSecondary = RetroMuted
private val UiNavy = RetroNavy
private val UiBorder = RetroBorder
private val UiSurfaceTint = RetroSand
private val UiError = RetroError

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Results(
        val places: List<PlaceResult>,
        val offline: Boolean = false,
    ) : SearchUiState
    data class Empty(
        val offline: Boolean = false,
        val hasIndex: Boolean = true,
    ) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

@Composable
fun SearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.cd_search),
                tint = RetroTeal,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.search_pill),
                color = UiTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun SearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    state: SearchUiState,
    onSearch: () -> Unit,
    onClose: () -> Unit,
    onClear: () -> Unit,
    onPlaceSelected: (PlaceResult) -> Unit,
    onRetry: () -> Unit,
    onImportGpx: (() -> Unit)? = null,
    favoriteKeys: Set<String> = emptySet(),
    onToggleFavorite: ((PlaceResult) -> Unit)? = null,
    voiceListening: Boolean = false,
    onVoiceClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // El campo puede no estar aún en la jerarquía.
        }
    }

    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.98f),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(
                            if (voiceListening) R.string.search_voice_listening
                            else R.string.search_placeholder,
                        ),
                        fontSize = 14.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = RetroTeal,
                        modifier = Modifier.size(21.dp),
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = onClear, modifier = Modifier.pressSink()) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = UiTextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        onVoiceClick?.let { voiceClick ->
                            IconButton(onClick = voiceClick, modifier = Modifier.pressSink()) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mic),
                                    contentDescription = stringResource(
                                        if (voiceListening) R.string.search_voice_listening
                                        else R.string.search_voice,
                                    ),
                                    tint = if (voiceListening) RetroCoral else RetroPlum,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        onSearch()
                    },
                ),
                shape = RoundedCornerShape(0.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UiBlue,
                    unfocusedBorderColor = UiBorder,
                    focusedContainerColor = RetroCream,
                    unfocusedContainerColor = RetroCream,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onImportGpx?.let { importGpx ->
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            importGpx()
                        },
                        modifier = Modifier.pressSink(),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.route_import_gpx),
                            color = UiBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        onClose()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.search_close),
                        color = UiTextSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onSearch()
                    },
                    enabled = query.isNotBlank() && state !is SearchUiState.Loading,
                    shape = RoundedCornerShape(0.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .pressSink(),
                ) {
                    Text(
                        text = stringResource(R.string.search_action),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            when (state) {
                SearchUiState.Idle -> Unit
                SearchUiState.Loading -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = UiBlue,
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.search_loading),
                        color = UiTextSecondary,
                        fontSize = 13.sp,
                    )
                }
                is SearchUiState.Empty -> Text(
                    text = stringResource(
                        when {
                            state.offline && !state.hasIndex -> R.string.search_offline_no_index
                            state.offline -> R.string.search_offline_empty
                            else -> R.string.search_empty
                        },
                    ),
                    color = UiTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                )
                is SearchUiState.Error -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = state.message,
                        color = UiError,
                        fontSize = 13.sp,
                    )
                    TextButton(onClick = onRetry, modifier = Modifier.pressSink()) {
                        Text(
                            text = stringResource(R.string.retry),
                            color = UiBlue,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                is SearchUiState.Results -> Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.offline) {
                        Text(
                            text = stringResource(R.string.search_offline_note),
                            color = UiTextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 322.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        state.places.forEachIndexed { index, place ->
                            PlaceRow(
                                place = place,
                                isFavorite = favoriteKeys.contains(AppSettings.favoriteKey(place)),
                                onToggleFavorite = onToggleFavorite?.let { toggle ->
                                    { toggle(place) }
                                },
                                onClick = {
                                    focusManager.clearFocus()
                                    onPlaceSelected(place)
                                },
                            )
                            if (index < state.places.lastIndex) {
                                HorizontalDivider(color = RetroHairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(
    place: PlaceResult,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressSink()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(0.dp))
                .background(UiSoftBlue),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_location_pin),
                contentDescription = null,
                tint = UiBlue,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = place.name,
                color = UiTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = place.displayName,
                color = UiTextSecondary,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onToggleFavorite?.let { toggle ->
            IconButton(
                onClick = toggle,
                modifier = Modifier
                    .size(40.dp)
                    .pressSink(),
            ) {
                Icon(
                    painter = painterResource(
                        if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                    ),
                    contentDescription = stringResource(
                        if (isFavorite) R.string.favorites_remove else R.string.favorites_add,
                    ),
                    tint = if (isFavorite) RetroRose else UiTextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun RouteLoadingCard(
    destinationName: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(max = RoutePanelMaxWidth)
            .fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = UiBlue,
                strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.route_loading),
                    color = UiTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    text = destinationName,
                    color = UiTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onCancel, modifier = Modifier.pressSink()) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.cd_close_route),
                    tint = UiTextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun RouteErrorCard(
    destinationName: String,
    message: String,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(max = RoutePanelMaxWidth)
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(RetroCoralSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_location_pin),
                        contentDescription = null,
                        tint = RetroCoral,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.route_error_title),
                        color = UiTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = destinationName,
                        color = UiTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                color = UiTextSecondary,
                fontSize = 13.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel, modifier = Modifier.pressSink()) {
                    Text(
                        text = stringResource(R.string.search_close),
                        color = UiTextSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(0.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .pressSink(),
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun RouteSummaryCard(
    destinationName: String,
    route: RouteResult,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    country: CountryRules? = null,
    onExportGpx: (() -> Unit)? = null,
    metric: Boolean = country?.metric ?: true,
    use24h: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val eta = remember(route, use24h) { formatEta(route.durationSeconds, use24h) }
    AdaptivePanelWidth(
        maxPanelWidth = RoutePanelMaxWidth,
        wideAt = 560.dp,
        modifier = modifier,
    ) { wide ->
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = RetroCream.copy(alpha = 0.97f),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(RetroCoralSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_location_pin),
                        contentDescription = null,
                        tint = RetroCoral,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.route_to),
                        color = UiTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = destinationName,
                        color = UiTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onCancel, modifier = Modifier.pressSink()) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cd_close_route),
                        tint = UiTextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    RouteMeta(
                        route = route,
                        country = country,
                        eta = eta,
                        onExportGpx = onExportGpx,
                        modifier = Modifier.weight(1f),
                    )
                    Column(
                        modifier = Modifier.width(208.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RouteStartButton(
                            onStart = onStart,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        RouteCancelButton(
                            onCancel = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                RouteMeta(
                    route = route,
                    country = country,
                    eta = eta,
                    onExportGpx = onExportGpx,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RouteStartButton(
                        onStart = onStart,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    RouteCancelButton(onCancel = onCancel)
                }
            }
        }
        }
    }
}

@Composable
private fun RouteMeta(
    route: RouteResult,
    country: CountryRules?,
    eta: String,
    onExportGpx: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfoChip(formatDuration(route.durationSeconds), RetroTeal, RetroTealSoft)
            InfoChip(formatDistanceMeters(route.distanceMeters), RetroSky, RetroSkySoft)
            InfoChip(stringResource(R.string.route_eta, eta), RetroPlum, RetroPlumSoft)
        }
        if (route.speedCameras.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.route_radars, route.speedCameras.size),
                color = RetroCoral,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (country != null || onExportGpx != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (country != null) {
                    val extraParts = buildList {
                        country.alcoholLabel()?.let { value ->
                            add(stringResource(R.string.route_country_alcohol, value))
                        }
                        country.timeZone?.let { zone ->
                            val extraZones = country.extraTimeZoneCount
                            add(
                                when {
                                    extraZones > 0 && country.daylightSaving -> stringResource(
                                        R.string.route_country_timezone_many_dst,
                                        zone,
                                        extraZones,
                                    )
                                    extraZones > 0 -> stringResource(
                                        R.string.route_country_timezone_many,
                                        zone,
                                        extraZones,
                                    )
                                    country.daylightSaving -> stringResource(
                                        R.string.route_country_timezone_dst,
                                        zone,
                                    )
                                    else -> stringResource(R.string.route_country_timezone, zone)
                                },
                            )
                        }
                        country.phonePrefix?.let { prefix ->
                            add(stringResource(R.string.route_country_prefix, prefix))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.route_country_info,
                                country.name,
                                country.limitsSummary(),
                                country.emergency,
                            ),
                            color = UiTextSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                        )
                        if (extraParts.isNotEmpty()) {
                            Text(
                                text = extraParts.joinToString(" · "),
                                color = UiTextSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                onExportGpx?.let { export ->
                    TextButton(
                        onClick = export,
                        modifier = Modifier.pressSink(),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.route_export_gpx),
                            color = UiBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteStartButton(
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onStart,
        modifier = modifier
            .height(50.dp)
            .pressSink(),
        shape = RoundedCornerShape(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = UiBlue,
            contentColor = RetroOnAccent,
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_navigation),
            contentDescription = null,
            tint = RetroOnAccent,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.route_start),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun RouteCancelButton(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onCancel,
        modifier = modifier
            .height(50.dp)
            .pressSink(),
        shape = RoundedCornerShape(0.dp),
        border = BorderStroke(1.dp, UiBorder),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.route_cancel),
            color = UiTextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun InfoChip(text: String, accent: Color, background: Color) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = background,
        shadowElevation = 4.dp,
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun NavigationHud(
    guidance: NavigationGuidance?,
    destinationName: String,
    isRerouting: Boolean,
    rerouteMessage: String?,
    following: Boolean,
    onBackToRoute: () -> Unit,
    metric: Boolean = true,
    tripStats: TripStats? = null,
    use24h: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
        when {
            guidance == null -> Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = UiBlue,
                    strokeWidth = 2.5.dp,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.nav_preparing),
                    color = UiTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
            guidance.arrived -> Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(RetroMint),
                    contentAlignment = Alignment.Center,
                ) {
                    ManeuverIcon(
                        type = 4,
                        modifier = Modifier.size(36.dp),
                        tint = RetroOnAccent,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.nav_arrived_title),
                        color = UiTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = destinationName,
                        color = UiTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    tripStats?.let { stats ->
                        val altitude = stats.maxAltitudeMeters?.let { "${it.roundToInt()} m" } ?: "—"
                        val slope = stats.slopePercent()?.let { "$it %" } ?: "—"
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.nav_trip_stats,
                                stats.speedFor(metric),
                                if (metric) "km/h" else "mph",
                                altitude,
                                slope,
                            ),
                            color = UiTextSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
            else -> Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(0.dp))
                            .background(UiBlue),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManeuverIcon(
                            type = guidance.maneuverType,
                            modifier = Modifier.size(38.dp),
                            tint = RetroOnAccent,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = maneuverDistanceLabel(guidance),
                                color = UiBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                maxLines = 1,
                            )
                            val limit = guidance.speedLimitKmh
                            if (limit != null && limit > 0) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(0.dp),
                                    color = RetroMustard,
                                ) {
                                    Text(
                                        text = formatSpeedLimit(limit, metric),
                                        color = RetroInk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = guidance.instruction,
                            color = UiTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                guidance.radarDistanceMeters?.let { distance ->
                    val radarLimit = guidance.radarSpeedLimitKmh
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(0.dp),
                        color = RetroCoral,
                        shadowElevation = 6.dp,
                    ) {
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
                            color = RetroOnAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                guidance.laneHint?.takeIf { it.isNotBlank() }?.let { hint ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.nav_lane_hint, hint),
                        color = RetroPlum,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                guidance.signpost?.takeIf { it.isNotBlank() }?.let { sign ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.nav_signpost, sign),
                        color = UiTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(10.dp))
                when {
                    isRerouting -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = UiBlue,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = stringResource(R.string.nav_rerouting),
                            color = UiBlue,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    rerouteMessage != null -> Text(
                        text = rerouteMessage,
                        color = UiError,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    else -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.nav_remaining,
                                formatDistanceMeters(guidance.remainingDistanceMeters),
                                formatDuration(guidance.remainingDurationSeconds),
                            ),
                            color = UiTextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(
                                R.string.nav_eta,
                                formatEta(guidance.remainingDurationSeconds, use24h),
                            ),
                            color = UiTextSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
            if (!following) {
                Row(
                    modifier = Modifier
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                        .fillMaxWidth()
                        .height(42.dp)
                        .pressSink()
                        .plainClickable(onClick = onBackToRoute)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_navigation),
                        contentDescription = null,
                        tint = RetroPlum,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(R.string.nav_back_to_route),
                        color = RetroPlum,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

private fun maneuverDistanceLabel(guidance: NavigationGuidance): String {
    if (guidance.isFinalStep) return formatDistanceMeters(guidance.distanceToManeuverMeters)
    if (guidance.distanceToManeuverMeters <= 12.0) return "Ahora"
    return "En ${formatDistanceMeters(guidance.distanceToManeuverMeters)}"
}

@Composable
fun TachometerOverlay(
    speedKmh: Float,
    speedLimitKmh: Int?,
    metric: Boolean = true,
    overspeedAlert: Boolean = true,
    overspeedMarginPercent: Int = 5,
    modifier: Modifier = Modifier,
) {
    val speed = (if (metric) speedKmh else speedKmh / 1.609344f).roundToInt().coerceAtLeast(0)
    val speedUnit = if (metric) "km/h" else "mph"
    val overLimit = isOverspeed(speedKmh, speedLimitKmh, overspeedAlert, overspeedMarginPercent)
    val speedColor = if (overLimit) Color(0xFFE53935) else RetroNavy
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = speed.toString(),
                color = speedColor,
                style = TextStyle(
                    shadow = OverlayTextShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    lineHeight = 44.sp,
                ),
            )
            Text(
                text = speedUnit,
                color = speedColor,
                style = TextStyle(
                    shadow = OverlayTextShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
            )
        }
        if (speedLimitKmh != null && speedLimitKmh > 0) {
            Spacer(Modifier.width(10.dp))
            val limitValue = if (metric) {
                speedLimitKmh
            } else {
                (speedLimitKmh / 1.609344f).roundToInt()
            }
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val radius = size.minDimension / 2f
                    drawCircle(
                        color = if (overLimit) Color(0xFFD32F2F) else Color.White,
                        radius = radius,
                    )
                    drawCircle(
                        color = if (overLimit) Color.White else Color(0xFFD93A3A),
                        radius = radius - 2.dp.toPx(),
                        style = Stroke(width = 3.5.dp.toPx()),
                    )
                }
                Text(
                    text = limitValue.toString(),
                    color = if (overLimit) Color.White else UiTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }
        }
    }
}

@Composable
fun OverlayTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .pressSink()
            .plainClickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = UiTextPrimary,
            style = MaterialTheme.typography.labelLarge.copy(
                shadow = OverlayTextShadow,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            ),
        )
    }
}

@Composable
fun EndNavigationButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayTextButton(
        label = stringResource(R.string.nav_finish),
        onClick = onClick,
        modifier = modifier.height(48.dp),
    )
}

internal fun isOverspeed(
    speedKmh: Float,
    speedLimitKmh: Int?,
    alertEnabled: Boolean = true,
    marginPercent: Int = 5,
): Boolean {
    if (!alertEnabled || speedLimitKmh == null || speedLimitKmh <= 0) return false
    val factor = 1.0 + marginPercent.coerceAtLeast(0) / 100.0
    return speedKmh.toDouble() > speedLimitKmh * factor + 1.0
}

internal fun formatSpeedLimit(kmh: Int, metric: Boolean): String {
    return if (metric) "$kmh km/h" else "${(kmh / 1.609344f).roundToInt()} mph"
}

internal fun formatDistanceMeters(meters: Double): String {
    val value = meters.coerceAtLeast(0.0)
    if (value < 1000.0) {
        val rounded = ((value / 10.0).roundToInt() * 10).coerceAtLeast(0)
        return if (rounded < 1000) "$rounded m" else "1,0 km"
    }
    return String.format(Locale.US, "%.1f", value / 1000.0).replace('.', ',') + " km"
}

internal fun formatDuration(seconds: Double): String {
    val totalMinutes = (seconds.coerceAtLeast(0.0) / 60.0).roundToInt().coerceAtLeast(1)
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0) "$hours h" else "$hours h $minutes min"
}

internal fun formatEta(seconds: Double, use24h: Boolean = true): String {
    val time = LocalTime.now().plusSeconds(seconds.coerceAtLeast(0.0).roundToLong())
    val pattern = if (use24h) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}

private enum class ManeuverKind {
    STRAIGHT,
    LEFT,
    RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    SHARP_LEFT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    DESTINATION,
}

// Tipos de maniobra de Valhalla: https://valhalla.github.io/valhalla/api/turn-by-turn/api-reference/
private fun maneuverKind(type: Int): ManeuverKind = when (type) {
    4, 5, 6, 39 -> ManeuverKind.DESTINATION
    10 -> ManeuverKind.RIGHT
    11 -> ManeuverKind.SHARP_RIGHT
    15 -> ManeuverKind.LEFT
    14 -> ManeuverKind.SHARP_LEFT
    9, 18, 20, 23, 42 -> ManeuverKind.SLIGHT_RIGHT
    16, 19, 21, 24, 43 -> ManeuverKind.SLIGHT_LEFT
    12, 13 -> ManeuverKind.UTURN
    26, 27 -> ManeuverKind.ROUNDABOUT
    else -> ManeuverKind.STRAIGHT
}

@Composable
fun ManeuverIcon(
    type: Int,
    modifier: Modifier = Modifier,
    tint: Color = RetroOnAccent,
) {
    val kind = remember(type) { maneuverKind(type) }
    Canvas(modifier = modifier) {
        val unit = size.minDimension / 24f
        val strokeWidth = 2.5f * unit
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
        fun arrowHead(tipX: Float, tipY: Float, leftX: Float, leftY: Float, rightX: Float, rightY: Float) {
            line(leftX, leftY, tipX, tipY)
            line(rightX, rightY, tipX, tipY)
        }
        fun polyline(vararg points: Float) {
            if (points.size < 4) return
            val path = Path()
            path.moveTo(points[0] * unit, points[1] * unit)
            var index = 2
            while (index + 1 < points.size) {
                path.lineTo(points[index] * unit, points[index + 1] * unit)
                index += 2
            }
            drawPath(path, tint, style = stroke)
        }

        when (kind) {
            ManeuverKind.STRAIGHT -> {
                line(12f, 20f, 12f, 6f)
                arrowHead(12f, 6f, 7.5f, 10.5f, 16.5f, 10.5f)
            }
            ManeuverKind.RIGHT -> {
                val path = Path()
                path.moveTo(8f * unit, 20f * unit)
                path.lineTo(8f * unit, 13f * unit)
                path.quadraticTo(8f * unit, 10f * unit, 11f * unit, 10f * unit)
                path.lineTo(18f * unit, 10f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(18f, 10f, 14f, 6f, 14f, 14f)
            }
            ManeuverKind.LEFT -> {
                val path = Path()
                path.moveTo(16f * unit, 20f * unit)
                path.lineTo(16f * unit, 13f * unit)
                path.quadraticTo(16f * unit, 10f * unit, 13f * unit, 10f * unit)
                path.lineTo(6f * unit, 10f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(6f, 10f, 10f, 6f, 10f, 14f)
            }
            ManeuverKind.SLIGHT_RIGHT -> {
                val path = Path()
                path.moveTo(8f * unit, 20f * unit)
                path.lineTo(8f * unit, 15f * unit)
                path.quadraticTo(8f * unit, 13f * unit, 10f * unit, 11.4f * unit)
                path.lineTo(15.5f * unit, 8f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(15.5f, 8f, 10.5f, 8f, 15.5f, 13f)
            }
            ManeuverKind.SLIGHT_LEFT -> {
                val path = Path()
                path.moveTo(16f * unit, 20f * unit)
                path.lineTo(16f * unit, 15f * unit)
                path.quadraticTo(16f * unit, 13f * unit, 14f * unit, 11.4f * unit)
                path.lineTo(8.5f * unit, 8f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(8.5f, 8f, 13.5f, 8f, 8.5f, 13f)
            }
            ManeuverKind.SHARP_RIGHT -> {
                val path = Path()
                path.moveTo(7f * unit, 20f * unit)
                path.lineTo(7f * unit, 11f * unit)
                path.quadraticTo(7f * unit, 7f * unit, 11f * unit, 7f * unit)
                path.lineTo(14f * unit, 7f * unit)
                path.quadraticTo(17f * unit, 7f * unit, 17f * unit, 10f * unit)
                path.lineTo(17f * unit, 17f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(17f, 17f, 13f, 13f, 21f, 13f)
            }
            ManeuverKind.SHARP_LEFT -> {
                val path = Path()
                path.moveTo(17f * unit, 20f * unit)
                path.lineTo(17f * unit, 11f * unit)
                path.quadraticTo(17f * unit, 7f * unit, 13f * unit, 7f * unit)
                path.lineTo(10f * unit, 7f * unit)
                path.quadraticTo(7f * unit, 7f * unit, 7f * unit, 10f * unit)
                path.lineTo(7f * unit, 17f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(7f, 17f, 3f, 13f, 11f, 13f)
            }
            ManeuverKind.UTURN -> {
                val path = Path()
                path.moveTo(16f * unit, 20f * unit)
                path.lineTo(16f * unit, 12f * unit)
                path.cubicTo(16f * unit, 5.5f * unit, 8f * unit, 5.5f * unit, 8f * unit, 12f * unit)
                path.lineTo(8f * unit, 17f * unit)
                drawPath(path, tint, style = stroke)
                arrowHead(8f, 17f, 4.2f, 13.2f, 11.8f, 13.2f)
            }
            ManeuverKind.ROUNDABOUT -> {
                drawArc(
                    color = tint,
                    startAngle = -30f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = p(5.5f, 5.5f),
                    size = Size(13f * unit, 13f * unit),
                    style = stroke,
                )
                val triangle = Path()
                triangle.moveTo(16f * unit, 5.5f * unit)
                triangle.lineTo(11.7f * unit, 2.6f * unit)
                triangle.lineTo(11.7f * unit, 8.4f * unit)
                triangle.close()
                drawPath(triangle, tint)
            }
            ManeuverKind.DESTINATION -> {
                line(7f, 3.5f, 7f, 20.5f)
                polyline(7f, 5f, 17f, 5f, 14.4f, 8.5f, 17f, 12f, 7f, 12f)
            }
        }
    }
}
