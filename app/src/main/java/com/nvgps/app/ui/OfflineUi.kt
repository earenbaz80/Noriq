package com.nvgps.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.R
import com.nvgps.app.offline.OfflineArea
import com.nvgps.app.offline.OfflineAreaKind
import com.nvgps.app.offline.OfflineDownloadUiState
import com.nvgps.app.offline.OfflineBackfillStatus
import com.nvgps.app.offline.OfflinePlaceResult
import com.nvgps.app.offline.OfflinePlan
import com.nvgps.app.offline.OfflinePlanner
import com.nvgps.app.offline.OfflineZone
import com.nvgps.app.offline.formatOfflineMegabytes
import com.nvgps.app.offline.formatOfflineStorage
import com.nvgps.app.offline.hasEnoughOfflineSpace
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroDisabled
import com.nvgps.app.ui.theme.RetroError
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroSand
import com.nvgps.app.ui.theme.RetroSoft
import com.nvgps.app.ui.theme.RetroSuccess
import com.nvgps.app.ui.theme.RetroSuccessSurface
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroWarning
import com.nvgps.app.ui.theme.RetroWarningSoft
import com.nvgps.app.ui.theme.RetroWarningSurface
import com.nvgps.app.ui.theme.RetroWarningText
import com.nvgps.app.ui.theme.pressSink
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor

private val OfflineUiBlue = RetroTeal
private val OfflineUiSoftBlue = RetroSoft
private val OfflineUiTextPrimary = RetroInk
private val OfflineUiTextSecondary = RetroMuted
private val OfflineUiBorder = RetroBorder
private val OfflineUiSurfaceTint = RetroSand
private val OfflineUiError = RetroError
private val OfflineUiWarning = RetroWarning
private val OfflineUiWarningSurface = RetroWarningSurface
private val OfflineUiWarningSoft = RetroWarningSoft
private val OfflineUiWarningText = RetroWarningText

sealed interface PlacePickerState {
    data object Idle : PlacePickerState
    data object Searching : PlacePickerState
    data class Results(val places: List<OfflinePlaceResult>) : PlacePickerState
    data class SearchError(val message: String) : PlacePickerState
    data class Preparing(val place: OfflinePlaceResult) : PlacePickerState
    data class Ready(
        val place: OfflinePlaceResult,
        val area: OfflineArea,
        val plan: OfflinePlan,
    ) : PlacePickerState
    data class PrepareError(
        val place: OfflinePlaceResult,
        val message: String,
    ) : PlacePickerState
}

@Composable
private fun areaKindLabel(kind: OfflineAreaKind): String = stringResource(
    when (kind) {
        OfflineAreaKind.COUNTRY -> R.string.offline_kind_country
        OfflineAreaKind.REGION -> R.string.offline_kind_region
        OfflineAreaKind.CITY -> R.string.offline_kind_city
        OfflineAreaKind.CIRCLE -> R.string.offline_kind_circle
    },
)

@Composable
fun OfflineOutsideNotice(
    zoneName: String,
    distanceKm: Double,
    onGoToNearest: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = OfflineUiWarningSurface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(OfflineUiWarningSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_warning),
                        contentDescription = null,
                        tint = OfflineUiWarning,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.offline_outside_title),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiWarningText,
                        lineHeight = 17.sp,
                    )
                    Text(
                        text = stringResource(
                            R.string.offline_outside_body,
                            zoneName,
                            formatOfflineDistance(distanceKm),
                        ),
                        fontSize = 11.5.sp,
                        color = OfflineUiWarningText,
                        lineHeight = 15.sp,
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Button(
                onClick = onGoToNearest,
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OfflineUiWarningSoft,
                    contentColor = OfflineUiWarningText,
                ),
                elevation = null,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .pressSink(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_location_pin),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.offline_outside_action),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
fun OfflineMissingNotice(
    onOpenOffline: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = OfflineUiWarningSurface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(OfflineUiWarningSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_warning),
                        contentDescription = null,
                        tint = OfflineUiWarning,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.offline_no_network_subtitle),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OfflineUiWarningText,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(9.dp))
            Button(
                onClick = onOpenOffline,
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OfflineUiWarningSoft,
                    contentColor = OfflineUiWarningText,
                ),
                elevation = null,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .pressSink(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_offline),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.offline_title),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

private fun formatOfflineDistance(distanceKm: Double): String {
    return if (distanceKm >= 10.0) {
        String.format(Locale.US, "%.0f", distanceKm) + " km"
    } else {
        String.format(Locale.US, "%.1f", distanceKm).replace('.', ',') + " km"
    }
}

