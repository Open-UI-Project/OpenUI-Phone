package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveCallState(
  val number: String = "",
  val name: String = "",
  val phoneType: String = "Мобильный телефон",
  val photoUri: String? = null,
  val state: Int = Call.STATE_DIALING, // Call.STATE_CONNECTING, Call.STATE_ACTIVE, Call.STATE_DISCONNECTED
  val durationSeconds: Long = 0L,
  val isMuted: Boolean = false,
  val isSpeakerOn: Boolean = false,
  val audioRoute: Int = CallAudioState.ROUTE_EARPIECE,
  val audioRouteName: String = "Разговорный динамик",
  val isBluetoothConnected: Boolean = false,
  val bluetoothDeviceName: String? = null,
  val dtmfDigits: String = ""
)

object InCallManager {
  private val _activeCall = MutableStateFlow<ActiveCallState?>(null)
  val activeCall: StateFlow<ActiveCallState?> = _activeCall.asStateFlow()

  private var currentCall: Call? = null
  private var callService: InCallService? = null
  private var timerJob: Job? = null
  private var pendingName: String? = null
  private var pendingPhotoUri: String? = null
  private val scope = CoroutineScope(Dispatchers.Main + Job())

  private val callCallback = object : Call.Callback() {
    override fun onStateChanged(call: Call, state: Int) {
      super.onStateChanged(call, state)
      handleCallStateChange(call, state)
    }
  }

  fun registerCallService(service: InCallService) {
    callService = service
    service.callAudioState?.let { updateAudioState(it) }
  }

  fun unregisterCallService() {
    callService = null
  }

  fun onCallAdded(call: Call) {
    currentCall = call
    call.registerCallback(callCallback)

    val handle = call.details?.handle?.schemeSpecificPart ?: ""
    val currentName = _activeCall.value?.name
    val photoUri = _activeCall.value?.photoUri ?: pendingPhotoUri
    val name = when {
      !currentName.isNullOrBlank() && currentName != handle -> currentName
      !pendingName.isNullOrBlank() && pendingName != handle -> pendingName!!
      else -> handle
    }

    _activeCall.value = ActiveCallState(
      number = if (handle.isNotBlank()) handle else (_activeCall.value?.number ?: ""),
      name = name,
      photoUri = photoUri,
      state = call.state
    )

    handleCallStateChange(call, call.state)
  }

  fun onCallRemoved(call: Call) {
    if (currentCall == call) {
      call.unregisterCallback(callCallback)
      currentCall = null
      endCallState()
    }
  }

  fun updateAudioState(audioState: CallAudioState) {
    val isMuted = audioState.isMuted
    val route = audioState.route
    val isSpeaker = route == CallAudioState.ROUTE_SPEAKER
    val isBt = route == CallAudioState.ROUTE_BLUETOOTH
    val btDevice = audioState.activeBluetoothDevice
    val btName = btDevice?.name

    val routeName = when {
      isBt -> btName ?: "Bluetooth гарнитура"
      isSpeaker -> "Динамик"
      route == CallAudioState.ROUTE_WIRED_HEADSET -> "Гарнитура"
      else -> "Разговорный динамик"
    }

    _activeCall.update { current ->
      current?.copy(
        isMuted = isMuted,
        isSpeakerOn = isSpeaker,
        audioRoute = route,
        audioRouteName = routeName,
        isBluetoothConnected = isBt,
        bluetoothDeviceName = btName
      )
    }
  }

  private fun handleCallStateChange(call: Call, state: Int) {
    _activeCall.update { current ->
      current?.copy(state = state)
    }

    if (state == Call.STATE_ACTIVE) {
      startDurationTimer()
    } else if (state == Call.STATE_DISCONNECTED) {
      endCallState()
    }
  }

  fun startOutgoingCall(context: Context, number: String, name: String?, photoUri: String? = null) {
    val cleanNum = number.trim()
    val displayName = if (name.isNullOrBlank()) cleanNum else name

    pendingName = displayName
    pendingPhotoUri = photoUri

    _activeCall.value = ActiveCallState(
      number = cleanNum,
      name = displayName,
      photoUri = photoUri,
      state = Call.STATE_DIALING
    )

    val uri = Uri.parse("tel:" + Uri.encode(cleanNum))
    var callPlaced = false

    // 1. Try TelecomManager.placeCall directly if permission granted
    if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
      val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
      if (telecomManager != null) {
        try {
          telecomManager.placeCall(uri, null)
          callPlaced = true
        } catch (_: Exception) {}
      }
    }

    // 2. Fallback to ACTION_CALL if placeCall wasn't invoked
    if (!callPlaced) {
      try {
        val callIntent = Intent(Intent.ACTION_CALL).apply {
          data = uri
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(callIntent)
      } catch (_: Exception) {
        try {
          val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            data = uri
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
          context.startActivity(dialIntent)
        } catch (_: Exception) {}
      }
    }
  }

  private fun startDurationTimer() {
    timerJob?.cancel()
    timerJob = scope.launch {
      while (_activeCall.value?.state == Call.STATE_ACTIVE) {
        delay(1000)
        _activeCall.update { current ->
          current?.copy(durationSeconds = (current.durationSeconds + 1))
        }
      }
    }
  }

  fun toggleMute() {
    val currentMuted = _activeCall.value?.isMuted ?: false
    val newMuted = !currentMuted
    try {
      callService?.setMuted(newMuted)
    } catch (_: Exception) {}
    _activeCall.update { it?.copy(isMuted = newMuted) }
  }

  fun toggleSpeaker() {
    val currentSpeaker = _activeCall.value?.isSpeakerOn ?: false
    val newSpeaker = !currentSpeaker
    val route = if (newSpeaker) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE
    try {
      callService?.setAudioRoute(route)
    } catch (_: Exception) {}
    _activeCall.update {
      it?.copy(
        isSpeakerOn = newSpeaker,
        audioRoute = route,
        audioRouteName = if (newSpeaker) "Динамик" else "Разговорный динамик"
      )
    }
  }

  fun setAudioRoute(route: Int) {
    try {
      callService?.setAudioRoute(route)
    } catch (_: Exception) {}
  }

  fun sendDtmfDigit(digit: Char) {
    try {
      currentCall?.playDtmfTone(digit)
      scope.launch {
        delay(200)
        currentCall?.stopDtmfTone()
      }
    } catch (_: Exception) {}

    _activeCall.update { current ->
      current?.copy(dtmfDigits = (current.dtmfDigits + digit))
    }
  }

  fun answerCall() {
    try {
      currentCall?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
    } catch (_: Exception) {}
    _activeCall.update { current ->
      current?.copy(state = Call.STATE_ACTIVE)
    }
    startDurationTimer()
  }

  fun rejectCall() {
    try {
      currentCall?.reject(false, null)
    } catch (_: Exception) {
      try {
        currentCall?.disconnect()
      } catch (_: Exception) {}
    }
    endCallState()
  }

  fun simulateIncomingCall(number: String = "+7 (999) 123-45-67", name: String? = "Алексей Смирнов") {
    pendingName = name ?: number
    _activeCall.value = ActiveCallState(
      number = number,
      name = name ?: number,
      state = Call.STATE_RINGING
    )
  }

  fun endCall() {
    try {
      currentCall?.disconnect()
    } catch (_: Exception) {}
    endCallState()
  }

  private fun endCallState() {
    timerJob?.cancel()
    timerJob = null
    currentCall = null
    _activeCall.value = null
  }
}
