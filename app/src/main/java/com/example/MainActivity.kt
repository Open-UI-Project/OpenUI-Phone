package com.example

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.ui.screen.DialerScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.DialerViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: DialerViewModel by viewModels()

  private var hasPromptedInitialRole = false

  private val requestPermissionsLauncher = registerForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { _ ->
    viewModel.loadCallLogs(this)
    viewModel.loadContacts(this)
    requestDefaultDialerRole(forcePrompt = false)
  }

  private val requestDefaultDialerLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
  ) { _ ->
    viewModel.loadCallLogs(this)
    viewModel.loadContacts(this)
    if (isDefaultDialer()) {
      android.widget.Toast.makeText(this, getString(R.string.app_set_default_success), android.widget.Toast.LENGTH_SHORT).show()
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
      )
    }

    com.example.service.CallNotificationManager.setupNotificationChannels(this)

    setContent {
      MyApplicationTheme {
        val context = LocalContext.current

        LaunchedEffect(Unit) {
          if (!hasRequiredPermissions()) {
            requestRequiredPermissions()
          } else {
            requestDefaultDialerRole(forcePrompt = false)
          }
        }

        Surface(
          modifier = Modifier.fillMaxSize()
        ) {
          DialerScreen(
            viewModel = viewModel,
            onRequestDefaultDialer = { requestDefaultDialerRole(forcePrompt = true) }
          )
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.loadCallLogs(this)
    viewModel.loadContacts(this)
  }

  private fun hasRequiredPermissions(): Boolean {
    val permissions = mutableListOf(
      Manifest.permission.READ_CALL_LOG,
      Manifest.permission.WRITE_CALL_LOG,
      Manifest.permission.READ_CONTACTS,
      Manifest.permission.CALL_PHONE,
      Manifest.permission.READ_PHONE_STATE
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      permissions.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
  }

  private fun requestRequiredPermissions() {
    val permissionsNeeded = mutableListOf<String>()
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.READ_CALL_LOG)
    }
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.WRITE_CALL_LOG)
    }
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.READ_CONTACTS)
    }
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.CALL_PHONE)
    }
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.READ_PHONE_STATE)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
    }

    if (permissionsNeeded.isNotEmpty()) {
      requestPermissionsLauncher.launch(permissionsNeeded.toTypedArray())
    } else {
      requestDefaultDialerRole(forcePrompt = false)
    }
  }

  private fun isDefaultDialer(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
      roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
    } else {
      val telecomManager = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
      telecomManager?.defaultDialerPackage == packageName
    }
  }

  fun requestDefaultDialerRole(forcePrompt: Boolean = false) {
    if (isDefaultDialer()) {
      if (forcePrompt) {
        android.widget.Toast.makeText(this, getString(R.string.app_already_default), android.widget.Toast.LENGTH_SHORT).show()
      }
      return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val roleManager = getSystemService(Context.ROLE_SERVICE) as? RoleManager
      if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
        if (forcePrompt || !hasPromptedInitialRole) {
          hasPromptedInitialRole = true
          val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
          requestDefaultDialerLauncher.launch(intent)
        }
      }
    } else {
      val telecomManager = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
      if (telecomManager != null) {
        if (forcePrompt || !hasPromptedInitialRole) {
          hasPromptedInitialRole = true
          val intent = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, packageName)
          }
          requestDefaultDialerLauncher.launch(intent)
        }
      }
    }
  }
}
