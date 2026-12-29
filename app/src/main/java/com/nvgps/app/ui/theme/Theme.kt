@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.nvgps.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.nvgps.app.R

// Paleta retro del icono: azul marino, crema, mostaza, coral, verde azulado y ciruela.
val RetroNavy = Color(0xFF1E2235)
val RetroInk = Color(0xFF1E2235)
val RetroTeal = Color(0xFF19736D)
val RetroCoral = Color(0xFFC9563A)
val RetroMustard = Color(0xFFD99A2B)
val RetroPlum = Color(0xFF7A3E65)
val RetroCream = Color(0xFFFBF1DE)
val RetroPaper = Color(0xFFF3E6CE)
val RetroSand = Color(0xFFEDDDBF)
val RetroSoft = Color(0xFFF2DCB0)
val RetroBorder = Color(0xFFD3B98F)
val RetroHairline = Color(0xFFE3D2B5)
val RetroMuted = Color(0xFF6A5B52)
val RetroError = Color(0xFFB23A2B)
val RetroOnAccent = Color(0xFFFFF7E8)
val RetroMapBackground = Color(0xFFEFE2C8)
val RetroDisabled = Color(0xFFC7B594)
val RetroSuccess = Color(0xFF1B5A4F)
val RetroSuccessSurface = Color(0xFFDCEDE4)
val RetroWarning = Color(0xFFA8660F)
val RetroWarningSurface = Color(0xFFFBEFCF)
val RetroWarningSoft = Color(0xFFEBCB82)
val RetroWarningText = Color(0xFF5B3B08)

private val NvGpsColors = lightColorScheme(
    primary = RetroTeal,
    onPrimary = RetroOnAccent,
    primaryContainer = RetroSoft,
    onPrimaryContainer = RetroInk,
    secondary = RetroCoral,
    onSecondary = RetroOnAccent,
    secondaryContainer = Color(0xFFF7D9CB),
    onSecondaryContainer = RetroInk,
    tertiary = RetroMustard,
    onTertiary = RetroInk,
    background = RetroPaper,
    onBackground = RetroInk,
    surface = RetroCream,
    onSurface = RetroInk,
    surfaceVariant = RetroSand,
    onSurfaceVariant = RetroMuted,
    outline = RetroBorder,
    outlineVariant = RetroHairline,
    error = RetroError,
    onError = RetroOnAccent,
    errorContainer = Color(0xFFF7D9CB),
    onErrorContainer = RetroInk,
)

private val OrbitronFamily = FontFamily(
    Font(
        R.font.orbitron,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.orbitron,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.orbitron,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.orbitron,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        R.font.orbitron,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)

private val Exo2Family = FontFamily(
    Font(
        R.font.exo2,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.exo2,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.exo2,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.exo2,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

private val BaseTypography = Typography()

private val NvGpsTypography = BaseTypography.copy(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Bold),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.SemiBold),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Medium),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = OrbitronFamily, fontWeight = FontWeight.Normal),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = Exo2Family),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = Exo2Family),
)

@Composable
fun NvGpsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NvGpsColors,
        typography = NvGpsTypography,
        content = content,
    )
}
