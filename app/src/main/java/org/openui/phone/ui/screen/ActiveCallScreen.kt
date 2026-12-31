package org.openui.phone.ui.screen

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import org.openui.phone.R
import org.openui.phone.service.InCallManager
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.DialerRed
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.ui.theme.appSurface
import java.util.Locale

@OptIn(
  ExperimentalMaterial3Api::class,
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun ActiveCallScreen(
  onMinimize: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val activeCall by InCallManager.activeCall.collectAsState()
  val context = LocalContext.current

  LaunchedEffect(activeCall == null) {
    if (activeCall == null) onMinimize()
  }

  if (activeCall == null) return

  val call = activeCall!!
  var showDtmfDialpad by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showContactDetailsDialog by remember { mutableStateOf(false) }
  var showAudioRoutePicker by remember { mutableStateOf(false) }

  BackHandler(enabled = true) {
    onMinimize()
  }

  val photoBitmap = remember(call.photoUri) {
    if (!call.photoUri.isNullOrEmpty()) {
      try {
        val stream = context.contentResolver.openInputStream(Uri.parse(call.photoUri))
        BitmapFactory.decodeStream(stream)?.asImageBitmap()
      } catch (_: Exception) {
        null
      }
    } else null
  }

  val formattedDuration = remember(call.durationSeconds, call.state) {
    when (call.state) {
      Call.STATE_DIALING, Call.STATE_CONNECTING -> "HD+ Вызов..."
      Call.STATE_RINGING -> "Входящий вызов"
      Call.STATE_ACTIVE -> {
        val mins = call.durationSeconds / 60
        val secs = call.durationSeconds % 60
        val hours = mins / 60
        if (hours > 0) {
          String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, mins % 60, secs)
        } else {
          String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        }
      }
      else -> "Завершение вызова..."
    }
  }

  val wallpaperActive = org.openui.phone.ui.theme.LocalAppWallpaperActive.current
  val isM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
  val palette = rememberCallPalette(isM3E)
  // Haze source for the call background: the controls, keypad and info surfaces
  // can blur / refract it when the user enabled Blur or Liquid Glass.
  val callHazeState = dev.chrisbanes.haze.rememberHazeState()

  // Material 3 Expressive: gentle "living" motion for the organic containers.
  val callMotion = rememberInfiniteTransition(label = "m3e_call_motion")
  val breathe by callMotion.animateFloat(
    initialValue = 1f,
    targetValue = 1.045f,
    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
      animation = androidx.compose.animation.core.tween(
        durationMillis = 2600,
        easing = androidx.compose.animation.core.FastOutSlowInEasing
      ),
      repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
    ),
    label = "m3e_call_breathe"
  )
  val spin by callMotion.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
      animation = androidx.compose.animation.core.tween(
        durationMillis = 26000,
        easing = androidx.compose.animation.core.LinearEasing
      )
    ),
    label = "m3e_call_spin"
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(if (wallpaperActive) Color.Transparent else palette.background)
      .testTag("active_call_screen")
  ) {
    androidx.compose.runtime.CompositionLocalProvider(
      org.openui.phone.ui.theme.LocalHazeState provides callHazeState
    ) {
    if (photoBitmap != null) {
      Image(
        bitmap = photoBitmap,
        contentDescription = null,
        modifier = Modifier
          .fillMaxSize()
          .hazeSource(callHazeState)
          .blur(40.dp),
        contentScale = ContentScale.Crop
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .hazeSource(callHazeState)
          .background(palette.scrim)
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .hazeSource(callHazeState)
          .background(palette.gradient(wallpaperActive))
      )
    }

    IconButton(
      onClick = onMinimize,
      modifier = Modifier
        .align(Alignment.TopStart)
        .statusBarsPadding()
        .padding(start = 8.dp, top = 8.dp)
        .testTag("minimize_call_button")
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = stringResource(R.string.hide),
        tint = palette.text,
        modifier = Modifier.size(30.dp)
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 16.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          if (call.state != Call.STATE_RINGING) {
            Text(
              text = "HD+",
              color = palette.textSoft,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(palette.chipBg)
                .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = formattedDuration,
            color = palette.textSoft,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
          )
        }

        // Material 3 Expressive: the call timer becomes an animated wavy line.
        if (LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE) {
          Spacer(modifier = Modifier.height(6.dp))
          androidx.compose.material3.LinearWavyProgressIndicator(
            modifier = Modifier
              .width(132.dp)
              .height(14.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = palette.chipBg
          )
        }

        Spacer(modifier = Modifier.height(36.dp))

        if (isM3E) {
          // Living organic blob behind the caller name: slowly rotates and
          // breathes, so the M3E shape feels alive during the whole call.
          val blobShape = org.openui.phone.ui.theme.rememberAppContainerShape()
          Box(contentAlignment = Alignment.Center) {
            Box(
              modifier = Modifier
                .size(190.dp)
                .graphicsLayer {
                  rotationZ = spin
                  scaleX = breathe
                  scaleY = breathe
                }
                .clip(blobShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = call.name.ifEmpty { call.number },
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )

              Spacer(modifier = Modifier.height(8.dp))

              Text(
                text = "${call.phoneType} ${call.number}",
                fontSize = 15.sp,
                color = palette.textMuted,
                textAlign = TextAlign.Center
              )
            }
          }
        } else {
          Text(
            text = call.name.ifEmpty { call.number },
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "${call.phoneType} ${call.number}",
            fontSize = 15.sp,
            color = palette.textMuted,
            textAlign = TextAlign.Center
          )
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      if (call.state == Call.STATE_RINGING) {
        // Center Avatar for Incoming Call
        val avatarShape = org.openui.phone.ui.theme.rememberAppContainerShape()
        Box(
          modifier = Modifier.size(if (isM3E) 150.dp else 110.dp),
          contentAlignment = Alignment.Center
        ) {
          // Material 3 Expressive: the ringing avatar is surrounded by the
          // animated circular wavy progress indicator.
          if (isM3E) {
            androidx.compose.material3.CircularWavyProgressIndicator(
              modifier = Modifier.size(150.dp),
              color = MaterialTheme.colorScheme.primary,
              trackColor = palette.chipBg
            )
          }

          Box(
            modifier = Modifier
              .size(110.dp)
              // Living organic shape: slow breathing + very gentle rotation.
              .graphicsLayer {
                if (isM3E) {
                  scaleX = breathe
                  scaleY = breathe
                  rotationZ = spin
                }
              }
              .clip(if (isM3E) avatarShape else CircleShape)
              .background(palette.avatarBg),
            contentAlignment = Alignment.Center
          ) {
            if (photoBitmap != null) {
              Image(
                bitmap = photoBitmap,
                contentDescription = null,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(if (isM3E) avatarShape else CircleShape),
                contentScale = ContentScale.Crop
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = palette.textFaint,
                modifier = Modifier.size(60.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.weight(1f))

        val isRu = java.util.Locale.getDefault().language == "ru"
        val declineText = if (isRu) "Отклонить" else "Decline"
        val answerText = if (isRu) "Ответить" else "Answer"

        // Large Decline and Answer Buttons for Incoming Call
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 24.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Decline Button (Red)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .clickable { InCallManager.rejectCall() }
              .testTag("reject_incoming_call_button")
          ) {
            Box(
              modifier = Modifier
                .size(76.dp)
                .clip(if (isM3E) avatarShape else CircleShape)
                .background(palette.declineContainer),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.CallEnd,
                contentDescription = declineText,
                tint = palette.declineContent,
                modifier = Modifier.size(38.dp)
              )
            }
            Text(
              text = declineText,
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
              color = palette.text
            )
          }

          // Answer Button (Green)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .clickable { InCallManager.answerCall(openUi = false) }
              .testTag("answer_incoming_call_button")
          ) {
            Box(
              modifier = Modifier
                .size(76.dp)
                .clip(if (isM3E) avatarShape else CircleShape)
                .background(palette.answerContainer),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = answerText,
                tint = palette.answerContent,
                modifier = Modifier.size(38.dp)
              )
            }
            Text(
              text = answerText,
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
              color = palette.text
            )
          }
        }

        Spacer(modifier = Modifier.height(20.dp))
      } else {
        // Active / Outgoing Call Controls (Original 6 Buttons)
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            CallGridButton(
              icon = Icons.Rounded.Add,
              label = stringResource(R.string.add_call),
              isActive = false,
              onClick = {}
            )

            CallGridButton(
              icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
              label = if (call.isMuted) stringResource(R.string.mic_on) else stringResource(R.string.mic_off),
              isActive = call.isMuted,
              activeBgColor = palette.text,
              activeIconColor = Color.Black,
              onClick = { InCallManager.toggleMute() }
            )

            val headsetButtonIcon = when {
              call.isBluetoothConnected || call.isBluetoothAvailable -> Icons.Rounded.Bluetooth
              else -> Icons.Rounded.Headset
            }
            val headsetButtonLabel = if (java.util.Locale.getDefault().language == "ru") "Звук" else "Audio"
            CallGridButton(
              icon = headsetButtonIcon,
              label = headsetButtonLabel,
              isActive = call.isBluetoothConnected || call.isWiredHeadsetConnected,
              activeBgColor = Color(0xFF1B8A44),
              activeIconColor = palette.text,
              onClick = { showAudioRoutePicker = true }
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            val headphonesAvailable = call.isBluetoothConnected || call.isBluetoothAvailable ||
              call.isWiredHeadsetConnected || call.isWiredHeadsetAvailable
            val audioIcon = when {
              call.isBluetoothConnected -> Icons.Rounded.Bluetooth
              call.isWiredHeadsetConnected -> Icons.Rounded.Headset
              call.isSpeakerOn -> Icons.Rounded.VolumeUp
              headphonesAvailable -> Icons.Rounded.Headset
              else -> Icons.Rounded.VolumeOff
            }
            val audioLabel = when {
              call.isBluetoothConnected -> {
                val devName = call.bluetoothDeviceName ?: stringResource(R.string.bluetooth)
                if (devName.length > 12) devName.take(10) + "..." else devName
              }
              call.isWiredHeadsetConnected -> stringResource(R.string.wired_headset)
              call.isSpeakerOn -> stringResource(R.string.speaker)
              headphonesAvailable -> if (java.util.Locale.getDefault().language == "ru") "Наушники" else "Headset"
              else -> stringResource(R.string.speaker)
            }
            val audioActive = call.isSpeakerOn || call.isBluetoothConnected || call.isWiredHeadsetConnected
            CallGridButton(
              icon = audioIcon,
              label = audioLabel,
              isActive = audioActive,
              activeBgColor = palette.text,
              activeIconColor = Color.Black,
              onClick = {
                if (headphonesAvailable) {
                  showAudioRoutePicker = true
                } else {
                  InCallManager.toggleSpeaker()
                }
              }
            )

            CallGridButton(
              icon = Icons.Rounded.Dialpad,
              label = stringResource(R.string.keypad),
              isActive = showDtmfDialpad,
              onClick = { showDtmfDialpad = !showDtmfDialpad }
            )

            CallGridButton(
              icon = Icons.Rounded.MoreVert,
              label = stringResource(R.string.more),
              isActive = showMoreMenu,
              onClick = { showMoreMenu = true }
            )
          }
        }

        Spacer(modifier = Modifier.height(36.dp))

        // Material 3 Expressive: the End Call button uses the same organic
        // MaterialShapes container as the avatar (shape morphs + springy tap).
        val endCallShape: androidx.compose.ui.graphics.Shape = if (isM3E) {
          org.openui.phone.ui.theme.rememberAppContainerShape()
        } else {
          CircleShape
        }
        val endCallModifier =
          if (isM3E) Modifier.size(width = 132.dp, height = 72.dp) else Modifier.size(72.dp)
        val endInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val endPressed by endInteraction.collectIsPressedAsState()
        val endScale by animateFloatAsState(
          targetValue = if (endPressed) 0.93f else 1f,
          animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
          label = "m3e_end_call_scale"
        )

        Box(
          modifier = endCallModifier
            .graphicsLayer {
              scaleX = endScale
              scaleY = endScale
            }
            .clip(endCallShape)
            .background(palette.endCallContainer)
            .clickable(
              interactionSource = endInteraction,
              indication = androidx.compose.material3.ripple(color = palette.endCallContent),
              onClick = { InCallManager.endCall() }
            )
            .testTag("end_call_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.CallEnd,
            contentDescription = stringResource(R.string.end_call),
            tint = palette.endCallContent,
            modifier = Modifier.size(36.dp)
          )
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }

    AnimatedVisibility(
      visible = showDtmfDialpad,
      enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter)
    ) {
      InCallDtmfDialpad(
        dtmfDigits = call.dtmfDigits,
        onDigitClick = { digit ->
          InCallManager.sendDtmfDigit(digit[0])
        },
        onDismiss = { showDtmfDialpad = false }
      )
    }

    if (showMoreMenu) {
      ModalBottomSheet(
        onDismissRequest = { showMoreMenu = false },
        containerColor = palette.sheetContainer
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
        ) {
          Text(
            text = stringResource(R.string.call_options),
            color = palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                showMoreMenu = false
                showContactDetailsDialog = true
              }
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = null,
              tint = palette.text,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = stringResource(R.string.view_contact),
              color = palette.text,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                showMoreMenu = false
                org.openui.phone.util.SmsHelper.openSmsConversation(context, call.number)
              }
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Rounded.Send,
              contentDescription = null,
              tint = palette.text,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = stringResource(R.string.send_message),
              color = palette.text,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium
            )
          }

          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }

    if (showAudioRoutePicker) {
      ModalBottomSheet(
        onDismissRequest = { showAudioRoutePicker = false },
        containerColor = palette.sheetContainer
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
        ) {
          Text(
            text = stringResource(R.string.audio_source),
            color = palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
          )

          AudioRouteItem(
            title = stringResource(R.string.earpiece),
            icon = Icons.Rounded.Phone,
            isSelected = !call.isSpeakerOn && !call.isBluetoothConnected && !call.isWiredHeadsetConnected,
            onClick = {
              InCallManager.setAudioRoute(CallAudioState.ROUTE_EARPIECE)
              showAudioRoutePicker = false
            }
          )

          AudioRouteItem(
            title = stringResource(R.string.speakerphone),
            icon = Icons.Rounded.VolumeUp,
            isSelected = call.isSpeakerOn,
            onClick = {
              InCallManager.setAudioRoute(CallAudioState.ROUTE_SPEAKER)
              showAudioRoutePicker = false
            }
          )

          if (call.isBluetoothConnected || call.isBluetoothAvailable) {
            AudioRouteItem(
              title = call.bluetoothDeviceName ?: stringResource(R.string.bluetooth),
              icon = Icons.Rounded.Bluetooth,
              isSelected = call.isBluetoothConnected,
              onClick = {
                InCallManager.setAudioRoute(CallAudioState.ROUTE_BLUETOOTH)
                showAudioRoutePicker = false
              }
            )
          }

          if (call.isWiredHeadsetConnected || call.isWiredHeadsetAvailable) {
            AudioRouteItem(
              title = stringResource(R.string.wired_headset),
              icon = Icons.Rounded.Headset,
              isSelected = call.isWiredHeadsetConnected,
              onClick = {
                InCallManager.setAudioRoute(CallAudioState.ROUTE_WIRED_HEADSET)
                showAudioRoutePicker = false
              }
            )
          }

          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }

    if (showContactDetailsDialog) {
      ContactDetailsDialog(
        name = call.name,
        number = call.number,
        phoneType = call.phoneType,
        photoBitmap = photoBitmap,
        onDismiss = { showContactDetailsDialog = false }
      )
    }
    }
  }
}

