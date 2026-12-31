package org.openui.phone.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Characters a dialed number may contain. */
private fun sanitizeDialedNumber(raw: String): String =
  raw.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }.take(30)

@Composable
fun NumberDisplayArea(
  number: String,
  onNumberChange: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val targetFontSize = when {
    number.length > 20 -> 24f
    number.length > 15 -> 28f
    number.length > 10 -> 34f
    else -> 42f
  }

  val animatedFontSize by animateFloatAsState(
    targetValue = targetFontSize,
    animationSpec = spring(stiffness = 600f),
    label = "font_size_anim"
  )

  // Local editing state so the field behaves like a real text field (system
  // selection menu with Copy / Paste / Select all), while the dialpad keeps
  // feeding digits through the view model.
  var fieldValue by remember { mutableStateOf(TextFieldValue(number, TextRange(number.length))) }
  var lastKnownNumber by remember { mutableStateOf(number) }
  var isFocused by remember { mutableStateOf(false) }
  val keyboardController = LocalSoftwareKeyboardController.current

  LaunchedEffect(number) {
    if (number != lastKnownNumber) {
      lastKnownNumber = number
      fieldValue = TextFieldValue(number, TextRange(number.length))
    }
  }

  // The dialpad is the input method here, so the soft keyboard stays hidden
  // while long-press still opens the native selection toolbar.
  LaunchedEffect(isFocused) {
    if (isFocused) keyboardController?.hide()
  }

  val textColor = MaterialTheme.colorScheme.onBackground

  Box(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 70.dp, max = 95.dp)
      .padding(horizontal = 20.dp),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp)
    ) {
      BasicTextField(
        value = fieldValue,
        onValueChange = { newValue ->
          val sanitized = sanitizeDialedNumber(newValue.text)
          val cursor = newValue.selection.end.coerceIn(0, sanitized.length)
          fieldValue = TextFieldValue(sanitized, TextRange(cursor))
          lastKnownNumber = sanitized
          onNumberChange?.invoke(sanitized)
        },
        singleLine = true,
        textStyle = TextStyle(
          color = textColor,
          fontSize = animatedFontSize.sp,
          fontWeight = FontWeight.Normal,
          letterSpacing = 1.5.sp,
          textAlign = TextAlign.Center
        ),
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Phone,
          showKeyboardOnFocus = false
        ),
        // The caret is drawn by the text field itself, so it always sits right
        // after the digits (and never drifts to the edge of the row).
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
          .weight(1f, fill = false)
          .onFocusChanged { isFocused = it.isFocused }
          .testTag("dialer_number_display"),
        decorationBox = { innerTextField ->
          Box(contentAlignment = Alignment.Center) {
            innerTextField()
          }
        }
      )
    }
  }
}
