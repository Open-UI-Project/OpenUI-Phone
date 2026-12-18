package org.openui.phone.ui.screen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.openui.phone.service.AppVisibility
import org.openui.phone.service.InCallManager
import org.openui.phone.service.IncomingCallOverlay as IncomingCallOverlayRef
import org.openui.phone.ui.theme.MyApplicationTheme
import org.openui.phone.ui.theme.ThemeManager
import org.openui.phone.util.ContactsStorageStore

/**
 * Dedicated in-call window in its own task. When the user leaves it, the
 * compact semi-transparent IncomingCallOverlay plus the native CallStyle
 * ongoing notification (Live Update chip on Android 16+) provide controls.
 */
class InCallActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    InCallManager.init(this)
    ThemeManager.init(this)
    org.openui.phone.service.CallNotificationManager.setupNotificationChannels(this)
    ContactsStorageStore.init(this)
    enableEdgeToEdge()
    enableLockScreenFlags()
    dismissKeyguardIfNeeded()
    applyHighestRefreshRate()
    InCallManager.setCallUiVisible(true)
    handleIntent(intent)

    setContent {
      MyApplicationTheme {
        val activeCall by InCallManager.activeCall.collectAsState()
        LaunchedEffect(activeCall == null) {
          if (activeCall == null) finish()
        }
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = Color.Transparent
        ) {
          ActiveCallScreen(
            onMinimize = {
              if (InCallManager.activeCall.value == null) {
                finish()
              } else {
                try {
                  moveTaskToBack(true)
                } catch (_: Exception) {}
              }
            }
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    InCallManager.setCallUiVisible(true)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent?.action == "ACTION_ANSWER_CALL") {
      InCallManager.answerCall(openUi = false)
    }
  }

  private fun isOngoing(): Boolean {
    val state = InCallManager.activeCall.value ?: return false
    return state.state == android.telecom.Call.STATE_ACTIVE ||
      state.state == android.telecom.Call.STATE_DIALING ||
      state.state == android.telecom.Call.STATE_CONNECTING
  }

  override fun onResume() {
    super.onResume()
    AppVisibility.isForeground = true
    InCallManager.setCallUiVisible(true)
    IncomingCallOverlayRef.hide()
    val state = InCallManager.activeCall.value
    if (state?.state == android.telecom.Call.STATE_RINGING) {
      // Big call screen is visible: remove the heads-up/foreground notification
      // so no card is drawn on top of the full-screen call UI.
      org.openui.phone.service.CallNotificationManager.cancelIncomingNotification(this)
      InCallManager.stopIncomingForeground()
    } else {
      org.openui.phone.service.CallNotificationManager.cancelIncomingNotification(this)
    }
    applyHighestRefreshRate()
  }

  override fun onPause() {
    super.onPause()
    AppVisibility.isForeground = false
    InCallManager.markCallUiMinimized()
    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (km?.isKeyguardLocked == true) return
    val state = InCallManager.activeCall.value
    if (state != null) {
      if (state.state == android.telecom.Call.STATE_RINGING) {
        val shown = IncomingCallOverlayRef.showRinging(this, state)
        if (!shown) {
          org.openui.phone.service.CallNotificationManager.showIncomingCallNotification(
            context = this,
            number = state.number,
            name = state.name,
            photoUri = state.photoUri,
            silent = false
          )
        }
      } else if (state.state == android.telecom.Call.STATE_ACTIVE ||
        state.state == android.telecom.Call.STATE_DIALING ||
        state.state == android.telecom.Call.STATE_CONNECTING
      ) {
        IncomingCallOverlayRef.showActive(this, state)
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    if (isOngoing()) {
      InCallManager.markCallUiMinimized()
    } else {
      InCallManager.setCallUiVisible(false)
    }
  }

  private fun enableLockScreenFlags() {
    try {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
          WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
          WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
      }
    } catch (_: Exception) {}
  }

  private fun dismissKeyguardIfNeeded() {
    try {
      val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km != null && km.isKeyguardLocked) {
        km.requestDismissKeyguard(this, null)
      }
    } catch (_: Exception) {}
  }

  private fun applyHighestRefreshRate() {
    try {
      val display: android.view.Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
      } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
      }
      if (display == null) return
      val modes = display.supportedModes
      if (modes.isEmpty()) return
      val current = display.mode
      val sameResolution = modes.filter {
        it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
      }
      val candidates = sameResolution.ifEmpty { modes.toList() }
      val fastest = candidates.maxByOrNull { it.refreshRate } ?: return
      val attributes = window.attributes
      if (attributes.preferredDisplayModeId == fastest.modeId &&
        attributes.preferredRefreshRate == fastest.refreshRate
      ) {
        return
      }
      attributes.preferredDisplayModeId = fastest.modeId
      attributes.preferredRefreshRate = fastest.refreshRate
      window.attributes = attributes
    } catch (_: Exception) {}
  }
}