@Composable
private fun CallGridButton(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeBgColor: Color = Color.White,
  activeIconColor: Color = Color.Black,
  onClick: () -> Unit
) {
  val isM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE

  if (isM3E) {
    // Material 3 Expressive: a FilledTonalToggleButton whose corners morph
    // between the idle and the checked state with spring physics.
    val scheme = MaterialTheme.colorScheme
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.width(96.dp)
    ) {
      val effectOn = org.openui.phone.ui.theme.isSurfaceEffectActive()
      // When Blur / Liquid Glass is on, the button itself is a glass circle
      // (no extra halo, macOS/iOS style); with the effect off it stays a normal
      // tonal Material button, exactly as before.
      androidx.compose.material3.FilledTonalToggleButton(
        checked = isActive,
        onCheckedChange = { onClick() },
        modifier = Modifier
          .size(64.dp)
          .then(
            if (effectOn) {
              Modifier.appSurface(shape = CircleShape, color = scheme.surfaceContainerHigh)
            } else {
              Modifier
            }
          ),
        shapes = androidx.compose.material3.FilledTonalToggleButtonDefaults.shapesFor(
          androidx.compose.material3.FilledTonalToggleButtonDefaults.size
        ),
        colors = androidx.compose.material3.ToggleButtonDefaults.colors(
          containerColor = if (effectOn) Color.Transparent else scheme.surfaceContainerHigh,
          contentColor = scheme.onSurfaceVariant,
          checkedContainerColor = if (effectOn) {
            scheme.primary.copy(alpha = 0.35f)
          } else {
            scheme.primaryContainer
          },
          checkedContentColor = if (effectOn) scheme.onSurface else scheme.onPrimaryContainer
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
      ) {
        // The icon goes into the content slot (not the `icon` slot): the icon
        // slot always appends a spacer, which is what pushed the glyph off
        // centre before.
        Icon(
          imageVector = icon,
          contentDescription = label,
          modifier = Modifier.size(26.dp)
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = label,
        fontSize = 12.sp,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        lineHeight = 15.sp
      )
    }
    return
  }

  val buttonShape = CircleShape
  val resolvedActiveBg = activeBgColor
  val resolvedActiveIcon = activeIconColor
  val resolvedInactiveBg = Color(0xFF2C2C38).copy(alpha = 0.85f)
  val resolvedInactiveIcon = Color.White

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.width(96.dp)
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        // OpenUI Project Style: with the effect off this is exactly the old
        // solid circle; with Blur / Liquid Glass on the button becomes glass.
        .appSurface(
          shape = buttonShape,
          color = if (isActive) resolvedActiveBg else resolvedInactiveBg
        )
        .clickable { onClick() },
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isActive) resolvedActiveIcon else resolvedInactiveIcon,
        modifier = Modifier.size(28.dp)
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = label,
      fontSize = 12.sp,
      color = Color.White.copy(alpha = 0.85f),
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      lineHeight = 15.sp
    )
  }
}

