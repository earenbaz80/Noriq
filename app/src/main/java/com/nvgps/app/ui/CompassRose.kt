package com.nvgps.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import kotlin.math.cos
import kotlin.math.sin

/**
 * Brújula con puntos cardinales. Gira con el rumbo del mapa y, al pulsarla,
 * vuelve al norte.
 */
@Composable
fun CompassRose(
    rotationDegrees: Float,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    labels: List<String> = listOf("N", "E", "S", "O"),
) {
    Box(
        modifier = modifier
            .size(size)
            .pressSink()
            .plainClickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val radius = this.size.minDimension / 2f
            val dark = Color(0xFF1F1E1E)
            val light = Color.White
            val ringRadius = radius - 2.dp.toPx()

            // Anillo con sombra oscura y trazo claro para que se lea en mapa claro y oscuro.
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = ringRadius,
                center = Offset(cx, cy + 1.5.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            drawCircle(
                color = light.copy(alpha = 0.9f),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx()),
            )

            fun polar(degrees: Float, distance: Float): Offset {
                val radians = Math.toRadians((degrees - 90).toDouble())
                return Offset(
                    cx + cos(radians).toFloat() * distance,
                    cy + sin(radians).toFloat() * distance,
                )
            }

            // Aguja: mitad norte clara y mitad sur oscura.
            val rotation = -rotationDegrees
            val needleLength = radius * 0.36f
            val needleWidth = radius * 0.13f
            val northTip = polar(rotation, needleLength)
            val southTip = polar(rotation + 180f, needleLength * 0.78f)
            val left = polar(rotation - 90f, needleWidth)
            val right = polar(rotation + 90f, needleWidth)

            val south = Path().apply {
                moveTo(cx, cy)
                lineTo(southTip.x, southTip.y)
                lineTo(left.x, left.y)
                close()
            }
            drawPath(south, color = Color.White.copy(alpha = 0.75f))
            drawPath(
                south,
                color = dark,
                style = Stroke(width = 1.dp.toPx()),
            )

            val north = Path().apply {
                moveTo(cx, cy)
                lineTo(northTip.x, northTip.y)
                lineTo(right.x, right.y)
                close()
            }
            val northShadow = Path().apply {
                moveTo(cx, cy + 1.5.dp.toPx())
                lineTo(northTip.x, northTip.y + 1.5.dp.toPx())
                lineTo(right.x, right.y + 1.5.dp.toPx())
                close()
            }
            drawPath(northShadow, color = Color.Black.copy(alpha = 0.4f))
            drawPath(north, color = light)
            drawPath(north, color = dark, style = Stroke(width = 1.dp.toPx()))

            // Puntos cardinales.
            val labelRadius = radius * 0.70f
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                labels.forEachIndexed { index, label ->
                    val point = polar(rotation + index * 90f, labelRadius)
                    paint.textSize = (if (index == 0) 12.sp else 9.sp).toPx()
                    val metrics = paint.fontMetrics
                    val baseline = point.y - (metrics.ascent + metrics.descent) / 2f
                    val shadowOffset = 1.3.dp.toPx()
                    paint.color = Color.Black.copy(alpha = 0.6f).toArgb()
                    native.drawText(label, point.x, baseline + shadowOffset, paint)
                    paint.color = light.toArgb()
                    native.drawText(label, point.x, baseline, paint)
                }
            }
        }
    }
}
