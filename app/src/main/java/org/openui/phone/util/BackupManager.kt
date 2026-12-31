package org.openui.phone.util

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import org.openui.phone.BuildConfig
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Full local backup of everything the user configured.
 *
 * The file is a plain ZIP archive with the `.backup` extension that contains:
 *  - `meta.json` – format version, app version, creation time;
 *  - all shared preferences XML files – theme, icon, blocked numbers, contact
 *    groups, trash bin, custom font name, update preferences, storage selection;
 *  - the whole `files` directory – app background (photo/GIF/video), contact
 *    photos, the custom font;
 *  - `call_log.json` – the call history entries so they can be restored too.
 *
 * Nothing leaves the device: the user picks the destination with the system
 * file picker, so the app needs no storage permission at all.
 */
object BackupManager {

  const val FILE_EXTENSION = "backup"
  const val MIME_TYPE = "application/octet-stream"

  private const val META_ENTRY = "meta.json"
  private const val CALL_LOG_ENTRY = "call_log.json"
  private const val PREFS_PREFIX = "shared_prefs/"
  private const val FILES_PREFIX = "files/"
  private const val FORMAT_VERSION = 1

  /** Default file name shown in the "save as" dialog. */
  fun suggestedFileName(): String {
    val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US)
      .format(java.util.Date())
    return "openui-phone-$stamp.$FILE_EXTENSION"
  }

  fun createBackup(context: Context, uri: Uri): Boolean {
    val ctx = context.applicationContext
    return try {
      val dataDir = File(ctx.applicationInfo.dataDir)
      ctx.contentResolver.openOutputStream(uri, "wt")?.use { output ->
        ZipOutputStream(output).use { zip ->
          val meta = JSONObject().apply {
            put("format", FORMAT_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("createdAt", System.currentTimeMillis())
            put("packageName", ctx.packageName)
          }
          zip.writeBackupEntry(META_ENTRY, meta.toString().toByteArray())

          val prefsDir = File(dataDir, "shared_prefs")
          prefsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".xml") }
            ?.forEach { file ->
              zip.writeBackupEntry("$PREFS_PREFIX${file.name}", file.readBytes())
            }

          val filesDir = File(dataDir, "files")
          if (filesDir.exists()) {
            filesDir.walkTopDown()
              .filter { it.isFile }
              .forEach { file ->
                val relative = file.relativeTo(filesDir).path.replace(File.separatorChar, '/')
                zip.writeBackupEntry("$FILES_PREFIX$relative", file.readBytes())
              }
          }

          val callLog = readCallLog(ctx)
          zip.writeBackupEntry(CALL_LOG_ENTRY, callLog.toString().toByteArray())
        }
      } != null
    } catch (_: Throwable) {
      false
    }
  }

  /**
   * Restores a backup over the current data. The caller must restart the app
   * afterwards (see [restartApp]) because SharedPreferences are cached in memory.
   */
  fun restoreBackup(context: Context, uri: Uri): Boolean {
    val ctx = context.applicationContext
    return try {
      val dataDir = File(ctx.applicationInfo.dataDir)
      var metaFound = false
      var callLog: JSONArray? = null
      ctx.contentResolver.openInputStream(uri)?.use { input ->
        ZipInputStream(input).use { zip ->
          var entry = zip.nextEntry
          while (entry != null) {
            val name = entry.name
            if (!name.contains("..")) {
              when {
                name == META_ENTRY -> {
                  val meta = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                  metaFound = meta.optInt("format", 0) == FORMAT_VERSION
                }
                name == CALL_LOG_ENTRY -> {
                  callLog = JSONArray(zip.readBytes().toString(Charsets.UTF_8))
                }
                name.startsWith(PREFS_PREFIX) && name.endsWith(".xml") -> {
                  val target = File(File(dataDir, "shared_prefs"), name.removePrefix(PREFS_PREFIX))
                  writeBackupFile(target, zip.readBytes())
                }
                name.startsWith(FILES_PREFIX) -> {
                  val target = File(File(dataDir, "files"), name.removePrefix(FILES_PREFIX))
                  writeBackupFile(target, zip.readBytes())
                }
              }
            }
            zip.closeEntry()
            entry = zip.nextEntry
          }
        }
      } ?: return false
      if (!metaFound) return false
      callLog?.let { restoreCallLog(ctx, it) }
      true
    } catch (_: Throwable) {
      false
    }
  }

  /**
   * Relaunches the dialer and kills the current process so every singleton
   * (theme, stores, view model) is re-created from the restored preferences.
   */
  fun restartApp(context: Context) {
    val ctx = context.applicationContext
    try {
      val intent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      } ?: return
      ctx.startActivity(intent)
      Handler(Looper.getMainLooper()).postDelayed({
        android.os.Process.killProcess(android.os.Process.myPid())
      }, 700L)
    } catch (_: Throwable) {
      // Nothing else we can do — the data is already restored on disk.
    }
  }

  private fun ZipOutputStream.writeBackupEntry(name: String, bytes: ByteArray) {
    putNextEntry(ZipEntry(name))
    write(bytes)
    closeEntry()
  }

  private fun writeBackupFile(target: File, bytes: ByteArray) {
    try {
      target.parentFile?.mkdirs()
      target.outputStream().use { it.write(bytes) }
    } catch (_: Throwable) {
    }
  }

  private fun readCallLog(context: Context): JSONArray {
    val result = JSONArray()
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      return result
    }
    try {
      context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(
          CallLog.Calls.NUMBER,
          CallLog.Calls.TYPE,
          CallLog.Calls.DATE,
          CallLog.Calls.DURATION,
          CallLog.Calls.CACHED_NAME
        ),
        null,
        null,
        "${CallLog.Calls.DATE} DESC"
      )?.use { cursor ->
        while (cursor.moveToNext()) {
          val number = cursor.getString(0) ?: continue
          result.put(
            JSONObject().apply {
              put("number", number)
              put("type", cursor.getInt(1))
              put("date", cursor.getLong(2))
              put("duration", cursor.getLong(3))
              put("name", cursor.getString(4) ?: "")
            }
          )
        }
      }
    } catch (_: Throwable) {
    }
    return result
  }

  private fun restoreCallLog(context: Context, calls: JSONArray) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val existing = mutableSetOf<String>()
    try {
      context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE),
        null,
        null,
        null
      )?.use { cursor ->
        while (cursor.moveToNext()) {
          existing.add("${cursor.getString(0)}#${cursor.getLong(1)}")
        }
      }
    } catch (_: Throwable) {
    }

    for (index in 0 until calls.length()) {
      val item = calls.optJSONObject(index) ?: continue
      val number = item.optString("number", "")
      val date = item.optLong("date", 0L)
      if (number.isBlank() || date <= 0L) continue
      if (existing.contains("$number#$date")) continue
      try {
        val values = ContentValues().apply {
          put(CallLog.Calls.NUMBER, number)
          put(CallLog.Calls.TYPE, item.optInt("type", CallLog.Calls.INCOMING_TYPE))
          put(CallLog.Calls.DATE, date)
          put(CallLog.Calls.DURATION, item.optLong("duration", 0L))
          val name = item.optString("name", "")
          if (name.isNotBlank()) put(CallLog.Calls.CACHED_NAME, name)
        }
        context.contentResolver.insert(CallLog.Calls.CONTENT_URI, values)
        existing.add("$number#$date")
      } catch (_: Throwable) {
      }
    }
  }
}
