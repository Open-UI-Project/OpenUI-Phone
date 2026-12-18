package org.openui.phone.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class AppThemeMode(val title: String, val subtitle: String) {
  OPEN_UI(
    title = "OpenUI Project Style",
    subtitle = "Фирменный стиль One UI с плавающим островком и тёмным оформлением"
  ),
  MATERIAL_3_EXPRESSIVE(
    title = "Material 3 Expressive",
    subtitle = "Динамическая тема Material You: палитра автоматически подстраивается под обои (Monet)"
  )
}

object ThemeManager {
  private const val PREFS_NAME = "openui_theme_prefs"
  private const val KEY_THEME_MODE = "app_theme_mode"
  private const val KEY_MONET_OPENUI = "monet_openui"
  private const val KEY_MONET_M3E = "monet_m3e"
  private const val KEY_PILL_NAV = "pill_nav_m3e"
  private const val KEY_FONT_NAME = "custom_font_name"
  private const val FONT_FILE_NAME = "custom_font.ttf"

  private val _themeMode = MutableStateFlow(AppThemeMode.OPEN_UI)
  val themeMode = _themeMode.asStateFlow()

  // Monet defaults: OFF for OpenUI Project Style, ON for Material 3 Expressive.
  // Both can be toggled by the user independently and remembered per theme.
  private val _monetOpenUi = MutableStateFlow(false)
  val monetOpenUi = _monetOpenUi.asStateFlow()

  private val _monetM3E = MutableStateFlow(true)
  val monetM3E = _monetM3E.asStateFlow()

  // "Плавающая панель" (elongated pill) for Material 3 Expressive bottom nav.
  private val _pillNavEnabled = MutableStateFlow(false)
  val pillNavEnabled = _pillNavEnabled.asStateFlow()

  // Bumped whenever the custom font is imported or removed so Compose can
  // recreate the FontFamily.
  private val _fontVersion = MutableStateFlow(0)
  val fontVersion = _fontVersion.asStateFlow()

  private var appContext: Context? = null

  fun init(context: Context) {
    val ctx = context.applicationContext
    appContext = ctx
    try {
      val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val saved = prefs.getString(KEY_THEME_MODE, AppThemeMode.OPEN_UI.name)
      val mode = try {
        AppThemeMode.valueOf(saved ?: AppThemeMode.OPEN_UI.name)
      } catch (_: Exception) {
        AppThemeMode.OPEN_UI
      }
      _themeMode.value = mode
      _monetOpenUi.value = prefs.getBoolean(KEY_MONET_OPENUI, false)
      _monetM3E.value = prefs.getBoolean(KEY_MONET_M3E, true)
      _pillNavEnabled.value = prefs.getBoolean(KEY_PILL_NAV, false)
    } catch (_: Exception) {}
  }

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun setThemeMode(context: Context, mode: AppThemeMode) {
    _themeMode.value = mode
    try {
      prefs(context).edit().putString(KEY_THEME_MODE, mode.name).apply()
    } catch (_: Exception) {}
  }

  fun setMonetEnabled(context: Context, mode: AppThemeMode, enabled: Boolean) {
    when (mode) {
      AppThemeMode.OPEN_UI -> {
        _monetOpenUi.value = enabled
        try {
          prefs(context).edit().putBoolean(KEY_MONET_OPENUI, enabled).apply()
        } catch (_: Exception) {}
      }
      AppThemeMode.MATERIAL_3_EXPRESSIVE -> {
        _monetM3E.value = enabled
        try {
          prefs(context).edit().putBoolean(KEY_MONET_M3E, enabled).apply()
        } catch (_: Exception) {}
      }
    }
  }

  fun setPillNavEnabled(context: Context, enabled: Boolean) {
    _pillNavEnabled.value = enabled
    try {
      prefs(context).edit().putBoolean(KEY_PILL_NAV, enabled).apply()
    } catch (_: Exception) {}
  }

  fun customFontFile(context: Context): File? {
    val file = File(context.applicationContext.filesDir, FONT_FILE_NAME)
    return if (file.exists() && file.length() > 0) file else null
  }

  fun customFontName(context: Context): String? {
    return try {
      prefs(context).getString(KEY_FONT_NAME, null)
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Copies the picked font into app-private storage and validates it with
   * android.graphics.Typeface. Safe to call from an IO dispatcher.
   */
  fun importCustomFont(context: Context, uri: Uri): Boolean {
    val ctx = context.applicationContext
    val target = File(ctx.filesDir, FONT_FILE_NAME)
    val temp = File(ctx.filesDir, "$FONT_FILE_NAME.tmp")
    return try {
      ctx.contentResolver.openInputStream(uri)?.use { input ->
        temp.outputStream().use { output -> input.copyTo(output) }
      } ?: return false
      if (temp.length() <= 0) {
        temp.delete()
        return false
      }
      // Validate that Android can actually load it as a font.
      Typeface.createFromFile(temp)
      if (target.exists()) target.delete()
      if (!temp.renameTo(target)) {
        temp.copyTo(target, overwrite = true)
        temp.delete()
      }
      val displayName = queryDisplayName(ctx, uri) ?: uri.lastPathSegment ?: "Свой шрифт"
      prefs(ctx).edit().putString(KEY_FONT_NAME, displayName).apply()
      _fontVersion.value++
      true
    } catch (_: Throwable) {
      try {
        temp.delete()
      } catch (_: Exception) {}
      false
    }
  }

  fun clearCustomFont(context: Context) {
    val ctx = context.applicationContext
    try {
      File(ctx.filesDir, FONT_FILE_NAME).delete()
      File(ctx.filesDir, "$FONT_FILE_NAME.tmp").delete()
      prefs(ctx).edit().remove(KEY_FONT_NAME).apply()
      _fontVersion.value++
    } catch (_: Exception) {}
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    } catch (_: Exception) {
      null
    }
  }
}

val LocalAppThemeMode = compositionLocalOf { AppThemeMode.OPEN_UI }

