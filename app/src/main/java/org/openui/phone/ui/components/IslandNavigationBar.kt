package org.openui.phone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openui.phone.model.DialerTab
import org.openui.phone.ui.theme.appSurface
import org.openui.phone.ui.theme.AppSurfaceEffect
import org.openui.phone.ui.theme.appSurfaceEffect
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.ui.theme.ThemeManager

@Composable
fun IslandNavigationBar(
  selectedTab: DialerTab,
  onTabSelected: (DialerTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val themeMode = LocalAppThemeMode.current
  val pillNavEnabled by ThemeManager.pillNavEnabled.collectAsState()
  if (themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE) {
    M3ExpressiveFloatingPillBar(
      selectedTab = selectedTab,
      onTabSelected = onTabSelected,
      compact = pillNavEnabled,
      modifier = modifier
    )
  } else {
    OpenUiIslandNavigationBar(
      selectedTab = selectedTab,
      onTabSelected = onTabSelected,
      modifier = modifier
    )
  }
}

/**
 * Material 3 Expressive bottom navigation.
 *
 * @param compact when false the stock Material 3 [NavigationBar] is used
 * (default, switch "Плавающая панель" is off); when true the elongated
 * floating capsule dock is drawn instead.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun M3ExpressiveFloatingPillBar(
  selectedTab: DialerTab,
  onTabSelected: (DialerTab) -> Unit,
  compact: Boolean,
  modifier: Modifier = Modifier
) {
  if (!compact) {
    M3ExpressiveNavigationBar(
      selectedTab = selectedTab,
      onTabSelected = onTabSelected,
      modifier = modifier
    )
    return
  }

  val view = androidx.compose.ui.platform.LocalView.current
  val tabs = listOf(DialerTab.DIALPAD, DialerTab.RECENTS, DialerTab.CONTACTS)
  val shape = RoundedCornerShape(36.dp)

  Box(
    modifier = modifier
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(bottom = 12.dp)
      .fillMaxWidth(),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp)
        .shadow(elevation = 10.dp, shape = shape, clip = false)
        .height(66.dp)
        .appSurface(
          shape = shape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
        )
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEach { tab ->
        val isSelected = selectedTab == tab
        val icon = when (tab) {
          DialerTab.DIALPAD -> Icons.Rounded.Dialpad
          DialerTab.RECENTS -> Icons.Rounded.Call
          DialerTab.CONTACTS -> Icons.Rounded.Person
        }
        val title = stringResource(id = tab.titleRes)
        val contentColor = if (isSelected) {
          MaterialTheme.colorScheme.onSecondaryContainer
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        }

        Row(
          modifier = Modifier
            .weight(1f)
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(
              if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
            )
            .clickable {
              view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
              onTabSelected(tab)
            }
            .testTag("m3e_pill_tab_$title"),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(
            text = title,
            color = contentColor,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false
          )
        }
      }
    }
  }
}

@Composable
private fun M3ExpressiveNavigationBar(
  selectedTab: DialerTab,
  onTabSelected: (DialerTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val view = androidx.compose.ui.platform.LocalView.current
  val tabs = listOf(DialerTab.DIALPAD, DialerTab.RECENTS, DialerTab.CONTACTS)

  val effect = org.openui.phone.ui.theme.rememberAppSurfaceEffect()
  NavigationBar(
    modifier = modifier
      .then(
        if (effect == org.openui.phone.ui.theme.AppSurfaceEffect.NONE) {
          Modifier
        } else {
          Modifier.appSurface(
            shape = androidx.compose.ui.graphics.RectangleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
          )
        }
      ),
    containerColor = if (effect == org.openui.phone.ui.theme.AppSurfaceEffect.NONE) {
      MaterialTheme.colorScheme.surfaceContainer
    } else {
      Color.Transparent
    },
    tonalElevation = if (effect == org.openui.phone.ui.theme.AppSurfaceEffect.NONE) 4.dp else 0.dp
  ) {
    tabs.forEach { tab ->
      val isSelected = selectedTab == tab
      val icon = when (tab) {
        DialerTab.DIALPAD -> Icons.Rounded.Dialpad
        DialerTab.RECENTS -> Icons.Rounded.Call
        DialerTab.CONTACTS -> Icons.Rounded.Person
      }
      val title = stringResource(id = tab.titleRes)

      NavigationBarItem(
        selected = isSelected,
        onClick = {
          view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
          onTabSelected(tab)
        },
        icon = {
          Icon(
            imageVector = icon,
            contentDescription = title,
            modifier = Modifier.size(24.dp)
          )
        },
        label = {
          Text(
            text = title,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp
          )
        },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
          selectedTextColor = MaterialTheme.colorScheme.onSurface,
          indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
          unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
          unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = Modifier.testTag("m3e_tab_${title}")
      )
    }
  }
}

@Composable
private fun OpenUiIslandNavigationBar(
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
        .appSurface(shape = shape, color = islandBg, edge = Color(0x33FFFFFF))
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
  val view = androidx.compose.ui.platform.LocalView.current
  val isDark = isSystemInDarkTheme()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.93f else 1.0f,
    animationSpec = spring(
      dampingRatio = 0.8f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "tab_item_scale"
  )

  val pillColor by animateColorAsState(
    targetValue = when {
      isSelected && isDark -> Color(0xFF42424A)
      isSelected && !isDark -> Color(0xFFDCDCE2)
      else -> Color.Transparent
    },
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "island_pill_color"
  )

  val contentColor by animateColorAsState(
    targetValue = when {
      isSelected && isDark -> Color.White
      isSelected && !isDark -> Color.Black
      isDark -> Color(0xFF9E9E9E)
      else -> Color(0xFF6E6E6E)
    },
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "island_content_color"
  )

  Box(
    modifier = modifier
      .height(50.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(25.dp))
      .background(color = pillColor)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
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
        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        lineHeight = 12.sp
      )
    }
  }
}
