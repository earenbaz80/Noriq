package com.nvgps.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.update.UpdateCheckResult
import com.nvgps.app.update.UpdateChecker
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMint
import com.nvgps.app.ui.theme.RetroMustard
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroPlum
import com.nvgps.app.ui.theme.RetroPlumSoft
import com.nvgps.app.ui.theme.RetroRose
import com.nvgps.app.ui.theme.RetroRoseSoft
import com.nvgps.app.ui.theme.RetroSky
import com.nvgps.app.ui.theme.RetroSkySoft
import com.nvgps.app.ui.theme.RetroSoft
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroTealSoft
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PanelShape = RoundedCornerShape(0.dp)
private const val PANELS_TAG = "NoriqPanels"

private val SettingsPanelMaxWidth = 860.dp
private val FavoritesPanelMaxWidth = 720.dp
internal val RoutePanelMaxWidth = 640.dp

/**
 * Centra el panel y limita su ancho en pantallas anchas o plegables.
 * [content] recibe si hay espacio suficiente para usar dos columnas.
 */
@Composable
internal fun AdaptivePanelWidth(
    maxPanelWidth: Dp,
    wideAt: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (wide: Boolean) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = maxPanelWidth)
            .fillMaxWidth(),
    ) {
        content(maxWidth >= wideAt)
    }
}

