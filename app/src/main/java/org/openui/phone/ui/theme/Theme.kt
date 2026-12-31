package org.openui.phone.ui.theme

import android.graphics.BitmapFactory
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.openui.phone.util.AppBackgroundStore
import org.openui.phone.util.AppBackgroundType
import java.io.File

// OpenUI Project Style palette. This theme is intentionally static and must not be
// affected by Monet / dynamic color, so it keeps its signature One UI look.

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

// Material 3 Expressive fallback palettes.
// Used only when Monet (Android 12+ dynamic color) is unavailable. The seed is a
// fresh green/teal tone — never the fixed purple Material baseline — so the
// Expressive theme still adapts instead of collapsing into one violet look.
private val M3ExpressiveFallbackDark = darkColorScheme(
  primary = Color(0xFF7EDCB0),
  onPrimary = Color(0xFF003823),
  primaryContainer = Color(0xFF005235),
  onPrimaryContainer = Color(0xFF9BF9CB),
  inversePrimary = Color(0xFF006C49),
  secondary = Color(0xFFB2CCBF),
  onSecondary = Color(0xFF1E352B),
  secondaryContainer = Color(0xFF344C41),
  onSecondaryContainer = Color(0xFFCEE9DA),
  tertiary = Color(0xFFA9CBE3),
  onTertiary = Color(0xFF0E3446),
  tertiaryContainer = Color(0xFF264B5E),
  onTertiaryContainer = Color(0xFFC5E7FF),
  error = Color(0xFFFFB4AB),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
  background = Color(0xFF0F1512),
  onBackground = Color(0xFFDEE4DF),
  surface = Color(0xFF0F1512),
  onSurface = Color(0xFFDEE4DF),
  surfaceVariant = Color(0xFF3F4944),
  onSurfaceVariant = Color(0xFFBEC9C3),
  outline = Color(0xFF889390),
  outlineVariant = Color(0xFF3F4944),
  surfaceDim = Color(0xFF0F1512),
  surfaceBright = Color(0xFF343B37),
  surfaceContainerLowest = Color(0xFF0A0F0C),
  surfaceContainerLow = Color(0xFF171D1A),
  surfaceContainer = Color(0xFF1B211E),
  surfaceContainerHigh = Color(0xFF252B28),
  surfaceContainerHighest = Color(0xFF303633),
  inverseSurface = Color(0xFFDEE4DF),
  inverseOnSurface = Color(0xFF2B322E)
)

private val M3ExpressiveFallbackLight = lightColorScheme(
  primary = Color(0xFF006C49),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFF89F8C7),
  onPrimaryContainer = Color(0xFF002114),
  inversePrimary = Color(0xFF7EDCB0),
  secondary = Color(0xFF4C6358),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFCEE9DA),
  onSecondaryContainer = Color(0xFF092017),
  tertiary = Color(0xFF3F6375),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFC5E7FF),
  onTertiaryContainer = Color(0xFF001E2C),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
  background = Color(0xFFF5FBF6),
  onBackground = Color(0xFF171D1A),
  surface = Color(0xFFF5FBF6),
  onSurface = Color(0xFF171D1A),
  surfaceVariant = Color(0xFFDBE5DE),
  onSurfaceVariant = Color(0xFF3F4944),
  outline = Color(0xFF6F7974),
  outlineVariant = Color(0xFFBFC9C2),
  surfaceDim = Color(0xFFD5DBD6),
  surfaceBright = Color(0xFFF5FBF6),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFEFF5F0),
  surfaceContainer = Color(0xFFE9EFEA),
  surfaceContainerHigh = Color(0xFFE3E9E4),
  surfaceContainerHighest = Color(0xFFDEE4DF),
  inverseSurface = Color(0xFF2B322E),
  inverseOnSurface = Color(0xFFECF2ED)
)

private fun monetSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** System Monet palette (Android 12+), with a safe fallback. */
@Composable
private fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? {
  if (!monetSupported()) return null
  val context = LocalContext.current
  return try {
    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  } catch (_: Throwable) {
    null
  }
}

