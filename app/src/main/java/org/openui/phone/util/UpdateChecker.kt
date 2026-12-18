package org.openui.phone.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.openui.phone.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

data class UpdateInfo(
  val latestVersion: String,
  val htmlUrl: String,
  val releaseName: String? = null
)

/**
 * Privacy-friendly update check.
 *
 * It only performs a plain HTTPS GET to the public GitHub Releases endpoint
 * (`api.github.com` / `github.com`) and compares the release tag with the
 * installed version. No identifiers, analytics or user data are sent, there is
 * no backend server and no tracking of any kind. The check can be disabled in
 * Settings.
 */
object UpdateChecker {
  private const val PREFS = "openui_update_prefs"
  private const val KEY_ENABLED = "check_enabled"

  private const val API_URL =
    "https://api.github.com/repos/Open-UI-Project/OpenUI-Phone/releases/latest"
  private const val RELEASES_PAGE =
    "https://github.com/Open-UI-Project/OpenUI-Phone/releases"
  private const val LATEST_PAGE =
    "https://github.com/Open-UI-Project/OpenUI-Phone/releases/latest"

  private val _enabled = MutableStateFlow(true)
  val enabled = _enabled.asStateFlow()

  private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
  val updateInfo = _updateInfo.asStateFlow()

  fun init(context: Context) {
    try {
      val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      _enabled.value = prefs.getBoolean(KEY_ENABLED, true)
    } catch (_: Exception) {
      _enabled.value = true
    }
  }

  fun setEnabled(context: Context, enabled: Boolean) {
    _enabled.value = enabled
    try {
      context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_ENABLED, enabled)
        .apply()
    } catch (_: Exception) {}
  }

  /** Clears the current prompt (the user pressed "Later"). */
  fun dismiss() {
    _updateInfo.value = null
  }

  /**
   * Checks GitHub Releases for a newer version. Returns the update (also stored
   * in [updateInfo]) or null when already up to date / offline.
   */
  suspend fun checkForUpdate(context: Context): UpdateInfo? {
    init(context)
    if (!_enabled.value) return null
    val result = withContext(Dispatchers.IO) {
      try {
        fetchLatest()
      } catch (_: Throwable) {
        null
      }
    } ?: return null

    if (isNewer(result.latestVersion, BuildConfig.VERSION_NAME)) {
      _updateInfo.value = result
      return result
    }
    return null
  }

  private fun fetchLatest(): UpdateInfo? {
    // 1) GitHub REST API (unauthenticated, public data, no cookies/identifiers)
    try {
      val body = httpGet(API_URL) ?: ""
      if (body.isNotBlank()) {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim()
        if (tag.isNotEmpty()) {
          val html = json.optString("html_url").trim().ifEmpty { RELEASES_PAGE }
          return UpdateInfo(
            latestVersion = tag.removePrefix("v").removePrefix("V"),
            htmlUrl = html,
            releaseName = json.optString("name").trim().ifEmpty { null }
          )
        }
      }
    } catch (_: Throwable) {
      // fall through to the redirect-based fallback
    }

    // 2) Fallback: /releases/latest redirects to /releases/tag/<version>.
    try {
      val conn = (URL(LATEST_PAGE).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10_000
        readTimeout = 10_000
        requestMethod = "GET"
        setRequestProperty("User-Agent", "OpenUI-Phone/${BuildConfig.VERSION_NAME}")
        setRequestProperty("Accept", "text/html")
      }
      try {
        val location = conn.getHeaderField("Location") ?: ""
        val tag = if (location.contains("/tag/")) {
          location.substringAfter("/tag/").substringBefore("?").trim('/')
        } else ""
        if (tag.isNotEmpty()) {
          return UpdateInfo(
            latestVersion = tag.removePrefix("v").removePrefix("V"),
            htmlUrl = if (location.startsWith("http")) location else RELEASES_PAGE
          )
        }
      } finally {
        conn.disconnect()
      }
    } catch (_: Throwable) {}

    return null
  }

  private fun httpGet(url: String): String? {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
      instanceFollowRedirects = true
      connectTimeout = 10_000
      readTimeout = 10_000
      requestMethod = "GET"
      setRequestProperty("User-Agent", "OpenUI-Phone/${BuildConfig.VERSION_NAME}")
      setRequestProperty("Accept", "application/vnd.github+json")
    }
    return try {
      if (conn.responseCode !in 200..299) return null
      conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
      conn.disconnect()
    }
  }

  /** True when [latest] is strictly newer than [current]. */
  fun isNewer(latest: String, current: String): Boolean {
    val l = parseVersion(latest)
    val c = parseVersion(current)
    if (l.isEmpty()) return false
    val size = max(l.size, c.size)
    for (i in 0 until size) {
      val lv = l.getOrElse(i) { 0 }
      val cv = c.getOrElse(i) { 0 }
      if (lv != cv) return lv > cv
    }
    return false
  }

  private fun parseVersion(version: String): List<Int> {
    return version
      .trim()
      .removePrefix("v")
      .removePrefix("V")
      .substringBefore('-')
      .substringBefore('+')
      .split('.')
      .mapNotNull { part ->
        part.takeWhile { it.isDigit() }.toIntOrNull()
      }
  }
}