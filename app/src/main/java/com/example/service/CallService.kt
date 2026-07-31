package com.example.service

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

class CallService : InCallService() {

  override fun onCallAdded(call: Call) {
    super.onCallAdded(call)
    InCallManager.registerCallService(this)
    InCallManager.onCallAdded(call)
  }

  override fun onCallRemoved(call: Call) {
    super.onCallRemoved(call)
    InCallManager.onCallRemoved(call)
    InCallManager.unregisterCallService()
  }

  override fun onCallAudioStateChanged(audioState: CallAudioState) {
    super.onCallAudioStateChanged(audioState)
    InCallManager.updateAudioState(audioState)
  }
}