// Material 3 Expressive fallback palette (used when Monet is disabled or
// unavailable). The seed is a fresh green/teal tone — never the fixed purple
// Material baseline — so the Expressive theme still adapts instead of
// collapsing into one violet look.
@Composable
private fun expressiveColorScheme(darkTheme: Boolean, monetEnabled: Boolean): ColorScheme {
  if (monetEnabled) {
    dynamicColorScheme(darkTheme)?.let { return it }
  }
  return if (darkTheme) M3ExpressiveFallbackDark else M3ExpressiveFallbackLight
}

/** True when the user set a custom picture/GIF as the app background. */
val LocalAppWallpaperActive = staticCompositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
@Composable
private fun rememberCustomFontFamily(): FontFamily? {
  val context = LocalContext.current
  val fontVersion by ThemeManager.fontVersion.collectAsState()
  val file = remember(fontVersion) { ThemeManager.customFontFile(context) }
  return remember(file?.absolutePath) {
    file?.let { f ->
      try {
        FontFamily(Font(file = f, weight = FontWeight.Normal))
      } catch (_: Throwable) {
        null
      }
    }
  }
}

@Composable
private fun AppWallpaper(file: File, type: AppBackgroundType) {
  Box(modifier = Modifier.fillMaxSize()) {
    if (type == AppBackgroundType.VIDEO) {
      VideoWallpaper(file = file, modifier = Modifier.fillMaxSize())
    } else if (type == AppBackgroundType.GIF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
          android.widget.ImageView(ctx).apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            try {
              val source = android.graphics.ImageDecoder.createSource(file)
              val drawable = android.graphics.ImageDecoder.decodeDrawable(source)
              setImageDrawable(drawable)
              if (drawable is AnimatedImageDrawable) {
                drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                drawable.start()
              }
            } catch (_: Throwable) {}
          }
        },
        modifier = Modifier.fillMaxSize()
      )
    } else {
      val bitmap = remember(file) { BitmapFactory.decodeFile(file.absolutePath) }
      if (bitmap != null) {
        Image(
          bitmap = bitmap.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }
    }
    // Slight dark scrim keeps text readable on any picture.
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.32f))
    )
  }
}

@OptIn(
  ExperimentalTextApi::class,
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val themeMode by ThemeManager.themeMode.collectAsState()
  val monetOpenUi by ThemeManager.monetOpenUi.collectAsState()
  val monetM3E by ThemeManager.monetM3E.collectAsState()
  val context = LocalContext.current
  val backgroundVersion by AppBackgroundStore.version.collectAsState()
  val backgroundFile = remember(backgroundVersion) { AppBackgroundStore.file(context) }
  val backgroundType = remember(backgroundVersion) {
    AppBackgroundStore.type(context)
  }
  val wallpaperActive = backgroundFile != null

  val monetEnabled = if (themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE) monetM3E else monetOpenUi
  val monetScheme = if (monetEnabled) dynamicColorScheme(darkTheme) else null
  val colorScheme = when {
    monetScheme != null -> monetScheme
    themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE -> expressiveColorScheme(darkTheme, monetEnabled = false)
    else -> if (darkTheme) DarkColorScheme else LightColorScheme
  }

  val customFontFamily = rememberCustomFontFamily()
  val typography = remember(customFontFamily) { appTypography(customFontFamily) }
  val baseTextStyle = LocalTextStyle.current
  val m3eShapes = remember { expressiveShapes() }

  CompositionLocalProvider(
    LocalAppThemeMode provides themeMode,
    LocalAppWallpaperActive provides wallpaperActive,
    LocalTextStyle provides baseTextStyle.copy(
      fontFamily = customFontFamily ?: FontFamily.Default
    )
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colorScheme.background)
    ) {
      if (backgroundFile != null) {
        AppWallpaper(backgroundFile, backgroundType)
      }
      // Material 3 Expressive gets the real expressive theme: bouncy spring
      // physics (MotionScheme.expressive) and the M3E shape scale. The OpenUI
      // Project Style branch stays on the classic MaterialTheme untouched.
      if (themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE) {
        androidx.compose.material3.MaterialExpressiveTheme(
          colorScheme = colorScheme,
          motionScheme = androidx.compose.material3.MotionScheme.expressive(),
          shapes = m3eShapes,
          typography = typography,
          content = content
        )
      } else {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
      }
    }
  }
}
