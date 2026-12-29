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

// Paleta monocroma de la plantilla: fondo gris claro, tarjetas blancas, tinta gris oscura e iconos gris medio.
val RetroNavy = Color(0xFF2B2B2A)
val RetroInk = Color(0xFF1F1E1E)
val RetroTeal = Color(0xFF2B2B2A)
val RetroCoral = Color(0xFF636463)
val RetroMustard = Color(0xFFC4C4C3)
val RetroPlum = Color(0xFF4F4F4E)
val RetroCream = Color(0xFFFFFFFF)
val RetroPaper = Color(0xFFE4E4E3)
val RetroSand = Color(0xFFF0F0EF)
val RetroSoft = Color(0xFFEFEFEE)
val RetroBorder = Color(0xFFC9C9C8)
val RetroHairline = Color(0xFFE0E0DF)
val RetroMuted = Color(0xFF6B6B6A)
val RetroError = Color(0xFF3A3A39)
val RetroOnAccent = Color(0xFFFFFFFF)
val RetroMapBackground = Color(0xFFE4E4E3)
val RetroDisabled = Color(0xFFBDBDBC)
val RetroSuccess = Color(0xFF1F1E1E)
val RetroSuccessSurface = Color(0xFFF0F0EF)
val RetroWarning = Color(0xFF3A3A39)
val RetroWarningSurface = Color(0xFFEBEBEA)
val RetroWarningSoft = Color(0xFFD6D6D5)
val RetroWarningText = Color(0xFF1F1E1E)

private val NvGpsColors = lightColorScheme(
    primary = RetroTeal,
    onPrimary = RetroOnAccent,
    primaryContainer = RetroSoft,
    onPrimaryContainer = RetroInk,
    secondary = RetroCoral,
    onSecondary = RetroOnAccent,
    secondaryContainer = Color(0xFFEAEAE9),
    onSecondaryContainer = RetroInk,
    tertiary = RetroMustard,
    onTertiary = RetroInk,
    background = RetroPaper,
    onBackground = RetroInk,
    surface = RetroCream,
    onSurface = RetroInk,
    surfaceVariant = RetroSand,
    onSurfaceVariant = RetroMuted,
    surfaceTint = RetroTeal,
    inverseSurface = RetroInk,
    inverseOnSurface = RetroCream,
    inversePrimary = Color(0xFFB8B8B7),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADAD9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F6),
    surfaceContainer = Color(0xFFF2F2F1),
    surfaceContainerHigh = Color(0xFFEDEDEC),
    surfaceContainerHighest = Color(0xFFE7E7E6),
    outline = RetroBorder,
    outlineVariant = RetroHairline,
    error = RetroError,
    onError = RetroOnAccent,
    errorContainer = Color(0xFFEFEFEE),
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
