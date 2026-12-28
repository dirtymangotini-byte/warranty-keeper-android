package com.mangotini.warranty.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF256B5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA9F2DC),
    onPrimaryContainer = Color(0xFF002019),
    secondary = Color(0xFF4D635C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8E0),
    onSecondaryContainer = Color(0xFF0A1F1A),
    tertiary = Color(0xFF3F6375),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC2E8FD),
    onTertiaryContainer = Color(0xFF001F2C),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBFDF9),
    onBackground = Color(0xFF191C1A),
    surface = Color(0xFFFBFDF9),
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF3F4945),
    outline = Color(0xFF6F7975),
    outlineVariant = Color(0xFFBFC9C3),
    surfaceBright = Color(0xFFFBFDF9),
    surfaceDim = Color(0xFFDBDDDA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F7F3),
    surfaceContainer = Color(0xFFEEF1ED),
    surfaceContainerHigh = Color(0xFFE8ECE7),
    surfaceContainerHighest = Color(0xFFE2E6E1),
    inverseSurface = Color(0xFF2D312E),
    inverseOnSurface = Color(0xFFEEF1ED),
    inversePrimary = Color(0xFF8DD5BF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD5BF),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF075143),
    onPrimaryContainer = Color(0xFFA9F2DC),
    secondary = Color(0xFFB4CCC4),
    onSecondary = Color(0xFF20352F),
    secondaryContainer = Color(0xFF354A44),
    onSecondaryContainer = Color(0xFFD0E8E0),
    tertiary = Color(0xFFA6CCDF),
    onTertiary = Color(0xFF083544),
    tertiaryContainer = Color(0xFF264B5C),
    onTertiaryContainer = Color(0xFFC2E8FD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111411),
    onBackground = Color(0xFFE1E3DF),
    surface = Color(0xFF111411),
    onSurface = Color(0xFFE1E3DF),
    surfaceVariant = Color(0xFF3F4945),
    onSurfaceVariant = Color(0xFFBFC9C3),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4945),
    surfaceBright = Color(0xFF373A37),
    surfaceDim = Color(0xFF111411),
    surfaceContainerLowest = Color(0xFF0C0F0C),
    surfaceContainerLow = Color(0xFF191C1A),
    surfaceContainer = Color(0xFF1D201E),
    surfaceContainerHigh = Color(0xFF272B28),
    surfaceContainerHighest = Color(0xFF323633),
    inverseSurface = Color(0xFFE1E3DF),
    inverseOnSurface = Color(0xFF2D312E),
    inversePrimary = Color(0xFF256B5B)
)

@Composable
fun WarrantyKeeperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
