package org.openui.phone.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_ANSWER -> {
        InCallManager.answerCall()
      }
      ACTION_REJECT -> {
        CallNotificationManager.cancelIncomingNotification(context)
        InCallManager.rejectCall()
      }
      ACTION_END -> {
        CallNotificationManager.cancelActiveNotification(context)
        InCallManager.endCall()
      }
      ACTION_TOGGLE_MUTE -> {
        InCallManager.toggleMute()
      }
      ACTION_TOGGLE_SPEAKER -> {
        InCallManager.toggleSpeaker()
      }
      ACTION_CALLBACK -> {
        val number = intent.getStringExtra("EXTRA_NUMBER") ?: ""
        val name = intent.getStringExtra("EXTRA_NAME")
        if (number.isNotBlank()) {
          InCallManager.startOutgoingCall(context, number, name)
        }
      }
    }
  }

  companion object {
    const val ACTION_ANSWER = "org.openui.phone.ACTION_ANSWER_CALL"
    const val ACTION_REJECT = "org.openui.phone.ACTION_REJECT_CALL"
    const val ACTION_END = "org.openui.phone.ACTION_END_CALL"
    const val ACTION_TOGGLE_MUTE = "org.openui.phone.ACTION_TOGGLE_MUTE"
    const val ACTION_TOGGLE_SPEAKER = "org.openui.phone.ACTION_TOGGLE_SPEAKER"
    const val ACTION_CALLBACK = "org.openui.phone.ACTION_CALLBACK_CALL"
  }
}
