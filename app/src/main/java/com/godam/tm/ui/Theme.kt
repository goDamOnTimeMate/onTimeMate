package com.godam.tm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.godam.tm.TmApplication
import com.godam.tm.domain.AppThemeMode

internal val BrandGreen = Color(0xFF008638)

private val Light = lightColorScheme(
    primary = BrandGreen, onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F8F0), onPrimaryContainer = Color(0xFF006125),
    tertiary = Color(0xFF275DCE), secondary = Color(0xFF456452), secondaryContainer = Color(0xFFE6F8F0),
    onSecondary = Color.White, onSecondaryContainer = Color(0xFF16492F),
    onTertiary = Color.White, tertiaryContainer = Color(0xFFE2EBFF), onTertiaryContainer = Color(0xFF0D3778),
    background = Color.White, surface = Color.White,
    surfaceVariant = Color(0xFFE9EEE8), onSurface = Color(0xFF151916), onBackground = Color(0xFF151916),
    onSurfaceVariant = Color(0xFF4C5D50), outline = Color(0xFF6E7E72),
    outlineVariant = Color(0xFFC2CFC2), surfaceTint = BrandGreen,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F7F1),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFE6EDE3),
    surfaceContainerHighest = Color(0xFFDFE7DC),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF92D6AB), onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF1B5134), onPrimaryContainer = Color(0xFFC5F4D4),
    tertiary = Color(0xFFAFC8FF), secondary = Color(0xFFB0CDB7), secondaryContainer = Color(0xFF304B38),
    onSecondary = Color(0xFF173622), onSecondaryContainer = Color(0xFFCDEDD3),
    onTertiary = Color(0xFF092F6A), tertiaryContainer = Color(0xFF224980), onTertiaryContainer = Color(0xFFDCE8FF),
    background = Color(0xFF121212), surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF28332B), onSurface = Color(0xFFE0E9DF), onBackground = Color(0xFFE0E9DF),
    onSurfaceVariant = Color(0xFFBBCBBC), outline = Color(0xFF85978A),
    outlineVariant = Color(0xFF445248), surfaceTint = Color(0xFF92D6AB),
    surfaceContainerLowest = Color(0xFF0C120E), surfaceContainerLow = Color(0xFF18221B),
    surfaceContainer = Color(0xFF1D2921), surfaceContainerHigh = Color(0xFF26342B),
    surfaceContainerHighest = Color(0xFF304036),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun TmTheme(content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext as? TmApplication
    val mode = if (app != null) {
        val preferences by app.preferences.state.collectAsState()
        preferences.themeMode
    } else AppThemeMode.SYSTEM
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, content = content)
}
