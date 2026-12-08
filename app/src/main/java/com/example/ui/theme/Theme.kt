package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = HarvestGreen,
    onPrimary = OnHarvestGreen,
    primaryContainer = HarvestGreenContainer,
    onPrimaryContainer = OnHarvestGreenContainer,
    secondary = SunlitAmber,
    onSecondary = OnSunlitAmber,
    secondaryContainer = SunlitAmberContainer,
    onSecondaryContainer = OnSunlitAmberContainer,
    tertiary = MonsoonTeal,
    onTertiary = OnMonsoonTeal,
    tertiaryContainer = MonsoonTealContainer,
    onTertiaryContainer = OnMonsoonTealContainer,
    background = WarmCream,
    onBackground = SoilInk,
    surface = PureIvory,
    onSurface = SoilInk,
    surfaceVariant = SageMist,
    onSurfaceVariant = SoilMuted,
    outline = FieldOutline,
    error = AlertRed,
    errorContainer = AlertRedContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = LeafMint,
    onPrimary = OnHarvestGreenContainer,
    primaryContainer = DarkHarvestContainer,
    onPrimaryContainer = HarvestGreenContainer,
    secondary = HarvestGoldDark,
    onSecondary = OnSunlitAmberContainer,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = SunlitAmberContainer,
    tertiary = TealMintDark,
    onTertiary = OnMonsoonTealContainer,
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = MonsoonTealContainer,
    background = NightSoil,
    onBackground = CreamInk,
    surface = NightCanopy,
    onSurface = CreamInk,
    surfaceVariant = NightMoss,
    onSurfaceVariant = MutedSage,
    outline = DarkOutline,
    error = AlertRedContainer,
    errorContainer = AlertRed
)

val FreshuntShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FreshuntTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FreshuntTypography,
        shapes = FreshuntShapes,
        content = content
    )
}
