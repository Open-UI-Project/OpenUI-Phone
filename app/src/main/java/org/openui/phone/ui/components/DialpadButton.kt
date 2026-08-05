package org.openui.phone.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openui.phone.model.DialpadButtonData

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialpadButton(
  item: DialpadButtonData,
  onClick: (String) -> Unit,
  onLongClick: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.88f else 1.0f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessLow
    ),
    label = "button_press_scale"
  )

  Box(
    modifier = modifier
      .size(width = 96.dp, height = 66.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(CircleShape)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onBackground),
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick(item.digit)
        },
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          if (onLongClick != null) {
            onLongClick(item.digit)
          } else {
            onClick(item.digit)
          }
        }
      )
      .testTag("dialpad_button_${item.digit}"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Text(
        text = item.digit,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 38.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 40.sp
      )

      when {
        item.isVoicemail -> {
          VoicemailIcon(
            modifier = Modifier
              .padding(top = 3.dp)
              .height(10.dp)
          )
        }
        item.symbol.isNotEmpty() -> {
          Text(
            text = item.symbol,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 1.dp)
          )
        }
        item.latinT9.isNotEmpty() -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 1.dp)
          ) {
            Text(
              text = item.latinT9,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 10.sp,
              fontWeight = FontWeight.Normal,
              letterSpacing = 0.5.sp,
              lineHeight = 11.sp,
              textAlign = TextAlign.Center
            )
            Text(
              text = item.cyrillicT9,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 10.sp,
              fontWeight = FontWeight.Normal,
              letterSpacing = 0.3.sp,
              lineHeight = 11.sp,
              textAlign = TextAlign.Center
            )
          }
        }
        else -> {
          Box(modifier = Modifier.height(14.dp))
        }
      }
    }
  }
}

@Composable
private fun VoicemailIcon(modifier: Modifier = Modifier) {
  val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
  Canvas(modifier = modifier.size(width = 18.dp, height = 8.dp)) {
    val radius = size.height / 2f
    val strokeWidth = 1.2.dp.toPx()

    drawCircle(
      color = iconColor,
      radius = radius - strokeWidth / 2f,
      center = Offset(radius, radius),
      style = Stroke(width = strokeWidth)
    )

    drawCircle(
      color = iconColor,
      radius = radius - strokeWidth / 2f,
      center = Offset(size.width - radius, radius),
      style = Stroke(width = strokeWidth)
    )

    drawLine(
      color = iconColor,
      start = Offset(radius, size.height - strokeWidth / 2f),
      end = Offset(size.width - radius, size.height - strokeWidth / 2f),
      strokeWidth = strokeWidth
    )
  }
}
