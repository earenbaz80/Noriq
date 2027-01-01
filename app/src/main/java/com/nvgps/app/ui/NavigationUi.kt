package com.nvgps.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.navigation.CountryRules
import com.nvgps.app.navigation.CruiseGuidance
import com.nvgps.app.navigation.LaneDirection
import com.nvgps.app.navigation.LaneGuide
import com.nvgps.app.navigation.LiveAlternative
import com.nvgps.app.navigation.ModeEstimate
import com.nvgps.app.navigation.NavigationGuidance
import com.nvgps.app.navigation.OsmLimitsState
import com.nvgps.app.navigation.SpeedCameraType
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.navigation.RouteBarEvent
import com.nvgps.app.navigation.RouteBarEventKind
import com.nvgps.app.navigation.RouteElevationProfile
import com.nvgps.app.navigation.RoutePlace
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.RouteVariant
import com.nvgps.app.navigation.RouteVariantKind
import com.nvgps.app.navigation.TransitItinerary
import com.nvgps.app.navigation.TransitStopRef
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
import com.nvgps.app.ui.theme.RetroSunSoft
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroTealSoft
import com.nvgps.app.ui.theme.OverlayTextShadow
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val UiBlue = RetroTeal
private val UiSoftBlue = RetroTealSoft
private val UiTextPrimary = RetroInk
private val UiTextSecondary = RetroMuted
private val UiNavy = RetroNavy
private val UiBorder = RetroBorder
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
        modifier = modifier,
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
            Column {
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
        modifier = modifier,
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
                Column {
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
                modifier = Modifier.align(Alignment.End),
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
    onSimulate: (() -> Unit)? = null,
    country: CountryRules? = null,
    onExportGpx: (() -> Unit)? = null,
    metric: Boolean = country?.metric ?: true,
    use24h: Boolean = true,
    limitsState: OsmLimitsState? = null,
    variants: List<RouteVariant> = emptyList(),
    selectedVariantIndex: Int = -1,
    onSelectVariant: ((Int) -> Unit)? = null,
    profile: String = AppSettings.PROFILE_CAR,
    onProfileChange: ((String) -> Unit)? = null,
    modeEstimates: Map<String, ModeEstimate> = emptyMap(),
    transitItineraries: List<TransitItinerary> = emptyList(),
    selectedTransitIndex: Int = -1,
    onSelectTransit: ((Int) -> Unit)? = null,
    onSelectTransitStop: ((TransitStopRef) -> Unit)? = null,
    arrivalEpochMillis: Long? = null,
    elevationProfile: RouteElevationProfile? = null,
    elevationLoading: Boolean = false,
    places: List<RoutePlace> = emptyList(),
    placesLoading: Boolean = false,
    onSelectPlace: ((RoutePlace) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val transitActive = AppSettings.normalizeProfile(profile) == AppSettings.PROFILE_TRANSIT
    val selectedItinerary = transitItineraries.getOrNull(selectedTransitIndex)
    val connections = if (transitActive) selectedItinerary?.connections else null
    val eta = remember(route, use24h, arrivalEpochMillis) {
        arrivalEpochMillis?.let { formatTransitClock(it, use24h) }
            ?: formatEta(route.durationSeconds, use24h)
    }
    BoxWithConstraints(
        modifier = modifier.widthIn(max = RoutePanelMaxWidth),
    ) {
        val wide = maxWidth >= 560.dp
        val actionColumnWidth = (maxWidth * 0.34f).coerceIn(160.dp, 208.dp)
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = RetroCream.copy(alpha = 0.97f),
            shadowElevation = 10.dp,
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
                Column(modifier = Modifier.weight(1f, fill = false)) {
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
            if (onProfileChange != null) {
                Spacer(Modifier.height(10.dp))
                TransportModeRow(
                    profile = profile,
                    estimates = modeEstimates,
                    currentDurationSeconds = route.durationSeconds,
                    selectedConnections = selectedItinerary?.connections,
                    onSelectProfile = onProfileChange,
                )
            }
            if (transitActive && transitItineraries.isNotEmpty() && onSelectTransit != null) {
                Spacer(Modifier.height(10.dp))
                TransitItineraryRow(
                    itineraries = transitItineraries,
                    selectedIndex = selectedTransitIndex,
                    use24h = use24h,
                    onSelect = onSelectTransit,
                )
                if (selectedItinerary != null) {
                    Spacer(Modifier.height(8.dp))
                    TransitTimeline(
                        itinerary = selectedItinerary,
                        use24h = use24h,
                        onSelectStop = onSelectTransitStop,
                    )
                }
                Spacer(Modifier.height(10.dp))
            } else if (!transitActive && onSelectVariant != null &&
                (variants.size > 1 || variants.singleOrNull()?.kind in setOf(
                    RouteVariantKind.ECONOMICAL,
                    RouteVariantKind.SCENIC,
                ))
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    variants.forEachIndexed { index, variant ->
                        RouteVariantChip(
                            variant = variant,
                            selected = index == selectedVariantIndex,
                            onClick = { onSelectVariant(index) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            } else {
                Spacer(Modifier.height(12.dp))
            }
            if (wide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    RouteMeta(
                        route = route,
                        country = country,
                        eta = eta,
                        limitsState = limitsState,
                        onExportGpx = onExportGpx,
                        connections = connections,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Column(
                        modifier = Modifier.width(actionColumnWidth),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RouteStartButton(
                            onStart = onStart,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (onSimulate != null) {
                            RouteSimulateButton(
                                onSimulate = onSimulate,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        RouteCancelButton(
                            onCancel = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (hasRouteExtras(elevationProfile, elevationLoading, places, placesLoading)) {
                    Spacer(Modifier.height(8.dp))
                    RouteExtrasSection(
                        elevationProfile = elevationProfile,
                        elevationLoading = elevationLoading,
                        places = places,
                        placesLoading = placesLoading,
                        onSelectPlace = onSelectPlace,
                    )
                }
            } else {
                RouteMeta(
                    route = route,
                    country = country,
                    eta = eta,
                    limitsState = limitsState,
                    onExportGpx = onExportGpx,
                    connections = connections,
                )
                if (hasRouteExtras(elevationProfile, elevationLoading, places, placesLoading)) {
                    Spacer(Modifier.height(6.dp))
                    RouteExtrasSection(
                        elevationProfile = elevationProfile,
                        elevationLoading = elevationLoading,
                        places = places,
                        placesLoading = placesLoading,
                        onSelectPlace = onSelectPlace,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (onSimulate != null) {
                    RouteStartButton(
                        onStart = onStart,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RouteSimulateButton(
                            onSimulate = onSimulate,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        RouteCancelButton(
                            onCancel = onCancel,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RouteStartButton(
                            onStart = onStart,
                            modifier = Modifier.widthIn(min = 170.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        RouteCancelButton(onCancel = onCancel)
                    }
                }
            }
        }
        }
    }
}

private fun hasRouteExtras(
    profile: RouteElevationProfile?,
    elevationLoading: Boolean,
    places: List<RoutePlace>,
    placesLoading: Boolean,
): Boolean = profile != null || elevationLoading || places.isNotEmpty() || placesLoading

private fun placeCategoryLabelRes(category: String): Int = when (category) {
    "food" -> R.string.poi_category_food
    "fuel" -> R.string.poi_category_fuel
    "parking" -> R.string.poi_category_parking
    "lodging" -> R.string.poi_category_lodging
    "health" -> R.string.poi_category_health
    "shopping" -> R.string.poi_category_shopping
    "transit" -> R.string.poi_category_transit
    "leisure" -> R.string.poi_category_leisure
    else -> R.string.poi_category_shopping
}

@Composable
private fun RouteExtrasSection(
    elevationProfile: RouteElevationProfile?,
    elevationLoading: Boolean,
    places: List<RoutePlace>,
    placesLoading: Boolean,
    onSelectPlace: ((RoutePlace) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (elevationProfile != null) {
            Text(
                text = stringResource(R.string.route_elevation_title),
                color = RetroMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            ElevationProfileChart(profile = elevationProfile, modifier = Modifier.fillMaxWidth())
        } else if (elevationLoading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    color = RetroTeal,
                    strokeWidth = 1.6.dp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.route_elevation_title),
                    color = RetroMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (placesLoading || places.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.route_places_title),
                color = RetroMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (placesLoading && places.isEmpty()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        color = RetroTeal,
                        strokeWidth = 1.6.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.route_places_loading),
                        color = UiTextSecondary,
                        fontSize = 11.sp,
                    )
                }
            } else {
                places.take(4).forEach { place ->
                    val clickable = if (onSelectPlace != null) {
                        Modifier
                            .fillMaxWidth()
                            .pressSink()
                            .plainClickable { onSelectPlace(place) }
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Row(
                        modifier = clickable.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = place.name,
                            color = UiTextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(placeCategoryLabelRes(place.category)) +
                                " · " + formatDistanceMeters(place.routeProgressMeters),
                            color = RetroMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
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
    limitsState: OsmLimitsState?,
    onExportGpx: (() -> Unit)?,
    connections: Int? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfoChip(formatDuration(route.durationSeconds), RetroTeal, RetroTealSoft)
            InfoChip(formatDistanceMeters(route.distanceMeters), RetroSky, RetroSkySoft)
            if (connections != null) {
                InfoChip(
                    transitConnectionsLabel(connections),
                    RetroPlum,
                    RetroPlumSoft,
                )
            }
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
        limitsState?.takeIf { it != OsmLimitsState.AVAILABLE }?.let { state ->
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state == OsmLimitsState.LOADING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        color = UiBlue,
                        strokeWidth = 1.6.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.route_osm_limits_loading),
                        color = UiTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.route_osm_limits_unavailable),
                        color = RetroCoral,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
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
                    Column(
                        modifier = Modifier.widthIn(
                            max = if (onExportGpx != null) 200.dp else 280.dp,
                        ),
                    ) {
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
private fun RouteVariantChip(
    variant: RouteVariant,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = when (variant.kind) {
        RouteVariantKind.FASTEST -> RetroTeal
        RouteVariantKind.SHORTEST -> RetroSky
        RouteVariantKind.ECONOMICAL -> RetroPlum
        RouteVariantKind.SCENIC -> RetroMustard
        RouteVariantKind.ALTERNATIVE -> UiBlue
    }
    val background = when (variant.kind) {
        RouteVariantKind.FASTEST -> RetroTealSoft
        RouteVariantKind.SHORTEST -> RetroSkySoft
        RouteVariantKind.ECONOMICAL -> RetroPlumSoft
        RouteVariantKind.SCENIC -> RetroSunSoft
        RouteVariantKind.ALTERNATIVE -> UiSoftBlue
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent else background,
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = Modifier
            .pressSink()
            .plainClickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(variantLabelRes(variant.kind)),
                color = if (selected) Color.White else accent,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
            )
            Text(
                text = "${formatDuration(variant.route.durationSeconds)} · " +
                    formatDistanceMeters(variant.route.distanceMeters),
                color = if (selected) Color.White.copy(alpha = 0.9f) else UiTextSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
    }
}

private fun variantLabelRes(kind: RouteVariantKind): Int = when (kind) {
    RouteVariantKind.FASTEST -> R.string.route_variant_fastest
    RouteVariantKind.SHORTEST -> R.string.route_variant_shortest
    RouteVariantKind.ECONOMICAL -> R.string.route_variant_economical
    RouteVariantKind.SCENIC -> R.string.route_variant_scenic
    RouteVariantKind.ALTERNATIVE -> R.string.route_variant_alternative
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
private fun RouteSimulateButton(
    onSimulate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onSimulate,
        modifier = modifier
            .height(50.dp)
            .pressSink(),
        shape = RoundedCornerShape(0.dp),
        border = BorderStroke(1.dp, UiBlue),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_navigation),
            contentDescription = null,
            tint = UiBlue,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.route_simulate),
            color = UiBlue,
            fontWeight = FontWeight.SemiBold,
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
private fun GlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(modifier = modifier.shadow(10.dp, shape, clip = false)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(18.dp)
                .background(RetroCream.copy(alpha = 0.55f), shape),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.82f),
                            RetroCream.copy(alpha = 0.74f),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.70f), shape),
        ) {
            content()
        }
    }
}

@Composable
private fun ReportLimitAction(
    onClick: () -> Unit,
    limitKmh: Int? = null,
    metric: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xF2FFFFFF),
        shadowElevation = 3.dp,
        modifier = modifier
            .pressSink()
            .plainClickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (limitKmh != null && limitKmh > 0) {
                SpeedLimitSign(
                    limitKmh = limitKmh,
                    metric = metric,
                    modifier = if (metric) {
                        Modifier.size(15.dp)
                    } else {
                        Modifier.size(width = 20.dp, height = 13.dp)
                    },
                    fontSize = 6.5.sp,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = stringResource(R.string.report_limit_action),
                color = UiBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactAlertChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                color = RetroOnAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NavigationManeuverRow(
    guidance: NavigationGuidance,
    metric: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(UiBlue),
            contentAlignment = Alignment.Center,
        ) {
            ManeuverIcon(
                type = guidance.maneuverType,
                modifier = Modifier.size(26.dp),
                tint = RetroOnAccent,
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = maneuverDistanceLabel(guidance),
                    color = UiBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                )
                val limit = guidance.speedLimitKmh
                if (limit != null && limit > 0) {
                    Spacer(Modifier.width(6.dp))
                    SpeedLimitSign(
                        limitKmh = limit,
                        metric = metric,
                        modifier = if (metric) {
                            Modifier.size(22.dp)
                        } else {
                            Modifier.size(width = 28.dp, height = 20.dp)
                        },
                        fontSize = 9.sp,
                    )
                }
            }
            Text(
                text = guidance.instruction,
                color = UiTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun hasNavigationExtras(guidance: NavigationGuidance): Boolean =
    guidance.averageZoneActive ||
        guidance.averageZoneDistanceMeters != null ||
        guidance.radarDistanceMeters != null ||
        guidance.dangerZoneDistanceMeters != null ||
        guidance.dangerZoneActive ||
        guidance.laneGuide != null ||
        !guidance.laneHint.isNullOrBlank() ||
        !guidance.signpost.isNullOrBlank()

@Composable
private fun NavigationExtras(
    guidance: NavigationGuidance,
    metric: Boolean,
    modifier: Modifier = Modifier,
) {
    val zoneText = averageZoneWarningText(
        active = guidance.averageZoneActive,
        distanceMeters = guidance.averageZoneDistanceMeters,
        speedLimitKmh = guidance.averageZoneSpeedLimitKmh,
        metric = metric,
    )
    val dangerText = dangerZoneWarningText(
        active = guidance.dangerZoneActive,
        distanceMeters = guidance.dangerZoneDistanceMeters,
        metric = metric,
    )
    val radarText = guidance.radarDistanceMeters?.let { distance ->
        radarWarningText(
            guidance.radarType,
            distance,
            guidance.radarSpeedLimitKmh,
            metric,
        )
    }
    val laneGuide = guidance.laneGuide
    val laneHint = guidance.laneHint?.takeIf { it.isNotBlank() }
    val signpost = guidance.signpost?.takeIf { it.isNotBlank() }
    if (zoneText == null && dangerText == null && radarText == null &&
        laneGuide == null && laneHint == null && signpost == null
    ) {
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        zoneText?.let {
            CompactAlertChip(it, RetroPlum, icon = {
                CameraAlertIcon(averageZone = true, modifier = Modifier.size(13.dp))
            })
        }
        dangerText?.let {
            CompactAlertChip(it, RetroCoral, icon = {
                CameraAlertIcon(type = null, dangerZone = true, modifier = Modifier.size(13.dp))
            })
        }
        radarText?.let {
            CompactAlertChip(it, RetroCoral, icon = {
                CameraAlertIcon(type = guidance.radarType, modifier = Modifier.size(13.dp))
            })
        }
        if (laneGuide != null) {
            LaneGuidancePanel(guide = laneGuide, fallbackText = guidance.laneHint)
        } else if (laneHint != null) {
            Text(
                text = stringResource(R.string.nav_lane_hint, laneHint),
                color = RetroPlum,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        signpost?.let { sign ->
            Text(
                text = stringResource(R.string.nav_signpost, sign),
                color = UiTextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NavigationFooter(
    guidance: NavigationGuidance,
    isRerouting: Boolean,
    rerouteMessage: String?,
    following: Boolean,
    onBackToRoute: () -> Unit,
    use24h: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when {
                isRerouting -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        color = UiBlue,
                        strokeWidth = 1.8.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.nav_rerouting),
                        color = UiBlue,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                rerouteMessage != null -> Text(
                    text = rerouteMessage,
                    color = UiError,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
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
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            R.string.nav_eta,
                            formatEta(guidance.remainingDurationSeconds, use24h),
                        ),
                        color = UiTextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        if (!following) {
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RetroPlumSoft)
                    .pressSink()
                    .plainClickable(onClick = onBackToRoute)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_navigation),
                    contentDescription = null,
                    tint = RetroPlum,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.nav_back_to_route),
                    color = RetroPlum,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LegacyNavigationHud(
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
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            when {
                guidance == null -> Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = UiBlue,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = stringResource(R.string.nav_preparing),
                        color = UiTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                }
                guidance.arrived -> Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RetroMint),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManeuverIcon(
                            type = 4,
                            modifier = Modifier.size(26.dp),
                            tint = RetroOnAccent,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.nav_arrived_title),
                            color = UiTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Text(
                            text = destinationName,
                            color = UiTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        tripStats?.let { stats ->
                            val altitude = stats.maxAltitudeMeters?.let { "${it.roundToInt()} m" } ?: "—"
                            val slope = stats.slopePercent()?.let { "$it %" } ?: "—"
                            Text(
                                text = stringResource(
                                    R.string.nav_trip_stats,
                                    stats.speedFor(metric),
                                    if (metric) "km/h" else "mph",
                                    altitude,
                                    slope,
                                ),
                                color = UiTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                else -> Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val hasExtras = hasNavigationExtras(guidance)
                    if (wide && hasExtras) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NavigationManeuverRow(
                                guidance = guidance,
                                metric = metric,
                                modifier = Modifier.weight(1f),
                            )
                            NavigationExtras(
                                guidance = guidance,
                                metric = metric,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        NavigationManeuverRow(guidance = guidance, metric = metric)
                        if (hasExtras) NavigationExtras(guidance = guidance, metric = metric)
                    }
                    NavigationFooter(
                        guidance = guidance,
                        isRerouting = isRerouting,
                        rerouteMessage = rerouteMessage,
                        following = following,
                        onBackToRoute = onBackToRoute,
                        use24h = use24h,
                    )
                }
            }
        }
    }
}

private val NavigationBlue = Color(0xFF2F6FB2)
private val NavigationArrivalGreen = Color(0xFF2E8B6E)
private val NavigationSidebarColor = Color(0xFF5B6168)
private val NavigationAlertRed = Color(0xFFD6453D)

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
    limitsState: OsmLimitsState? = null,
    onReportSpeedLimit: (() -> Unit)? = null,
    liveAlternative: LiveAlternative? = null,
    onAcceptLiveAlternative: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        when {
            guidance == null -> NavigationCardSurface {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.nav_preparing),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }
            guidance.arrived -> NavigationCardSurface(color = NavigationArrivalGreen) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ManeuverIcon(
                        type = 4,
                        modifier = Modifier.size(42.dp),
                        tint = Color.White,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.nav_arrived_title),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            lineHeight = 20.sp,
                        )
                        Text(
                            text = destinationName,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        tripStats?.let { stats ->
                            val altitude = stats.maxAltitudeMeters?.let { "${it.roundToInt()} m" } ?: "—"
                            val slope = stats.slopePercent()?.let { "$it %" } ?: "—"
                            Text(
                                text = stringResource(
                                    R.string.nav_trip_stats,
                                    stats.speedFor(metric),
                                    if (metric) "km/h" else "mph",
                                    altitude,
                                    slope,
                                ),
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            else -> {
                NavigationInstructionCard(guidance = guidance)
                if (onReportSpeedLimit != null && (guidance.speedLimitKmh ?: 0) > 0) {
                    ReportLimitAction(
                        onClick = onReportSpeedLimit,
                        limitKmh = guidance.speedLimitKmh,
                        metric = metric,
                    )
                }
                if (liveAlternative != null && !isRerouting && onAcceptLiveAlternative != null) {
                    LiveAlternativeCard(
                        alternative = liveAlternative,
                        onAccept = onAcceptLiveAlternative,
                    )
                }
                if (hasNavigationExtras(guidance)) {
                    NavigationAlertCards(guidance = guidance, metric = metric)
                }
                if (isRerouting || rerouteMessage != null || !following) {
                    NavigationStatusCard(
                        isRerouting = isRerouting,
                        rerouteMessage = rerouteMessage,
                        following = following,
                        onBackToRoute = onBackToRoute,
                    )
                }
                limitsState?.takeIf { it != OsmLimitsState.AVAILABLE }?.let { state ->
                    NavigationLimitStatusCard(state = state)
                }
            }
        }
    }
}

@Composable
private fun LiveAlternativeCard(
    alternative: LiveAlternative,
    onAccept: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = RetroTealSoft,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .pressSink()
            .plainClickable(onClick = onAccept),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_alt_live_title),
                    color = RetroTeal,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(
                        R.string.nav_alt_live,
                        formatDuration(alternative.timeSavedSeconds.coerceAtLeast(0.0)),
                        formatDistanceMeters(alternative.route.distanceMeters),
                    ),
                    color = RetroInk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.nav_alt_switch),
                color = RetroTeal,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun NavigationLimitStatusCard(state: OsmLimitsState) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xF2FFFFFF),
        shadowElevation = 5.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state == OsmLimitsState.LOADING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    color = NavigationBlue,
                    strokeWidth = 1.6.dp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.route_osm_limits_loading),
                    color = UiTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NavigationAlertRed),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.route_osm_limits_unavailable),
                    color = NavigationAlertRed,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun NavigationCardSurface(
    color: Color = NavigationBlue,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = color,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        content()
    }
}

// El próximo giro solo parpadea cuando faltan pocos metros para la maniobra.
internal const val NEXT_TURN_BLINK_METERS = 60.0

internal fun nextTurnBlinks(guidance: NavigationGuidance): Boolean =
    !guidance.isFinalStep && !guidance.arrived && guidance.distanceToManeuverMeters <= NEXT_TURN_BLINK_METERS

internal const val NEXT_TURN_LED_CYCLE_MILLIS = 700
internal const val NEXT_TURN_LED_ON_MILLIS = 420
internal const val NEXT_TURN_LED_SWITCH_MILLIS = 35
internal const val NEXT_TURN_LED_OFF_ALPHA = 0.08f

@Composable
internal fun rememberNextTurnBlinkAlpha(blinking: Boolean): Float {
    if (!blinking) return 1f
    val blink = rememberInfiniteTransition(label = "nextTurnBlink")
    val blinkAlpha by blink.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = NEXT_TURN_LED_CYCLE_MILLIS
                1f at 0 using LinearEasing
                1f at NEXT_TURN_LED_ON_MILLIS using LinearEasing
                NEXT_TURN_LED_OFF_ALPHA at (NEXT_TURN_LED_ON_MILLIS + NEXT_TURN_LED_SWITCH_MILLIS) using LinearEasing
                NEXT_TURN_LED_OFF_ALPHA at (NEXT_TURN_LED_CYCLE_MILLIS - NEXT_TURN_LED_SWITCH_MILLIS) using LinearEasing
                1f at NEXT_TURN_LED_CYCLE_MILLIS
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "nextTurnBlinkAlpha",
    )
    return blinkAlpha
}

@Composable
private fun NavigationInstructionCard(guidance: NavigationGuidance) {
    val blinkAlpha = rememberNextTurnBlinkAlpha(nextTurnBlinks(guidance))
    NavigationCardSurface {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ManeuverIcon(
                type = guidance.maneuverType,
                modifier = Modifier
                    .size(58.dp)
                    .alpha(blinkAlpha),
                tint = Color.White,
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = tomTomManeuverDistance(guidance),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                    lineHeight = 27.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = guidance.instruction,
                    color = Color.White.copy(alpha = 0.96f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun tomTomManeuverDistance(guidance: NavigationGuidance): String {
    if (!guidance.isFinalStep && guidance.distanceToManeuverMeters <= 12.0) {
        return stringResource(R.string.nav_now)
    }
    return formatDistanceMeters(guidance.distanceToManeuverMeters)
}

@Composable
private fun NavigationAlertCards(
    guidance: NavigationGuidance,
    metric: Boolean,
) {
    Column(
        modifier = Modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (guidance.laneGuide != null) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color.White.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    LaneGuidancePanel(
                        guide = guidance.laneGuide,
                        fallbackText = guidance.laneHint,
                    )
                }
            }
        } else {
            guidance.laneHint?.takeIf { it.isNotBlank() }?.let { hint ->
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = stringResource(R.string.nav_lane_hint, hint),
                        color = RetroInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
        averageZoneWarningText(
            active = guidance.averageZoneActive,
            distanceMeters = guidance.averageZoneDistanceMeters,
            speedLimitKmh = guidance.averageZoneSpeedLimitKmh,
            metric = metric,
        )?.let { text ->
            NavigationBannerCard(
                text = text,
                color = RetroPlum,
                icon = { CameraAlertIcon(averageZone = true, modifier = Modifier.size(15.dp)) },
            )
        }
        dangerZoneWarningText(
            active = guidance.dangerZoneActive,
            distanceMeters = guidance.dangerZoneDistanceMeters,
            metric = metric,
        )?.let { text ->
            NavigationBannerCard(
                text = text,
                color = RetroCoral,
                icon = { CameraAlertIcon(type = null, dangerZone = true, modifier = Modifier.size(15.dp)) },
            )
        }
        guidance.radarDistanceMeters?.let { distance ->
            NavigationBannerCard(
                text = radarWarningText(
                    guidance.radarType,
                    distance,
                    guidance.radarSpeedLimitKmh,
                    metric,
                ),
                color = RetroCoral,
                icon = { CameraAlertIcon(type = guidance.radarType, modifier = Modifier.size(15.dp)) },
            )
        }
        guidance.signpost?.takeIf { it.isNotBlank() }?.let { sign ->
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = NavigationSidebarColor.copy(alpha = 0.92f),
                shadowElevation = 5.dp,
            ) {
                Text(
                    text = stringResource(R.string.nav_signpost, sign),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun NavigationBannerCard(
    text: String,
    color: Color,
    icon: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = color,
        shadowElevation = 5.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NavigationStatusCard(
    isRerouting: Boolean,
    rerouteMessage: String?,
    following: Boolean,
    onBackToRoute: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 5.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                when {
                    isRerouting -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = UiBlue,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.nav_rerouting),
                            color = UiBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    rerouteMessage != null -> Text(
                        text = rerouteMessage,
                        color = UiError,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    else -> Spacer(Modifier.height(1.dp))
                }
            }
            if (!following) {
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RetroPlumSoft)
                        .pressSink()
                        .plainClickable(onClick = onBackToRoute)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_navigation),
                        contentDescription = null,
                        tint = RetroPlum,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.nav_back_to_route),
                        color = RetroPlum,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun NavigationSidebar(
    guidance: NavigationGuidance?,
    destinationName: String,
    routeTotalDistanceMeters: Double? = null,
    use24h: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(15_000L)
        }
    }
    val clockPattern = if (use24h) "HH:mm" else "h:mm a"
    val clock = remember(now, use24h) {
        now.format(DateTimeFormatter.ofPattern(clockPattern, Locale.US))
    }
    val remainingDuration = guidance?.remainingDurationSeconds
    val totalDistance = routeTotalDistanceMeters?.takeIf { it > 1.0 }
    val progress = if (guidance != null && totalDistance != null) {
        ((totalDistance - guidance.remainingDistanceMeters) / totalDistance)
            .coerceIn(0.0, 1.0)
            .toFloat()
    } else {
        0f
    }
    val eta = remainingDuration?.let { formatEta(it, use24h) } ?: "--:--"

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = NavigationSidebarColor.copy(alpha = 0.93f),
        shadowElevation = 8.dp,
        modifier = modifier
            .width(82.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = clock,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 17.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.nav_sidebar_remaining),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 8.5.sp,
                maxLines = 1,
            )
            Text(
                text = guidance?.remainingDistanceMeters?.let { formatSidebarDistance(it) } ?: "—",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(5.dp))
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = NavigationAlertRed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = remainingDuration?.let { formatDuration(it) } ?: "—",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = stringResource(R.string.nav_sidebar_eta),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 8.5.sp,
                maxLines = 1,
            )
            Text(
                text = eta,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            RouteProgressBar(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 80.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = destinationName,
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 8.5.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatSidebarDistance(meters: Double): String {
    val value = meters.coerceAtLeast(0.0)
    if (value < 1000.0) {
        val rounded = ((value / 10.0).roundToInt() * 10).coerceAtLeast(0)
        return "$rounded m"
    }
    val km = value / 1000.0
    val roundedTenth = (km * 10.0).roundToInt() / 10.0
    return if (roundedTenth % 1.0 == 0.0) {
        "${roundedTenth.toInt()} km"
    } else {
        String.format(Locale.US, "%.1f", roundedTenth).replace('.', ',') + " km"
    }
}

@Composable
private fun RouteProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val barHeight = if (maxHeight.value.isFinite()) maxHeight else 160.dp
        val heightPx = with(density) { barHeight.toPx() }
        val topPad = with(density) { 12.dp.toPx() }
        val bottomPad = with(density) { 18.dp.toPx() }
        val usable = (heightPx - topPad - bottomPad).coerceAtLeast(1f)
        val carY = topPad + usable * clamped
        val carSize = 24.dp
        val carSizePx = with(density) { carSize.toPx() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val top = topPad
            val bottom = (size.height - bottomPad).coerceAtLeast(top + 8f)
            val stroke = 3.5.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(cx, top),
                end = Offset(cx, bottom),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.88f),
                start = Offset(cx, carY),
                end = Offset(cx, bottom),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = NavigationAlertRed,
                start = Offset(cx, top),
                end = Offset(cx, carY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White,
                radius = 3.dp.toPx(),
                center = Offset(cx, top),
            )
            val destinationFlag = Path().apply {
                moveTo(cx, bottom + 2.dp.toPx())
                lineTo(cx - 6.dp.toPx(), bottom + 12.dp.toPx())
                lineTo(cx + 6.dp.toPx(), bottom + 12.dp.toPx())
                close()
            }
            drawPath(destinationFlag, color = Color.White)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (carY - carSizePx / 2f).roundToInt()) }
                .size(carSize)
                .clip(CircleShape)
                .background(NavigationAlertRed),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_profile_car),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
fun NavigationRoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.White.copy(alpha = 0.94f),
    description: String? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(background)
            .pressSink()
            .plainClickable(onClick = onClick)
            .then(
                if (description != null) {
                    Modifier.semantics { contentDescription = description }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun CruiseHud(
    guidance: CruiseGuidance?,
    hasFix: Boolean,
    hasData: Boolean,
    dataLoading: Boolean,
    restrictedCountryName: String?,
    metric: Boolean = true,
    onExit: () -> Unit,
    onReportSpeedLimit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val statusText = when {
        !hasFix -> stringResource(R.string.cruise_waiting_gps)
        dataLoading && !hasData -> stringResource(R.string.cruise_loading)
        !hasData -> stringResource(R.string.cruise_no_data)
        else -> null
    }
    val zoneText = guidance?.let { current ->
        averageZoneWarningText(
            active = current.averageZoneActive,
            distanceMeters = current.averageZoneDistanceMeters,
            speedLimitKmh = current.averageZoneSpeedLimitKmh,
            metric = metric,
        )
    }
    val dangerText = guidance?.let { current ->
        dangerZoneWarningText(
            active = current.dangerZoneActive,
            distanceMeters = current.dangerZoneDistanceMeters,
            metric = metric,
        )
    }
    val radarText = guidance?.radarDistanceMeters?.let { distance ->
        radarWarningText(
            guidance.radarType,
            distance,
            guidance.radarSpeedLimitKmh,
            metric,
        )
    }
    GlassPanel(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.cruise_title),
                    color = UiTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                val limit = guidance?.speedLimitKmh
                if (limit != null && limit > 0) {
                    SpeedLimitSign(
                        limitKmh = limit,
                        metric = metric,
                        modifier = if (metric) {
                            Modifier.size(22.dp)
                        } else {
                            Modifier.size(width = 28.dp, height = 20.dp)
                        },
                        fontSize = 9.sp,
                    )
                } else if (hasFix && !dataLoading && hasData) {
                    Text(
                        text = stringResource(R.string.cruise_limit_unknown),
                        color = UiTextSecondary,
                        fontSize = 11.5.sp,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(UiSoftBlue)
                        .pressSink()
                        .plainClickable(onClick = onExit)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.cruise_stop),
                        color = UiBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                }
            }
            val cruiseLimit = guidance?.speedLimitKmh
            if (cruiseLimit != null && cruiseLimit > 0 && onReportSpeedLimit != null) {
                ReportLimitAction(
                    onClick = onReportSpeedLimit,
                    limitKmh = cruiseLimit,
                    metric = metric,
                )
            }
            statusText?.let { text ->
                Text(
                    text = text,
                    color = UiTextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            guidance?.currentStreet?.takeIf { it.isNotBlank() }?.let { street ->
                Text(
                    text = street,
                    color = UiTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            guidance?.nextExitDistanceMeters?.let { distance ->
                val ref = guidance.nextExitRef?.takeIf { it.isNotBlank() }
                val base = if (ref != null) {
                    stringResource(R.string.cruise_exit_ahead, ref, formatDistanceMeters(distance))
                } else {
                    stringResource(R.string.cruise_exit_ahead_no_ref, formatDistanceMeters(distance))
                }
                val name = guidance.nextExitName?.takeIf { it.isNotBlank() }
                CompactAlertChip(
                    text = if (name != null) "$base · $name" else base,
                    color = RetroTeal,
                )
            }
            restrictedCountryName?.let { name ->
                Text(
                    text = stringResource(R.string.cruise_radar_restricted, name),
                    color = RetroCoral,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            zoneText?.let {
                CompactAlertChip(it, RetroPlum, icon = {
                    CameraAlertIcon(averageZone = true, modifier = Modifier.size(13.dp))
                })
            }
            dangerText?.let {
                CompactAlertChip(it, RetroCoral, icon = {
                    CameraAlertIcon(type = null, dangerZone = true, modifier = Modifier.size(13.dp))
                })
            }
            radarText?.let {
                CompactAlertChip(it, RetroCoral, icon = {
                    CameraAlertIcon(type = guidance?.radarType, modifier = Modifier.size(13.dp))
                })
            }
        }
    }
}

@Composable
internal fun radarWarningText(
    type: SpeedCameraType?,
    distanceMeters: Double,
    speedLimitKmh: Int?,
    metric: Boolean,
): String {
    val distance = formatDistanceMeters(distanceMeters)
    val limit = speedLimitKmh?.takeIf { it > 0 }
    val kind = when (type) {
        SpeedCameraType.FIXED -> stringResource(R.string.camera_type_fixed)
        SpeedCameraType.MOBILE -> stringResource(R.string.camera_type_mobile)
        SpeedCameraType.RED_LIGHT -> stringResource(R.string.camera_type_red_light)
        SpeedCameraType.AVERAGE_SPEED -> stringResource(R.string.camera_type_average_speed)
        SpeedCameraType.FIXED_RED_LIGHT -> stringResource(R.string.camera_type_fixed_red_light)
        SpeedCameraType.RESTRICTED -> stringResource(R.string.camera_type_restricted)
        null -> null
    }
    return when {
        kind != null && limit != null -> stringResource(
            R.string.nav_radar_kind,
            kind,
            distance,
            formatSpeedLimit(limit, metric),
        )
        kind != null -> stringResource(R.string.nav_radar_kind_no_limit, kind, distance)
        limit != null -> stringResource(
            R.string.nav_radar,
            distance,
            formatSpeedLimit(limit, metric),
        )
        else -> stringResource(R.string.nav_radar_no_limit, distance)
    }
}

@Composable
internal fun dangerZoneWarningText(
    active: Boolean,
    distanceMeters: Double?,
    metric: Boolean,
): String? = when {
    active -> stringResource(R.string.nav_danger_zone_active)
    distanceMeters != null -> stringResource(
        R.string.nav_danger_zone_ahead,
        formatDistanceMeters(distanceMeters),
    )
    else -> null
}

@Composable
internal fun averageZoneWarningText(
    active: Boolean,
    distanceMeters: Double?,
    speedLimitKmh: Int?,
    metric: Boolean,
): String? {
    val limit = speedLimitKmh?.takeIf { it > 0 }?.let { formatSpeedLimit(it, metric) }
    return when {
        active && limit != null -> stringResource(R.string.nav_average_zone_active_limit, limit)
        active -> stringResource(R.string.nav_average_zone_active)
        distanceMeters != null && limit != null -> stringResource(
            R.string.nav_average_zone_ahead_limit,
            formatDistanceMeters(distanceMeters),
            limit,
        )
        distanceMeters != null -> stringResource(
            R.string.nav_average_zone_ahead,
            formatDistanceMeters(distanceMeters),
        )
        else -> null
    }
}

@Composable
private fun maneuverDistanceLabel(guidance: NavigationGuidance): String {
    if (guidance.isFinalStep) return formatDistanceMeters(guidance.distanceToManeuverMeters)
    if (guidance.distanceToManeuverMeters <= 12.0) return stringResource(R.string.nav_now)
    return stringResource(
        R.string.nav_in_distance,
        formatDistanceMeters(guidance.distanceToManeuverMeters),
    )
}

private val SpeedLegalGreen = Color(0xFF2ECC71)
private val SpeedOverLimitRed = Color(0xFFFF3B30)
private val SpeedGlowShadow = Shadow(
    color = SpeedOverLimitRed.copy(alpha = 0.95f),
    offset = Offset.Zero,
    blurRadius = 18f,
)

@Composable
private fun speedAlertBlinkAlpha(blinking: Boolean): Float {
    if (!blinking) return 1f
    val transition = rememberInfiniteTransition(label = "overspeedBlink")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "overspeedBlinkAlpha",
    )
    return alpha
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
    val hasLimit = speedLimitKmh != null && speedLimitKmh > 0
    val overLimit = isOverspeed(speedKmh, speedLimitKmh, overspeedAlert, overspeedMarginPercent)
    val atPermittedSpeed = hasLimit && overspeedAlert && !overLimit
    val speedColor = when {
        overLimit -> SpeedOverLimitRed
        atPermittedSpeed -> SpeedLegalGreen
        else -> RetroNavy
    }
    val blinkAlpha = speedAlertBlinkAlpha(overLimit)
    val speedShadow = if (overLimit) SpeedGlowShadow else OverlayTextShadow
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.alpha(blinkAlpha),
        ) {
            Text(
                text = speed.toString(),
                color = speedColor,
                style = TextStyle(
                    shadow = speedShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    lineHeight = 44.sp,
                ),
            )
            Text(
                text = speedUnit,
                color = speedColor,
                style = TextStyle(
                    shadow = speedShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
            )
        }
        if (speedLimitKmh != null && speedLimitKmh > 0) {
            Spacer(Modifier.width(10.dp))
            SpeedLimitSign(
                limitKmh = speedLimitKmh,
                metric = metric,
                overLimit = overLimit,
                modifier = if (metric) {
                    Modifier.size(46.dp)
                } else {
                    Modifier.size(width = 58.dp, height = 42.dp)
                },
                fontSize = 16.sp,
            )
        }
    }
}

/** Estilo de las señales de límite según el país de la ruta. */
data class SpeedSignStyle(
    val countryCode: String? = null,
    val byCountry: Boolean = true,
)

val LocalSpeedSignStyle = compositionLocalOf { SpeedSignStyle() }

@Composable
fun SpeedLimitSign(
    limitKmh: Int,
    metric: Boolean = true,
    overLimit: Boolean = false,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
) {
    val signStyle = LocalSpeedSignStyle.current
    val country = signStyle.countryCode?.trim()?.lowercase().orEmpty()
    val rectangular = if (signStyle.byCountry && country.isNotEmpty()) {
        country in setOf("us", "ca", "au", "mx")
    } else {
        !metric
    }
    val limitValue = if (metric) limitKmh else (limitKmh / 1.609344f).roundToInt()
    val fillColor = if (overLimit) Color(0xFFD32F2F) else Color.White
    val textColor = if (overLimit) Color.White else Color(0xFF1C1C1E)
    if (!rectangular) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension / 2f
                drawCircle(color = fillColor, radius = radius)
                if (!overLimit) {
                    val strokeWidth = size.minDimension * 0.16f
                    drawCircle(
                        color = Color(0xFFD93A3A),
                        radius = radius - strokeWidth / 2f,
                        style = Stroke(width = strokeWidth),
                    )
                }
            }
            Text(
                text = limitValue.toString(),
                color = textColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize,
                maxLines = 1,
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(3.dp))
                .background(fillColor)
                .border(
                    1.5.dp,
                    if (overLimit) Color.White else Color(0xFF1C1C1E),
                    RoundedCornerShape(3.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = limitValue.toString(),
                color = textColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun JunctionViewOverlay(
    laneGuide: LaneGuide?,
    maneuverType: Int,
    streetName: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RetroCream,
        shadowElevation = 8.dp,
        modifier = modifier.widthIn(max = 320.dp),
    ) {
        Box(modifier = Modifier.padding(6.dp)) {
            JunctionViewCard(
                laneGuide = laneGuide,
                maneuverType = maneuverType,
                streetName = streetName,
            )
        }
    }
}

@Composable
fun MapStatusPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC1B2A4A),
        modifier = modifier,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun CameraAlertIcon(
    type: SpeedCameraType? = null,
    dangerZone: Boolean = false,
    averageZone: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val average = averageZone || type == SpeedCameraType.AVERAGE_SPEED
    val bg = when {
        dangerZone -> Color(0xFFF59E0B)
        average -> Color(0xFF2563EB)
        type == SpeedCameraType.MOBILE -> Color(0xFFF59E0B)
        type == SpeedCameraType.RED_LIGHT -> Color(0xFF334155)
        type == SpeedCameraType.FIXED_RED_LIGHT -> Color(0xFFDC2626)
        type == SpeedCameraType.RESTRICTED -> Color(0xFF475569)
        else -> Color(0xFFE8553E)
    }
    val roundedSquare = type == SpeedCameraType.MOBILE || type == SpeedCameraType.RESTRICTED
    Canvas(modifier = modifier) {
        val s = size.minDimension
        if (roundedSquare) {
            drawRoundRect(color = bg, cornerRadius = CornerRadius(s * 0.22f))
        } else {
            drawCircle(color = bg, radius = s / 2f)
        }
        when {
            dangerZone -> drawDangerGlyph(bg, s)
            average -> drawAverageGlyph(s)
            type == SpeedCameraType.RED_LIGHT -> drawTrafficLightGlyph(bg, s)
            type == SpeedCameraType.RESTRICTED -> drawRestrictedGlyph(bg, s)
            else -> {
                drawCameraGlyph(bg, s, 0f, 0f)
                if (type == SpeedCameraType.FIXED_RED_LIGHT) {
                    drawCircle(
                        color = Color.White,
                        radius = s * 0.15f,
                        center = Offset(s * 0.78f, s * 0.24f),
                    )
                    drawCircle(
                        color = bg,
                        radius = s * 0.075f,
                        center = Offset(s * 0.78f, s * 0.24f),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCameraGlyph(bg: Color, s: Float, ox: Float, oy: Float) {
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(ox + s * 0.16f, oy + s * 0.34f),
        size = Size(s * 0.54f, s * 0.34f),
        cornerRadius = CornerRadius(s * 0.08f),
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(ox + s * 0.68f, oy + s * 0.40f),
        size = Size(s * 0.16f, s * 0.22f),
        cornerRadius = CornerRadius(s * 0.05f),
    )
    drawCircle(color = bg, radius = s * 0.13f, center = Offset(ox + s * 0.43f, oy + s * 0.51f))
    drawCircle(color = Color.White, radius = s * 0.055f, center = Offset(ox + s * 0.43f, oy + s * 0.51f))
}

private fun DrawScope.drawTrafficLightGlyph(bg: Color, s: Float) {
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(s * 0.34f, s * 0.12f),
        size = Size(s * 0.32f, s * 0.76f),
        cornerRadius = CornerRadius(s * 0.10f),
    )
    listOf(0.30f, 0.50f, 0.70f).forEach { y ->
        drawCircle(color = bg, radius = s * 0.085f, center = Offset(s * 0.50f, s * y))
    }
}

private fun DrawScope.drawAverageGlyph(s: Float) {
    val strokeWidth = s * 0.12f
    drawCircle(
        color = Color.White,
        radius = s * 0.29f,
        style = Stroke(width = strokeWidth),
    )
    drawLine(
        color = Color.White,
        start = Offset(s * 0.30f, s * 0.70f),
        end = Offset(s * 0.70f, s * 0.30f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawRestrictedGlyph(bg: Color, s: Float) {
    drawCircle(color = Color.White, radius = s * 0.34f)
    drawRoundRect(
        color = bg,
        topLeft = Offset(s * 0.20f, s * 0.435f),
        size = Size(s * 0.60f, s * 0.13f),
        cornerRadius = CornerRadius(s * 0.06f),
    )
}

private fun DrawScope.drawDangerGlyph(bg: Color, s: Float) {
    val triangle = Path().apply {
        moveTo(s * 0.50f, s * 0.14f)
        lineTo(s * 0.92f, s * 0.84f)
        lineTo(s * 0.08f, s * 0.84f)
        close()
    }
    drawPath(triangle, color = Color.White)
    drawRoundRect(
        color = bg,
        topLeft = Offset(s * 0.455f, s * 0.38f),
        size = Size(s * 0.09f, s * 0.24f),
        cornerRadius = CornerRadius(s * 0.045f),
    )
    drawCircle(color = bg, radius = s * 0.05f, center = Offset(s * 0.50f, s * 0.72f))
}

@Composable
fun RouteBar(
    events: List<RouteBarEvent>,
    metric: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (events.isEmpty()) return
    Column(
        modifier = modifier.width(76.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        events.forEach { event ->
            RouteBarEventCard(event = event, metric = metric)
        }
    }
}

@Composable
private fun RouteBarEventCard(event: RouteBarEvent, metric: Boolean) {
    val danger = event.kind == RouteBarEventKind.DANGER_ZONE
    val averageZone = event.kind == RouteBarEventKind.AVERAGE_SPEED_ZONE
    val description = when {
        danger -> dangerZoneWarningText(
            active = false,
            distanceMeters = event.distanceMeters,
            metric = metric,
        ).orEmpty()
        averageZone -> averageZoneWarningText(
            active = event.active,
            distanceMeters = if (event.active) null else event.distanceMeters,
            speedLimitKmh = event.speedLimitKmh,
            metric = metric,
        ).orEmpty()
        else -> radarWarningText(
            type = event.cameraType,
            distanceMeters = event.distanceMeters,
            speedLimitKmh = event.speedLimitKmh,
            metric = metric,
        )
    }
    val distanceText = if (averageZone && event.active) {
        stringResource(R.string.route_bar_average_zone_active)
    } else {
        formatDistanceMeters(event.distanceMeters)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NavigationSidebarColor.copy(alpha = 0.93f),
        shadowElevation = 6.dp,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            CameraAlertIcon(
                type = event.cameraType,
                dangerZone = danger,
                averageZone = averageZone,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = distanceText,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            if (!danger) {
                event.speedLimitKmh?.takeIf { it > 0 }?.let { limit ->
                    SpeedLimitSign(
                        limitKmh = limit,
                        metric = metric,
                        modifier = if (metric) {
                            Modifier.size(19.dp)
                        } else {
                            Modifier.size(width = 26.dp, height = 17.dp)
                        },
                        fontSize = 7.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun NavigationSpeedCapsule(
    speedKmh: Float,
    speedLimitKmh: Int?,
    metric: Boolean = true,
    overspeedAlert: Boolean = true,
    overspeedMarginPercent: Int = 5,
    modifier: Modifier = Modifier,
) {
    val speed = (if (metric) speedKmh else speedKmh / 1.609344f).roundToInt().coerceAtLeast(0)
    val speedUnit = if (metric) "km/h" else "mph"
    val limit = speedLimitKmh?.takeIf { it > 0 }
    val overLimit = isOverspeed(speedKmh, limit, overspeedAlert, overspeedMarginPercent)
    val atPermittedSpeed = limit != null && overspeedAlert && !overLimit
    val speedColor = when {
        overLimit -> SpeedOverLimitRed
        atPermittedSpeed -> SpeedLegalGreen
        else -> Color.White
    }
    val blinkAlpha = speedAlertBlinkAlpha(overLimit)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (limit != null) {
            val signShape = if (metric) CircleShape else RoundedCornerShape(4.dp)
            SpeedLimitSign(
                limitKmh = limit,
                metric = metric,
                overLimit = overLimit,
                modifier = if (metric) {
                    Modifier.size(40.dp).shadow(4.dp, signShape).clip(signShape)
                } else {
                    Modifier.size(width = 52.dp, height = 38.dp).shadow(4.dp, signShape).clip(signShape)
                },
                fontSize = 15.sp,
            )
            Spacer(Modifier.width(6.dp))
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF2B2F36).copy(alpha = 0.92f),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .alpha(blinkAlpha),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = speed.toString(),
                    color = speedColor,
                    style = TextStyle(
                        shadow = if (overLimit) SpeedGlowShadow else null,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 26.sp,
                    ),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = speedUnit,
                    color = if (overLimit || atPermittedSpeed) {
                        speedColor
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    },
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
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

/** Perfiles de vehículo en el orden en que se muestran (ajustes y ficha de ruta). */
@Composable
internal fun vehicleProfileOptions(): List<Pair<String, String>> = listOf(
    AppSettings.PROFILE_CAR to stringResource(R.string.profile_car),
    AppSettings.PROFILE_MOTORCYCLE to stringResource(R.string.profile_motorcycle),
    AppSettings.PROFILE_BICYCLE to stringResource(R.string.profile_bicycle),
    AppSettings.PROFILE_PEDESTRIAN to stringResource(R.string.profile_pedestrian),
    AppSettings.PROFILE_HIKING to stringResource(R.string.profile_hiking),
    AppSettings.PROFILE_TRANSIT to stringResource(R.string.profile_transit),
)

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
private fun LaneGuidancePanel(
    guide: LaneGuide,
    fallbackText: String?,
) {
    val description = fallbackText?.trim()?.takeIf { it.isNotEmpty() }?.let {
        stringResource(R.string.nav_lane_hint, it)
    } ?: stringResource(R.string.nav_lanes_title)
    val laneCount = guide.lanes.size.coerceAtLeast(1)
    val laneWidth = when {
        laneCount >= 7 -> 22.dp
        laneCount >= 5 -> 26.dp
        laneCount >= 4 -> 28.dp
        else -> 32.dp
    }
    Column(
        modifier = Modifier
            .widthIn(max = 236.dp)
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_lanes_title),
                color = UiTextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (guide.recommendedIndex != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.nav_lane_recommended),
                    color = UiBlue,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Row(
            modifier = Modifier,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            guide.lanes.forEachIndexed { index, lane ->
                val recommended = index == guide.recommendedIndex
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (recommended) UiBlue else RetroCream.copy(alpha = 0.72f),
                    border = if (recommended) null else BorderStroke(1.dp, UiBorder),
                    modifier = Modifier
                        .width(laneWidth)
                        .height(24.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val iconSize = when {
                            lane.arrows.size >= 3 -> 6.5.dp
                            lane.arrows.size == 2 -> 9.dp
                            else -> 14.dp
                        }
                        lane.arrows.forEach { direction ->
                            Icon(
                                painter = painterResource(laneArrowIconRes(direction)),
                                contentDescription = null,
                                tint = if (recommended) RetroOnAccent else UiNavy,
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun laneArrowIconRes(direction: LaneDirection): Int = when (direction) {
    LaneDirection.LEFT -> R.drawable.ic_lane_left
    LaneDirection.SLIGHT_LEFT -> R.drawable.ic_lane_slight_left
    LaneDirection.SHARP_LEFT -> R.drawable.ic_lane_sharp_left
    LaneDirection.THROUGH -> R.drawable.ic_lane_straight
    LaneDirection.SLIGHT_RIGHT -> R.drawable.ic_lane_slight_right
    LaneDirection.SHARP_RIGHT -> R.drawable.ic_lane_sharp_right
    LaneDirection.RIGHT -> R.drawable.ic_lane_right
    LaneDirection.UTURN -> R.drawable.ic_lane_uturn
    LaneDirection.MERGE_LEFT -> R.drawable.ic_lane_merge_left
    LaneDirection.MERGE_RIGHT -> R.drawable.ic_lane_merge_right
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
