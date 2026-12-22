package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val KadimZarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun buildKadimZarColorScheme(
    accent: Color = BrassGold,
    secondaryAccent: Color = DarkFantasySecondary
) = darkColorScheme(
    primary = accent,
    onPrimary = ObsidianVoid,
    primaryContainer = BrassContainer,
    onPrimaryContainer = BrassBright,
    secondary = secondaryAccent,
    onSecondary = ParchmentLight,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = ParchmentLight,
    tertiary = ExperienceEmerald,
    onTertiary = ObsidianVoid,
    tertiaryContainer = ExperienceContainer,
    onTertiaryContainer = ExperienceEmerald,
    background = ObsidianVoid,
    onBackground = ParchmentLight,
    surface = SlateSurface,
    onSurface = ParchmentLight,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = ParchmentMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = Color(0xFF14171D),
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateHighest,
    outline = HairlineBorder,
    outlineVariant = Color(0xFF232934),
    error = VitalityCrimson,
    onError = ParchmentLight,
    errorContainer = VitalityContainer,
    onErrorContainer = Color(0xFFFFB4B8)
)

@Composable
fun KadimZarTheme(
    accentColor: Color = BrassGold,
    secondaryColor: Color = DarkFantasySecondary,
    content: @Composable () -> Unit
) {
    val colorScheme = buildKadimZarColorScheme(accent = accentColor, secondaryAccent = secondaryColor)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KadimZarTypography,
        shapes = KadimZarShapes,
        content = content
    )
}
