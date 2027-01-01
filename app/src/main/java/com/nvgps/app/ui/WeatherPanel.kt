package com.nvgps.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.R
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroHairline
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroSky
import com.nvgps.app.ui.theme.RetroSkySoft
import com.nvgps.app.weather.WeatherApi
import com.nvgps.app.weather.WeatherReport
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data object NoLocation : WeatherUiState
    data object Error : WeatherUiState
    data class Ready(val report: WeatherReport) : WeatherUiState
}

private fun weatherConditionRes(code: Int): Int = when (code) {
    0 -> R.string.weather_clear
    1 -> R.string.weather_mainly_clear
    2 -> R.string.weather_partly_cloudy
    3 -> R.string.weather_overcast
    45, 48 -> R.string.weather_fog
    51, 53, 55, 56, 57 -> R.string.weather_drizzle
    61, 63, 65, 66, 67 -> R.string.weather_rain
    71, 73, 75, 77 -> R.string.weather_snow
    80, 81, 82 -> R.string.weather_showers
    85, 86 -> R.string.weather_snow_showers
    95, 96, 99 -> R.string.weather_thunderstorm
    else -> R.string.weather_unknown
}

private fun formatTemperature(celsius: Double, metric: Boolean): String {
    val value = if (metric) celsius else celsius * 9.0 / 5.0 + 32.0
    return if (metric) "${value.roundToInt()}°" else "${value.roundToInt()}°F"
}

private fun formatWind(kmh: Double, metric: Boolean): String =
    if (metric) "${kmh.roundToInt()} km/h"
    else "${(kmh * 0.621371).roundToInt()} mph"

private fun formatPrecipitation(mm: Double, metric: Boolean): String =
    if (metric) String.format(Locale.getDefault(), "%.1f mm", mm)
    else String.format(Locale.getDefault(), "%.2f in", mm * 0.0393701)

private fun weekdayName(date: String): String = try {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)
    if (parsed == null) {
        date
    } else {
        val name = SimpleDateFormat("EEE", Locale.getDefault()).format(parsed)
        name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
} catch (_: Exception) {
    date
}

@Composable
fun WeatherPanel(
    latitude: Double?,
    longitude: Double?,
    metric: Boolean,
    online: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var state by remember { mutableStateOf<WeatherUiState>(WeatherUiState.Loading) }
    // Redondeo a ~1 km: los fixes de GPS no deben repetir la consulta.
    val latKey = latitude?.let { (it * 100.0).roundToInt() }
    val lonKey = longitude?.let { (it * 100.0).roundToInt() }
    LaunchedEffect(latKey, lonKey, online) {
        if (latKey == null || lonKey == null) {
            state = WeatherUiState.NoLocation
            return@LaunchedEffect
        }
        if (!online) {
            state = WeatherUiState.Error
            return@LaunchedEffect
        }
        state = WeatherUiState.Loading
        val report = WeatherApi.load(latKey / 100.0, lonKey / 100.0)
        state = if (report != null) WeatherUiState.Ready(report) else WeatherUiState.Error
    }
    val today = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    }
    val tomorrow = remember {
        val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    AdaptivePanelWidth(
        maxPanelWidth = 560.dp,
        wideAt = 480.dp,
        modifier = modifier,
    ) { _ ->
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = RetroCream,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                PanelHeader(
                    icon = painterResource(R.drawable.ic_weather),
                    title = stringResource(R.string.weather_title),
                    onClose = onClose,
                    accent = RetroSky,
                    accentSoft = RetroSkySoft,
                )
                Spacer(Modifier.height(10.dp))
                when (val current = state) {
                    WeatherUiState.Loading -> WeatherMessage(stringResource(R.string.weather_loading))
                    WeatherUiState.NoLocation -> WeatherMessage(stringResource(R.string.weather_no_location))
                    WeatherUiState.Error -> WeatherMessage(stringResource(R.string.weather_error))
                    is WeatherUiState.Ready -> WeatherReportContent(
                        report = current.report,
                        metric = metric,
                        today = today,
                        tomorrow = tomorrow,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherMessage(text: String) {
    Text(
        text = text,
        color = RetroMuted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun WeatherReportContent(
    report: WeatherReport,
    metric: Boolean,
    today: String,
    tomorrow: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTemperature(report.temperatureC, metric),
                color = RetroInk,
                fontSize = 46.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(weatherConditionRes(report.weatherCode)),
                    color = RetroInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(
                        R.string.weather_feels_like,
                        formatTemperature(report.apparentC, metric),
                    ),
                    color = RetroMuted,
                    fontSize = 12.sp,
                )
            }
            val todayReport = report.days.firstOrNull()
            if (todayReport != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatTemperature(todayReport.maxC, metric),
                        color = RetroInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = formatTemperature(todayReport.minC, metric),
                        color = RetroMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WeatherStat(
                label = stringResource(R.string.weather_humidity),
                value = "${report.humidityPercent} %",
                modifier = Modifier.weight(1f),
            )
            WeatherStat(
                label = stringResource(R.string.weather_wind),
                value = formatWind(report.windKmh, metric),
                modifier = Modifier.weight(1f),
            )
            WeatherStat(
                label = stringResource(R.string.weather_precipitation),
                value = formatPrecipitation(report.precipitationMm, metric),
                modifier = Modifier.weight(1f),
            )
        }
        if (report.days.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            WeatherDivider()
            Spacer(Modifier.height(4.dp))
            report.days.forEachIndexed { index, day ->
                val label = when (day.date) {
                    today -> stringResource(R.string.weather_today)
                    tomorrow -> stringResource(R.string.weather_tomorrow)
                    else -> weekdayName(day.date)
                }
                WeatherDayRow(
                    label = label,
                    condition = stringResource(weatherConditionRes(day.weatherCode)),
                    max = formatTemperature(day.maxC, metric),
                    min = formatTemperature(day.minC, metric),
                )
                if (index < report.days.lastIndex) WeatherDivider()
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.weather_source),
            color = RetroMuted,
            fontSize = 10.sp,
            modifier = Modifier.align(Alignment.End),
        )
    }
}

@Composable
private fun WeatherStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(RetroSkySoft.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = RetroMuted,
            fontSize = 11.sp,
        )
        Text(
            text = value,
            color = RetroInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun WeatherDayRow(
    label: String,
    condition: String,
    max: String,
    min: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = RetroInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = condition,
            color = RetroMuted,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = max,
            color = RetroInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(44.dp),
        )
        Text(
            text = min,
            color = RetroMuted,
            fontSize = 13.sp,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun WeatherDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(RetroHairline),
    )
}