@Composable
internal fun PanelHeader(
    icon: Painter,
    title: String,
    onClose: () -> Unit,
    accent: Color = RetroTeal,
    accentSoft: Color = RetroTealSoft,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = RetroInk,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(40.dp)
                .pressSink(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.close_panel),
                tint = RetroMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun FavoritesPanel(
    favorites: List<PlaceResult>,
    onSelect: (PlaceResult) -> Unit,
    onRemove: (PlaceResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AdaptivePanelWidth(
        maxPanelWidth = FavoritesPanelMaxWidth,
        wideAt = 560.dp,
        modifier = modifier,
    ) { wide ->
        Surface(
            shape = PanelShape,
            color = RetroCream,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                PanelHeader(
                    icon = painterResource(R.drawable.ic_favorite),
                    title = stringResource(R.string.favorites_title),
                    onClose = onClose,
                    accent = RetroRose,
                    accentSoft = RetroRoseSoft,
                )
                Spacer(Modifier.height(10.dp))
                if (favorites.isEmpty()) {
                    Text(
                        text = stringResource(R.string.favorites_empty),
                        color = RetroMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = if (wide) 380.dp else 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        val columns = if (wide) 2 else 1
                        val rows = favorites.chunked(columns)
                        rows.forEachIndexed { rowIndex, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(
                                    if (wide) 16.dp else 0.dp,
                                ),
                            ) {
                                row.forEach { place ->
                                    FavoriteRow(
                                        place = place,
                                        onSelect = onSelect,
                                        onRemove = onRemove,
                                        modifier = if (wide) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.fillMaxWidth()
                                        },
                                    )
                                }
                                if (wide && row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                            if (rowIndex < rows.lastIndex) {
                                FavoriteDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteRow(
    place: PlaceResult,
    onSelect: (PlaceResult) -> Unit,
    onRemove: (PlaceResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .pressSink()
            .clickable { onSelect(place) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(RetroRoseSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_location_pin),
                contentDescription = null,
                tint = RetroRose,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = place.name,
                color = RetroInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (place.displayName.isNotBlank()) {
                Text(
                    text = place.displayName,
                    color = RetroMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = { onRemove(place) },
            modifier = Modifier
                .size(40.dp)
                .pressSink(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_favorite_border),
                contentDescription = stringResource(R.string.favorites_remove),
                tint = RetroRose,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FavoriteDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(RetroHairline),
    )
}

@Composable
private fun LanguageOptions(
    language: String,
    onLanguageSelect: (String) -> Unit,
) {
    val options = listOf(
        AppSettings.LANGUAGE_SPANISH to stringResource(R.string.language_spanish),
        AppSettings.LANGUAGE_ENGLISH to stringResource(R.string.language_english),
        AppSettings.LANGUAGE_GERMAN to stringResource(R.string.language_german),
        AppSettings.LANGUAGE_FRENCH to stringResource(R.string.language_french),
        AppSettings.LANGUAGE_ITALIAN to stringResource(R.string.language_italian),
        AppSettings.LANGUAGE_RUSSIAN to stringResource(R.string.language_russian),
        AppSettings.LANGUAGE_JAPANESE to stringResource(R.string.language_japanese),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (code, label) ->
            val selected = AppSettings.normalizeLanguage(language) == code
            Surface(
                onClick = { onLanguageSelect(code) },
                shape = PanelShape,
                color = if (selected) RetroSky else RetroSoft,
                contentColor = if (selected) RetroOnAccent else RetroInk,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .pressSink(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_language),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = label,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(if (selected) RetroOnAccent else RetroBorder),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String, accent: Color = RetroTeal) {
    Row(
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(14.dp)
                .background(accent),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = title,
            color = RetroInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    body: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .background(RetroSoft)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = RetroInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (body != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = body,
                    color = RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.pressSink(),
            colors = SwitchDefaults.colors(
                checkedThumbColor = RetroOnAccent,
                checkedTrackColor = RetroTeal,
                uncheckedThumbColor = RetroMuted,
                uncheckedTrackColor = RetroBorder,
            ),
        )
    }
}

private data class SwitchOption(
    val title: String,
    val body: String? = null,
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
)

@Composable
private fun SettingSwitchGrid(
    items: List<SwitchOption>,
    columns: Int,
) {
    val cols = columns.coerceAtLeast(1)
    if (cols == 1 || items.size == 1) {
        items.forEach { item ->
            SettingSwitchRow(
                title = item.title,
                body = item.body,
                checked = item.checked,
                onCheckedChange = item.onCheckedChange,
            )
        }
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        items.chunked(cols).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { item ->
                    SettingSwitchRow(
                        title = item.title,
                        body = item.body,
                        checked = item.checked,
                        onCheckedChange = item.onCheckedChange,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                repeat(cols - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun OptionGroup(
    title: String,
    body: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    columns: Int = options.size,
) {
    OptionHeading(title = title, body = body)
    OptionButtons(
        options = options,
        selectedValue = selectedValue,
        onSelect = onSelect,
        columns = columns,
    )
}

@Composable
private fun OptionHeading(title: String, body: String) {
    Text(
        text = title,
        color = RetroInk,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(1.dp))
    Text(
        text = body,
        color = RetroMuted,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun OptionButtons(
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    columns: Int = options.size,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { (value, label) ->
                    val selected = value == selectedValue
                    Surface(
                        onClick = { onSelect(value) },
                        shape = PanelShape,
                        color = if (selected) RetroTeal else RetroSoft,
                        contentColor = if (selected) RetroOnAccent else RetroInk,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .pressSink(),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverspeedMarginGroup(
    margin: String,
    onMarginChange: (String) -> Unit,
) {
    OptionHeading(
        title = stringResource(R.string.settings_overspeed_margin_title),
        body = stringResource(R.string.settings_overspeed_margin_body),
    )
    OptionButtons(
        options = listOf(
            AppSettings.OVERSPEED_MARGIN_5 to stringResource(R.string.overspeed_margin_5),
            AppSettings.OVERSPEED_MARGIN_10 to stringResource(R.string.overspeed_margin_10),
            AppSettings.OVERSPEED_MARGIN_15 to stringResource(R.string.overspeed_margin_15),
        ),
        selectedValue = AppSettings.normalizeOverspeedMargin(margin),
        onSelect = onMarginChange,
    )
}

@Composable
private fun OverspeedVoiceToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingSwitchRow(
        title = stringResource(R.string.settings_overspeed_voice_title),
        body = stringResource(R.string.settings_overspeed_voice_body),
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
private fun ThemeOptionGroup(
    mapTheme: String,
    onMapThemeChange: (String) -> Unit,
) {
    OptionGroup(
        title = stringResource(R.string.settings_theme_title),
        body = stringResource(R.string.settings_theme_body),
        options = listOf(
            AppSettings.THEME_DAY to stringResource(R.string.theme_day),
            AppSettings.THEME_NIGHT to stringResource(R.string.theme_night),
            AppSettings.THEME_AUTO to stringResource(R.string.theme_auto),
        ),
        selectedValue = AppSettings.normalizeTheme(mapTheme),
        onSelect = onMapThemeChange,
    )
}

@Composable
private fun OrientationOptionGroup(
    mapOrientation: String,
    onMapOrientationChange: (String) -> Unit,
) {
    OptionGroup(
        title = stringResource(R.string.settings_orientation_title),
        body = stringResource(R.string.settings_orientation_body),
        options = listOf(
            AppSettings.ORIENT_HEADING to stringResource(R.string.orientation_heading),
            AppSettings.ORIENT_NORTH to stringResource(R.string.orientation_north),
        ),
        selectedValue = AppSettings.normalizeOrientation(mapOrientation),
        onSelect = onMapOrientationChange,
    )
}

@Composable
private fun StartViewOptionGroup(
    startView: String,
    onStartViewChange: (String) -> Unit,
) {
    OptionGroup(
        title = stringResource(R.string.settings_start_view_title),
        body = stringResource(R.string.settings_start_view_body),
        options = listOf(
            AppSettings.START_VIEW_3D to stringResource(R.string.start_view_3d),
            AppSettings.START_VIEW_2D to stringResource(R.string.start_view_2d),
        ),
        selectedValue = AppSettings.normalizeStartView(startView),
        onSelect = onStartViewChange,
    )
}

@Composable
private fun MarkerOptionGroup(
    locationMarker: String,
    onLocationMarkerChange: (String) -> Unit,
) {
    OptionGroup(
        title = stringResource(R.string.settings_marker_title),
        body = stringResource(R.string.settings_marker_body),
        options = listOf(
            AppSettings.MARKER_AUTO to stringResource(R.string.marker_auto),
            AppSettings.MARKER_ARROW to stringResource(R.string.marker_arrow),
            AppSettings.MARKER_CAR to stringResource(R.string.marker_car),
            AppSettings.MARKER_MOTORCYCLE to stringResource(R.string.marker_motorcycle),
            AppSettings.MARKER_BICYCLE to stringResource(R.string.marker_bicycle),
            AppSettings.MARKER_SCOOTER to stringResource(R.string.marker_scooter),
            AppSettings.MARKER_TRANSIT to stringResource(R.string.marker_transit),
            AppSettings.MARKER_PERSON to stringResource(R.string.marker_person),
            AppSettings.MARKER_HIKING to stringResource(R.string.marker_hiking),
            AppSettings.MARKER_DOT to stringResource(R.string.marker_dot),
        ),
        selectedValue = AppSettings.normalizeMarker(locationMarker),
        onSelect = onLocationMarkerChange,
        columns = 3,
    )
}

@Composable
fun SettingsPanel(
    language: String,
    voiceEnabled: Boolean,
    onVoiceChange: (Boolean) -> Unit,
    dashcamEnabled: Boolean,
    onDashcamChange: (Boolean) -> Unit,
    buildings3D: Boolean,
    onBuildings3DChange: (Boolean) -> Unit,
    reliefEnabled: Boolean,
    onReliefChange: (Boolean) -> Unit,
    topoMap: Boolean,
    onTopoMapChange: (Boolean) -> Unit,
    mapTheme: String,
    onMapThemeChange: (String) -> Unit,
    mapOrientation: String,
    onMapOrientationChange: (String) -> Unit,
    locationMarker: String,
    onLocationMarkerChange: (String) -> Unit,
    showZoomButtons: Boolean,
    onShowZoomButtonsChange: (Boolean) -> Unit,
    showCompass: Boolean,
    onShowCompassChange: (Boolean) -> Unit,
    showScale: Boolean,
    onShowScaleChange: (Boolean) -> Unit,
    startView: String,
    onStartViewChange: (String) -> Unit,
    showStreetNames: Boolean,
    onShowStreetNamesChange: (Boolean) -> Unit,
    showPlaceNames: Boolean,
    onShowPlaceNamesChange: (Boolean) -> Unit,
    showPois: Boolean,
    onShowPoisChange: (Boolean) -> Unit,
    poiCategories: Set<String>,
    onPoiCategoryChange: (String, Boolean) -> Unit,
    showHouseNumbers: Boolean,
    onShowHouseNumbersChange: (Boolean) -> Unit,
    showRadarsOnMap: Boolean,
    onShowRadarsOnMapChange: (Boolean) -> Unit,
    showSpeedLimitsOnMap: Boolean,
    onShowSpeedLimitsOnMapChange: (Boolean) -> Unit,
    showTrafficSignals: Boolean,
    onShowTrafficSignalsChange: (Boolean) -> Unit,
    showRoadEvents: Boolean,
    onShowRoadEventsChange: (Boolean) -> Unit,
    showTachometer: Boolean,
    onShowTachometerChange: (Boolean) -> Unit,
    overspeedAlert: Boolean,
    onOverspeedAlertChange: (Boolean) -> Unit,
    overspeedMargin: String,
    onOverspeedMarginChange: (String) -> Unit,
    overspeedVoice: Boolean,
    onOverspeedVoiceChange: (Boolean) -> Unit,
    radarWarnings: Boolean,
    onRadarWarningsChange: (Boolean) -> Unit,
    routeBarEnabled: Boolean,
    onRouteBarEnabledChange: (Boolean) -> Unit,
    laneWarnings: Boolean,
    onLaneWarningsChange: (Boolean) -> Unit,
    autoReroute: Boolean,
    onAutoRerouteChange: (Boolean) -> Unit,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    avoidTolls: Boolean,
    onAvoidTollsChange: (Boolean) -> Unit,
    avoidHighways: Boolean,
    onAvoidHighwaysChange: (Boolean) -> Unit,
    avoidFerries: Boolean,
    onAvoidFerriesChange: (Boolean) -> Unit,
    avoidUnpaved: Boolean,
    onAvoidUnpavedChange: (Boolean) -> Unit,
    avoidTunnels: Boolean,
    onAvoidTunnelsChange: (Boolean) -> Unit,
    vehicleProfile: String,
    onVehicleProfileChange: (String) -> Unit,
    routeType: String,
    onRouteTypeChange: (String) -> Unit,
    autozoomEnabled: Boolean,
    onAutozoomEnabledChange: (Boolean) -> Unit,
    liveAlternativesEnabled: Boolean,
    onLiveAlternativesEnabledChange: (Boolean) -> Unit,
    showPlacesOnRoute: Boolean,
    onShowPlacesOnRouteChange: (Boolean) -> Unit,
    signColorByCountry: Boolean,
    onSignColorByCountryChange: (Boolean) -> Unit,
    offline: Boolean = false,
    unitsMode: String,
    onUnitsModeChange: (String) -> Unit,
    timeFormat24h: Boolean,
    onTimeFormat24hChange: (Boolean) -> Unit,
    onLanguageSelect: (String) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AdaptivePanelWidth(
        maxPanelWidth = SettingsPanelMaxWidth,
        wideAt = 640.dp,
        modifier = modifier,
    ) { wide ->
        Surface(
            shape = PanelShape,
            color = RetroCream,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            PanelHeader(
                icon = painterResource(R.drawable.ic_settings),
                title = stringResource(R.string.settings_title),
                onClose = onClose,
                accent = RetroPlum,
                accentSoft = RetroPlumSoft,
            )

            SettingsSectionTitle(stringResource(R.string.settings_section_vehicle), accent = RetroSky)
            OptionHeading(
                title = stringResource(R.string.settings_profile_title),
                body = stringResource(R.string.settings_profile_body),
            )
            OptionButtons(
                options = vehicleProfileOptions(),
                selectedValue = AppSettings.normalizeProfile(vehicleProfile),
                onSelect = onVehicleProfileChange,
                columns = if (wide) 6 else 3,
            )

            SettingsSectionTitle(stringResource(R.string.settings_section_navigation), accent = RetroTeal)
            SettingSwitchGrid(
                items = listOf(
                    SwitchOption(
                        title = stringResource(R.string.settings_voice_title),
                        body = stringResource(R.string.settings_voice_body),
                        checked = voiceEnabled,
                        onCheckedChange = onVoiceChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_radar_title),
                        body = stringResource(R.string.settings_radar_body),
                        checked = radarWarnings,
                        onCheckedChange = onRadarWarningsChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_route_bar_title),
                        body = stringResource(R.string.settings_route_bar_body),
                        checked = routeBarEnabled,
                        onCheckedChange = onRouteBarEnabledChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_lane_title),
                        body = stringResource(R.string.settings_lane_body),
                        checked = laneWarnings,
                        onCheckedChange = onLaneWarningsChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_auto_reroute_title),
                        body = stringResource(R.string.settings_auto_reroute_body),
                        checked = autoReroute,
                        onCheckedChange = onAutoRerouteChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_keep_screen_title),
                        body = stringResource(R.string.settings_keep_screen_body),
                        checked = keepScreenOn,
                        onCheckedChange = onKeepScreenOnChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_tachometer_title),
                        body = stringResource(R.string.settings_tachometer_body),
                        checked = showTachometer,
                        onCheckedChange = onShowTachometerChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_autozoom_title),
                        body = stringResource(R.string.settings_autozoom_body),
                        checked = autozoomEnabled,
                        onCheckedChange = onAutozoomEnabledChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_live_alternatives_title),
                        body = stringResource(R.string.settings_live_alternatives_body),
                        checked = liveAlternativesEnabled,
                        onCheckedChange = onLiveAlternativesEnabledChange,
                    ),
                ),
                columns = if (wide) 2 else 1,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_overspeed_title),
                body = stringResource(R.string.settings_overspeed_body),
                checked = overspeedAlert,
                onCheckedChange = onOverspeedAlertChange,
            )
            if (overspeedAlert) {
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            OverspeedMarginGroup(overspeedMargin, onOverspeedMarginChange)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OverspeedVoiceToggle(overspeedVoice, onOverspeedVoiceChange)
                        }
                    }
                } else {
                    OverspeedMarginGroup(overspeedMargin, onOverspeedMarginChange)
                    OverspeedVoiceToggle(overspeedVoice, onOverspeedVoiceChange)
                }
            }

            SettingsSectionTitle(stringResource(R.string.settings_section_route), accent = RetroPlum)
            OptionHeading(
                title = stringResource(R.string.settings_route_type_title),
                body = stringResource(R.string.settings_route_type_body),
            )
            OptionButtons(
                options = listOf(
                    AppSettings.ROUTE_FASTEST to stringResource(R.string.route_type_fastest),
                    AppSettings.ROUTE_SHORTEST to stringResource(R.string.route_type_shortest),
                    AppSettings.ROUTE_ECONOMICAL to stringResource(R.string.route_type_economical),
                    AppSettings.ROUTE_SCENIC to stringResource(R.string.route_type_scenic),
                ),
                selectedValue = AppSettings.normalizeRouteType(routeType),
                onSelect = onRouteTypeChange,
                columns = if (wide) 4 else 2,
            )
            val normalizedRouteType = AppSettings.normalizeRouteType(routeType)
            if (normalizedRouteType == AppSettings.ROUTE_ECONOMICAL) {
                Text(
                    text = stringResource(R.string.route_type_economical_note),
                    color = RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            } else if (normalizedRouteType == AppSettings.ROUTE_SCENIC) {
                Text(
                    text = stringResource(R.string.route_type_scenic_note),
                    color = RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (offline) {
                Text(
                    text = stringResource(R.string.settings_route_type_offline),
                    color = RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            SettingSwitchGrid(
                items = listOf(
                    SwitchOption(
                        title = stringResource(R.string.settings_avoid_tolls_title),
                        checked = avoidTolls,
                        onCheckedChange = onAvoidTollsChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_avoid_highways_title),
                        checked = avoidHighways,
                        onCheckedChange = onAvoidHighwaysChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_avoid_ferries_title),
                        checked = avoidFerries,
                        onCheckedChange = onAvoidFerriesChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_avoid_unpaved_title),
                        checked = avoidUnpaved,
                        onCheckedChange = onAvoidUnpavedChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_avoid_tunnels_title),
                        checked = avoidTunnels,
                        onCheckedChange = onAvoidTunnelsChange,
                    ),
                    SwitchOption(
                        title = stringResource(R.string.settings_places_route_title),
                        body = stringResource(R.string.settings_places_route_body),
                        checked = showPlacesOnRoute,
                        onCheckedChange = onShowPlacesOnRouteChange,
                    ),
                ),
                columns = if (wide) 3 else 2,
            )

            SettingsSectionTitle(stringResource(R.string.settings_section_map), accent = RetroCoral)
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        ThemeOptionGroup(mapTheme, onMapThemeChange)
                        OrientationOptionGroup(mapOrientation, onMapOrientationChange)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        StartViewOptionGroup(startView, onStartViewChange)
                        MarkerOptionGroup(locationMarker, onLocationMarkerChange)
                    }
                }
            } else {
                ThemeOptionGroup(mapTheme, onMapThemeChange)
                OrientationOptionGroup(mapOrientation, onMapOrientationChange)
                StartViewOptionGroup(startView, onStartViewChange)
                MarkerOptionGroup(locationMarker, onLocationMarkerChange)
            }
            val mapSwitchesTop = listOf(
                SwitchOption(
                    title = stringResource(R.string.settings_buildings_title),
                    body = stringResource(R.string.settings_buildings_body),
                    checked = buildings3D,
                    onCheckedChange = onBuildings3DChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_relief_title),
                    body = stringResource(R.string.settings_relief_body),
                    checked = reliefEnabled,
                    onCheckedChange = onReliefChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_topo_title),
                    body = stringResource(R.string.settings_topo_body),
                    checked = topoMap,
                    onCheckedChange = onTopoMapChange,
                ),
            )
            SettingSwitchGrid(
                items = mapSwitchesTop,
                columns = if (wide) 2 else 1,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_pois_title),
                body = stringResource(R.string.settings_pois_body),
                checked = showPois,
                onCheckedChange = onShowPoisChange,
            )
            if (showPois) {
                Text(
                    text = stringResource(R.string.settings_poi_categories_title),
                    color = RetroInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                )
                val categoryLabels = listOf(
                    "food" to stringResource(R.string.poi_category_food),
                    "fuel" to stringResource(R.string.poi_category_fuel),
                    "parking" to stringResource(R.string.poi_category_parking),
                    "lodging" to stringResource(R.string.poi_category_lodging),
                    "health" to stringResource(R.string.poi_category_health),
                    "shopping" to stringResource(R.string.poi_category_shopping),
                    "transit" to stringResource(R.string.poi_category_transit),
                    "leisure" to stringResource(R.string.poi_category_leisure),
                )
                SettingSwitchGrid(
                    items = categoryLabels.map { (key, label) ->
                        SwitchOption(
                            title = label,
                            checked = key in poiCategories,
                            onCheckedChange = { enabled -> onPoiCategoryChange(key, enabled) },
                        )
                    },
                    columns = 2,
                )
            }
            val mapSwitchesBottom = listOf(
                SwitchOption(
                    title = stringResource(R.string.settings_street_names_title),
                    body = stringResource(R.string.settings_street_names_body),
                    checked = showStreetNames,
                    onCheckedChange = onShowStreetNamesChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_place_names_title),
                    body = stringResource(R.string.settings_place_names_body),
                    checked = showPlaceNames,
                    onCheckedChange = onShowPlaceNamesChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_housenumbers_title),
                    body = stringResource(R.string.settings_housenumbers_body),
                    checked = showHouseNumbers,
                    onCheckedChange = onShowHouseNumbersChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_zoom_buttons_title),
                    body = stringResource(R.string.settings_zoom_buttons_body),
                    checked = showZoomButtons,
                    onCheckedChange = onShowZoomButtonsChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_show_compass_title),
                    body = stringResource(R.string.settings_show_compass_body),
                    checked = showCompass,
                    onCheckedChange = onShowCompassChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_show_scale_title),
                    body = stringResource(R.string.settings_show_scale_body),
                    checked = showScale,
                    onCheckedChange = onShowScaleChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_map_radars_title),
                    body = stringResource(R.string.settings_map_radars_body),
                    checked = showRadarsOnMap,
                    onCheckedChange = onShowRadarsOnMapChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_map_limits_title),
                    body = stringResource(R.string.settings_map_limits_body),
                    checked = showSpeedLimitsOnMap,
                    onCheckedChange = onShowSpeedLimitsOnMapChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_map_signals_title),
                    body = stringResource(R.string.settings_map_signals_body),
                    checked = showTrafficSignals,
                    onCheckedChange = onShowTrafficSignalsChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_map_events_title),
                    body = stringResource(R.string.settings_map_events_body),
                    checked = showRoadEvents,
                    onCheckedChange = onShowRoadEventsChange,
                ),
                SwitchOption(
                    title = stringResource(R.string.settings_sign_color_title),
                    body = stringResource(R.string.settings_sign_color_body),
                    checked = signColorByCountry,
                    onCheckedChange = onSignColorByCountryChange,
                ),
            )
            SettingSwitchGrid(
                items = mapSwitchesBottom,
                columns = if (wide) 2 else 1,
            )

            SettingsSectionTitle(stringResource(R.string.settings_section_units), accent = RetroMustard)
            OptionHeading(
                title = stringResource(R.string.settings_units_title),
                body = stringResource(R.string.settings_units_body),
            )
            OptionButtons(
                options = listOf(
                    AppSettings.UNITS_AUTO to stringResource(R.string.units_auto),
                    AppSettings.UNITS_METRIC to stringResource(R.string.units_metric),
                    AppSettings.UNITS_IMPERIAL to stringResource(R.string.units_imperial),
                ),
                selectedValue = AppSettings.normalizeUnits(unitsMode),
                onSelect = onUnitsModeChange,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_time24_title),
                body = stringResource(R.string.settings_time24_body),
                checked = timeFormat24h,
                onCheckedChange = onTimeFormat24hChange,
            )

            SettingsSectionTitle(stringResource(R.string.settings_section_app), accent = RetroMint)
            SettingSwitchRow(
                title = stringResource(R.string.settings_dashcam_title),
                body = stringResource(R.string.settings_dashcam_body),
                checked = dashcamEnabled,
                onCheckedChange = onDashcamChange,
            )
            OfflineEntryCard(onOpenOfflineMaps = onOpenOfflineMaps)
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        LanguageSection(language = language, onLanguageSelect = onLanguageSelect)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        AttributionSection()
                    }
                }
                Spacer(Modifier.height(6.dp))
            } else {
                Spacer(Modifier.height(12.dp))
                LanguageSection(language = language, onLanguageSelect = onLanguageSelect)
                Spacer(Modifier.height(12.dp))
                AttributionSection()
            }

            Spacer(Modifier.height(12.dp))
            SettingsSectionTitle(stringResource(R.string.settings_section_about), accent = RetroSky)
            AboutSection()
        }
        }
    }
}

