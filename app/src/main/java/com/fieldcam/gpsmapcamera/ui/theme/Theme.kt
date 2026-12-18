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
  background = Color(0xFF090E1A),
  surface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFF1E293B),
  surfaceContainerLowest = Color(0xFF070B14),
  surfaceContainerLow = Color(0xFF131C31),
  surfaceContainer = Color(0xFF182238),
  surfaceContainerHigh = Color(0xFF1E293B),
  outline = Color(0xFF475569),
  outlineVariant = Color(0xFF334155),
  onBackground = Color(0xFFF8FAFC),
  onSurface = Color(0xFFF8FAFC),
  onSurfaceVariant = Color(0xFF94A3B8),
)

private val LightPalette = lightColorScheme(
  primary = Color(0xFF0284C7),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F2FE),
  onPrimaryContainer = Color(0xFF0C4A6E),
  secondary = Color(0xFF059669),
  onSecondary = Color.White,
  background = Color(0xFFF1F5F9),
  surface = Color(0xFFFFFFFF),
  surfaceVariant = Color(0xFFE2E8F0),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFFFFFFF),
  surfaceContainer = Color(0xFFF8FAFC),
  surfaceContainerHigh = Color(0xFFF1F5F9),
  outline = Color(0xFF94A3B8),
  outlineVariant = Color(0xFFCBD5E1),
  onBackground = Color(0xFF0F172A),
  onSurface = Color(0xFF0F172A),
  onSurfaceVariant = Color(0xFF475569),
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
