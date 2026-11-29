package com.godam.tm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF008638), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F8F0), onPrimaryContainer = Color(0xFF006125),
    tertiary = Color(0xFF275DCE), secondary = Color(0xFF456452), secondaryContainer = Color(0xFFE0F6E9),
    background = Color(0xFFF7F8FC), surface = Color(0xFFF7F8FC),
    surfaceVariant = Color(0xFFE9EEE8), onSurface = Color(0xFF151916),
    onSurfaceVariant = Color(0xFF4C5D50), outline = Color(0xFF6E7E72),
    outlineVariant = Color(0xFFC2CFC2), surfaceTint = Color(0xFF008638),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F7F1),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFE6EDE3),
    surfaceContainerHighest = Color(0xFFDFE7DC),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF92D6AB), onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF1B5134), onPrimaryContainer = Color(0xFFC5F4D4),
    tertiary = Color(0xFFAFC8FF), secondary = Color(0xFFB0CDB7), secondaryContainer = Color(0xFF304B38),
    background = Color(0xFF111813), surface = Color(0xFF111813),
    surfaceVariant = Color(0xFF28332B), onSurface = Color(0xFFE0E9DF),
    onSurfaceVariant = Color(0xFFBBCBBC), outline = Color(0xFF85978A),
    outlineVariant = Color(0xFF445248), surfaceTint = Color(0xFF92D6AB),
    surfaceContainerLowest = Color(0xFF0C120E), surfaceContainerLow = Color(0xFF18221B),
    surfaceContainer = Color(0xFF1D2921), surfaceContainerHigh = Color(0xFF26342B),
    surfaceContainerHighest = Color(0xFF304036),
)

@Composable
fun TmTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
