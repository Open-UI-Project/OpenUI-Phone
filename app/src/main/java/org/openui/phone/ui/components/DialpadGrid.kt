package org.openui.phone.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.openui.phone.model.DialpadButtonData

@Composable
fun DialpadGrid(
  onDigitClick: (String) -> Unit,
  onDigitLongClick: (digit: String, symbol: String) -> Unit,
  modifier: Modifier = Modifier,
  gridItems: List<DialpadButtonData> = DialpadButtonData.defaultGrid
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    gridItems.chunked(3).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        rowItems.forEach { item ->
          DialpadButton(
            item = item,
            onClick = { digit -> onDigitClick(digit) },
            onLongClick = { digit -> onDigitLongClick(digit, item.symbol) }
          )
        }
      }
    }
  }
}
