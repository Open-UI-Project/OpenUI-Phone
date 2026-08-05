package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_ANSWER -> {
        CallNotificationManager.cancelIncomingNotification(context)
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
    const val ACTION_ANSWER = "com.example.ACTION_ANSWER_CALL"
    const val ACTION_REJECT = "com.example.ACTION_REJECT_CALL"
    const val ACTION_END = "com.example.ACTION_END_CALL"
    const val ACTION_CALLBACK = "com.example.ACTION_CALLBACK_CALL"
  }
}
