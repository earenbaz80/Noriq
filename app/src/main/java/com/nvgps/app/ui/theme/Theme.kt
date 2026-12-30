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

// Paleta «cartografía retro»: papel cálido, tinta índigo y acentos vivos (turquesa, coral, sol, ciruela y cielo).
val RetroNavy = Color(0xFF1B2A4A)
val RetroInk = Color(0xFF1F2740)
val RetroTeal = Color(0xFF0F8B8D)
val RetroCoral = Color(0xFFE8553E)
val RetroMustard = Color(0xFFF2B134)
val RetroPlum = Color(0xFF7B4B94)
val RetroSky = Color(0xFF2E6FD9)
val RetroMint = Color(0xFF2E9E6B)
val RetroRose = Color(0xFFD94A6E)
val RetroCream = Color(0xFFFFFDF7)
val RetroPaper = Color(0xFFF6EFE1)
val RetroSand = Color(0xFFFBF4E6)
val RetroSoft = Color(0xFFF1E7D6)
val RetroBorder = Color(0xFFDCCDB3)
val RetroHairline = Color(0xFFEADFCB)
val RetroMuted = Color(0xFF6B6478)
val RetroError = Color(0xFFC4362F)
val RetroOnAccent = Color(0xFFFFFFFF)
val RetroMapBackground = Color(0xFFF6EFE1)
val RetroDisabled = Color(0xFFC9C0B2)
val RetroSuccess = Color(0xFF1F8A5B)
val RetroSuccessSurface = Color(0xFFE3F5EA)
val RetroWarning = Color(0xFFB45F06)
val RetroWarningSurface = Color(0xFFFFF1DC)
val RetroWarningSoft = Color(0xFFFCE0B6)
val RetroWarningText = Color(0xFF6B3A00)
val RetroTealSoft = Color(0xFFD7EFEC)
val RetroCoralSoft = Color(0xFFFCE1DA)
val RetroSunSoft = Color(0xFFFCEFCB)
val RetroPlumSoft = Color(0xFFEEE2F4)
val RetroSkySoft = Color(0xFFDCE8FB)
val RetroMintSoft = Color(0xFFDCF2E6)
val RetroRoseSoft = Color(0xFFFBE0E7)

private val NvGpsColors = lightColorScheme(
    primary = RetroTeal,
    onPrimary = RetroOnAccent,
    primaryContainer = RetroTealSoft,
    onPrimaryContainer = RetroInk,
    secondary = RetroCoral,
    onSecondary = RetroOnAccent,
    secondaryContainer = RetroCoralSoft,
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
    inverseSurface = RetroNavy,
    inverseOnSurface = RetroCream,
    inversePrimary = Color(0xFF8FD6D4),
    surfaceBright = Color(0xFFFFFEFB),
    surfaceDim = Color(0xFFE8DFCC),
    surfaceContainerLowest = Color(0xFFFFFCF6),
    surfaceContainerLow = Color(0xFFFBF5E9),
    surfaceContainer = Color(0xFFF7EFE0),
    surfaceContainerHigh = Color(0xFFF3EAD8),
    surfaceContainerHighest = Color(0xFFEDE2CE),
    outline = RetroBorder,
    outlineVariant = RetroHairline,
    error = RetroError,
    onError = RetroOnAccent,
    errorContainer = RetroCoralSoft,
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
