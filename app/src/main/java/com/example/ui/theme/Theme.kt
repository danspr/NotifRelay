package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemeMode

private val DarkColorScheme = darkColorScheme(
  primary = Teal80,
  onPrimary = OnTeal20,
  primaryContainer = TealContainer30,
  onPrimaryContainer = OnTealContainer90,
  secondary = Sky80,
  onSecondary = OnSky20,
  secondaryContainer = SkyContainer30,
  onSecondaryContainer = OnSkyContainer90,
  tertiary = Amber80,
  onTertiary = OnAmber20,
  tertiaryContainer = AmberContainer30,
  onTertiaryContainer = OnAmberContainer90,
  background = DarkBackground,
  onBackground = DarkOnSurface,
  surface = DarkSurface,
  onSurface = DarkOnSurface,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = DarkOnSurfaceVariant,
  surfaceContainer = DarkSurface,
  surfaceContainerHigh = DarkSurfaceHigh,
  surfaceContainerLow = DarkBackground,
  outline = DarkOutline,
  outlineVariant = DarkSurfaceHigh,
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2)
)

private val LightColorScheme = lightColorScheme(
  primary = Teal40,
  onPrimary = OnTealLight,
  primaryContainer = TealContainerLight,
  onPrimaryContainer = OnTealContainerLight,
  secondary = Sky40,
  onSecondary = OnSkyLight,
  secondaryContainer = SkyContainerLight,
  onSecondaryContainer = OnSkyContainerLight,
  tertiary = Amber40,
  onTertiary = OnAmberLight,
  tertiaryContainer = AmberContainerLight,
  onTertiaryContainer = OnAmberContainerLight,
  background = LightBackground,
  onBackground = LightOnSurface,
  surface = LightSurface,
  onSurface = LightOnSurface,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = LightOnSurfaceVariant,
  surfaceContainer = LightSurface,
  surfaceContainerHigh = LightSurfaceHigh,
  surfaceContainerLow = LightBackground,
  outline = LightOutline,
  outlineVariant = LightSurfaceVariant,
  error = Color(0xFFDC2626),
  onError = Color.White,
  errorContainer = Color(0xFFFEE2E2),
  onErrorContainer = Color(0xFF7F1D1D)
)

val NotiRelayShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NotiRelayTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit
) {
  val useDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

  MaterialTheme(
    colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
    typography = Typography,
    shapes = NotiRelayShapes,
    content = content
  )
}
