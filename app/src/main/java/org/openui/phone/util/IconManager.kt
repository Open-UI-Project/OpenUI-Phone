package org.openui.phone.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import org.openui.phone.R

data class AppIconVariant(
  val id: String,
  val label: String,
  @DrawableRes val previewRes: Int,
  val aliasClassName: String
)

/**
 * Lets the user pick the launcher icon. Uses standard Android activity-alias
 * components (no proprietary launcher APIs and no tracking).
 */
object IconManager {
  private const val PREFS = "openui_icon_prefs"
  private const val KEY_ID = "app_icon_id"
  private const val DEFAULT_ID = "default"

  val variants: List<AppIconVariant> = listOf(
    AppIconVariant(
      id = "default",
      label = "OpenUI",
      previewRes = R.drawable.ic_icon_preview_default,
      aliasClassName = "org.openui.phone.MainActivityIconDefault"
    ),
    AppIconVariant(
      id = "material3expressive",
      label = "Material 3 Expressive",
      previewRes = R.drawable.ic_icon_preview_material3expressive,
      aliasClassName = "org.openui.phone.MainActivityIconMaterial3Expressive"
    ),
    AppIconVariant(
      id = "hatsunemiku",
      label = "Hatsune Miku",
      previewRes = R.drawable.ic_icon_preview_hatsunemiku,
      aliasClassName = "org.openui.phone.MainActivityIconHatsuneMiku"
    ),
    AppIconVariant(
      id = "kitagavamarin",
      label = "Kitagawa Marin",
      previewRes = R.drawable.ic_icon_preview_kitagavamarin,
      aliasClassName = "org.openui.phone.MainActivityIconKitagawaMarin"
    ),
    AppIconVariant(
      id = "minecrafr-sakura",
      label = "Minecraft Sakura",
      previewRes = R.drawable.ic_icon_preview_minecraft_sakura,
      aliasClassName = "org.openui.phone.MainActivityIconMinecraftSakura"
    ),
    AppIconVariant(
      id = "minecraft",
      label = "Minecraft",
      previewRes = R.drawable.ic_icon_preview_minecraft,
      aliasClassName = "org.openui.phone.MainActivityIconMinecraft"
    )
  )

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  fun currentId(context: Context): String {
    val saved = try {
      prefs(context).getString(KEY_ID, DEFAULT_ID)
    } catch (_: Exception) {
      DEFAULT_ID
    } ?: DEFAULT_ID
    return if (variants.any { it.id == saved }) saved else DEFAULT_ID
  }

  /**
   * Enables the alias for [id] and disables all others, then remembers the
   * choice. Returns true when at least the selected alias was applied.
   */
  fun setIcon(context: Context, id: String): Boolean {
    val safeId = if (variants.any { it.id == id }) id else DEFAULT_ID
    try {
      prefs(context).edit().putString(KEY_ID, safeId).apply()
    } catch (_: Exception) {}
    return applyAlias(context, safeId)
  }

  /** Re-applies the saved alias (keeps launcher state consistent after updates). */
  fun applySaved(context: Context) {
    applyAlias(context, currentId(context))
  }

  private fun applyAlias(context: Context, id: String): Boolean {
    return try {
      val pm = context.applicationContext.packageManager
      val pkg = context.applicationContext.packageName
      var selectedOk = true
      for (variant in variants) {
        val enabled = variant.id == id
        val cn = ComponentName(pkg, variant.aliasClassName)
        val want = if (enabled) {
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val current = try {
          pm.getComponentEnabledSetting(cn)
        } catch (_: Throwable) {
          PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }
        if (current != want) {
          try {
            pm.setComponentEnabledSetting(cn, want, PackageManager.DONT_KILL_APP)
          } catch (_: Throwable) {
            if (enabled) selectedOk = false
          }
        }
      }
      selectedOk
    } catch (_: Throwable) {
      false
    }
  }
}