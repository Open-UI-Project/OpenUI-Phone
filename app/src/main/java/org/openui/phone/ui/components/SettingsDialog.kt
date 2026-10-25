package org.openui.phone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.openui.phone.R
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.ThemeManager

@Composable
fun SettingsDialog(
  onDismiss: () -> Unit,
  onRequestDefaultDialer: () -> Unit
) {
  val context = LocalContext.current
  val currentThemeMode by ThemeManager.themeMode.collectAsState()
  val isDark = isSystemInDarkTheme()

  val isM3E = currentThemeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE
  val dialogBg = if (isM3E) MaterialTheme.colorScheme.surface else if (isDark) Color(0xFF1E1E28) else Color(0xFFF7F7FA)
  val cardBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else if (isDark) Color(0xFF282836) else Color(0xFFFFFFFF)
  val textMuted = if (isM3E) MaterialTheme.colorScheme.onSurfaceVariant else if (isDark) Color(0xFFAAAAAA) else Color(0xFF777777)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = dialogBg,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp)
        .testTag("settings_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(24.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp)
            )
          }

          Spacer(modifier = Modifier.width(14.dp))

          Text(
            text = "Настройки",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Theme Section Header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(bottom = 8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Выбор темы оформления",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
          )
        }

        // Theme 1: OpenUI Project Style (Default)
        ThemeOptionCard(
          title = AppThemeMode.OPEN_UI.title,
          subtitle = AppThemeMode.OPEN_UI.subtitle,
          badge = "По умолчанию",
          isSelected = currentThemeMode == AppThemeMode.OPEN_UI,
          activeColor = DialerGreen,
          cardBg = cardBg,
          textMuted = textMuted,
          onClick = {
            ThemeManager.setThemeMode(context, AppThemeMode.OPEN_UI)
          }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Theme 2: Material 3 Expressive
        ThemeOptionCard(
          title = AppThemeMode.MATERIAL_3_EXPRESSIVE.title,
          subtitle = AppThemeMode.MATERIAL_3_EXPRESSIVE.subtitle,
          badge = "Google M3E",
          isSelected = currentThemeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE,
          activeColor = Color(0xFFA88BFF),
          cardBg = cardBg,
          textMuted = textMuted,
          onClick = {
            ThemeManager.setThemeMode(context, AppThemeMode.MATERIAL_3_EXPRESSIVE)
          }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Default Dialer Action
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = cardBg),
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = {
              onDismiss()
              onRequestDefaultDialer()
            })
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(DialerGreen.copy(alpha = 0.15f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Phone,
                contentDescription = null,
                tint = DialerGreen,
                modifier = Modifier.size(20.dp)
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.menu_set_default),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Назначить основным приложением",
                fontSize = 12.sp,
                color = textMuted
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(onClick = onDismiss) {
            Text(
              text = "Готово",
              color = MaterialTheme.colorScheme.primary,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ThemeOptionCard(
  title: String,
  subtitle: String,
  badge: String,
  isSelected: Boolean,
  activeColor: Color,
  cardBg: Color,
  textMuted: Color,
  onClick: () -> Unit
) {
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) activeColor else Color.Transparent,
    label = "theme_border"
  )

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = cardBg),
    modifier = Modifier
      .fillMaxWidth()
      .border(2.dp, borderColor, RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .testTag("theme_card_$title")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      RadioButton(
        selected = isSelected,
        onClick = onClick,
        colors = RadioButtonDefaults.colors(selectedColor = activeColor)
      )

      Spacer(modifier = Modifier.width(8.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(activeColor.copy(alpha = 0.18f))
              .padding(horizontal = 8.dp, vertical = 3.dp)
          ) {
            Text(
              text = badge,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = activeColor,
              maxLines = 1,
              softWrap = false
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = subtitle,
          fontSize = 12.sp,
          color = textMuted,
          lineHeight = 16.sp
        )
      }
    }
  }
}
