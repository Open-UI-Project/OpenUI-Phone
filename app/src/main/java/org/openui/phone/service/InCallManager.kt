package org.openui.phone.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.content.ContextCompat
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
  private var wasRingingBeforeDisconnect = false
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

  fun onCallAdded(service: InCallService, call: Call) {
    registerCallService(service)
    currentCall = call
    call.registerCallback(callCallback)

    val handle = call.details?.handle?.schemeSpecificPart ?: ""
    val (resolvedName, resolvedPhoto) = resolveContact(service, handle)

    val finalName = when {
      !resolvedName.isNullOrBlank() -> resolvedName
      !pendingName.isNullOrBlank() && pendingName != handle -> pendingName!!
      else -> handle
    }
    val finalPhoto = resolvedPhoto ?: pendingPhotoUri

    _activeCall.value = ActiveCallState(
      number = if (handle.isNotBlank()) handle else (_activeCall.value?.number ?: ""),
      name = finalName,
      photoUri = finalPhoto,
      state = call.state
    )

    handleCallStateChange(call, call.state)
  }

  fun onCallAdded(call: Call) {
    callService?.let { onCallAdded(it, call) } ?: run {
      currentCall = call
      call.registerCallback(callCallback)
      val handle = call.details?.handle?.schemeSpecificPart ?: ""
      _activeCall.value = ActiveCallState(
        number = handle,
        name = pendingName ?: handle,
        photoUri = pendingPhotoUri,
        state = call.state
      )
      handleCallStateChange(call, call.state)
    }
  }

  fun onCallRemoved(call: Call) {
    if (currentCall == call) {
      call.unregisterCallback(callCallback)
      currentCall = null
      endCallState()
    }
  }

  private fun resolveContact(context: Context, number: String): Pair<String?, String?> {
    if (number.isBlank()) return Pair(null, null)
    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      return Pair(null, null)
    }
    return try {
      val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
      val projection = arrayOf(
        ContactsContract.PhoneLookup.DISPLAY_NAME,
        ContactsContract.PhoneLookup.PHOTO_URI
      )
      context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
          val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
          val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
          val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
          Pair(name, photoUri)
        } else Pair(null, null)
      } ?: Pair(null, null)
    } catch (_: Exception) {
      Pair(null, null)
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

    val activeState = _activeCall.value
    val context = callService

    if (state == Call.STATE_RINGING) {
      wasRingingBeforeDisconnect = true
      if (context != null && activeState != null) {
        CallNotificationManager.showIncomingCallNotification(
          context = context,
          number = activeState.number,
          name = activeState.name,
          photoUri = activeState.photoUri
        )
      }
    } else if (state == Call.STATE_ACTIVE) {
      wasRingingBeforeDisconnect = false
      if (context != null) {
        CallNotificationManager.cancelIncomingNotification(context)
      }
      startDurationTimer()
    } else if (state == Call.STATE_DISCONNECTED) {
      if (wasRingingBeforeDisconnect && context != null && activeState != null) {
        CallNotificationManager.showMissedCallNotification(
          context = context,
          number = activeState.number,
          name = activeState.name
        )
      } else if (context != null) {
        CallNotificationManager.cancelAllCallNotifications(context)
      }
      endCallState()
    }
  }

  fun startOutgoingCall(context: Context, number: String, name: String?, photoUri: String? = null) {
    val cleanNum = number.trim()
    val (resolvedName, resolvedPhoto) = resolveContact(context, cleanNum)
    val displayName = name ?: resolvedName ?: cleanNum
    val finalPhoto = photoUri ?: resolvedPhoto

    pendingName = displayName
    pendingPhotoUri = finalPhoto
    wasRingingBeforeDisconnect = false

    _activeCall.value = ActiveCallState(
      number = cleanNum,
      name = displayName,
      photoUri = finalPhoto,
      state = Call.STATE_DIALING
    )

    val uri = Uri.parse("tel:" + Uri.encode(cleanNum))
    var callPlaced = false

    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
      val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
      if (telecomManager != null) {
        try {
          telecomManager.placeCall(uri, null)
          callPlaced = true
        } catch (_: Exception) {}
      }
    }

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
        val current = _activeCall.value ?: break
        val newDuration = current.durationSeconds + 1
        _activeCall.value = current.copy(durationSeconds = newDuration)

        callService?.let { ctx ->
          CallNotificationManager.showActiveCallNotification(
            context = ctx,
            number = current.number,
            name = current.name,
            durationSec = newDuration
          )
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
    callService?.let { CallNotificationManager.cancelIncomingNotification(it) }
    try {
      currentCall?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
    } catch (_: Exception) {}
    _activeCall.update { current ->
      current?.copy(state = Call.STATE_ACTIVE)
    }
    startDurationTimer()
  }

  fun rejectCall() {
    callService?.let { CallNotificationManager.cancelIncomingNotification(it) }
    try {
      currentCall?.reject(false, null)
    } catch (_: Exception) {
      try {
        currentCall?.disconnect()
      } catch (_: Exception) {}
    }
    endCallState()
  }

  fun simulateIncomingCall(context: Context? = null, number: String = "+7 (999) 123-45-67", name: String? = "Алексей Смирнов") {
    val ctx = context ?: callService
    val (resolvedName, resolvedPhoto) = if (ctx != null) resolveContact(ctx, number) else Pair(null, null)
    val displayName = name ?: resolvedName ?: number

    pendingName = displayName
    pendingPhotoUri = resolvedPhoto
    wasRingingBeforeDisconnect = true

    _activeCall.value = ActiveCallState(
      number = number,
      name = displayName,
      photoUri = resolvedPhoto,
      state = Call.STATE_RINGING
    )

    ctx?.let {
      CallNotificationManager.showIncomingCallNotification(it, number, displayName, resolvedPhoto)
    }
  }

  fun endCall() {
    callService?.let { CallNotificationManager.cancelAllCallNotifications(it) }
    try {
      currentCall?.disconnect()
    } catch (_: Exception) {}
    endCallState()
  }

  private fun endCallState() {
    callService?.let { CallNotificationManager.cancelAllCallNotifications(it) }
    timerJob?.cancel()
    timerJob = null
    currentCall = null
    wasRingingBeforeDisconnect = false
    _activeCall.value = null
  }
}
