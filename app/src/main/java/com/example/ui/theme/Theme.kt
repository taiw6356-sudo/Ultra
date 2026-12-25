package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

enum class UltraThemeMode {
    ICE_LAB,
    OBSIDIAN_CITADEL
}

@Immutable
data class UltraPalette(
    val mode: UltraThemeMode,
    val background: Color,
    val card: Color,
    val cardRaised: Color,
    val cardDeep: Color,
    val border: Color,
    val hairline: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryDim: Color,
    val secondary: Color,
    val secondaryDim: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val pass: Color,
    val passDim: Color,
    val warn: Color,
    val warnDim: Color,
    val fail: Color,
    val failDim: Color,
    val cardShape: Shape,
    val smallShape: Shape,
    val buttonShape: Shape
)

val IceLabPalette = UltraPalette(
    mode = UltraThemeMode.ICE_LAB,
    background = IceLabBg,
    card = IceLabCard,
    cardRaised = IceLabCardRaised,
    cardDeep = IceLabCardDeep,
    border = IceLabBorder,
    hairline = IceLabHairline,
    primary = IceLabViolet,
    onPrimary = IceLabBg, // ~5.7:1 contrast on violet
    primaryDim = IceLabVioletDim,
    secondary = IceLabCyan,
    secondaryDim = IceLabCyanDim,
    text = IceLabText,
    textSecondary = IceLabTextSecondary,
    textMuted = IceLabTextMuted,
    pass = IceLabPass,
    passDim = IceLabPassDim,
    warn = IceLabWarn,
    warnDim = IceLabWarnDim,
    fail = IceLabFail,
    failDim = IceLabFailDim,
    cardShape = RoundedCornerShape(14.dp),
    smallShape = RoundedCornerShape(10.dp),
    buttonShape = RoundedCornerShape(12.dp)
)

val ObsidianCitadelPalette = UltraPalette(
    mode = UltraThemeMode.OBSIDIAN_CITADEL,
    background = CitadelBg,
    card = CitadelCard,
    cardRaised = CitadelCardRaised,
    cardDeep = CitadelCardDeep,
    border = CitadelBorder,
    hairline = CitadelHairline,
    primary = CitadelCrimson,
    onPrimary = CitadelText, // ~5.8:1 contrast on dark crimson
    primaryDim = CitadelCrimsonDim,
    secondary = CitadelGold,
    secondaryDim = CitadelGoldDim,
    text = CitadelText,
    textSecondary = CitadelTextSecondary,
    textMuted = CitadelTextMuted,
    pass = CitadelPass,
    passDim = CitadelPassDim,
    warn = CitadelWarn,
    warnDim = CitadelWarnDim,
    fail = CitadelFail,
    failDim = CitadelFailDim,
    cardShape = CutCornerShape(10.dp),
    smallShape = CutCornerShape(6.dp),
    buttonShape = CutCornerShape(8.dp)
)

val LocalUltraPalette = staticCompositionLocalOf { IceLabPalette }

val IceLabColorScheme = darkColorScheme(
    primary = IceLabViolet,
    onPrimary = IceLabBg,
    primaryContainer = IceLabVioletDim,
    onPrimaryContainer = IceLabCyan,
    secondary = IceLabCyan,
    onSecondary = IceLabBg,
    secondaryContainer = IceLabCyanDim,
    onSecondaryContainer = IceLabCyan,
    tertiary = IceLabWarn,
    onTertiary = IceLabBg,
    tertiaryContainer = IceLabWarnDim,
    onTertiaryContainer = IceLabWarn,
    error = IceLabFail,
    onError = IceLabBg,
    errorContainer = IceLabFailDim,
    onErrorContainer = IceLabFail,
    background = IceLabBg,
    onBackground = IceLabText,
    surface = IceLabBg,
    onSurface = IceLabText,
    surfaceVariant = IceLabCard,
    onSurfaceVariant = IceLabTextSecondary,
    surfaceContainerLowest = IceLabBg,
    surfaceContainerLow = IceLabCard,
    surfaceContainer = IceLabCardRaised,
    surfaceContainerHigh = IceLabCardRaised,
    surfaceContainerHighest = IceLabBorder,
    outline = IceLabBorder,
    outlineVariant = IceLabHairline
)

val ObsidianCitadelColorScheme = darkColorScheme(
    primary = CitadelCrimson,
    onPrimary = CitadelText,
    primaryContainer = CitadelCrimsonDim,
    onPrimaryContainer = CitadelGold,
    secondary = CitadelGold,
    onSecondary = CitadelBg,
    secondaryContainer = CitadelGoldDim,
    onSecondaryContainer = CitadelGold,
    tertiary = CitadelWarn,
    onTertiary = CitadelBg,
    tertiaryContainer = CitadelWarnDim,
    onTertiaryContainer = CitadelWarn,
    error = CitadelFail,
    onError = CitadelText,
    errorContainer = CitadelFailDim,
    onErrorContainer = CitadelFail,
    background = CitadelBg,
    onBackground = CitadelText,
    surface = CitadelBg,
    onSurface = CitadelText,
    surfaceVariant = CitadelCard,
    onSurfaceVariant = CitadelTextSecondary,
    surfaceContainerLowest = CitadelBg,
    surfaceContainerLow = CitadelCard,
    surfaceContainer = CitadelCardRaised,
    surfaceContainerHigh = CitadelCardRaised,
    surfaceContainerHighest = CitadelBorder,
    outline = CitadelBorder,
    outlineVariant = CitadelHairline
)

val IceLabShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

val CitadelShapes = Shapes(
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(10.dp),
    extraLarge = CutCornerShape(12.dp)
)

// Backwards-compatible alias
val UltraShapes = IceLabShapes

@Composable
fun UltraBoosterTheme(
    mode: UltraThemeMode = UltraThemeMode.ICE_LAB,
    content: @Composable () -> Unit
) {
    val palette = if (mode == UltraThemeMode.OBSIDIAN_CITADEL) ObsidianCitadelPalette else IceLabPalette
    val scheme = if (mode == UltraThemeMode.OBSIDIAN_CITADEL) ObsidianCitadelColorScheme else IceLabColorScheme
    val typography = if (mode == UltraThemeMode.OBSIDIAN_CITADEL) ObsidianCitadelTypography else IceLabTypography
    val shapes = if (mode == UltraThemeMode.OBSIDIAN_CITADEL) CitadelShapes else IceLabShapes

    CompositionLocalProvider(LocalUltraPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
