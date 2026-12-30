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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroNavy
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import kotlin.math.cos
import kotlin.math.sin

/**
 * Brújula con puntos cardinales. Gira con el rumbo del mapa y, al pulsarla,
 * vuelve al norte. No tiene fondo ni borde; en mapas 3D se dibuja en perspectiva.
 */
@Composable
fun CompassRose(
    rotationDegrees: Float,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    labels: List<String> = listOf("N", "E", "S", "O"),
    is3D: Boolean = false,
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
            val dark = RetroNavy
            val coral = RetroCoral
            val verticalScale = if (is3D) 0.68f else 1f

            fun point(degrees: Float, degreesOffset: Float, distance: Float): Offset {
                val radians = Math.toRadians((degrees + degreesOffset - 90f).toDouble())
                return Offset(
                    cx + cos(radians).toFloat() * distance,
                    cy + sin(radians).toFloat() * distance * verticalScale,
                )
            }

            val rotation = -rotationDegrees
            val needleLength = radius * 0.42f
            val southLength = needleLength * 0.78f
            val needleWidth = radius * (if (is3D) 0.24f else 0.18f)
            val northTip = point(rotation, 0f, needleLength)
            val southTip = point(rotation, 180f, southLength)
            val eastTip = point(rotation, 90f, needleWidth)
            val westTip = point(rotation, -90f, needleWidth)
            val center = Offset(cx, cy)

            fun diamond(tipN: Offset, tipS: Offset, tipE: Offset, tipW: Offset): Path =
                Path().apply {
                    moveTo(tipN.x, tipN.y)
                    lineTo(tipE.x, tipE.y)
                    lineTo(tipS.x, tipS.y)
                    lineTo(tipW.x, tipW.y)
                    close()
                }

            fun triangle(a: Offset, b: Offset, c: Offset): Path = Path().apply {
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(c.x, c.y)
                close()
            }

            // Sombra suave para separar la aguja del mapa claro u oscuro.
            val shadowOffset = if (is3D) radius * 0.13f else radius * 0.055f
            val shadow = diamond(
                Offset(northTip.x, northTip.y + shadowOffset),
                Offset(southTip.x, southTip.y + shadowOffset),
                Offset(eastTip.x, eastTip.y + shadowOffset),
                Offset(westTip.x, westTip.y + shadowOffset),
            )
            drawPath(shadow, color = Color.Black.copy(alpha = 0.26f))

            if (is3D) {
                // Canto de la aguja para dar volumen sobre el plano inclinado.
                val depth = radius * 0.11f
                val base = diamond(
                    Offset(northTip.x, northTip.y + depth),
                    Offset(southTip.x, southTip.y + depth),
                    Offset(eastTip.x, eastTip.y + depth),
                    Offset(westTip.x, westTip.y + depth),
                )
                drawPath(base, color = dark.copy(alpha = 0.92f))

                // Cuatro caras con distinta luz: norte coral y sur azul índigo.
                drawPath(triangle(northTip, westTip, center), color = Color(0xFFFF7D68))
                drawPath(triangle(northTip, eastTip, center), color = coral)
                drawPath(triangle(southTip, westTip, center), color = Color(0xFF2C406B))
                drawPath(triangle(southTip, eastTip, center), color = dark)
            } else {
                // Aguja plana de dos mitades.
                drawPath(triangle(northTip, eastTip, westTip), color = coral)
                drawPath(triangle(southTip, eastTip, westTip), color = dark)
            }

            drawCircle(
                color = if (is3D) Color.White.copy(alpha = 0.85f) else dark,
                radius = if (is3D) 1.5.dp.toPx() else 1.2.dp.toPx(),
                center = center,
            )

            // Puntos cardinales, sin fondo para que se lea sobre el mapa.
            val labelRadius = radius * 0.74f
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                labels.forEachIndexed { index, label ->
                    val p = point(rotation, index * 90f, labelRadius)
                    paint.textSize = (if (index == 0) 12.sp else 9.sp).toPx()
                    val metrics = paint.fontMetrics
                    val baseline = p.y - (metrics.ascent + metrics.descent) / 2f
                    val shadowOffset = (if (is3D) 1.5.dp else 1.1.dp).toPx()
                    paint.color = Color.White.copy(alpha = 0.85f).toArgb()
                    native.drawText(label, p.x, baseline + shadowOffset, paint)
                    paint.color = (if (index == 0) coral else dark).toArgb()
                    native.drawText(label, p.x, baseline, paint)
                }
            }
        }
    }
}
