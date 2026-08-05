package org.openui.phone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openui.phone.model.DialerTab
import androidx.compose.ui.draw.shadow

@Composable
fun IslandNavigationBar(
  selectedTab: DialerTab,
  onTabSelected: (DialerTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val isDark = isSystemInDarkTheme()
  val islandBg = if (isDark) Color(0xF025252A) else Color(0xF0F0F0F5)
  val shape = RoundedCornerShape(30.dp)

  Box(
    modifier = modifier
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(bottom = 12.dp),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .shadow(elevation = 12.dp, shape = shape, clip = false)
        .widthIn(min = 250.dp, max = 280.dp)
        .height(58.dp)
        .clip(shape)
        .background(color = islandBg)
        .padding(horizontal = 6.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically
    ) {
      IslandTabItem(
        title = stringResource(id = DialerTab.DIALPAD.titleRes),
        icon = Icons.Rounded.Dialpad,
        isSelected = selectedTab == DialerTab.DIALPAD,
        onClick = { onTabSelected(DialerTab.DIALPAD) },
        modifier = Modifier.weight(1f)
      )

      IslandTabItem(
        title = stringResource(id = DialerTab.RECENTS.titleRes),
        icon = Icons.Rounded.Call,
        isSelected = selectedTab == DialerTab.RECENTS,
        onClick = { onTabSelected(DialerTab.RECENTS) },
        modifier = Modifier.weight(1f)
      )

      IslandTabItem(
        title = stringResource(id = DialerTab.CONTACTS.titleRes),
        icon = Icons.Rounded.Person,
        isSelected = selectedTab == DialerTab.CONTACTS,
        onClick = { onTabSelected(DialerTab.CONTACTS) },
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun IslandTabItem(
  title: String,
  icon: ImageVector,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val isDark = isSystemInDarkTheme()
  val interactionSource = remember { MutableInteractionSource() }

  val pillColor by animateColorAsState(
    targetValue = when {
      isSelected && isDark -> Color(0xFF42424A)
      isSelected && !isDark -> Color(0xFFDCDCE2)
      else -> Color.Transparent
    },
    label = "island_pill_color"
  )

  val contentColor by animateColorAsState(
    targetValue = when {
      isSelected && isDark -> Color.White
      isSelected && !isDark -> Color.Black
      isDark -> Color(0xFF9E9E9E)
      else -> Color(0xFF6E6E6E)
    },
    label = "island_content_color"
  )

  Box(
    modifier = modifier
      .height(50.dp)
      .clip(RoundedCornerShape(25.dp))
      .background(color = pillColor)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
      )
      .testTag("island_tab_${title}"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = contentColor,
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = title,
        color = contentColor,
        fontSize = 11.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        lineHeight = 13.sp
      )
    }
  }
}
