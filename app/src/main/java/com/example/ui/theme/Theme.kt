package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApniSawariLightScheme = lightColorScheme(
    primary = BrandDarkGreen,
    onPrimary = BrandWhite,
    primaryContainer = BrandMintContainer,
    onPrimaryContainer = BrandDeepGreen,
    secondary = BrandBlack,
    onSecondary = BrandWhite,
    secondaryContainer = BrandSurfaceVariant,
    onSecondaryContainer = BrandBlack,
    tertiary = BrandGold,
    onTertiary = BrandBlack,
    tertiaryContainer = BrandGoldContainer,
    onTertiaryContainer = BrandBlack,
    background = BrandOffWhite,
    onBackground = BrandBlack,
    surface = BrandWhite,
    onSurface = BrandBlack,
    surfaceVariant = BrandSurfaceVariant,
    onSurfaceVariant = BrandMutedText,
    outline = BrandOutline,
    error = BrandDanger,
    onError = BrandWhite,
    errorContainer = BrandDangerContainer,
    onErrorContainer = BrandDanger
)

private val ApniSawariDarkScheme = darkColorScheme(
    primary = BrandEmerald,
    onPrimary = BrandWhite,
    primaryContainer = BrandDarkGreen,
    onPrimaryContainer = BrandMintWash,
    secondary = BrandWhite,
    onSecondary = BrandBlack,
    secondaryContainer = BrandSlate,
    onSecondaryContainer = BrandWhite,
    tertiary = BrandGold,
    onTertiary = BrandBlack,
    tertiaryContainer = BrandCharcoal,
    onTertiaryContainer = BrandGoldContainer,
    background = BrandBlack,
    onBackground = BrandWhite,
    surface = BrandCharcoal,
    onSurface = BrandWhite,
    surfaceVariant = BrandSlate,
    onSurfaceVariant = BrandOutline,
    outline = BrandSlate,
    error = BrandDanger,
    onError = BrandWhite
)

val ApniSawariShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ApniSawariTheme(
    darkTheme: Boolean = false,
    isUrdu: Boolean = false,
    largeText: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ApniSawariDarkScheme else ApniSawariLightScheme
    val typography = buildAppTypography(isUrdu = isUrdu, largeText = largeText)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = ApniSawariShapes,
        content = content
    )
}