@Composable
private fun AudioRouteItem(
  title: String,
  icon: ImageVector,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(if (isSelected) Color.White.copy(alpha = 0.1f) else Color.Transparent)
      .clickable { onClick() }
      .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (isSelected) DialerGreen else Color.White,
      modifier = Modifier.size(24.dp)
    )
    Spacer(modifier = Modifier.width(16.dp))
    Text(
      text = title,
      color = Color.White,
      fontSize = 16.sp,
      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
      modifier = Modifier.weight(1f)
    )
    if (isSelected) {
      Text(
        text = "✓",
        color = DialerGreen,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
private fun InCallDtmfDialpad(
  dtmfDigits: String,
  onDigitClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  // Material 3 Expressive draws the keypad from the Monet scheme; OpenUI keeps
  // its original dark night-blue card.
  val dtmIsM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
  val scheme = MaterialTheme.colorScheme
  val dtmfCardBg = if (dtmIsM3E) scheme.surfaceContainerHigh else Color(0xFF1E1E2A)
  val dtmfText = if (dtmIsM3E) scheme.onSurface else Color.White
  val dtmfMuted = if (dtmIsM3E) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.7f)
  val dtmfPlaceholder = if (dtmIsM3E) scheme.onSurfaceVariant.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.4f)
  val dtmfKeyBg = if (dtmIsM3E) scheme.surfaceContainerHighest else Color(0xFF2E2E3E)
  val dtmfKeyShape: androidx.compose.ui.graphics.Shape =
    if (dtmIsM3E) org.openui.phone.ui.theme.rememberAppContainerShape() else CircleShape

  var toneGen by remember {
    mutableStateOf<ToneGenerator?>(null)
  }

  LaunchedEffect(Unit) {
    try {
      toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    } catch (_: Exception) {}
  }

  fun playAudioTone(digit: String) {
    val tone = when (digit) {
      "0" -> ToneGenerator.TONE_DTMF_0
      "1" -> ToneGenerator.TONE_DTMF_1
      "2" -> ToneGenerator.TONE_DTMF_2
      "3" -> ToneGenerator.TONE_DTMF_3
      "4" -> ToneGenerator.TONE_DTMF_4
      "5" -> ToneGenerator.TONE_DTMF_5
      "6" -> ToneGenerator.TONE_DTMF_6
      "7" -> ToneGenerator.TONE_DTMF_7
      "8" -> ToneGenerator.TONE_DTMF_8
      "9" -> ToneGenerator.TONE_DTMF_9
      "*" -> ToneGenerator.TONE_DTMF_S
      "#" -> ToneGenerator.TONE_DTMF_P
      else -> ToneGenerator.TONE_PROP_BEEP
    }
    try {
      toneGen?.startTone(tone, 120)
    } catch (_: Exception) {}
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(12.dp)
      .then(
        if (org.openui.phone.ui.theme.isSurfaceEffectActive()) {
          Modifier.appSurface(shape = RoundedCornerShape(28.dp), color = dtmfCardBg)
        } else {
          Modifier
        }
      ),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (org.openui.phone.ui.theme.isSurfaceEffectActive()) {
        Color.Transparent
      } else {
        dtmfCardBg
      }
    )
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = stringResource(R.string.keypad),
          color = dtmfText,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold
        )

        TextButton(onClick = onDismiss) {
          Text(text = stringResource(R.string.hide), color = dtmfMuted, fontSize = 14.sp)
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = dtmfDigits.ifEmpty { "Наберите номер..." },
          color = if (dtmfDigits.isNotEmpty()) dtmfText else dtmfPlaceholder,
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      val buttons = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#")
      )

      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        buttons.forEach { row ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            row.forEach { digit ->
              Box(
                modifier = Modifier
                  .size(64.dp)
                  .clip(dtmfKeyShape)
                  .background(dtmfKeyBg)
                  .clickable {
                    playAudioTone(digit)
                    onDigitClick(digit)
                  },
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = digit,
                  color = dtmfText,
                  fontSize = 24.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ContactDetailsDialog(
  name: String,
  number: String,
  phoneType: String,
  photoBitmap: androidx.compose.ui.graphics.ImageBitmap?,
  onDismiss: () -> Unit
) {
  val dialogIsM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
  val scheme = MaterialTheme.colorScheme
  val dialogBg = if (dialogIsM3E) scheme.surfaceContainerHigh else Color(0xFF222232)
  val dialogText = if (dialogIsM3E) scheme.onSurface else Color.White
  val dialogMuted = if (dialogIsM3E) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.7f)
  val dialogAvatarBg = if (dialogIsM3E) scheme.surfaceContainerHighest else Color(0xFF3E3E52)
  val dialogAvatarShape: androidx.compose.ui.graphics.Shape =
    if (dialogIsM3E) org.openui.phone.ui.theme.rememberAppContainerShape() else CircleShape

  Card(
    modifier = Modifier
      .fillMaxWidth(0.85f)
      .padding(16.dp),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = dialogBg)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      if (photoBitmap != null) {
        Image(
          bitmap = photoBitmap,
          contentDescription = null,
          modifier = Modifier
            .size(80.dp)
            .clip(dialogAvatarShape),
          contentScale = ContentScale.Crop
        )
      } else {
        Box(
          modifier = Modifier
            .size(80.dp)
            .clip(dialogAvatarShape)
            .background(dialogAvatarBg),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = null,
            tint = dialogText,
            modifier = Modifier.size(44.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = name,
        color = dialogText,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = "$phoneType $number",
        color = dialogMuted,
        fontSize = 14.sp,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(24.dp))

      TextButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = stringResource(R.string.close),
          color = if (dialogIsM3E) scheme.primary else Color.White,
          fontSize = 16.sp
        )
      }
    }
  }
}

