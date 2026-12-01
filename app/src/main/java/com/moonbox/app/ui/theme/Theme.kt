package com.moonbox.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── 月匣配色：柔和的「月光蓝」为主色，浅灰中性底 ──
// 主色 #2B7FFF，略偏紫，夜里看着不刺眼
private val MbBlue = Color(0xFF2B7FFF)
private val MbBlueDark = Color(0xFF1B5FD9)
private val MbBlueContainer = Color(0xFFE3EEFF)
private val MbBgLight = Color(0xFFF2F3F7)      // 浅灰中性背景
private val MbBgDark = Color(0xFF111114)
private val MbSurfaceDark = Color(0xFF1C1C20)
private val MbRed = Color(0xFFFF4D4F)          // 未读红点
private val MbDivider = Color(0xFFE6E8EE)

private val LightColors = lightColorScheme(
    primary = MbBlue,
    onPrimary = Color.White,
    primaryContainer = MbBlueContainer,
    onPrimaryContainer = MbBlueDark,
    secondary = Color(0xFF4C9AFF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F1FF),
    onSecondaryContainer = Color(0xFF0B4A99),
    background = MbBgLight,
    onBackground = Color(0xFF18181B),
    surface = Color.White,
    onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFF5F6F9),
    onSurfaceVariant = Color(0xFF8A8F99),
    outline = MbDivider,
    outlineVariant = Color(0xFFEFF1F5),
    error = MbRed
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6AA8FF),
    onPrimary = Color(0xFF00224D),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF8FBBFF),
    onSecondary = Color(0xFF00224D),
    secondaryContainer = Color(0xFF243447),
    onSecondaryContainer = Color(0xFFD6E6FF),
    background = MbBgDark,
    onBackground = Color(0xFFE8E8EC),
    surface = MbSurfaceDark,
    onSurface = Color(0xFFE8E8EC),
    surfaceVariant = Color(0xFF25252B),
    onSurfaceVariant = Color(0xFF9A9AA5),
    outline = Color(0xFF303038),
    outlineVariant = Color(0xFF26262C),
    error = Color(0xFFFF6B6D)
)

val UnreadRed = MbRed

@Composable
fun MoonboxTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}
