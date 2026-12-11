package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NosferatuDarkColorScheme = darkColorScheme(
    primary = DriedCrimson,
    onPrimary = PaleBone,
    primaryContainer = ManorStone,
    onPrimaryContainer = PaleBone,
    secondary = SicklyAmber,
    onSecondary = AbyssBlack,
    secondaryContainer = AshFog,
    onSecondaryContainer = PaleBone,
    tertiary = SpectralCyan,
    onTertiary = AbyssBlack,
    background = AbyssBlack,
    onBackground = PaleBone,
    surface = CryptSlate,
    onSurface = PaleBone,
    surfaceVariant = ManorStone,
    onSurfaceVariant = TarnishedSilver,
    error = BloodPulse,
    onError = PaleBone,
    outline = AshFog
)

@Composable
fun NosferatuTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NosferatuDarkColorScheme,
        typography = Typography,
        content = content
    )
}