/**
 * Colour palette of the In-Call screen.
 *
 * For Material 3 Expressive every colour comes from the active [ColorScheme],
 * so with Monet enabled the whole call screen (including the End Call button
 * and the ringing Answer / Decline buttons) follows the wallpaper palette.
 * OpenUI Project Style keeps its original fixed colours.
 */
private data class CallPalette(
  val text: Color,
  val textSoft: Color,
  val textMuted: Color,
  val textFaint: Color,
  val scrim: Color,
  val chipBg: Color,
  val avatarBg: Color,
  val background: Color,
  val gradientColors: List<Color>,
  val endCallContainer: Color,
  val endCallContent: Color,
  val answerContainer: Color,
  val answerContent: Color,
  val declineContainer: Color,
  val declineContent: Color,
  val sheetContainer: Color
) {
  fun gradient(wallpaperActive: Boolean): Brush = Brush.verticalGradient(
    colors = gradientColors.mapIndexed { index, color ->
      color.copy(alpha = if (wallpaperActive) 0.72f + index * 0.08f else 1f)
    }
  )
}

@Composable
private fun rememberCallPalette(isM3E: Boolean): CallPalette {
  val scheme = MaterialTheme.colorScheme
  return if (isM3E) {
    CallPalette(
      text = scheme.onSurface,
      textSoft = scheme.onSurface.copy(alpha = 0.92f),
      textMuted = scheme.onSurfaceVariant,
      textFaint = scheme.onSurfaceVariant.copy(alpha = 0.9f),
      scrim = scheme.surface.copy(alpha = 0.72f),
      chipBg = scheme.surfaceContainerHighest,
      avatarBg = scheme.surfaceContainerHigh,
      background = scheme.surface,
      gradientColors = listOf(
        scheme.surfaceContainerHighest,
        scheme.surfaceContainer,
        scheme.surface
      ),
      endCallContainer = scheme.error,
      endCallContent = scheme.onError,
      answerContainer = scheme.primary,
      answerContent = scheme.onPrimary,
      declineContainer = scheme.errorContainer,
      declineContent = scheme.onErrorContainer,
      sheetContainer = scheme.surfaceContainerHigh
    )
  } else {
    CallPalette(
      text = Color.White,
      textSoft = Color.White.copy(alpha = 0.9f),
      textMuted = Color.White.copy(alpha = 0.7f),
      textFaint = Color.White.copy(alpha = 0.85f),
      scrim = Color.Black.copy(alpha = 0.65f),
      chipBg = Color.White.copy(alpha = 0.15f),
      avatarBg = Color.White.copy(alpha = 0.12f),
      background = Color(0xFF14141E),
      gradientColors = listOf(Color(0xFF242238), Color(0xFF181824), Color(0xFF12121A)),
      endCallContainer = DialerRed,
      endCallContent = Color.White,
      answerContainer = DialerGreen,
      answerContent = Color.White,
      declineContainer = DialerRed,
      declineContent = Color.White,
      sheetContainer = Color(0xFF1F1F2C)
    )
  }
}

