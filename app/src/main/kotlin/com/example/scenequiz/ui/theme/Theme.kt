package com.example.scenequiz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// The app is always dark, whatever the system setting.
private val CinemaColors =
  darkColorScheme(
    primary = Gold,
    onPrimary = OnGold,
    background = Ink,
    onBackground = Paper,
    surface = Panel,
    onSurface = Paper,
    surfaceVariant = Panel,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = MissRed,
  )

@Composable
fun SceneQuizTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = CinemaColors, typography = Typography, content = content)
}
