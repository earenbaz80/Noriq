package com.nvgps.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.ui.theme.RetroBorder
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMint
import com.nvgps.app.ui.theme.RetroMustard
import com.nvgps.app.ui.theme.RetroPlum
import com.nvgps.app.ui.theme.RetroRose
import com.nvgps.app.ui.theme.RetroSky
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ArcCarouselItem(
    val key: String,
    val label: String,
    val description: String,
    val icon: Painter,
    val tint: Color,
    val profileKey: String? = null,
)

private fun circularDelta(index: Int, center: Float, count: Int): Float {
    var delta = index - center
    val half = count / 2f
    while (delta > half) delta -= count
    while (delta < -half) delta += count
    return delta
}

/**
 * Arco giratorio en la parte inferior central. Reúne búsqueda, favoritos, ajustes
 * y los perfiles de navegación. Se puede girar arrastrando o tocar cada botón.
 * Solo el botón central muestra su etiqueta para mantener el arco compacto.
 */
@Composable
fun BottomArcCarousel(
    activeProfile: String,
    onSearch: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onCruise: () -> Unit,
    onWeather: () -> Unit,
    onProfileSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        ArcCarouselItem(
            key = "favorites",
            label = stringResource(R.string.cd_favorites),
            description = stringResource(R.string.cd_favorites),
            icon = painterResource(R.drawable.ic_favorite),
            tint = RetroRose,
        ),
        ArcCarouselItem(
            key = "settings",
            label = stringResource(R.string.cd_settings),
            description = stringResource(R.string.cd_settings),
            icon = painterResource(R.drawable.ic_settings),
            tint = RetroPlum,
        ),
        ArcCarouselItem(
            key = "search",
            label = stringResource(R.string.search_action),
            description = stringResource(R.string.cd_search),
            icon = painterResource(R.drawable.ic_search),
            tint = RetroTeal,
        ),
        ArcCarouselItem(
            key = "cruise",
            label = stringResource(R.string.cruise_start),
            description = stringResource(R.string.cruise_title),
            icon = painterResource(R.drawable.ic_cruise),
            tint = RetroCoral,
        ),
        ArcCarouselItem(
            key = "weather",
            label = stringResource(R.string.cd_weather),
            description = stringResource(R.string.cd_weather),
            icon = painterResource(R.drawable.ic_weather),
            tint = RetroMustard,
        ),
        ArcCarouselItem(
            key = "car",
            label = stringResource(R.string.profile_car),
            description = stringResource(R.string.profile_car),
            icon = painterResource(R.drawable.ic_profile_car),
            tint = RetroSky,
            profileKey = AppSettings.PROFILE_CAR,
        ),
        ArcCarouselItem(
            key = "motorcycle",
            label = stringResource(R.string.profile_motorcycle),
            description = stringResource(R.string.profile_motorcycle),
            icon = painterResource(R.drawable.ic_profile_motorcycle),
            tint = RetroCoral,
            profileKey = AppSettings.PROFILE_MOTORCYCLE,
        ),
        ArcCarouselItem(
            key = "bicycle",
            label = stringResource(R.string.profile_bicycle),
            description = stringResource(R.string.profile_bicycle),
            icon = painterResource(R.drawable.ic_profile_bicycle),
            tint = RetroMint,
            profileKey = AppSettings.PROFILE_BICYCLE,
        ),
        ArcCarouselItem(
            key = "pedestrian",
            label = stringResource(R.string.profile_pedestrian),
            description = stringResource(R.string.profile_pedestrian),
            icon = painterResource(R.drawable.ic_profile_pedestrian),
            tint = RetroPlum,
            profileKey = AppSettings.PROFILE_PEDESTRIAN,
        ),
        ArcCarouselItem(
            key = "hiking",
            label = stringResource(R.string.profile_hiking),
            description = stringResource(R.string.profile_hiking),
            icon = painterResource(R.drawable.ic_profile_hiking),
            tint = RetroMint,
            profileKey = AppSettings.PROFILE_HIKING,
        ),
        ArcCarouselItem(
            key = "transit",
            label = stringResource(R.string.profile_transit),
            description = stringResource(R.string.profile_transit),
            icon = painterResource(R.drawable.ic_profile_transit),
            tint = RetroSky,
            profileKey = AppSettings.PROFILE_TRANSIT,
        ),
    )

    val normalizedProfile = AppSettings.normalizeProfile(activeProfile)
    val profileKeys = items.mapNotNull { it.profileKey }
    val profileStart = items.indexOfFirst { it.profileKey != null }
    val initialCenter = profileStart + profileKeys.indexOf(normalizedProfile).coerceAtLeast(0)

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val width = (screenWidth - 158.dp).coerceIn(228.dp, 320.dp)
    val wide = width >= 300.dp
    val visibleHalf = if (wide) 3 else 2
    val spacingDeg = if (wide) 22f else 27f
    val maxAngle = visibleHalf * spacingDeg
    val buttonVisual = if (wide) 44.dp else 42.dp
    val topPad = 24.dp
    val arcSpan = width - 64.dp
    val maxAngleRad = maxAngle * PI / 180.0
    val radiusDp = (arcSpan.value / (2.0 * sin(maxAngleRad))).dp
    val riseDp = radiusDp * (1f - cos(maxAngleRad).toFloat())
    val height = topPad + riseDp + 28.dp

    var position by remember { mutableFloatStateOf(initialCenter.toFloat()) }
    var motionJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragStepPx = with(density) { 54.dp.toPx() }
    val itemCount = items.size
    val nearestIndex = ((position.roundToInt() % itemCount) + itemCount) % itemCount
    val centeredItem = items[nearestIndex]

    fun animateToPosition(target: Float) {
        motionJob?.cancel()
        if (abs(target - position) < 0.001f) {
            position = target
            return
        }
        motionJob = scope.launch {
            animate(
                initialValue = position,
                targetValue = target,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) { value, _ ->
                position = value
            }
        }
    }

    // Posición equivalente más cercana a la actual para un índice del arco.
    fun wrappedTarget(index: Int): Float =
        (index + ((position - index) / itemCount).roundToInt() * itemCount).toFloat()

    // Si el modo cambia fuera del arco (ajustes, plan de ruta u otro sitio),
    // el arco gira hasta dejar centrado el icono del modo activo.
    LaunchedEffect(normalizedProfile) {
        val targetIndex = items.indexOfFirst { it.profileKey == normalizedProfile }
        if (targetIndex < 0) return@LaunchedEffect
        val nearest = ((position.roundToInt() % itemCount) + itemCount) % itemCount
        if (nearest == targetIndex) return@LaunchedEffect
        animateToPosition(wrappedTarget(targetIndex))
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .width(width)
            .height(height)
            .pointerInput(dragStepPx) {
                var startValue = 0f
                var accumulated = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        motionJob?.cancel()
                        startValue = position
                        accumulated = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumulated += dragAmount
                        position = startValue - accumulated / dragStepPx
                    },
                    onDragEnd = {
                        animateToPosition(position.roundToInt().toFloat())
                    },
                    onDragCancel = {
                        animateToPosition(position.roundToInt().toFloat())
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radiusPx = radiusDp.toPx()
            val centerX = size.width / 2f
            val pivotY = topPad.toPx() + radiusPx
            val topLeft = Offset(centerX - radiusPx, pivotY - radiusPx)
            val arcSize = Size(radiusPx * 2f, radiusPx * 2f)
            val startAngle = -90f - maxAngle
            val sweepAngle = maxAngle * 2f
            drawArc(
                color = Color.Black.copy(alpha = 0.18f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(topLeft.x, topLeft.y + 2.dp.toPx()),
                size = arcSize,
                style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = RetroCream.copy(alpha = 0.84f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = RetroBorder.copy(alpha = 0.55f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        items.forEachIndexed { index, item ->
            val delta = circularDelta(index, position, itemCount)
            val absDelta = abs(delta)
            val edge = absDelta - visibleHalf
            if (edge > 0.58f) return@forEachIndexed
            val alpha = if (edge <= 0f) 1f else (1f - edge / 0.58f).coerceIn(0f, 1f)
            if (alpha <= 0.01f) return@forEachIndexed

            val angleRad = delta * spacingDeg * PI / 180.0
            val centerX = width / 2 + radiusDp * sin(angleRad).toFloat()
            val offsetY = radiusDp * (1f - cos(angleRad).toFloat())
            val centered = absDelta < 0.5f
            val scale = if (centered) 1.08f else 1f - 0.11f * (absDelta / visibleHalf).coerceIn(0f, 1f)
            val selected = item.profileKey != null && item.profileKey == normalizedProfile

            Box(
                modifier = Modifier
                    .offset(
                        x = centerX - 24.dp,
                        y = topPad + offsetY - 24.dp,
                    )
                    .size(48.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                    }
                    .pressSink()
                    .plainClickable {
                        val profileKey = item.profileKey
                        if (profileKey != null) {
                            onProfileSelected(profileKey)
                            animateToPosition(wrappedTarget(index))
                        } else {
                            when (item.key) {
                                "search" -> onSearch()
                                "favorites" -> onFavorites()
                                "settings" -> onSettings()
                                "cruise" -> onCruise()
                                "weather" -> onWeather()
                            }
                        }
                    }
                    .semantics { contentDescription = item.description },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(buttonVisual)
                        .shadow(
                            elevation = if (centered || selected) 4.dp else 2.dp,
                            shape = CircleShape,
                            clip = false,
                        )
                        .clip(CircleShape)
                        .background(
                            if (selected) item.tint else RetroCream.copy(alpha = 0.95f),
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = when {
                                selected -> Color.White
                                centered -> item.tint.copy(alpha = 0.9f)
                                else -> item.tint.copy(alpha = 0.30f)
                            },
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = item.icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else item.tint,
                        modifier = Modifier.size(if (wide) 23.dp else 21.dp),
                    )
                }
            }
        }

        Text(
            text = centeredItem.label,
            color = RetroInk,
            fontSize = if (wide) 11.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = topPad + 27.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(RetroCream.copy(alpha = 0.90f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
