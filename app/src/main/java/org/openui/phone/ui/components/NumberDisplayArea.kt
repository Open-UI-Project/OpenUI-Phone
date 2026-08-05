package org.openui.phone.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NumberDisplayArea(
  number: String,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 70.dp, max = 100.dp)
      .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = number,
      color = MaterialTheme.colorScheme.onBackground,
      fontSize = when {
        number.length > 18 -> 28.sp
        number.length > 12 -> 34.sp
        else -> 44.sp
      },
      fontWeight = FontWeight.Normal,
      letterSpacing = 1.8.sp,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .padding(horizontal = 8.dp)
        .testTag("dialer_number_display")
    )
  }
}
