package org.openui.phone.service

import android.app.Notification
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.util.Log

class CallService : InCallService() {

  override fun onCallAdded(call: Call) {
    super.onCallAdded(call)
    InCallManager.onCallAdded(this, call)

    val keyguardManager = getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
    val isLocked = keyguardManager?.isKeyguardLocked == true

    // When the phone is locked, launch incoming call UI on lockscreen.
    // When the user is using the phone (unlocked), do NOT steal the screen!
    // The heads-up notification at the top handles incoming call alerts.
    if (isLocked) {
      try {
        val intent = android.content.Intent(this, org.openui.phone.MainActivity::class.java).apply {
          action = "ACTION_INCOMING_CALL"
          addFlags(
            android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
            android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
            android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
          )
        }
        startActivity(intent)
      } catch (_: Exception) {}
    }
  }

  override fun onCallRemoved(call: Call) {
    super.onCallRemoved(call)
    InCallManager.onCallRemoved(call)
    if (calls.isEmpty()) {
      stopCallForeground()
      InCallManager.unregisterCallService()
    }
  }

  override fun onCallAudioStateChanged(audioState: CallAudioState) {
    super.onCallAudioStateChanged(audioState)
    InCallManager.updateAudioState(audioState)
  }

  fun startCallForeground(notification: Notification) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
          CallNotificationManager.ACTIVE_NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        )
      } else {
        startForeground(CallNotificationManager.ACTIVE_NOTIFICATION_ID, notification)
      }
    } catch (e: Exception) {
      Log.e("CallService", "Failed to start foreground service: ${e.message}")
    }
  }

  fun stopCallForeground() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        stopForeground(STOP_FOREGROUND_REMOVE)
      } else {
        @Suppress("DEPRECATION")
        stopForeground(true)
      }
    } catch (_: Exception) {}
  }

  override fun onDestroy() {
    super.onDestroy()
    stopCallForeground()
    InCallManager.unregisterCallService()
  }
}
