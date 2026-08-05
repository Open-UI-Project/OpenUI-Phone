package org.openui.phone.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.telecom.Call
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openui.phone.R
import org.openui.phone.service.ActiveCallState
import org.openui.phone.service.InCallManager
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.DialerRed
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Top Floating Banner (Samsung One UI Pop-up Call Card)
 * Shows at the top of the screen when an incoming or active call is minimized.
 */
@Composable
fun FloatingCallBanner(
  callState: ActiveCallState,
  onExpandFullScreen: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isDark = isSystemInDarkTheme()
  val context = LocalContext.current
  val isIncoming = callState.state == Call.STATE_RINGING

  val cardBg = if (isDark) Color(0xFF1E1E28) else Color(0xFFFFFFFF)
  val textMuted = if (isDark) Color(0xFFA0A0AA) else Color(0xFF6E6E73)

  val formattedDuration = remember(callState.durationSeconds) {
    val mins = callState.durationSeconds / 60
    val secs = callState.durationSeconds % 60
    String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
  }

  Card(
    modifier = modifier
      .fillMaxWidth(0.94f)
      .shadow(elevation = 16.dp, shape = RoundedCornerShape(26.dp))
      .clip(RoundedCornerShape(26.dp))
      .clickable { onExpandFullScreen() }
      .testTag("floating_call_banner"),
    shape = RoundedCornerShape(26.dp),
    colors = CardDefaults.cardColors(containerColor = cardBg)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Avatar
      Box(
        modifier = Modifier
          .size(46.dp)
          .clip(CircleShape)
          .background(
            if (isIncoming) DialerGreen else Color(0xFF2979FF)
          ),
        contentAlignment = Alignment.Center
      ) {
        val initial = callState.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
        Text(
          text = initial,
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      // Name & Subtitle
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = callState.name.ifEmpty { callState.number },
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
          text = if (isIncoming) {
            stringResource(R.string.incoming_call) + " • " + callState.number
          } else {
            "$formattedDuration • ${callState.number}"
          },
          fontSize = 12.sp,
          color = textMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      // Action Buttons
      if (isIncoming) {
        // Decline Button
        Box(
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(DialerRed)
            .clickable { InCallManager.rejectCall() },
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.CallEnd,
            contentDescription = stringResource(R.string.end_call),
            tint = Color.White,
            modifier = Modifier.size(20.dp)
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Answer Button
        Box(
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(DialerGreen)
            .clickable { InCallManager.answerCall() },
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = stringResource(R.string.call),
            tint = Color.White,
            modifier = Modifier.size(20.dp)
          )
        }
      } else {
        // Active Call Quick Actions: Mute, Speaker, End
        IconButton(
          onClick = { InCallManager.toggleMute() },
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (callState.isMuted) Color.White else Color.Transparent)
        ) {
          Icon(
            imageVector = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = null,
            tint = if (callState.isMuted) Color.Black else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = { InCallManager.toggleSpeaker() },
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (callState.isSpeakerOn) Color.White else Color.Transparent)
        ) {
          Icon(
            imageVector = if (callState.isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
            contentDescription = null,
            tint = if (callState.isSpeakerOn) Color.Black else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = { InCallManager.endCall() },
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(DialerRed)
        ) {
          Icon(
            imageVector = Icons.Rounded.CallEnd,
            contentDescription = stringResource(R.string.end_call),
            tint = Color.White,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }
  }
}

/**
 * Full-Screen Incoming Call View (Samsung One UI Style with Swipe to Answer / Reject)
 */
@Composable
fun IncomingCallFullScreen(
  callState: ActiveCallState,
  onMinimizeToBanner: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current

  val photoBitmap = remember(callState.photoUri) {
    if (!callState.photoUri.isNullOrEmpty()) {
      try {
        val stream = context.contentResolver.openInputStream(Uri.parse(callState.photoUri))
        BitmapFactory.decodeStream(stream)?.asImageBitmap()
      } catch (_: Exception) {
        null
      }
    } else null
  }

  // Pulsing animation for call handles
  val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 1.0f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(1000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulse_scale"
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF101018))
      .testTag("incoming_call_fullscreen")
  ) {
    // Ambient background
    if (photoBitmap != null) {
      Image(
        bitmap = photoBitmap,
        contentDescription = null,
        modifier = Modifier
          .fillMaxSize()
          .blur(50.dp),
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
                Color(0xFF1E2238),
                Color(0xFF141624),
                Color(0xFF0C0D14)
              )
            )
          )
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top bar: Minimize button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
      ) {
        IconButton(
          onClick = onMinimizeToBanner,
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Minimize to pop-up banner",
            tint = Color.White,
            modifier = Modifier.size(28.dp)
          )
        }
      }

      // Middle: Caller Details
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 20.dp)
      ) {
        // Caller Avatar/Photo
        if (photoBitmap != null) {
          Image(
            bitmap = photoBitmap,
            contentDescription = null,
            modifier = Modifier
              .size(110.dp)
              .clip(CircleShape),
            contentScale = ContentScale.Crop
          )
        } else {
          Box(
            modifier = Modifier
              .size(110.dp)
              .clip(CircleShape)
              .background(Color(0xFF2B3352)),
            contentAlignment = Alignment.Center
          ) {
            val initial = callState.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
            Text(
              text = initial,
              color = Color.White,
              fontSize = 44.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
          text = callState.name.ifEmpty { callState.number },
          fontSize = 32.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "${callState.phoneType} ${callState.number}",
          fontSize = 16.sp,
          color = Color.White.copy(alpha = 0.75f),
          textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = stringResource(R.string.incoming_call),
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = DialerGreen,
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DialerGreen.copy(alpha = 0.18f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
        )
      }

      // Bottom: Samsung One UI Answer & Reject Draggable / Tap Handles
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(bottom = 32.dp)
      ) {
        Text(
          text = "Свайпните или нажмите для ответа",
          color = Color.White.copy(alpha = 0.6f),
          fontSize = 13.sp,
          modifier = Modifier.padding(bottom = 28.dp)
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Left Handle: DECLINE (Red)
          SwipeOrTapCallHandle(
            icon = Icons.Rounded.CallEnd,
            label = "Сбросить",
            color = DialerRed,
            pulseScale = pulseScale,
            onTrigger = { InCallManager.rejectCall() }
          )

          // Right Handle: ANSWER (Green)
          SwipeOrTapCallHandle(
            icon = Icons.Rounded.Call,
            label = "Ответить",
            color = DialerGreen,
            pulseScale = pulseScale,
            onTrigger = { InCallManager.answerCall() }
          )
        }
      }
    }
  }
}

@Composable
private fun SwipeOrTapCallHandle(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  color: Color,
  pulseScale: Float,
  onTrigger: () -> Unit
) {
  var offsetX by remember { mutableFloatStateOf(0f) }
  val maxDragThreshold = 120f

  val draggableState = rememberDraggableState { delta ->
    offsetX = (offsetX + delta).coerceIn(-maxDragThreshold, maxDragThreshold)
    if (kotlin.math.abs(offsetX) >= maxDragThreshold) {
      onTrigger()
    }
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(contentAlignment = Alignment.Center) {
      // Outer pulse ring
      Box(
        modifier = Modifier
          .size(80.dp)
          .scale(pulseScale)
          .clip(CircleShape)
          .background(color.copy(alpha = 0.25f))
      )

      // Main handle button
      Box(
        modifier = Modifier
          .offset { IntOffset(offsetX.roundToInt(), 0) }
          .size(68.dp)
          .clip(CircleShape)
          .background(color)
          .draggable(
            state = draggableState,
            orientation = Orientation.Horizontal,
            onDragStopped = { offsetX = 0f }
          )
          .clickable { onTrigger() },
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = Color.White,
          modifier = Modifier.size(32.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
      text = label,
      color = Color.White,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold
    )
  }
}
