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
    try {
      super.onCallAdded(call)
      InCallManager.onCallAdded(this, call)
    } catch (t: Throwable) {
      Log.e("CallService", "onCallAdded failed: ${t.message}", t)
    }
  }

  override fun onCallRemoved(call: Call) {
    try {
      super.onCallRemoved(call)
      InCallManager.onCallRemoved(call)
      if (calls.isEmpty()) {
        stopCallForeground()
        InCallManager.unregisterCallService()
      }
    } catch (t: Throwable) {
      Log.e("CallService", "onCallRemoved failed: ${t.message}", t)
    }
  }

  override fun onCallAudioStateChanged(audioState: CallAudioState) {
    try {
      super.onCallAudioStateChanged(audioState)
      InCallManager.updateAudioState(audioState)
    } catch (t: Throwable) {
      Log.e("CallService", "onCallAudioStateChanged failed: ${t.message}", t)
    }
  }

  fun startCallForeground(
    notification: Notification,
    notificationId: Int = CallNotificationManager.ACTIVE_NOTIFICATION_ID
  ) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
          notificationId,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        )
      } else {
        startForeground(notificationId, notification)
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
