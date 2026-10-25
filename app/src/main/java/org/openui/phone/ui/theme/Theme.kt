package org.openui.phone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

private val DarkColorScheme = darkColorScheme(
  primary = DialerGreen,
  onPrimary = Color.White,
  secondary = DarkSurfaceVariant,
  onSecondary = TextPrimaryDark,
  tertiary = IslandBackgroundDark,
  onTertiary = TextPrimaryDark,
  background = DarkBackground,
  onBackground = TextPrimaryDark,
  surface = DarkSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = TextSecondaryDark
)

private val LightColorScheme = lightColorScheme(
  primary = DialerGreen,
  onPrimary = Color.White,
  secondary = LightSurfaceVariant,
  onSecondary = TextPrimaryLight,
  tertiary = IslandBackgroundLight,
  onTertiary = TextPrimaryLight,
  background = LightBackground,
  onBackground = TextPrimaryLight,
  surface = LightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = TextSecondaryLight
)

// Material 3 Expressive Themes
private val M3ExpressiveDarkColorScheme = darkColorScheme(
  primary = Color(0xFFA88BFF),
  onPrimary = Color(0xFF22005D),
  primaryContainer = Color(0xFF3B1E78),
  onPrimaryContainer = Color(0xFFEADBFF),
  secondary = Color(0xFFCCC2DC),
  secondaryContainer = Color(0xFF332D41),
  onSecondaryContainer = Color(0xFFE8DEF8),
  tertiary = Color(0xFFFFB4A2),
  tertiaryContainer = Color(0xFF5E1B0F),
  onTertiaryContainer = Color(0xFFFFDAD4),
  background = Color(0xFF0F0D13),
  onBackground = Color(0xFFE6E0E9),
  surface = Color(0xFF141218),
  onSurface = Color(0xFFE6E0E9),
  surfaceVariant = Color(0xFF211F26),
  onSurfaceVariant = Color(0xFFCAC4D0)
)

private val M3ExpressiveLightColorScheme = lightColorScheme(
  primary = Color(0xFF6750A4),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFEADDFF),
  onPrimaryContainer = Color(0xFF21005D),
  secondary = Color(0xFF625B71),
  secondaryContainer = Color(0xFFE8DEF8),
  onSecondaryContainer = Color(0xFF1D192B),
  tertiary = Color(0xFF904A3C),
  tertiaryContainer = Color(0xFFFFDAD4),
  onTertiaryContainer = Color(0xFF3A0B04),
  background = Color(0xFFFEF7FF),
  onBackground = Color(0xFF1D1B20),
  surface = Color(0xFFFEF7FF),
  onSurface = Color(0xFF1D1B20),
  surfaceVariant = Color(0xFFE7E0EC),
  onSurfaceVariant = Color(0xFF49454F)
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val themeMode by ThemeManager.themeMode.collectAsState()

  val colorScheme = when (themeMode) {
    AppThemeMode.MATERIAL_3_EXPRESSIVE -> {
      if (darkTheme) M3ExpressiveDarkColorScheme else M3ExpressiveLightColorScheme
    }
    AppThemeMode.OPEN_UI -> {
      if (darkTheme) DarkColorScheme else LightColorScheme
    }
  }

  CompositionLocalProvider(LocalAppThemeMode provides themeMode) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
