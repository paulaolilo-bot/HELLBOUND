package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = MilitaryAmber,
    onPrimary = AbyssalGraphite,
    primaryContainer = AmberDim,
    onPrimaryContainer = AmberGlow,
    secondary = HudCyan,
    onSecondary = AbyssalGraphite,
    secondaryContainer = CyanDeep,
    onSecondaryContainer = TitaniumWhite,
    tertiary = ShieldEmerald,
    onTertiary = AbyssalGraphite,
    background = AbyssalGraphite,
    onBackground = TitaniumWhite,
    surface = TacticalSteel,
    onSurface = TitaniumWhite,
    surfaceVariant = ElevatedPanel,
    onSurfaceVariant = InstrumentGray,
    outline = ArmorBorder,
    outlineVariant = MutedSlate,
    error = CrimsonImpact,
    onError = TitaniumWhite,
    errorContainer = CrimsonDark,
    onErrorContainer = TitaniumWhite
)

private val TacticalShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun LastFrontierTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = LastFrontierTypography,
        shapes = TacticalShapes,
        content = content
    )
}
