package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CableLinkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = TextPrimary,
    primaryContainer = NavySurfaceElevated,
    onPrimaryContainer = CyanAccent,
    secondary = CyanAccent,
    onSecondary = NavyDeep,
    secondaryContainer = NavySurface,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanSoft,
    onTertiary = NavyDeep,
    background = NavyDeep,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = NavyBorder,
    outlineVariant = NavyBorderSubtle,
    error = ErrorRed,
    onError = TextPrimary
)

val CableLinkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Tema fijo azul marino comercial de CABLELINK RD (LM Produce).
 */
@Composable
fun CableLinkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CableLinkColorScheme,
        typography = CableLinkTypography,
        shapes = CableLinkShapes,
        content = content
    )
}
