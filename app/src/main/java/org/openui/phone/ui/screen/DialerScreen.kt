package org.openui.phone.ui.screen

import androidx.activity.compose.BackHandler
import org.openui.phone.service.InCallManager
import org.openui.phone.ui.components.FloatingIncomingCallBanner

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.openui.phone.R
import org.openui.phone.model.DialerTab
import org.openui.phone.ui.components.CallButton
import org.openui.phone.ui.components.ContactsScreen
import org.openui.phone.ui.components.DialpadGrid
import org.openui.phone.ui.components.IslandNavigationBar
import org.openui.phone.ui.components.NumberDisplayArea
import org.openui.phone.ui.components.RecentsScreen
import org.openui.phone.ui.theme.DarkBackground
import org.openui.phone.ui.theme.LightBackground
import org.openui.phone.ui.theme.PureBlackBackground
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.viewmodel.DialerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialerScreen(
  modifier: Modifier = Modifier,
  viewModel: DialerViewModel = viewModel(),
  onRequestDefaultDialer: () -> Unit = {}
) {
  val context = LocalContext.current
  val isDark = isSystemInDarkTheme()
  val rawNumber by viewModel.rawNumber.collectAsStateWithLifecycle()
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val recents by viewModel.recents.collectAsStateWithLifecycle()
  val contacts by viewModel.contacts.collectAsStateWithLifecycle()

  var isMenuExpanded by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }

  val activeCallState by InCallManager.activeCall.collectAsStateWithLifecycle()
  var expandIncomingCallToFullScreen by remember { mutableStateOf(false) }

  val keyguardManager = remember { context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager }
  val isLocked = keyguardManager?.isKeyguardLocked == true
  val isIncomingRinging = activeCallState?.state == android.telecom.Call.STATE_RINGING

  LaunchedEffect(activeCallState?.state) {
    if (activeCallState?.state != android.telecom.Call.STATE_RINGING) {
      expandIncomingCallToFullScreen = false
    }
  }

  val isBackHandlerEnabled = showSettingsDialog || showAboutDialog || isMenuExpanded || (activeCallState != null) || (selectedTab == DialerTab.DIALPAD && rawNumber.isNotEmpty()) || selectedTab != DialerTab.RECENTS

  BackHandler(enabled = isBackHandlerEnabled) {
    when {
      showSettingsDialog -> showSettingsDialog = false
      showAboutDialog -> showAboutDialog = false
      isMenuExpanded -> isMenuExpanded = false
      activeCallState != null -> {}
      selectedTab == DialerTab.DIALPAD && rawNumber.isNotEmpty() -> viewModel.clearNumber()
      else -> {
        val handled = viewModel.navigateBack()
        if (!handled && selectedTab != DialerTab.RECENTS) {
          viewModel.selectTab(DialerTab.RECENTS)
        }
      }
    }
  }

  val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
  ) { _ ->
    viewModel.loadCallLogs(context)
    viewModel.loadContacts(context)
  }

  LaunchedEffect(Unit) {
    if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALL_LOG) != android.content.pm.PackageManager.PERMISSION_GRANTED ||
        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      permissionLauncher.launch(
        arrayOf(
          android.Manifest.permission.READ_CALL_LOG,
          android.Manifest.permission.WRITE_CALL_LOG,
          android.Manifest.permission.READ_CONTACTS,
          android.Manifest.permission.READ_PHONE_STATE,
          android.Manifest.permission.CALL_PHONE
        )
      )
    } else {
      viewModel.loadCallLogs(context)
      viewModel.loadContacts(context)
    }
  }

  val themeMode = LocalAppThemeMode.current
  val isM3E = themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE

  val backgroundColor = if (isM3E) {
    MaterialTheme.colorScheme.background
  } else when {
    !isDark -> LightBackground
    selectedTab == DialerTab.DIALPAD -> DarkBackground
    else -> PureBlackBackground
  }

  Box(modifier = modifier.fillMaxSize().background(backgroundColor)) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .background(backgroundColor),
      containerColor = backgroundColor,
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        if (selectedTab == DialerTab.DIALPAD) {
          TopAppBar(
            title = { },
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = Color.Transparent,
              actionIconContentColor = MaterialTheme.colorScheme.onBackground
            ),
            actions = {
              AnimatedVisibility(
                visible = rawNumber.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
              ) {
                IconButton(
                  onClick = {
                    try {
                      val intent = Intent(Intent.ACTION_INSERT).apply {
                        type = ContactsContract.Contacts.CONTENT_TYPE
                        putExtra(ContactsContract.Intents.Insert.PHONE, rawNumber)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      }
                      context.startActivity(intent)
                    } catch (_: Exception) {}
                  }
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.create_contact),
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.onBackground
                  )
                }
              }

              IconButton(onClick = { viewModel.selectTab(DialerTab.CONTACTS) }) {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = stringResource(R.string.search_contacts),
                  modifier = Modifier.size(24.dp),
                  tint = MaterialTheme.colorScheme.onBackground
                )
              }

              Box {
                IconButton(onClick = { isMenuExpanded = true }) {
                  Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.menu_more),
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onBackground
                  )
                }

                DropdownMenu(
                  expanded = isMenuExpanded,
                  onDismissRequest = { isMenuExpanded = false },
                  modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = "Настройки",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                      )
                    },
                    onClick = {
                      isMenuExpanded = false
                      showSettingsDialog = true
                    }
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = stringResource(R.string.menu_set_default),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                      )
                    },
                    onClick = {
                      isMenuExpanded = false
                      onRequestDefaultDialer()
                    }
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = stringResource(R.string.menu_about),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                      )
                    },
                    onClick = {
                      isMenuExpanded = false
                      showAboutDialog = true
                    }
                  )
                }
              }
            }
          )
        }
      }
    ) { innerPadding ->
      Crossfade(
        targetState = selectedTab,
        label = "tab_crossfade",
        modifier = Modifier
          .fillMaxSize()
          .padding(top = if (selectedTab == DialerTab.DIALPAD) innerPadding.calculateTopPadding() else 0.dp)
      ) { tab ->
        when (tab) {
          DialerTab.DIALPAD -> {
            DialpadContent(
              number = rawNumber,
              onDigitClick = { digit -> viewModel.onDigitClick(digit, context) },
              onDigitLongClick = { digit, symbol -> viewModel.onDigitLongClick(digit, symbol, context) },
              onBackspaceClick = { viewModel.onBackspaceClick(context) },
              onBackspaceLongClick = { viewModel.onBackspaceLongClick(context) },
              onCallClick = { viewModel.onCallClick(context) }
            )
          }
          DialerTab.RECENTS -> {
            RecentsScreen(
              recents = recents,
              onCallClick = { number, name, photoUri -> 
                viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context) 
              },
              onRequestPermissions = {
                permissionLauncher.launch(
                  arrayOf(
                    android.Manifest.permission.READ_CALL_LOG,
                    android.Manifest.permission.WRITE_CALL_LOG,
                    android.Manifest.permission.READ_CONTACTS,
                    android.Manifest.permission.READ_PHONE_STATE,
                    android.Manifest.permission.CALL_PHONE
                  )
                )
              },
              onRefresh = {
                viewModel.loadCallLogs(context)
              }
            )
          }
          DialerTab.CONTACTS -> {
            ContactsScreen(
              contacts = contacts,
              onContactClick = { number, name, photoUri -> 
                viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context)
              },
              onRequestPermissions = {
                permissionLauncher.launch(
                  arrayOf(
                    android.Manifest.permission.READ_CALL_LOG,
                    android.Manifest.permission.WRITE_CALL_LOG,
                    android.Manifest.permission.READ_CONTACTS,
                    android.Manifest.permission.READ_PHONE_STATE,
                    android.Manifest.permission.CALL_PHONE
                  )
                )
              },
              onRefresh = {
                viewModel.loadContacts(context)
              },
              onRequestDefaultDialer = onRequestDefaultDialer
            )
          }
        }
      }
    }

    IslandNavigationBar(
      selectedTab = selectedTab,
      onTabSelected = { tab -> viewModel.selectTab(tab) },
      modifier = Modifier.align(Alignment.BottomCenter)
    )

    if (activeCallState != null && isIncomingRinging && !isLocked && !expandIncomingCallToFullScreen) {
      FloatingIncomingCallBanner(
        call = activeCallState!!,
        onAnswer = { InCallManager.answerCall() },
        onDecline = { InCallManager.rejectCall() },
        onExpand = { expandIncomingCallToFullScreen = true },
        modifier = Modifier.align(Alignment.TopCenter)
      )
    }

    val showFullScreenCall = activeCallState != null && (!isIncomingRinging || isLocked || expandIncomingCallToFullScreen)

    AnimatedVisibility(
      visible = showFullScreenCall,
      enter = slideInVertically(
        initialOffsetY = { fullHeight -> fullHeight },
        animationSpec = spring(
          dampingRatio = 0.82f,
          stiffness = Spring.StiffnessMediumLow
        )
      ) + fadeIn(
        animationSpec = tween(350, easing = LinearOutSlowInEasing)
      ),
      exit = slideOutVertically(
        targetOffsetY = { fullHeight -> fullHeight },
        animationSpec = tween(280, easing = FastOutLinearInEasing)
      ) + fadeOut(
        animationSpec = tween(250)
      )
    ) {
      ActiveCallScreen()
    }

    if (showAboutDialog) {
      org.openui.phone.ui.components.AboutOpenUiDialog(
        onDismiss = { showAboutDialog = false }
      )
    }

    if (showSettingsDialog) {
      org.openui.phone.ui.components.SettingsDialog(
        onDismiss = { showSettingsDialog = false },
        onRequestDefaultDialer = onRequestDefaultDialer
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialpadContent(
  number: String,
  onDigitClick: (String) -> Unit,
  onDigitLongClick: (digit: String, symbol: String) -> Unit,
  onBackspaceClick: () -> Unit,
  onBackspaceLongClick: () -> Unit,
  onCallClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val view = androidx.compose.ui.platform.LocalView.current
  val haptic = LocalHapticFeedback.current

  Column(
    modifier = modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentAlignment = Alignment.BottomCenter
    ) {
      NumberDisplayArea(number = number)
    }

    Spacer(modifier = Modifier.height(10.dp))

    DialpadGrid(
      onDigitClick = onDigitClick,
      onDigitLongClick = onDigitLongClick
    )

    Spacer(modifier = Modifier.height(28.dp))

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 85.dp, start = 24.dp, end = 24.dp),
      contentAlignment = Alignment.Center
    ) {
      if (number.isEmpty()) {
        CallButton(onClick = onCallClick)
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          val smsInteractionSource = remember { MutableInteractionSource() }
          val isSmsPressed by smsInteractionSource.collectIsPressedAsState()
          val smsScale by animateFloatAsState(
            targetValue = if (isSmsPressed) 0.88f else 1.0f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
            label = "sms_scale"
          )

          val isM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
          val smsBgColor = if (isM3E) MaterialTheme.colorScheme.secondaryContainer else Color(0xFF1976D2)
          val smsIconTint = if (isM3E) MaterialTheme.colorScheme.onSecondaryContainer else Color.White
          val buttonSize = if (isM3E) 46.dp else 38.dp

          Box(
            modifier = Modifier.width(96.dp),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size(buttonSize)
                .graphicsLayer {
                  scaleX = smsScale
                  scaleY = smsScale
                }
                .clip(CircleShape)
                .background(smsBgColor)
                .clickable(
                  interactionSource = smsInteractionSource,
                  indication = androidx.compose.material3.ripple(color = smsIconTint),
                  onClick = {
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    org.openui.phone.util.SmsHelper.openSmsConversation(context, number)
                  }
                )
                .testTag("sms_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Sms,
                contentDescription = stringResource(id = R.string.send_sms),
                tint = smsIconTint,
                modifier = Modifier.size(if (isM3E) 22.dp else 19.dp)
              )
            }
          }

          Box(
            modifier = Modifier.width(if (isM3E) 116.dp else 96.dp),
            contentAlignment = Alignment.Center
          ) {
            CallButton(onClick = onCallClick)
          }

          val backspaceInteractionSource = remember { MutableInteractionSource() }
          val isBackspacePressed by backspaceInteractionSource.collectIsPressedAsState()
          val backspaceScale by animateFloatAsState(
            targetValue = if (isBackspacePressed) 0.88f else 1.0f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
            label = "backspace_scale"
          )
          val backspaceBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent

          Box(
            modifier = Modifier.width(96.dp),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size(buttonSize)
                .graphicsLayer {
                  scaleX = backspaceScale
                  scaleY = backspaceScale
                }
                .clip(CircleShape)
                .background(backspaceBg)
                .combinedClickable(
                  interactionSource = backspaceInteractionSource,
                  indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onBackground),
                  onClick = {
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    onBackspaceClick()
                  },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBackspaceLongClick()
                  }
                )
                .testTag("backspace_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = stringResource(id = R.string.erase),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
              )
            }
          }
        }
      }
    }
  }
}
