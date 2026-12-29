package com.nvgps.app.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroSoft
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink

private val PanelShape = RoundedCornerShape(0.dp)
private const val PANELS_TAG = "NoriqPanels"

@Composable
private fun PanelHeader(
    icon: Painter,
    title: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(RetroSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = RetroTeal,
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
    Surface(
        shape = PanelShape,
        color = RetroCream,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeader(
                icon = painterResource(R.drawable.ic_favorite),
                title = stringResource(R.string.favorites_title),
                onClose = onClose,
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
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    favorites.forEachIndexed { index, place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressSink()
                                .clickable { onSelect(place) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(RetroSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_location_pin),
                                    contentDescription = null,
                                    tint = RetroTeal,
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
                                    tint = RetroMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (index < favorites.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(RetroHairline),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageOptions(
    language: String,
    onLanguageSelect: (String) -> Unit,
) {
    val options = listOf(
        AppSettings.LANGUAGE_SPANISH to stringResource(R.string.language_spanish),
        AppSettings.LANGUAGE_ENGLISH to stringResource(R.string.language_english),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (code, label) ->
            val selected = AppSettings.normalizeLanguage(language) == code
            Surface(
                onClick = { onLanguageSelect(code) },
                shape = PanelShape,
                color = if (selected) RetroTeal else RetroSoft,
                contentColor = if (selected) RetroOnAccent else RetroInk,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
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
fun SettingsPanel(
    language: String,
    voiceEnabled: Boolean,
    onVoiceChange: (Boolean) -> Unit,
    dashcamEnabled: Boolean,
    onDashcamChange: (Boolean) -> Unit,
    onLanguageSelect: (String) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = PanelShape,
        color = RetroCream,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            PanelHeader(
                icon = painterResource(R.drawable.ic_settings),
                title = stringResource(R.string.settings_title),
                onClose = onClose,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RetroSoft)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_voice_title),
                        color = RetroInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_voice_body),
                        color = RetroMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = onVoiceChange,
                    modifier = Modifier.pressSink(),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RetroOnAccent,
                        checkedTrackColor = RetroTeal,
                        uncheckedThumbColor = RetroMuted,
                        uncheckedTrackColor = RetroBorder,
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RetroSoft)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_dashcam_title),
                        color = RetroInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_dashcam_body),
                        color = RetroMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = dashcamEnabled,
                    onCheckedChange = onDashcamChange,
                    modifier = Modifier.pressSink(),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RetroOnAccent,
                        checkedTrackColor = RetroTeal,
                        uncheckedThumbColor = RetroMuted,
                        uncheckedTrackColor = RetroBorder,
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(RetroInk),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_offline),
                            contentDescription = null,
                            tint = RetroCream,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.offline_title),
                            color = RetroInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_offline_body),
                            color = RetroMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "›",
                        color = RetroMuted,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.settings_language_title),
                color = RetroInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.settings_language_body),
                color = RetroMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(8.dp))
            LanguageOptions(
                language = language,
                onLanguageSelect = onLanguageSelect,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.settings_attribution_title),
                color = RetroInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            AttributionLinks()
        }
    }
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

@Composable
fun LanguagePanel(
    language: String,
    onLanguageSelect: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = PanelShape,
        color = RetroCream,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeader(
                icon = painterResource(R.drawable.ic_language),
                title = stringResource(R.string.language_title),
                onClose = onClose,
            )
            Spacer(Modifier.height(12.dp))
            LanguageOptions(
                language = language,
                onLanguageSelect = onLanguageSelect,
            )
        }
    }
}
