package org.openui.phone.ui.screen

import androidx.activity.compose.BackHandler
import org.openui.phone.service.InCallManager
import org.openui.phone.ui.components.FloatingIncomingCallBanner

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.chrisbanes.haze.hazeSource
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
import org.openui.phone.ui.theme.LocalAppWallpaperActive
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
  // Full screen search (opened from the magnifier of any tab).
  var showSearch by remember { mutableStateOf(false) }
  // True while calls are selected in Recents: the bottom navigation hides and
  // the delete/cancel pill of the Recents screen takes its place.
  var recentsSelectionActive by remember { mutableStateOf(false) }
  val scope = androidx.compose.runtime.rememberCoroutineScope()

  val activeCallState by InCallManager.activeCall.collectAsStateWithLifecycle()
  var pendingAddNumber by remember { mutableStateOf<String?>(null) }
  var pickerNumber by remember { mutableStateOf<String?>(null) }

  val keyguardManager = remember { context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager }
  val isLocked = keyguardManager?.isKeyguardLocked == true
  val isIncomingRinging = activeCallState?.state == android.telecom.Call.STATE_RINGING

  val isBackHandlerEnabled = showSettingsDialog || showAboutDialog || isMenuExpanded || showSearch ||
    (selectedTab == DialerTab.DIALPAD && rawNumber.isNotEmpty()) || selectedTab != DialerTab.RECENTS

  BackHandler(enabled = isBackHandlerEnabled) {
    when {
      showSettingsDialog -> showSettingsDialog = false
      showAboutDialog -> showAboutDialog = false
      isMenuExpanded -> isMenuExpanded = false
      showSearch -> showSearch = false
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
        org.openui.phone.util.AppPermissions.required().toTypedArray()
      )
    } else {
      viewModel.loadCallLogs(context)
      viewModel.loadContacts(context)
    }
  }

  val themeMode = LocalAppThemeMode.current
  val isM3E = themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE

  // Full screen contact card (view/edit/unknown) hosted above the tabs so the
  // bottom navigation hides and back transitions stay animated.
  var contactCard by remember { mutableStateOf<org.openui.phone.ui.components.ContactCardTarget?>(null) }
  val tabsAlpha by animateFloatAsState(
    targetValue = if (contactCard == null) 1f else 0f,
    animationSpec = tween(durationMillis = 180),
    label = "tabs_alpha"
  )

  BackHandler(enabled = contactCard != null) {
    contactCard = null
  }

  // Opens the contact card of a call log entry. SIM / eSIM contacts are not in
  // ContactsProvider, so findContactForNumber() would return null and the call
  // would open as "unknown number": resolve it against the loaded list first.
  val openCallDetails: (org.openui.phone.model.RecentCall) -> Unit = { call ->
    val known = contacts.firstOrNull { contact ->
      org.openui.phone.util.PhoneNumbers.matches(contact.number, call.number)
    }
    contactCard = if (known != null) {
      org.openui.phone.ui.components.ContactCardTarget.View(known)
    } else {
      org.openui.phone.ui.components.ContactCardTarget.Unknown(
        number = call.number,
        callLogId = call.id
      )
    }
  }

  // Bottom UI (floating island or Material 3 navigation bar) is measured so that
  // screen content can reserve exactly as much space as it occupies.
  val density = LocalDensity.current
  var navigationBarHeightPx by remember { mutableStateOf(0) }
  val navigationBarHeight = with(density) { navigationBarHeightPx.toDp() }
  val bottomUiPadding = navigationBarHeight + 8.dp
  val systemNavBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  val backgroundColor = if (LocalAppWallpaperActive.current) {
    Color.Transparent
  } else if (isM3E) {
    MaterialTheme.colorScheme.background
  } else when {
    !isDark -> LightBackground
    selectedTab == DialerTab.DIALPAD -> DarkBackground
    else -> PureBlackBackground
  }

  Box(modifier = modifier.fillMaxSize().background(backgroundColor)) {
    val hazeState = dev.chrisbanes.haze.rememberHazeState()
    androidx.compose.runtime.CompositionLocalProvider(
      org.openui.phone.ui.theme.LocalHazeState provides hazeState
    ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { alpha = tabsAlpha }
    ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .background(backgroundColor)
        .hazeSource(hazeState),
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

              IconButton(onClick = { showSearch = true }) {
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
              bottomPadding = bottomUiPadding,
              onDigitClick = { digit -> viewModel.onDigitClick(digit, context) },
              onDigitLongClick = { digit, symbol -> viewModel.onDigitLongClick(digit, symbol, context) },
              onNumberChange = { viewModel.setNumber(it) },
              onBackspaceClick = { viewModel.onBackspaceClick(context) },
              onBackspaceLongClick = { viewModel.onBackspaceLongClick(context) },
              onCallClick = { viewModel.onCallClick(context) }
            )
          }
          DialerTab.RECENTS -> {
            RecentsScreen(
              recents = recents,
              bottomContentPadding = bottomUiPadding,
              onCallClick = { number, name, photoUri -> 
                viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context) 
              },
              onRequestPermissions = {
                permissionLauncher.launch(
                  org.openui.phone.util.AppPermissions.required().toTypedArray()
                )
              },
              onRefresh = {
                viewModel.loadCallLogs(context)
              },
              onSelectionModeChange = { active -> recentsSelectionActive = active },
              onOpenContactCard = { contact ->
                contactCard = org.openui.phone.ui.components.ContactCardTarget.View(contact)
              },
              onOpenUnknownCall = openCallDetails,
              onOpenSearch = { showSearch = true }
            )
          }
          DialerTab.CONTACTS -> {
            ContactsScreen(
              contacts = contacts,
              bottomContentPadding = bottomUiPadding,
              onContactClick = { number, name, photoUri -> 
                viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context)
              },
              onRequestPermissions = {
                permissionLauncher.launch(
                  org.openui.phone.util.AppPermissions.required().toTypedArray()
                )
              },
              onRefresh = {
                viewModel.loadContacts(context)
              },
              onOpenContactCard = { contact ->
                contactCard = org.openui.phone.ui.components.ContactCardTarget.View(contact)
              },
              onCreateContact = {
                contactCard = org.openui.phone.ui.components.ContactCardTarget.Edit(contact = null)
              },
              onOpenSearch = { showSearch = true },
              onRequestDefaultDialer = onRequestDefaultDialer
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = !recentsSelectionActive,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter)
    ) {
      IslandNavigationBar(
        selectedTab = selectedTab,
        onTabSelected = { tab -> viewModel.selectTab(tab) },
        modifier = Modifier
          .onSizeChanged { navigationBarHeightPx = it.height }
      )
    }

    // Full screen search: opens above the tabs and the navigation bar with the
    // keyboard already up.
    AnimatedVisibility(
      visible = showSearch,
      enter = fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(200)) { it / 16 },
      exit = fadeOut(animationSpec = tween(140)) + slideOutVertically(animationSpec = tween(180)) { it / 16 }
    ) {
      org.openui.phone.ui.components.SearchScreen(
        contacts = contacts,
        recents = recents,
        bottomContentPadding = bottomUiPadding,
        // While a contact card is open above the search screen, Back must close
        // the card first.
        backHandlerEnabled = contactCard == null,
        onDismiss = { showSearch = false },
        onCall = { number, name, photoUri ->
          viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context)
        },
        onOpenContactCard = { contact ->
          contactCard = org.openui.phone.ui.components.ContactCardTarget.View(contact)
        },
        onOpenUnknownCall = openCallDetails
      )
    }
    }

    AnimatedContent(
      targetState = contactCard,
      transitionSpec = {
        if (targetState != null) {
          (
            slideInVertically(
              animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
              initialOffsetY = { height -> height / 2 }
            ) + fadeIn(animationSpec = tween(220))
            ).togetherWith(fadeOut(animationSpec = tween(120)))
        } else {
          fadeIn(animationSpec = tween(180)).togetherWith(
            slideOutVertically(animationSpec = tween(260)) { height -> height } +
              fadeOut(animationSpec = tween(200))
          )
        }
      },
      label = "contact_card",
      modifier = Modifier.fillMaxSize()
    ) { target ->
      if (target == null) {
        Box(modifier = Modifier.fillMaxSize())
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
        ) {
          // Touch shield so taps never reach the dimmed tabs.
          Box(
            modifier = Modifier
              .fillMaxSize()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
              ) {}
          )

          when (target) {
            is org.openui.phone.ui.components.ContactCardTarget.View -> {
              org.openui.phone.ui.components.ContactDetailView(
                contact = target.contact,
                isM3E = isM3E,
                bottomContentPadding = systemNavBarPadding,
                onBack = { contactCard = null },
                onCall = { number, name, photoUri ->
                  viewModel.initiateCall(number = number, name = name, photoUri = photoUri, context = context)
                },
                onMessage = { number ->
                  org.openui.phone.util.SmsHelper.openSmsConversation(context, number)
                },
                onEdit = {
                  contactCard = org.openui.phone.ui.components.ContactCardTarget.Edit(target.contact)
                },
                onChanged = {
                  viewModel.loadContacts(context)
                  viewModel.loadCallLogs(context)
                },
                onDeleted = {
                  contactCard = null
                  viewModel.loadContacts(context)
                  viewModel.loadCallLogs(context)
                }
              )
            }

            is org.openui.phone.ui.components.ContactCardTarget.Edit -> {
              org.openui.phone.ui.components.ContactEditView(
                contact = target.contact,
                isM3E = isM3E,
                initialNumber = target.initialNumber,
                bottomContentPadding = systemNavBarPadding,
                onCancel = {
                  contactCard = target.contact?.let {
                    org.openui.phone.ui.components.ContactCardTarget.View(it)
                  }
                },
                onSaved = {
                  viewModel.loadContacts(context)
                  contactCard = target.contact?.let {
                    org.openui.phone.ui.components.ContactCardTarget.View(it)
                  }
                }
              )
            }

            is org.openui.phone.ui.components.ContactCardTarget.Unknown -> {
              org.openui.phone.ui.components.UnknownNumberView(
                number = target.number,
                isM3E = isM3E,
                bottomContentPadding = systemNavBarPadding,
                onBack = { contactCard = null },
                onCall = {
                  viewModel.initiateCall(number = target.number, name = null, context = context)
                },
                onMessage = {
                  org.openui.phone.util.SmsHelper.openSmsConversation(context, target.number)
                },
                onAddToContacts = { pendingAddNumber = target.number },
                onEdit = {
                  contactCard = org.openui.phone.ui.components.ContactCardTarget.Edit(
                    contact = null,
                    initialNumber = target.number
                  )
                },
                onDeleteFromLog = {
                  target.callLogId?.let { id ->
                    try {
                      context.contentResolver.delete(
                        android.provider.CallLog.Calls.CONTENT_URI,
                        "${android.provider.CallLog.Calls._ID}=?",
                        arrayOf(id.toString())
                      )
                    } catch (_: Exception) {}
                  }
                  contactCard = null
                  viewModel.loadCallLogs(context)
                }
              )
            }
          }
        }
      }
    }

    if (activeCallState != null && isIncomingRinging && !isLocked) {
      FloatingIncomingCallBanner(
        call = activeCallState!!,
        onAnswer = { InCallManager.answerCall() },
        onDecline = { InCallManager.rejectCall() },
        onExpand = { InCallManager.openCallUi(context, force = true) },
        modifier = Modifier.align(Alignment.TopCenter)
      )
    }

    val callDisconnected = activeCallState?.state == android.telecom.Call.STATE_DISCONNECTED
    if (activeCallState != null && !callDisconnected && !isIncomingRinging) {
      ReturnToCallChip(
        state = activeCallState!!,
        onOpen = { InCallManager.openCallUi(context, force = true) },
        modifier = Modifier.align(Alignment.TopCenter)
      )
    }

    val sheetNumber = pendingAddNumber
    if (sheetNumber != null) {
      androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { pendingAddNumber = null },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
        ) {
          Text(
            text = sheetNumber,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(12.dp))
          AddNumberSheetRow(
            icon = Icons.Rounded.PersonAdd,
            title = "Создать новый контакт"
          ) {
            contactCard = org.openui.phone.ui.components.ContactCardTarget.Edit(
              contact = null,
              initialNumber = sheetNumber
            )
            pendingAddNumber = null
          }
          AddNumberSheetRow(
            icon = Icons.Rounded.Contacts,
            title = "Добавить к существующему"
          ) {
            pickerNumber = sheetNumber
            pendingAddNumber = null
          }
        }
      }
    }

    val numberForExisting = pickerNumber
    if (numberForExisting != null) {
      org.openui.phone.ui.components.ContactSinglePickerDialog(
        title = "Добавить номер к контакту",
        contacts = contacts,
        onSelect = { contact ->
          org.openui.phone.repository.ContactsRepository.addPhoneToContact(
            context,
            contact.id,
            numberForExisting
          )
          viewModel.loadContacts(context)
        },
        onDismiss = { pickerNumber = null }
      )
    }

    if (showAboutDialog) {
      org.openui.phone.ui.components.AboutOpenUiDialog(
        onDismiss = { showAboutDialog = false }
      )
    }

    if (showSettingsDialog) {
      org.openui.phone.ui.components.SettingsDialog(
        onDismiss = { showSettingsDialog = false }
      )
    }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialpadContent(
  number: String,
  bottomPadding: Dp,
  onDigitClick: (String) -> Unit,
  onDigitLongClick: (digit: String, symbol: String) -> Unit,
  onNumberChange: (String) -> Unit,
  onBackspaceClick: () -> Unit,
  onBackspaceLongClick: () -> Unit,
  onCallClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val view = androidx.compose.ui.platform.LocalView.current
  val haptic = LocalHapticFeedback.current
  val dialpadIsM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
  // Material 3 Expressive paints the SMS / backspace actions with the organic
  // container shape chosen in the settings; OpenUI keeps plain circles.
  val actionShape = if (dialpadIsM3E) {
    org.openui.phone.ui.theme.rememberAppContainerShape()
  } else {
    CircleShape
  }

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
      NumberDisplayArea(number = number, onNumberChange = onNumberChange)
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
        .padding(bottom = bottomPadding, start = 24.dp, end = 24.dp),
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
                .clip(actionShape)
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
                .clip(actionShape)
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

@Composable
private fun ReturnToCallChip(
  state: org.openui.phone.service.ActiveCallState,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier
) {
  val minutes = state.durationSeconds / 60
  val seconds = state.durationSeconds % 60
  val duration = String.format("%02d:%02d", minutes, seconds)

  Surface(
    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shadowElevation = 10.dp,
    modifier = modifier
      .statusBarsPadding()
      .padding(top = 8.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.primary)
      ) { onOpen() }
      .testTag("return_to_call_chip")
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.Rounded.Phone,
        contentDescription = null,
        tint = org.openui.phone.ui.theme.DialerGreen,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = state.name.ifBlank { state.number },
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = duration,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun AddNumberSheetRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(22.dp)
    )
    Spacer(modifier = Modifier.width(14.dp))
    Text(
      text = title,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}
