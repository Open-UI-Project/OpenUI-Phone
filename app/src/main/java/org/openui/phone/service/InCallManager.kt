package org.openui.phone.service

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import org.openui.phone.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
  val state: Int = Call.STATE_DIALING,
  val durationSeconds: Long = 0L,
  val isMuted: Boolean = false,
  val isSpeakerOn: Boolean = false,
  val audioRoute: Int = CallAudioState.ROUTE_EARPIECE,
  val audioRouteName: String = "Разговорный динамик",
  val isBluetoothConnected: Boolean = false,
  val bluetoothDeviceName: String? = null,
  val isWiredHeadsetConnected: Boolean = false,
  val isBluetoothAvailable: Boolean = false,
  val isWiredHeadsetAvailable: Boolean = false,
  val supportedRoutes: Int = 0,
  val dtmfDigits: String = "",
  val connectTimeMillis: Long = 0L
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
  private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

  private var cpuWakeLock: PowerManager.WakeLock? = null
  private var proximityWakeLock: PowerManager.WakeLock? = null
  private var appContext: Context? = null

  // Separate in-call window state (InCallActivity). When the user minimizes
  // the call window we keep a compact floating island on screen instead of
  // auto-reopening the full screen UI.
  @Volatile private var callActivityVisible = false
  @Volatile private var userMinimizedCallUi = false

  private val callCallback = object : Call.Callback() {
    override fun onStateChanged(call: Call, state: Int) {
      super.onStateChanged(call, state)
      handleCallStateChange(call, state)
    }
  }

  fun init(context: Context) {
    appContext = context.applicationContext
  }

  fun registerCallService(service: InCallService) {
    callService = service
    service.callAudioState?.let { updateAudioState(it) }
  }

  fun unregisterCallService() {
    callService = null
  }

  fun onCallAdded(service: InCallService, call: Call) {
    try {
      registerCallService(service)
      currentCall = call
      call.registerCallback(callCallback)
      IncomingCallOverlay.hide()

      val handle = try {
        call.details?.handle?.schemeSpecificPart ?: ""
      } catch (_: Throwable) {
        ""
      }
      val (resolvedName, resolvedPhoto) = resolveContact(service, handle)

      val finalName = when {
        !resolvedName.isNullOrBlank() -> resolvedName
        !pendingName.isNullOrBlank() && pendingName != handle -> pendingName!!
        else -> handle
      }
      val finalPhoto = resolvedPhoto ?: pendingPhotoUri

      userMinimizedCallUi = false
      _activeCall.value = ActiveCallState(
        number = if (handle.isNotBlank()) handle else (_activeCall.value?.number ?: ""),
        name = finalName,
        photoUri = finalPhoto,
        state = call.state
      )
      service.callAudioState?.let { updateAudioState(it) }

      handleCallStateChange(call, call.state)
    } catch (t: Throwable) {
      Log.e("InCallManager", "onCallAdded failed: ${t.message}", t)
    }
  }

  fun onCallAdded(call: Call) {
    callService?.let { onCallAdded(it, call) } ?: run {
      try {
        currentCall = call
        call.registerCallback(callCallback)
        val handle = try {
          call.details?.handle?.schemeSpecificPart ?: ""
        } catch (_: Throwable) {
          ""
        }
        userMinimizedCallUi = false
        _activeCall.value = ActiveCallState(
          number = handle,
          name = pendingName ?: handle,
          photoUri = pendingPhotoUri,
          state = call.state
        )
        handleCallStateChange(call, call.state)
      } catch (t: Throwable) {
        Log.e("InCallManager", "onCallAdded (no service) failed: ${t.message}", t)
      }
    }
  }

  fun onCallRemoved(call: Call) {
    try {
      if (currentCall == call) {
        call.unregisterCallback(callCallback)
        currentCall = null
        IncomingCallOverlay.hide()
        scope.launch {
          delay(1200)
          endCallState()
        }
      }
    } catch (t: Throwable) {
      Log.e("InCallManager", "onCallRemoved failed: ${t.message}", t)
    }
  }

  private fun resolveContact(context: Context, number: String): Pair<String?, String?> {
    if (number.isBlank()) return Pair(null, null)
    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      return Pair(null, null)
    }

    // Primary lookup goes through the phone book table, so it works even for
    // contacts that are not aggregated yet (e.g. just created by this app).
    try {
      val contact = org.openui.phone.repository.ContactsRepository
        .findContactForNumber(context, number)
      if (contact != null && contact.name.isNotBlank() && contact.name != number) {
        return Pair(contact.name, contact.photoUri)
      }
    } catch (_: Exception) {}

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

  private fun acquireCpuWakeLock(context: Context?) {
    val ctx = context ?: callService ?: appContext ?: return
    if (cpuWakeLock == null || cpuWakeLock?.isHeld == false) {
      try {
        val powerManager = ctx.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        cpuWakeLock = powerManager?.newWakeLock(
          PowerManager.PARTIAL_WAKE_LOCK,
          "OpenUI:CpuWakeLock"
        )?.apply {
          setReferenceCounted(false)
          acquire(2 * 60 * 60 * 1000L)
        }
      } catch (_: Exception) {}
    }
  }

  private fun releaseCpuWakeLock() {
    try {
      if (cpuWakeLock?.isHeld == true) {
        cpuWakeLock?.release()
      }
    } catch (_: Exception) {}
    cpuWakeLock = null
  }

  fun updateProximitySensor(isSpeakerOn: Boolean, isBluetoothOn: Boolean) {
    val ctx = callService ?: appContext ?: return
    val state = _activeCall.value?.state
    val isCallOngoing = state == Call.STATE_ACTIVE || state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
    val shouldTurnOffScreen = isCallOngoing && !isSpeakerOn && !isBluetoothOn

    if (shouldTurnOffScreen) {
      acquireProximityWakeLock(ctx)
    } else {
      releaseProximityWakeLock()
    }
  }

  private fun acquireProximityWakeLock(context: Context) {
    try {
      val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
      if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
        if (proximityWakeLock == null) {
          proximityWakeLock = pm.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "OpenUI:ProximityScreenOff"
          ).apply {
            setReferenceCounted(false)
          }
        }
        if (proximityWakeLock?.isHeld == false) {
          proximityWakeLock?.acquire()
        }
      }
    } catch (_: Exception) {}
  }

  private fun releaseProximityWakeLock() {
    try {
      if (proximityWakeLock?.isHeld == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          proximityWakeLock?.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        } else {
          proximityWakeLock?.release()
        }
      }
    } catch (_: Exception) {
      try {
        if (proximityWakeLock?.isHeld == true) {
          proximityWakeLock?.release()
        }
      } catch (_: Exception) {}
    }
    proximityWakeLock = null
  }

  private fun playEndCallTone() {
    scope.launch(Dispatchers.Default) {
      try {
        val generator = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 80)
        generator.startTone(ToneGenerator.TONE_PROP_PROMPT, 200)
        delay(260)
        generator.release()
      } catch (_: Exception) {}
    }
  }

  fun updateAudioState(audioState: CallAudioState) {
    try {
      val isMuted = audioState.isMuted
      val route = audioState.route
      val isSpeaker = route == CallAudioState.ROUTE_SPEAKER
      val isBt = route == CallAudioState.ROUTE_BLUETOOTH
      val isWired = route == CallAudioState.ROUTE_WIRED_HEADSET

      // BluetoothDevice#getName() throws SecurityException on Android 12+ unless
      // BLUETOOTH_CONNECT is granted. An uncaught exception here crashed the
      // whole InCallService during a Bluetooth call.
      val ctx = callService ?: appContext
      val hasBtPermission = ctx == null || ContextCompat.checkSelfPermission(
        ctx,
        android.Manifest.permission.BLUETOOTH_CONNECT
      ) == android.content.pm.PackageManager.PERMISSION_GRANTED
      val activeBt = if (hasBtPermission) {
        try {
          audioState.activeBluetoothDevice
        } catch (_: Throwable) {
          null
        }
      } else null
      val btDevices = if (hasBtPermission) {
        try {
          audioState.supportedBluetoothDevices.toList()
        } catch (_: Throwable) {
          emptyList()
        }
      } else emptyList()
      val btName = if (hasBtPermission) {
        try {
          activeBt?.name ?: btDevices.firstNotNullOfOrNull { it.name }
        } catch (_: Throwable) {
          null
        }
      } else null
      val supported = try {
        audioState.supportedRouteMask
      } catch (_: Throwable) {
        0
      }
      val audioManager = ctx?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      val outputs = try {
        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      } catch (_: Throwable) {
        null
      }
      val hasBtOutput = outputs?.any {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
          it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
      } == true
      val hasWiredOutput = outputs?.any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET
      } == true
      val hasBtDevice = isBt || activeBt != null || btDevices.isNotEmpty() || hasBtOutput
      val hasWired = isWired || hasWiredOutput

      val routeName = when {
        isBt -> btName ?: "Bluetooth гарнитура"
        isSpeaker -> "Динамик"
        isWired -> "Проводная гарнитура"
        else -> "Разговорный динамик"
      }

      _activeCall.update { current ->
        current?.copy(
          isMuted = isMuted,
          isSpeakerOn = isSpeaker,
          audioRoute = route,
          audioRouteName = routeName,
          isBluetoothConnected = isBt,
          bluetoothDeviceName = if (hasBtDevice) (btName ?: current.bluetoothDeviceName) else null,
          isWiredHeadsetConnected = isWired,
          isBluetoothAvailable = hasBtDevice,
          isWiredHeadsetAvailable = hasWired,
          supportedRoutes = supported
        )
      }
      updateProximitySensor(isSpeakerOn = isSpeaker, isBluetoothOn = isBt)
      _activeCall.value?.let { IncomingCallOverlay.update(it) }
      refreshActiveCallNotification()
    } catch (_: Throwable) {}
  }

  private fun handleCallStateChange(call: Call, state: Int) {
    try {
      val activeState = _activeCall.value
      val context = callService ?: appContext

      if (state == Call.STATE_RINGING) {
        val incomingNumber = activeState?.number
        if (incomingNumber != null && org.openui.phone.util.BlockedNumbers.isBlocked(context, incomingNumber)) {
          try {
            call.reject(false, null)
          } catch (_: Exception) {}
          _activeCall.value = null
          return
        }
        wasRingingBeforeDisconnect = true
        _activeCall.update { it?.copy(state = state) }

        val isDeviceLocked = context?.let { ctx ->
          val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
          km?.isKeyguardLocked == true
        } == true

        val canPostNotifications = context?.let { ctx ->
          Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
              ctx,
              android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } == true

        if (AppVisibility.isForeground || isDeviceLocked) {
          IncomingCallOverlay.hide()
        }

        if (context != null && !AppVisibility.isForeground) {
          var overlayShown = false
          if (!isDeviceLocked && activeState != null) {
            overlayShown = IncomingCallOverlay.showRinging(context, activeState)
          }

          if (isDeviceLocked) {
            // Lock screen: open the full call screen and wake the display.
            openCallUi(context, force = true)
          }

          if (canPostNotifications) {
            // When the floating window is already visible keep the notification
            // quiet (no duplicate big heads-up card); otherwise high-importance
            // CallStyle heads-up/full-screen intent is used.
            CallNotificationManager.showIncomingCallNotification(
              context = context,
              number = activeState?.number ?: "",
              name = activeState?.name ?: "",
              photoUri = activeState?.photoUri,
              silent = overlayShown
            )
          } else if (!overlayShown) {
            openCallUi(context, force = true)
          }
        }
      } else if (state == Call.STATE_DIALING || state == Call.STATE_CONNECTING) {
        _activeCall.update { it?.copy(state = state) }
        updateProximitySensor(
          isSpeakerOn = _activeCall.value?.isSpeakerOn ?: false,
          isBluetoothOn = _activeCall.value?.isBluetoothConnected ?: false
        )
        // Outgoing call -> dedicated call window (separate from the dialer).
        openCallUi(context, force = false)
        if (context != null && activeState != null) {
          CallNotificationManager.showActiveCallNotification(
            context = context,
            number = activeState.number,
            name = activeState.name,
            durationSec = 0L,
            statusLabel = "Набор номера...",
            isMuted = activeState.isMuted,
            isSpeakerOn = activeState.isSpeakerOn
          )
        }
      } else if (state == Call.STATE_ACTIVE) {
        wasRingingBeforeDisconnect = false
        _activeCall.update { current ->
          current?.copy(
            state = Call.STATE_ACTIVE,
            connectTimeMillis = if ((current.connectTimeMillis) > 0L) {
              current.connectTimeMillis
            } else {
              System.currentTimeMillis()
            }
          )
        }
        val updatedState = _activeCall.value
        if (context != null && updatedState != null) {
          openCallUi(context, force = true)
        }
        startDurationTimer()
        acquireCpuWakeLock(context)
        updateProximitySensor(
          isSpeakerOn = _activeCall.value?.isSpeakerOn ?: false,
          isBluetoothOn = _activeCall.value?.isBluetoothConnected ?: false
        )
        val currentState = _activeCall.value
        if (context != null && currentState != null) {
          CallNotificationManager.showActiveCallNotification(
            context = context,
            number = currentState.number,
            name = currentState.name,
            durationSec = currentState.durationSeconds,
            statusLabel = "Разговор",
            connectTimeMillis = currentState.connectTimeMillis,
            isMuted = currentState.isMuted,
            isSpeakerOn = currentState.isSpeakerOn
          )
        }
      } else if (state == Call.STATE_DISCONNECTED) {
        userMinimizedCallUi = false
        playEndCallTone()
        releaseProximityWakeLock()
        if (wasRingingBeforeDisconnect && context != null && activeState != null) {
          CallNotificationManager.showMissedCallNotification(
            context = context,
            number = activeState.number,
            name = activeState.name
          )
        } else if (context != null) {
          CallNotificationManager.cancelAllCallNotifications(context)
        }
        _activeCall.update { it?.copy(state = Call.STATE_DISCONNECTED) }
        scope.launch {
          delay(1200)
          endCallState()
        }
      }
    } catch (t: Throwable) {
      Log.e("InCallManager", "handleCallStateChange failed: ${t.message}", t)
    }
  }

  fun isDefaultDialer(context: Context): Boolean {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
        roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
      } else {
        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        telecomManager?.defaultDialerPackage == context.packageName
      }
    } catch (_: Exception) {
      false
    }
  }

  /**
   * Opens the dedicated in-call window (separate activity/task from the dialer).
   * [force] is used when the user explicitly taps the island / notification or
   * when a new call starts, so a previously minimized call window reopens.
   */
  fun openCallUi(context: Context? = null, force: Boolean = false) {
    try {
      if (!force && userMinimizedCallUi) return
      if (callActivityVisible) return
      val ctx = context?.applicationContext ?: appContext ?: return
      IncomingCallOverlay.hide()
      callActivityVisible = true
      val intent = Intent(ctx, org.openui.phone.ui.screen.InCallActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        )
      }
      ctx.startActivity(intent)
    } catch (t: Throwable) {
      callActivityVisible = false
      Log.e("InCallManager", "openCallUi failed: ${t.message}", t)
    }
  }

  fun setCallUiVisible(visible: Boolean) {
    callActivityVisible = visible
    if (visible) userMinimizedCallUi = false
  }

  fun isCallUiVisible(): Boolean = callActivityVisible

  /** Removes the incoming-call foreground notification when the full call
   *  screen is already visible (no heads-up card over the call UI). */
  fun stopIncomingForeground() {
    try {
      (callService as? CallService)?.stopCallForeground()
    } catch (_: Throwable) {}
  }

  /** Called when the call window is hidden (e.g. user went Home) so it is not
   *  auto-reopened on the next audio-route/state update. */
  fun markCallUiMinimized() {
    callActivityVisible = false
    userMinimizedCallUi = true
  }

  private fun refreshActiveCallNotification() {
    try {
      val state = _activeCall.value ?: return
      val ongoing = state.state == Call.STATE_ACTIVE ||
        state.state == Call.STATE_DIALING ||
        state.state == Call.STATE_CONNECTING
      if (!ongoing) return
      val ctx = callService ?: appContext ?: return
      CallNotificationManager.showActiveCallNotification(
        context = ctx,
        number = state.number,
        name = state.name,
        durationSec = state.durationSeconds,
        statusLabel = if (state.state == Call.STATE_ACTIVE) "Разговор" else "Набор номера...",
        connectTimeMillis = state.connectTimeMillis,
        isMuted = state.isMuted,
        isSpeakerOn = state.isSpeakerOn
      )
    } catch (_: Throwable) {}
  }

  fun startOutgoingCall(context: Context, number: String, name: String?, photoUri: String? = null) {
    try {
      val cleanNum = number.trim()
      if (cleanNum.isBlank()) return

      val (resolvedName, resolvedPhoto) = resolveContact(context, cleanNum)
      val displayName = name ?: resolvedName ?: cleanNum
      val finalPhoto = photoUri ?: resolvedPhoto

      pendingName = displayName
      pendingPhotoUri = finalPhoto
      wasRingingBeforeDisconnect = false
      userMinimizedCallUi = false

      val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
      val hasCallPermission = ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.CALL_PHONE
      ) == android.content.pm.PackageManager.PERMISSION_GRANTED

      val isDefault = isDefaultDialer(context)
      if (!isDefault) {
        if (context is MainActivity) {
          context.requestDefaultDialerRole(forcePrompt = true)
        } else {
          appContext?.let { ctx ->
            val mainIntent = Intent(ctx, MainActivity::class.java).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(mainIntent)
          }
        }
        android.widget.Toast.makeText(
          context,
          "Для совершения вызовов установите Open UI приложением по умолчанию",
          android.widget.Toast.LENGTH_LONG
        ).show()
        return
      }

      _activeCall.value = ActiveCallState(
        number = cleanNum,
        name = displayName,
        photoUri = finalPhoto,
        state = Call.STATE_DIALING
      )

      CallNotificationManager.showActiveCallNotification(
        context = context,
        number = cleanNum,
        name = displayName,
        durationSec = 0L,
        statusLabel = "Набор номера...",
        connectTimeMillis = 0L,
        isMuted = false,
        isSpeakerOn = false
      )
      acquireCpuWakeLock(context)
      openCallUi(context, force = true)

      val uri = Uri.fromParts("tel", cleanNum, null)
      val extras = android.os.Bundle().apply {
        putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, false)
      }

      if (telecomManager != null && hasCallPermission) {
        telecomManager.placeCall(uri, extras)
      }
    } catch (e: Exception) {
      Log.e("InCallManager", "Failed to start outgoing call: ${e.message}")
    }
  }

  private fun startDurationTimer() {
    timerJob?.cancel()
    timerJob = scope.launch {
      while (_activeCall.value?.state == Call.STATE_ACTIVE) {
        delay(1000)
        try {
          val current = _activeCall.value ?: break
          val newDuration = current.durationSeconds + 1
          _activeCall.value = current.copy(durationSeconds = newDuration)
          IncomingCallOverlay.update(_activeCall.value ?: current)
        } catch (_: Throwable) {
          // Never let a UI/notification hiccup crash the InCallService.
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
    _activeCall.value?.let { IncomingCallOverlay.update(it) }
    refreshActiveCallNotification()
  }

  fun toggleSpeaker() {
    val current = _activeCall.value ?: return
    if (current.isSpeakerOn) {
      val fallbackRoute = when {
        current.isBluetoothAvailable -> CallAudioState.ROUTE_BLUETOOTH
        current.isWiredHeadsetAvailable -> CallAudioState.ROUTE_WIRED_HEADSET
        else -> CallAudioState.ROUTE_EARPIECE
      }
      setAudioRoute(fallbackRoute)
    } else {
      setAudioRoute(CallAudioState.ROUTE_SPEAKER)
    }
  }

  fun setAudioRoute(route: Int) {
    try {
      callService?.setAudioRoute(route)
    } catch (_: Throwable) {}

    val current = _activeCall.value
    val isSpk = route == CallAudioState.ROUTE_SPEAKER
    val isBt = route == CallAudioState.ROUTE_BLUETOOTH
    val isWired = route == CallAudioState.ROUTE_WIRED_HEADSET
    val routeName = when {
      isBt -> current?.bluetoothDeviceName ?: "Bluetooth гарнитура"
      isSpk -> "Динамик"
      isWired -> "Проводная гарнитура"
      else -> "Разговорный динамик"
    }
    _activeCall.update { state ->
      state?.copy(
        isSpeakerOn = isSpk,
        isBluetoothConnected = isBt,
        isWiredHeadsetConnected = isWired,
        audioRoute = route,
        audioRouteName = routeName
      )
    }
    updateProximitySensor(isSpeakerOn = isSpk, isBluetoothOn = isBt)
    _activeCall.value?.let { IncomingCallOverlay.update(it) }
    refreshActiveCallNotification()
  }

  /** Cycles through all available routes (earpiece -> speaker -> BT -> wired). */
  fun cycleAudioRoute() {
    val state = _activeCall.value ?: return
    val routes = mutableListOf<Int>()
    routes.add(CallAudioState.ROUTE_EARPIECE)
    routes.add(CallAudioState.ROUTE_SPEAKER)
    if (state.isBluetoothAvailable || state.isBluetoothConnected) {
      routes.add(CallAudioState.ROUTE_BLUETOOTH)
    }
    if (state.isWiredHeadsetAvailable || state.isWiredHeadsetConnected) {
      routes.add(CallAudioState.ROUTE_WIRED_HEADSET)
    }
    val currentRoute = when {
      state.isBluetoothConnected -> CallAudioState.ROUTE_BLUETOOTH
      state.isSpeakerOn -> CallAudioState.ROUTE_SPEAKER
      state.isWiredHeadsetConnected -> CallAudioState.ROUTE_WIRED_HEADSET
      else -> CallAudioState.ROUTE_EARPIECE
    }
    val index = routes.indexOf(currentRoute).let { if (it < 0) 0 else it }
    val next = routes[(index + 1) % routes.size]
    setAudioRoute(next)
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

  fun answerCall(openUi: Boolean = true) {
    try {
      currentCall?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
    } catch (_: Exception) {}
    _activeCall.update { current ->
      current?.copy(
        state = Call.STATE_ACTIVE,
        connectTimeMillis = if ((current.connectTimeMillis) > 0L) {
          current.connectTimeMillis
        } else {
          System.currentTimeMillis()
        }
      )
    }
    userMinimizedCallUi = false
    acquireCpuWakeLock(callService)
    updateProximitySensor(
      isSpeakerOn = _activeCall.value?.isSpeakerOn ?: false,
      isBluetoothOn = _activeCall.value?.isBluetoothConnected ?: false
    )
    val activeState = _activeCall.value
    callService?.let { ctx ->
      if (activeState != null) {
        CallNotificationManager.showActiveCallNotification(
          context = ctx,
          number = activeState.number,
          name = activeState.name,
          durationSec = activeState.durationSeconds,
          statusLabel = "Разговор",
          connectTimeMillis = activeState.connectTimeMillis,
          isMuted = activeState.isMuted,
          isSpeakerOn = activeState.isSpeakerOn
        )
      }
    }
    if (openUi) {
      IncomingCallOverlay.hide()
      callActivityVisible = false
      openCallUi(callService ?: appContext, force = true)
    }
    startDurationTimer()
  }

  fun rejectCall() {
    IncomingCallOverlay.hide()
    playEndCallTone()
    releaseProximityWakeLock()
    callService?.let { CallNotificationManager.cancelIncomingNotification(it) }
    appContext?.let { CallNotificationManager.cancelIncomingNotification(it) }
    try {
      currentCall?.reject(false, null)
    } catch (_: Exception) {
      try {
        currentCall?.disconnect()
      } catch (_: Exception) {}
    }
    userMinimizedCallUi = false
    _activeCall.value = null
    scope.launch {
      delay(400)
      endCallState()
    }
  }

  fun endCall() {
    IncomingCallOverlay.hide()
    playEndCallTone()
    releaseProximityWakeLock()
    try {
      currentCall?.disconnect()
    } catch (_: Exception) {}
    userMinimizedCallUi = false
    _activeCall.update { it?.copy(state = Call.STATE_DISCONNECTED) }
    scope.launch {
      delay(1200)
      endCallState()
    }
  }

  private fun endCallState() {
    IncomingCallOverlay.hide()
    callService?.let {
      if (it is CallService) {
        it.stopCallForeground()
      }
      CallNotificationManager.cancelAllCallNotifications(it)
    }
    appContext?.let {
      CallNotificationManager.cancelAllCallNotifications(it)
    }
    releaseCpuWakeLock()
    releaseProximityWakeLock()
    timerJob?.cancel()
    timerJob = null
    currentCall = null
    wasRingingBeforeDisconnect = false
    userMinimizedCallUi = false
    callActivityVisible = false
    _activeCall.value = null
  }
}
