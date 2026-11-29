package com.godam.tm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 기획서의 강조색. 캘린더의 오늘 표시와 주요 버튼에 쓴다. */
val Coral = Color(0xFFFB6544)
val CoralSoft = Color(0xFFFFE9E3)

private val Light = lightColorScheme(
    primary = Coral, onPrimary = Color.White,
    primaryContainer = CoralSoft, onPrimaryContainer = Color(0xFF7A2410),
    secondary = Color(0xFF5B6470), onSecondary = Color.White,
    // 선택된 칩·세그먼트 버튼 배경. 회색이면 선택 여부가 잘 안 보여서 연한 주황을 쓴다.
    secondaryContainer = CoralSoft, onSecondaryContainer = Color(0xFF7A2410),
    tertiary = Color(0xFF2F7D5B), tertiaryContainer = Color(0xFFDDF3E8),
    background = Color(0xFFF8F7F5), surface = Color(0xFFF8F7F5),
    surfaceVariant = Color(0xFFF0EEEB), onSurface = Color(0xFF1D1B1A),
    onSurfaceVariant = Color(0xFF6B6763), outline = Color(0xFFB9B4AF),
    outlineVariant = Color(0xFFE6E2DE), surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCFBFA),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF3F1EF),
    surfaceContainerHighest = Color(0xFFECE9E6),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A6E), onPrimary = Color(0xFF4A1405),
    primaryContainer = Color(0xFF5C2213), onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFFBFC6D0), secondaryContainer = Color(0xFF5C2213), onSecondaryContainer = Color(0xFFFFDBD1),
    tertiary = Color(0xFF8FD3B1), tertiaryContainer = Color(0xFF1F4A37),
    background = Color(0xFF151312), surface = Color(0xFF151312),
    surfaceVariant = Color(0xFF2A2624), onSurface = Color(0xFFEDE7E4),
    onSurfaceVariant = Color(0xFFBDB5B0), outline = Color(0xFF6F6763),
    outlineVariant = Color(0xFF3A3431), surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF0F0D0C), surfaceContainerLow = Color(0xFF1B1917),
    surfaceContainer = Color(0xFF211E1C), surfaceContainerHigh = Color(0xFF2B2725),
    surfaceContainerHighest = Color(0xFF36312E),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun TmTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, shapes = AppShapes, content = content)
}
