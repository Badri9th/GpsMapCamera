package com.fieldcam.gpsmapcamera.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.fieldcam.gpsmapcamera.model.ThemeMode

private val DarkPalette = darkColorScheme(
  primary = Color(0xFF38BDF8),
  onPrimary = Color(0xFF002538),
  primaryContainer = Color(0xFF0C4A6E),
  onPrimaryContainer = Color(0xFFE0F2FE),
  secondary = Color(0xFF34D399),
  onSecondary = Color(0xFF022C22),
  background = Color(0xFF0B1120),
  surface = Color(0xFF111827),
  surfaceVariant = Color(0xFF1E293B),
  onBackground = Color(0xFFF8FAFC),
  onSurface = Color(0xFFF8FAFC),
)

private val LightPalette = lightColorScheme(
  primary = Color(0xFF0284C7),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F2FE),
  onPrimaryContainer = Color(0xFF0C4A6E),
  secondary = Color(0xFF059669),
  onSecondary = Color.White,
  background = Color(0xFFF8FAFC),
  surface = Color.White,
  surfaceVariant = Color(0xFFE2E8F0),
  onBackground = Color(0xFF0F172A),
  onSurface = Color(0xFF0F172A),
)

@Composable
fun GpsMapCameraTheme(
  themeMode: ThemeMode,
  content: @Composable () -> Unit,
) {
  val darkTheme = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
  }
  MaterialTheme(
    colorScheme = if (darkTheme) DarkPalette else LightPalette,
    content = content,
  )
}
