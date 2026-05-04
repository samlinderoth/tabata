package com.samuel.tabata.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7043),
    onPrimary = Color.White,
    secondary = Color(0xFF4FC3F7),
    background = Color(0xFF111122),
    surface = Color(0xFF1A1A2E),
    onBackground = Color.White,
    onSurface = Color.White,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE64A19),
    onPrimary = Color.White,
    secondary = Color(0xFF0288D1),
    background = Color(0xFFFAFAFA),
    surface = Color.White,
)

val WorkColor = Color(0xFFE53935)
val RestColor = Color(0xFF1E88E5)
val CountdownColor = Color(0xFFFFB300)
val DoneColor = Color(0xFF43A047)

@Composable
fun TabataTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
