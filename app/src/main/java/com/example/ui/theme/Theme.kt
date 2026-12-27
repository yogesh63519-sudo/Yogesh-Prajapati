package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TrackDashColorScheme = darkColorScheme(
    primary = BlazeOrange,
    onPrimary = WarmWhite,
    primaryContainer = BlazeOrangeDark,
    onPrimaryContainer = WarmWhite,
    secondary = ElectricCyan,
    onSecondary = MidnightNavy,
    secondaryContainer = CyanDark,
    onSecondaryContainer = WarmWhite,
    tertiary = CoinGold,
    onTertiary = MidnightNavy,
    background = MidnightNavy,
    onBackground = WarmWhite,
    surface = DeepIndigo,
    onSurface = WarmWhite,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = MutedSlate,
    outline = SurfaceCardBorder,
    error = HazardRed,
    onError = WarmWhite
)

private val TrackDashShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TrackDashTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TrackDashColorScheme,
        typography = TrackDashTypography,
        shapes = TrackDashShapes,
        content = content
    )
}
