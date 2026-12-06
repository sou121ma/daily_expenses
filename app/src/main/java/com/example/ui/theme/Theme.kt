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
    primary = LedgerEmeraldPrimary,
    onPrimary = LedgerOnPrimary,
    primaryContainer = LedgerPrimaryContainer,
    onPrimaryContainer = LedgerOnPrimaryContainer,
    secondary = LedgerGoldSecondary,
    onSecondary = LedgerOnSecondary,
    secondaryContainer = LedgerSecondaryContainer,
    onSecondaryContainer = LedgerOnSecondaryContainer,
    tertiary = LedgerTealTertiary,
    onTertiary = LedgerOnTertiary,
    tertiaryContainer = LedgerTertiaryContainer,
    onTertiaryContainer = LedgerOnTertiaryContainer,
    background = LedgerPaperBackground,
    onBackground = LedgerOnSurface,
    surface = LedgerSurface,
    onSurface = LedgerOnSurface,
    surfaceVariant = LedgerSurfaceVariant,
    onSurfaceVariant = LedgerOnSurfaceVariant,
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineVariant,
    error = LedgerError,
    onError = LedgerOnError,
    errorContainer = LedgerErrorContainer,
    onErrorContainer = LedgerOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = LedgerDarkPrimary,
    onPrimary = LedgerDarkOnPrimary,
    primaryContainer = LedgerDarkPrimaryContainer,
    onPrimaryContainer = LedgerDarkOnPrimaryContainer,
    secondary = LedgerDarkSecondary,
    onSecondary = LedgerDarkOnSecondary,
    secondaryContainer = LedgerDarkSecondaryContainer,
    onSecondaryContainer = LedgerDarkOnSecondaryContainer,
    tertiary = LedgerDarkTertiary,
    onTertiary = LedgerDarkOnTertiary,
    tertiaryContainer = LedgerDarkTertiaryContainer,
    onTertiaryContainer = LedgerDarkOnTertiaryContainer,
    background = LedgerDarkBackground,
    onBackground = LedgerDarkOnSurface,
    surface = LedgerDarkSurface,
    onSurface = LedgerDarkOnSurface,
    surfaceVariant = LedgerDarkSurfaceVariant,
    onSurfaceVariant = LedgerDarkOnSurfaceVariant,
    outline = LedgerDarkOutline,
    outlineVariant = LedgerDarkOutlineVariant,
    error = LedgerError,
    onError = LedgerOnError,
    errorContainer = LedgerErrorContainer,
    onErrorContainer = LedgerOnErrorContainer
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun YourExpensesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
