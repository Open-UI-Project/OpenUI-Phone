package org.openui.phone.ui.screen

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.zIndex
import org.openui.phone.R
import org.openui.phone.service.InCallManager
import org.openui.phone.ui.components.FloatingCallBanner
import org.openui.phone.ui.components.IncomingCallFullScreen
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.DialerRed
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveCallScreen(
  isMinimized: Boolean = false,
  onMinimizeChange: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val activeCall by InCallManager.activeCall.collectAsState()
  val context = LocalContext.current

  if (activeCall == null) return

  val call = activeCall!!

  BackHandler(enabled = !isMinimized) {
    onMinimizeChange(true)
  }

  // Handle Incoming Call State
  if (call.state == Call.STATE_RINGING) {
    if (isMinimized) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(top = 8.dp)
          .zIndex(999f),
        contentAlignment = Alignment.TopCenter
      ) {
        FloatingCallBanner(
          callState = call,
          onExpandFullScreen = { onMinimizeChange(false) }
        )
      }
    } else {
      IncomingCallFullScreen(
        callState = call,
        onMinimizeToBanner = { onMinimizeChange(true) },
        modifier = modifier.zIndex(999f)
      )
    }
    return
  }

  // Handle Active / Outgoing Call Minimized Banner
  if (isMinimized) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(top = 8.dp)
        .zIndex(999f),
      contentAlignment = Alignment.TopCenter
    ) {
      FloatingCallBanner(
        callState = call,
        onExpandFullScreen = { onMinimizeChange(false) }
      )
    }
    return
  }

  // Full Screen Active / Outgoing Call Screen
  var showDtmfDialpad by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showContactDetailsDialog by remember { mutableStateOf(false) }
  var showAudioRoutePicker by remember { mutableStateOf(false) }

  // Load contact photo bitmap if available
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

  val callingText = stringResource(R.string.calling)
  val callEndedText = stringResource(R.string.call_ended)

  val formattedDuration = remember(call.durationSeconds, call.state, callingText, callEndedText) {
    when (call.state) {
      Call.STATE_DIALING, Call.STATE_CONNECTING -> "HD+ $callingText"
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
      else -> callEndedText
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF14141E))
      .zIndex(999f)
      .testTag("active_call_screen")
  ) {
    // Atmospheric background gradient / photo blur
    if (photoBitmap != null) {
      Image(
        bitmap = photoBitmap,
        contentDescription = null,
        modifier = Modifier
          .fillMaxSize()
          .blur(40.dp),
        contentScale = ContentScale.Crop
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.65f))
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color(0xFF242238),
                Color(0xFF181824),
                Color(0xFF12121A)
              )
            )
          )
      )
    }

    // Main Column Layout
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top bar: Minimize button & Status
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = { onMinimizeChange(true) },
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Minimize call to pop-up banner",
            tint = Color.White,
            modifier = Modifier.size(28.dp)
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "HD+",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(Color.White.copy(alpha = 0.15f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = formattedDuration,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
          )
        }

        // Balance spacer
        Spacer(modifier = Modifier.width(44.dp))
      }

      // Contact Details Section
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 16.dp)
      ) {
        // Large Contact Name
        Text(
          text = call.name.ifEmpty { call.number },
          fontSize = 32.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Subtitle line (Phone type & number)
        Text(
          text = "${call.phoneType} ${call.number}",
          fontSize = 15.sp,
          color = Color.White.copy(alpha = 0.7f),
          textAlign = TextAlign.Center
        )
      }

      Spacer(modifier = Modifier.weight(1f))

      // Control Buttons Grid (2 rows x 3 columns)
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
      ) {
        // Row 1
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          CallGridButton(
            icon = Icons.Rounded.Add,
            label = stringResource(R.string.add_call),
            isActive = false,
            onClick = { }
          )

          CallGridButton(
            icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            label = if (call.isMuted) stringResource(R.string.mic_on) else stringResource(R.string.mic_off),
            isActive = call.isMuted,
            activeBgColor = Color.White,
            activeIconColor = Color.Black,
            onClick = { InCallManager.toggleMute() }
          )

          val speakerLabel = stringResource(R.string.speaker)
          CallGridButton(
            icon = if (call.isBluetoothConnected) Icons.Rounded.Bluetooth else Icons.Rounded.Headset,
            label = if (call.isBluetoothConnected) {
              val name = call.bluetoothDeviceName ?: "Bluetooth"
              if (name.length > 12) name.take(10) + "..." else "$name >"
            } else "$speakerLabel >",
            isActive = call.isBluetoothConnected,
            activeBgColor = Color(0xFF1B8A44),
            activeIconColor = Color.White,
            onClick = { showAudioRoutePicker = true }
          )
        }

        // Row 2
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          CallGridButton(
            icon = if (call.isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
            label = stringResource(R.string.speaker),
            isActive = call.isSpeakerOn,
            activeBgColor = Color.White,
            activeIconColor = Color.Black,
            onClick = { InCallManager.toggleSpeaker() }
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

      // Bottom Red End Call Button
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(DialerRed)
          .clickable { InCallManager.endCall() }
          .testTag("end_call_button"),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.CallEnd,
          contentDescription = stringResource(R.string.end_call),
          tint = Color.White,
          modifier = Modifier.size(36.dp)
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }

    // In-Call DTMF Dialpad Modal Overlay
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

    // Options Bottom Sheet
    if (showMoreMenu) {
      ModalBottomSheet(
        onDismissRequest = { showMoreMenu = false },
        containerColor = Color(0xFF1F1F2C)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
        ) {
          Text(
            text = stringResource(R.string.call_options),
            color = Color.White,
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
              tint = Color.White,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = stringResource(R.string.view_contact),
              color = Color.White,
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
                try {
                  val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:${call.number}")
                  }
                  context.startActivity(intent)
                } catch (_: Exception) {}
              }
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Rounded.Send,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = stringResource(R.string.send_message),
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium
            )
          }

          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }

    // Audio Route Picker Sheet
    if (showAudioRoutePicker) {
      ModalBottomSheet(
        onDismissRequest = { showAudioRoutePicker = false },
        containerColor = Color(0xFF1F1F2C)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
        ) {
          Text(
            text = stringResource(R.string.audio_source),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
          )

          AudioRouteItem(
            title = stringResource(R.string.earpiece),
            icon = Icons.Rounded.Headset,
            isSelected = !call.isSpeakerOn && !call.isBluetoothConnected,
            onClick = {
              InCallManager.setAudioRoute(CallAudioState.ROUTE_WIRED_OR_EARPIECE)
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

          if (call.bluetoothDeviceName != null || call.isBluetoothConnected) {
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

          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }

    // Contact Details Dialog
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

@Composable
private fun CallGridButton(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeBgColor: Color = Color.White,
  activeIconColor: Color = Color.Black,
  onClick: () -> Unit
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.width(96.dp)
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(if (isActive) activeBgColor else Color(0xFF2C2C38).copy(alpha = 0.85f))
        .clickable { onClick() },
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isActive) activeIconColor else Color.White,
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
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(12.dp),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E2A))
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
          color = Color.White,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold
        )

        TextButton(onClick = onDismiss) {
          Text(text = stringResource(R.string.hide), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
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
          text = dtmfDigits,
          color = Color.White,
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
                  .clip(CircleShape)
                  .background(Color(0xFF2E2E3E))
                  .clickable { onDigitClick(digit) },
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = digit,
                  color = Color.White,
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
  Card(
    modifier = Modifier
      .fillMaxWidth(0.85f)
      .padding(16.dp),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFF222232))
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
            .clip(CircleShape),
          contentScale = ContentScale.Crop
        )
      } else {
        Box(
          modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(Color(0xFF3E3E52)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(44.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = name,
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = "$phoneType $number",
        color = Color.White.copy(alpha = 0.7f),
        fontSize = 14.sp,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(24.dp))

      TextButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(text = stringResource(R.string.close), color = Color.White, fontSize = 16.sp)
      }
    }
  }
}