private fun formatOfflineRadius(radiusKm: Double): String {
    return if (radiusKm == floor(radiusKm)) {
        radiusKm.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", radiusKm).replace('.', ',')
    }
}

private fun formatOfflineCoordinate(value: Double): String {
    return String.format(Locale.US, "%.4f", value).replace('.', ',')
}

@Composable
fun OfflinePanel(
    zones: List<OfflineZone>,
    forceOffline: Boolean,
    offlineActive: Boolean,
    isOnline: Boolean,
    notice: String?,
    noticeIsWarning: Boolean,
    freeSpaceBytes: Long,
    wifiOnly: Boolean,
    osmStatuses: Map<String, OfflineBackfillStatus>,
    placeStatuses: Map<String, OfflineBackfillStatus>,
    onToggleForceOffline: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onDownloadZone: () -> Unit,
    onViewZone: (OfflineZone) -> Unit,
    onUpdateZone: (OfflineZone) -> Unit,
    onDeleteZone: (OfflineZone) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.98f),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(OfflineUiSoftBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_offline),
                        contentDescription = null,
                        tint = OfflineUiBlue,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.offline_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Text(
                        text = stringResource(
                            when {
                                offlineActive -> R.string.offline_active_subtitle
                                !isOnline -> R.string.offline_no_network_subtitle
                                else -> R.string.offline_subtitle
                            },
                        ),
                        fontSize = 12.sp,
                        color = OfflineUiTextSecondary,
                        lineHeight = 15.sp,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .pressSink(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.offline_close),
                        tint = OfflineUiTextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (notice != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color = if (noticeIsWarning) OfflineUiWarningSurface else RetroSuccessSurface,
                ) {
                    Text(
                        text = notice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (noticeIsWarning) OfflineUiWarningText else RetroSuccess,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = OfflineUiSurfaceTint,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.offline_switch_title),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OfflineUiTextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.offline_switch_body),
                            fontSize = 11.5.sp,
                            color = OfflineUiTextSecondary,
                            lineHeight = 14.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = forceOffline,
                        onCheckedChange = onToggleForceOffline,
                        enabled = zones.isNotEmpty(),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = OfflineUiSurfaceTint,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.offline_wifi_only_title),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OfflineUiTextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.offline_wifi_only_body),
                            fontSize = 11.5.sp,
                            color = OfflineUiTextSecondary,
                            lineHeight = 14.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = wifiOnly,
                        onCheckedChange = onToggleWifiOnly,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDownloadZone,
                enabled = isOnline,
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OfflineUiBlue,
                    contentColor = RetroOnAccent,
                    disabledContainerColor = RetroDisabled,
                    disabledContentColor = RetroOnAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pressSink(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_offline),
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.offline_download_button),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (isOnline) R.string.offline_network_note else R.string.offline_need_network,
                ),
                fontSize = 11.5.sp,
                color = OfflineUiTextSecondary,
                lineHeight = 15.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.offline_routing_license_note),
                fontSize = 10.5.sp,
                color = OfflineUiTextSecondary,
                lineHeight = 14.sp,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = OfflineUiSurfaceTint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        R.string.offline_storage_free,
                        formatOfflineStorage(freeSpaceBytes),
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = OfflineUiTextPrimary,
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = RetroHairline)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.offline_zones_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = OfflineUiTextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (zones.isNotEmpty()) {
                    Text(
                        text = formatOfflineMegabytes(zones.sumOf { it.sizeBytes }),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = OfflineUiTextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (zones.isEmpty()) {
                Text(
                    text = stringResource(R.string.offline_zones_empty),
                    fontSize = 13.sp,
                    color = OfflineUiTextSecondary,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 210.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    zones.forEachIndexed { index, zone ->
                        OfflineZoneRow(
                            zone = zone,
                            osmStatus = osmStatuses[zone.id] ?: OfflineBackfillStatus.PENDING,
                            placeStatus = placeStatuses[zone.id] ?: OfflineBackfillStatus.PENDING,
                            updateEnabled = isOnline,
                            onView = { onViewZone(zone) },
                            onUpdate = { onUpdateZone(zone) },
                            onDelete = { onDeleteZone(zone) },
                        )
                        if (index < zones.lastIndex) {
                            HorizontalDivider(color = RetroHairline)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineZoneRow(
    zone: OfflineZone,
    osmStatus: OfflineBackfillStatus,
    placeStatus: OfflineBackfillStatus,
    updateEnabled: Boolean,
    onView: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
) {
    val updatedText = remember(zone.updatedAt) {
        if (zone.updatedAt <= 0L) {
            ""
        } else {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(zone.updatedAt))
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(0.dp))
                .background(OfflineUiSoftBlue),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_map),
                contentDescription = null,
                tint = OfflineUiBlue,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = zone.name,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = OfflineUiTextPrimary,
            )
            Text(
                text = if (zone.kind == OfflineAreaKind.CIRCLE && !zone.hasPolygon) {
                    stringResource(
                        R.string.offline_zone_details,
                        formatOfflineRadius(zone.radiusKm),
                        formatOfflineCoordinate(zone.centerLat),
                        formatOfflineCoordinate(zone.centerLon),
                    )
                } else {
                    stringResource(
                        R.string.offline_zone_details_place,
                        areaKindLabel(zone.kind),
                        formatOfflineCoordinate(zone.centerLat),
                        formatOfflineCoordinate(zone.centerLon),
                    )
                },
                fontSize = 11.sp,
                color = OfflineUiTextSecondary,
            )
            Text(
                text = formatOfflineMegabytes(zone.sizeBytes),
                fontSize = 11.sp,
                color = OfflineUiTextSecondary,
                fontWeight = FontWeight.Medium,
            )
            if (updatedText.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.offline_zone_updated_at, updatedText),
                    fontSize = 11.sp,
                    color = OfflineUiTextSecondary,
                )
            }
            Spacer(Modifier.height(4.dp))
            OfflineStatusLine(
                status = osmStatus,
                updatingRes = R.string.offline_osm_updating,
                updatedRes = R.string.offline_osm_updated,
                pendingRes = R.string.offline_osm_pending,
            )
            Spacer(Modifier.height(2.dp))
            OfflineStatusLine(
                status = placeStatus,
                updatingRes = R.string.offline_places_updating,
                updatedRes = R.string.offline_places_updated,
                pendingRes = R.string.offline_places_pending,
            )
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onUpdate,
                enabled = updateEnabled,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.pressSink(),
            ) {
                Text(
                    text = stringResource(R.string.offline_update),
                    color = if (updateEnabled) OfflineUiBlue else RetroDisabled,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
            }
        }
        TextButton(
            onClick = onView,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier
                .widthIn(min = 44.dp)
                .pressSink(),
        ) {
            Text(
                text = stringResource(R.string.offline_view),
                color = OfflineUiBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            )
        }
        TextButton(
            onClick = onDelete,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier
                .widthIn(min = 48.dp)
                .pressSink(),
        ) {
            Text(
                text = stringResource(R.string.offline_delete),
                color = OfflineUiError,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun OfflineStatusLine(
    status: OfflineBackfillStatus,
    updatingRes: Int,
    updatedRes: Int,
    pendingRes: Int,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (status == OfflineBackfillStatus.UPDATING) {
            CircularProgressIndicator(
                color = OfflineUiBlue,
                strokeWidth = 1.6.dp,
                modifier = Modifier.size(11.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = stringResource(
                when (status) {
                    OfflineBackfillStatus.UPDATING -> updatingRes
                    OfflineBackfillStatus.UPDATED -> updatedRes
                    OfflineBackfillStatus.PENDING -> pendingRes
                },
            ),
            fontSize = 10.5.sp,
            color = when (status) {
                OfflineBackfillStatus.UPDATING -> OfflineUiBlue
                OfflineBackfillStatus.UPDATED -> RetroSuccess
                OfflineBackfillStatus.PENDING -> OfflineUiTextSecondary
            },
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun ZoneSelectionCard(
    radiusKm: Double,
    plan: OfflinePlan,
    freeSpaceBytes: Long,
    onRadiusSelected: (Double) -> Unit,
    onCancel: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.98f),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val spaceSufficient = hasEnoughOfflineSpace(plan.estimatedBytes, freeSpaceBytes)
            Text(
                text = stringResource(R.string.offline_selection_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = OfflineUiTextPrimary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.offline_selection_body),
                fontSize = 12.5.sp,
                color = OfflineUiTextSecondary,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OfflinePlanner.RADIUS_OPTIONS_KM.forEach { option ->
                    RadiusChip(
                        label = stringResource(
                            R.string.offline_radius_option,
                            formatOfflineRadius(option),
                        ),
                        selected = option == radiusKm,
                        onClick = { onRadiusSelected(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = OfflineUiSurfaceTint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_offline),
                        contentDescription = null,
                        tint = OfflineUiBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.offline_plan_summary,
                                formatOfflineMegabytes(plan.estimatedBytes),
                                plan.tileCount,
                            ),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OfflineUiTextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.offline_selection_note),
                            fontSize = 11.sp,
                            color = OfflineUiTextSecondary,
                            lineHeight = 14.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.offline_storage_free,
                                formatOfflineStorage(freeSpaceBytes),
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (spaceSufficient) OfflineUiTextSecondary else OfflineUiWarning,
                        )
                    }
                }
            }
            if (!spaceSufficient) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color = OfflineUiWarningSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_warning),
                            contentDescription = null,
                            tint = OfflineUiWarning,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.offline_no_space_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = OfflineUiWarningText,
                                lineHeight = 17.sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    R.string.offline_no_space_body,
                                    formatOfflineStorage(plan.estimatedBytes),
                                    formatOfflineStorage(freeSpaceBytes),
                                ),
                                fontSize = 11.5.sp,
                                color = OfflineUiWarningText,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(0.dp),
                    border = BorderStroke(1.dp, OfflineUiBorder),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(46.dp)
                        .pressSink(),
                ) {
                    Text(
                        text = stringResource(R.string.offline_cancel),
                        color = OfflineUiTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                    )
                }
                Button(
                    onClick = onDownload,
                    enabled = spaceSufficient,
                    shape = RoundedCornerShape(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OfflineUiBlue,
                        contentColor = RetroOnAccent,
                        disabledContainerColor = RetroDisabled,
                        disabledContentColor = RetroOnAccent,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_offline),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(R.string.offline_download),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun PlacePickerCard(
    kind: OfflineAreaKind,
    query: String,
    state: PlacePickerState,
    isOnline: Boolean,
    freeSpaceBytes: Long,
    onKindSelected: (OfflineAreaKind) -> Unit,
    onCircleSelected: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPlaceSelected: (OfflinePlaceResult) -> Unit,
    onConfirm: (OfflinePlaceResult, OfflineArea, OfflinePlan) -> Unit,
    onCancelPreparation: () -> Unit,
    onRetryPrepare: (OfflinePlaceResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.98f),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(OfflineUiSoftBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_offline),
                        contentDescription = null,
                        tint = OfflineUiBlue,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.offline_picker_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.offline_picker_subtitle),
                        fontSize = 12.sp,
                        color = OfflineUiTextSecondary,
                        lineHeight = 15.sp,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .pressSink(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.offline_close),
                        tint = OfflineUiTextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val kinds = listOf(
                    OfflineAreaKind.COUNTRY,
                    OfflineAreaKind.REGION,
                    OfflineAreaKind.CITY,
                )
                kinds.forEach { option ->
                    RadiusChip(
                        label = areaKindLabel(option),
                        selected = option == kind,
                        onClick = { onKindSelected(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
                RadiusChip(
                    label = stringResource(R.string.offline_kind_circle),
                    selected = false,
                    onClick = onCircleSelected,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))
            when (state) {
                PlacePickerState.Idle,
                PlacePickerState.Searching,
                is PlacePickerState.Results,
                is PlacePickerState.SearchError,
                -> {
                    val placeholder = stringResource(
                        when (kind) {
                            OfflineAreaKind.COUNTRY -> R.string.offline_place_search_country
                            OfflineAreaKind.REGION -> R.string.offline_place_search_region
                            else -> R.string.offline_place_search_city
                        },
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = isOnline && state !is PlacePickerState.Searching,
                        placeholder = {
                            Text(
                                text = placeholder,
                                fontSize = 13.5.sp,
                                color = OfflineUiTextSecondary,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    onSearch()
                                },
                                modifier = Modifier.pressSink(),
                                enabled = isOnline && query.isNotBlank() &&
                                    state !is PlacePickerState.Searching,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_search),
                                    contentDescription = stringResource(R.string.search_action),
                                    tint = if (isOnline && query.isNotBlank()) {
                                        OfflineUiBlue
                                    } else {
                                        OfflineUiBorder
                                    },
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                if (isOnline && query.isNotBlank()) onSearch()
                            },
                        ),
                        shape = RoundedCornerShape(0.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OfflineUiBlue,
                            unfocusedBorderColor = OfflineUiBorder,
                            focusedContainerColor = OfflineUiSurfaceTint,
                            unfocusedContainerColor = OfflineUiSurfaceTint,
                            disabledContainerColor = OfflineUiSurfaceTint,
                            disabledBorderColor = OfflineUiBorder,
                            disabledTextColor = OfflineUiTextSecondary,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    when (state) {
                        PlacePickerState.Idle -> Text(
                            text = stringResource(
                                if (isOnline) {
                                    R.string.offline_place_search_hint
                                } else {
                                    R.string.offline_need_network
                                },
                            ),
                            fontSize = 12.5.sp,
                            color = OfflineUiTextSecondary,
                            lineHeight = 16.sp,
                        )
                        PlacePickerState.Searching -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = OfflineUiBlue,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.offline_place_searching),
                                fontSize = 13.sp,
                                color = OfflineUiTextSecondary,
                            )
                        }
                        is PlacePickerState.Results -> {
                            if (state.places.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.offline_place_empty),
                                    fontSize = 13.sp,
                                    color = OfflineUiTextSecondary,
                                    lineHeight = 17.sp,
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    state.places.forEachIndexed { index, place ->
                                        PlaceResultRow(
                                            place = place,
                                            onClick = { onPlaceSelected(place) },
                                        )
                                        if (index < state.places.lastIndex) {
                                            HorizontalDivider(color = RetroHairline)
                                        }
                                    }
                                }
                            }
                        }
                        is PlacePickerState.SearchError -> {
                            Text(
                                text = state.message,
                                fontSize = 13.sp,
                                color = OfflineUiError,
                                lineHeight = 17.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onSearch,
                                shape = RoundedCornerShape(0.dp),
                                border = BorderStroke(1.dp, OfflineUiBorder),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                .height(40.dp)
                                .pressSink(),
                            ) {
                                Text(
                                    text = stringResource(R.string.offline_download_retry),
                                    color = OfflineUiTextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        else -> Unit
                    }
                }
                is PlacePickerState.Preparing -> {
                    Text(
                        text = state.place.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = OfflineUiBlue,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.offline_place_preparing),
                            fontSize = 13.sp,
                            color = OfflineUiTextSecondary,
                        )
                    }
                }
                is PlacePickerState.Ready -> {
                    val plan = state.plan
                    val spaceSufficient = hasEnoughOfflineSpace(plan.estimatedBytes, freeSpaceBytes)
                    Text(
                        text = state.place.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Text(
                        text = areaKindLabel(state.area.kind),
                        fontSize = 11.5.sp,
                        color = OfflineUiTextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(0.dp),
                        color = OfflineUiSurfaceTint,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_offline),
                                contentDescription = null,
                                tint = OfflineUiBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.offline_plan_summary,
                                        formatOfflineMegabytes(plan.estimatedBytes),
                                        plan.tileCount,
                                    ),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OfflineUiTextPrimary,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.offline_place_plan_note,
                                        plan.maxVectorZoom,
                                    ),
                                    fontSize = 11.sp,
                                    color = OfflineUiTextSecondary,
                                    lineHeight = 14.sp,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(
                                        R.string.offline_storage_free,
                                        formatOfflineStorage(freeSpaceBytes),
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (spaceSufficient) {
                                        OfflineUiTextSecondary
                                    } else {
                                        OfflineUiWarning
                                    },
                                )
                            }
                        }
                    }
                    if (!spaceSufficient) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(0.dp),
                            color = OfflineUiWarningSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_warning),
                                    contentDescription = null,
                                    tint = OfflineUiWarning,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.offline_no_space_title),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OfflineUiWarningText,
                                        lineHeight = 17.sp,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.offline_no_space_body,
                                            formatOfflineStorage(plan.estimatedBytes),
                                            formatOfflineStorage(freeSpaceBytes),
                                        ),
                                        fontSize = 11.5.sp,
                                        color = OfflineUiWarningText,
                                        lineHeight = 15.sp,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCancelPreparation,
                            shape = RoundedCornerShape(0.dp),
                            border = BorderStroke(1.dp, OfflineUiBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                        .height(46.dp)
                        .pressSink(),
                        ) {
                            Text(
                                text = stringResource(R.string.offline_cancel),
                                color = OfflineUiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                        Button(
                            onClick = { onConfirm(state.place, state.area, state.plan) },
                            enabled = spaceSufficient,
                            shape = RoundedCornerShape(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OfflineUiBlue,
                                contentColor = RetroOnAccent,
                                disabledContainerColor = RetroDisabled,
                                disabledContentColor = RetroOnAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .pressSink(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_offline),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = stringResource(R.string.offline_download),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
                is PlacePickerState.PrepareError -> {
                    Text(
                        text = state.place.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.message,
                        fontSize = 12.5.sp,
                        color = OfflineUiTextSecondary,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCancelPreparation,
                            shape = RoundedCornerShape(0.dp),
                            border = BorderStroke(1.dp, OfflineUiBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                            .height(44.dp)
                            .pressSink(),
                        ) {
                            Text(
                                text = stringResource(R.string.offline_cancel),
                                color = OfflineUiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                        Button(
                            onClick = { onRetryPrepare(state.place) },
                            shape = RoundedCornerShape(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OfflineUiBlue,
                                contentColor = RetroOnAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .pressSink(),
                        ) {
                            Text(
                                text = stringResource(R.string.offline_download_retry),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceResultRow(
    place: OfflinePlaceResult,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressSink()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 2.dp),
    ) {
        Text(
            text = place.name,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = OfflineUiTextPrimary,
        )
        Text(
            text = place.displayName,
            fontSize = 11.sp,
            color = OfflineUiTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun RadiusChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        color = if (selected) OfflineUiBlue else OfflineUiSurfaceTint,
        contentColor = if (selected) RetroOnAccent else OfflineUiTextPrimary,
        modifier = modifier
            .height(40.dp)
            .pressSink(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
            )
        }
    }
}

@Composable
fun OfflineDownloadCard(
    state: OfflineDownloadUiState,
    cancelling: Boolean,
    isUpdate: Boolean = false,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.98f),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (state) {
                OfflineDownloadUiState.Idle -> Unit
                is OfflineDownloadUiState.Running -> {
                    Text(
                        text = stringResource(
                            if (isUpdate) R.string.offline_updating_title
                            else R.string.offline_downloading_title,
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    val fraction = if (state.total > 0) {
                        (state.done.toFloat() / state.total).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(0.dp))
                            .background(OfflineUiSoftBlue),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(0.dp))
                                .background(OfflineUiBlue),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (state.total <= 0) {
                            stringResource(
                                if (isUpdate) R.string.offline_updating_prepare
                                else R.string.offline_downloading_prepare,
                            )
                        } else {
                            stringResource(
                                R.string.offline_downloading_progress,
                                state.done,
                                state.total,
                                formatOfflineMegabytes(state.bytes),
                            )
                        },
                        fontSize = 12.5.sp,
                        color = OfflineUiTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !cancelling,
                            shape = RoundedCornerShape(0.dp),
                            border = BorderStroke(1.dp, OfflineUiBorder),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .pressSink(),
                        ) {
                            Text(
                                text = stringResource(
                                    if (cancelling) R.string.offline_cancelling else R.string.offline_cancel,
                                ),
                                color = OfflineUiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                OfflineDownloadUiState.WaitingForWifi -> {
                    Text(
                        text = stringResource(
                            if (isUpdate) R.string.offline_update_waiting_title
                            else R.string.offline_waiting_wifi_title,
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(0.dp),
                        color = OfflineUiWarningSurface,
                    ) {
                        Text(
                            text = stringResource(
                                if (isUpdate) R.string.offline_update_waiting_body
                                else R.string.offline_waiting_wifi_body,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            fontSize = 12.5.sp,
                            color = OfflineUiWarningText,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !cancelling,
                            shape = RoundedCornerShape(0.dp),
                            border = BorderStroke(1.dp, OfflineUiBorder),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .pressSink(),
                        ) {
                            Text(
                                text = stringResource(
                                    if (cancelling) R.string.offline_cancelling else R.string.offline_cancel,
                                ),
                                color = OfflineUiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                is OfflineDownloadUiState.Failed -> {
                    Text(
                        text = stringResource(
                            if (isUpdate) R.string.offline_update_error_title
                            else R.string.offline_download_error_title,
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfflineUiTextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.message,
                        fontSize = 12.5.sp,
                        color = OfflineUiTextSecondary,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onClose,
                            shape = RoundedCornerShape(0.dp),
                            border = BorderStroke(1.dp, OfflineUiBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                            .height(44.dp)
                            .pressSink(),
                        ) {
                            Text(
                                text = stringResource(R.string.offline_close),
                                color = OfflineUiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OfflineUiBlue,
                                contentColor = RetroOnAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .pressSink(),
                        ) {
                            Text(
                                text = stringResource(R.string.offline_download_retry),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