@Composable
private fun OfflineEntryCard(onOpenOfflineMaps: () -> Unit) {
    Surface(
        shape = PanelShape,
        color = RetroSoft,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .pressSink()
            .plainClickable(onClick = onOpenOfflineMaps),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(RetroTeal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_offline),
                    contentDescription = null,
                    tint = RetroCream,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.offline_title),
                    color = RetroInk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = stringResource(R.string.settings_offline_body),
                    color = RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "›",
                color = RetroMuted,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LanguageSection(
    language: String,
    onLanguageSelect: (String) -> Unit,
) {
    Text(
        text = stringResource(R.string.settings_language_title),
        color = RetroInk,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(1.dp))
    Text(
        text = stringResource(R.string.settings_language_body),
        color = RetroMuted,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    )
    Spacer(Modifier.height(6.dp))
    LanguageOptions(
        language = language,
        onLanguageSelect = onLanguageSelect,
    )
}

@Composable
private fun AttributionSection() {
    Text(
        text = stringResource(R.string.settings_attribution_title),
        color = RetroInk,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(4.dp))
    AttributionLinks()
}

@Composable
private fun AttributionLinks() {
    val uriHandler = LocalUriHandler.current
    val openLink: (String) -> Unit = { url ->
        try {
            uriHandler.openUri(url)
        } catch (error: RuntimeException) {
            Log.w(PANELS_TAG, "Could not open link: $url", error)
        }
    }
    val linkStyleSize = 11.sp
    val linkColor = RetroMuted
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.attribution_copyright),
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Spacer(Modifier.width(3.dp))
            AttributionLink(
                label = stringResource(R.string.attribution_osm),
                onClick = { openLink("https://www.openstreetmap.org/copyright") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Text(text = " · ", color = linkColor, fontSize = linkStyleSize)
            AttributionLink(
                label = stringResource(R.string.attribution_openmaptiles),
                onClick = { openLink("https://www.openmaptiles.org/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Text(text = " · ", color = linkColor, fontSize = linkStyleSize)
            AttributionLink(
                label = stringResource(R.string.attribution_openfreemap),
                onClick = { openLink("https://openfreemap.org/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.attribution_road_events),
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Spacer(Modifier.width(3.dp))
            AttributionLink(
                label = stringResource(R.string.attribution_osm),
                onClick = { openLink("https://www.openstreetmap.org/copyright") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Text(text = " · ", color = linkColor, fontSize = linkStyleSize)
            AttributionLink(
                label = "Overpass API",
                onClick = { openLink("https://overpass-api.de/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.attribution_relief),
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Spacer(Modifier.width(3.dp))
            AttributionLink(
                label = stringResource(R.string.attribution_mapterhorn),
                onClick = { openLink("https://mapterhorn.com/attribution") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.attribution_topographic),
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Spacer(Modifier.width(3.dp))
            AttributionLink(
                label = "OpenTopoMap",
                onClick = { openLink("https://opentopomap.org/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.attribution_route),
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Spacer(Modifier.width(3.dp))
            AttributionLink(
                label = stringResource(R.string.attribution_valhalla),
                onClick = { openLink("https://valhalla.github.io/valhalla/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
            Text(text = " · ", color = linkColor, fontSize = linkStyleSize)
            AttributionLink(
                label = stringResource(R.string.attribution_fossgis),
                onClick = { openLink("https://www.fossgis.de/") },
                color = linkColor,
                fontSize = linkStyleSize,
            )
        }
    }
}

@Composable
private fun AttributionLink(
    label: String,
    onClick: () -> Unit,
    color: androidx.compose.ui.graphics.Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    Text(
        text = label,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val version: String?) : UpdateUiState
    data class Available(val version: String, val url: String) : UpdateUiState
    data object NoReleases : UpdateUiState
    data object Error : UpdateUiState
}

private fun appVersionName(context: Context): String = runCatching {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    info.versionName.orEmpty()
}.getOrDefault("")

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val appVersion = remember(context) { appVersionName(context) }
    var status by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    val openLink: (String) -> Unit = { url ->
        try {
            uriHandler.openUri(url)
        } catch (error: RuntimeException) {
            Log.w(PANELS_TAG, "Could not open link: $url", error)
        }
    }
    Surface(
        shape = PanelShape,
        color = RetroSoft,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                color = RetroInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.about_version, appVersion),
                color = RetroMuted,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_creator),
                color = RetroInk,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.about_created),
                color = RetroInk,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AboutActionButton(
                    text = stringResource(R.string.about_check_update),
                    color = RetroTeal,
                    enabled = status != UpdateUiState.Checking,
                    onClick = {
                        status = UpdateUiState.Checking
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                UpdateChecker.check(appVersion)
                            }
                            status = when (result) {
                                is UpdateCheckResult.UpToDate ->
                                    UpdateUiState.UpToDate(result.latestVersion)
                                is UpdateCheckResult.Available ->
                                    UpdateUiState.Available(result.latestVersion, result.url)
                                UpdateCheckResult.NoReleases -> UpdateUiState.NoReleases
                                UpdateCheckResult.Error -> UpdateUiState.Error
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                AboutActionButton(
                    text = stringResource(R.string.about_share),
                    color = RetroSky,
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                resources.getString(R.string.about_share_text),
                            )
                        }
                        try {
                            context.startActivity(
                                Intent.createChooser(
                                    share,
                                    resources.getString(R.string.about_share_chooser),
                                ),
                            )
                        } catch (error: RuntimeException) {
                            Log.w(PANELS_TAG, "Could not share", error)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val statusText = updateStatusText(status, appVersion)
            if (statusText != null) {
                Spacer(Modifier.height(6.dp))
                val available = status as? UpdateUiState.Available
                Text(
                    text = statusText,
                    color = if (available != null) RetroTeal else RetroMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (available != null) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = if (available != null) {
                        Modifier.clickable { openLink(available.url) }
                    } else {
                        Modifier
                    },
                )
            }
        }
    }
}

@Composable
private fun updateStatusText(status: UpdateUiState, appVersion: String): String? = when (status) {
    UpdateUiState.Idle -> null
    UpdateUiState.Checking -> stringResource(R.string.about_checking)
    is UpdateUiState.UpToDate ->
        stringResource(R.string.about_up_to_date, status.version ?: appVersion)
    is UpdateUiState.Available ->
        stringResource(R.string.about_update_available, status.version)
    UpdateUiState.NoReleases -> stringResource(R.string.about_no_releases)
    UpdateUiState.Error -> stringResource(R.string.about_check_error)
}

@Composable
private fun AboutActionButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = PanelShape,
        color = if (enabled) color else RetroBorder,
        contentColor = RetroOnAccent,
        shadowElevation = 4.dp,
        modifier = modifier
            .height(40.dp)
            .pressSink(),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
