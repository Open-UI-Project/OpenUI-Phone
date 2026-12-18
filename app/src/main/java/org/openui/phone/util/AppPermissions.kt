package org.openui.phone.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Single source of truth for runtime permissions the dialer needs. */
object AppPermissions {

  fun required(): List<String> {
    val list = mutableListOf(
      Manifest.permission.READ_CALL_LOG,
      Manifest.permission.WRITE_CALL_LOG,
      Manifest.permission.READ_CONTACTS,
      Manifest.permission.WRITE_CONTACTS,
      Manifest.permission.CALL_PHONE,
      Manifest.permission.READ_PHONE_STATE
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      list.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      // Needed to read Bluetooth headset names on Android 12+ (crash guard).
      list.add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    return list
  }

  fun missing(context: Context): List<String> {
    return required().filter {
      ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
  }

  fun hasAll(context: Context): Boolean = missing(context).isEmpty()
}
