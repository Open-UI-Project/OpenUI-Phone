package org.openui.phone.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openui.phone.BuildConfig
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.ThemeManager
import org.openui.phone.util.AppBackgroundStore
import org.openui.phone.util.AppBackgroundType
import org.openui.phone.util.IconManager
import org.openui.phone.util.UpdateChecker


@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val currentThemeMode by ThemeManager.themeMode.collectAsState()
  val isDark = isSystemInDarkTheme()

  val backgroundVersion by AppBackgroundStore.version.collectAsState()
  val backgroundFile = remember(backgroundVersion) { AppBackgroundStore.file(context) }
  val backgroundType = remember(backgroundVersion) { AppBackgroundStore.type(context) }

  var cropSource by remember { mutableStateOf<Bitmap?>(null) }
  var showCropDialog by remember { mutableStateOf(false) }
  var appearanceExpanded by remember { mutableStateOf(false) }
  var iconSectionExpanded by remember { mutableStateOf(false) }
  var updatesExpanded by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  val monetOpenUi by ThemeManager.monetOpenUi.collectAsState()
  val monetM3E by ThemeManager.monetM3E.collectAsState()
  val pillNavEnabled by ThemeManager.pillNavEnabled.collectAsState()
  val fontVersion by ThemeManager.fontVersion.collectAsState()
  val updateCheckEnabled by UpdateChecker.enabled.collectAsState()
  val customFontName = remember(fontVersion) { ThemeManager.customFontName(context) }
  val hasCustomFont = remember(fontVersion) { ThemeManager.customFontFile(context) != null }
  var selectedIconId by remember { mutableStateOf(IconManager.currentId(context)) }

  val fontPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val ok = withContext(Dispatchers.IO) { ThemeManager.importCustomFont(context, uri) }
      Toast.makeText(
        context,
        if (ok) "Шрифт загружен" else "Не удалось загрузить шрифт. Поддерживаются .ttf и .otf",
        Toast.LENGTH_SHORT
      ).show()
    }
  }

  val backgroundPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    when (AppBackgroundStore.detectType(context, uri)) {
      AppBackgroundType.GIF -> AppBackgroundStore.saveGif(context, uri)
      AppBackgroundType.VIDEO -> AppBackgroundStore.saveVideo(context, uri)
      else -> scope.launch {
        val bitmap = withContext(Dispatchers.IO) { decodeBackgroundBitmap(context, uri) }
        if (bitmap != null) {
          cropSource = bitmap
          showCropDialog = true
        }
      }
    }
  }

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
        .heightIn(max = 660.dp)
        .testTag("settings_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp)
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = "Настройки",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        SettingsSection(
          icon = Icons.Rounded.Palette,
          title = "Оформление",
          expanded = appearanceExpanded,
          onToggle = { appearanceExpanded = !appearanceExpanded },
          cardBg = cardBg
        ) {
          ThemeRow(
            title = "OpenUI Project Style",
            selected = currentThemeMode == AppThemeMode.OPEN_UI,
            onClick = { ThemeManager.setThemeMode(context, AppThemeMode.OPEN_UI) }
          )
          Spacer(modifier = Modifier.height(6.dp))
          ThemeRow(
            title = "Material 3 Expressive",
            selected = currentThemeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE,
            onClick = { ThemeManager.setThemeMode(context, AppThemeMode.MATERIAL_3_EXPRESSIVE) }
          )
          Spacer(modifier = Modifier.height(12.dp))

          val monetEnabledForTheme = if (isM3E) monetM3E else monetOpenUi
          SettingsSwitchRow(
            title = "Monet (динамические цвета)",
            subtitle = if (isM3E) {
              "По умолчанию включён для Material 3 Expressive. Берёт палитру из обоев (Android 12+)."
            } else {
              "По умолчанию выключен для OpenUI Project Style. При включении берёт палитру из обоев (Android 12+)."
            },
            checked = monetEnabledForTheme,
            onCheckedChange = { ThemeManager.setMonetEnabled(context, currentThemeMode, it) },
            modifier = Modifier.testTag("settings_monet_switch")
          )

          Spacer(modifier = Modifier.height(8.dp))

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .padding(vertical = 2.dp)
          ) {
            Text(
              text = "Свой шрифт",
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = if (hasCustomFont) "Загружен: ${customFontName ?: "custom_font.ttf"}" else "Системный шрифт",
              fontSize = 11.sp,
              color = textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedButton(
                onClick = { fontPicker.launch("*/*") },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("font_pick")
              ) {
                Text(if (hasCustomFont) "Заменить шрифт" else "Загрузить шрифт")
              }
              if (hasCustomFont) {
                TextButton(
                  onClick = { ThemeManager.clearCustomFont(context) },
                  modifier = Modifier.testTag("font_clear")
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Сбросить", color = MaterialTheme.colorScheme.error)
                }
              }
            }
            Text(
              text = "Поддерживаются файлы .ttf и .otf",
              fontSize = 11.sp,
              color = textMuted
            )
          }

          if (isM3E) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingsSwitchRow(
              title = "Плавающая панель",
              subtitle = "Как островок в OpenUI, но намного более вытянутая. Доступно только для Material 3 Expressive.",
              checked = pillNavEnabled,
              onCheckedChange = { ThemeManager.setPillNavEnabled(context, it) },
              modifier = Modifier.testTag("settings_pill_nav_switch")
            )
          }

          Spacer(modifier = Modifier.height(14.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Wallpaper,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Фон приложения",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          if (backgroundFile != null) {
            val previewBitmap = remember(backgroundVersion, backgroundFile) {
              BitmapFactory.decodeFile(backgroundFile.absolutePath)
            }
            if (previewBitmap != null) {
              Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(130.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .testTag("background_preview")
              )
              Spacer(modifier = Modifier.height(8.dp))
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedButton(
              onClick = { backgroundPicker.launch("*/*") },
              shape = RoundedCornerShape(20.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("background_pick")
            ) {
              Text(if (backgroundFile == null) "Фото / GIF / Видео" else "Заменить")
            }

            if (backgroundFile != null) {
              TextButton(
                onClick = { AppBackgroundStore.clear(context) },
                modifier = Modifier.testTag("background_clear")
              ) {
                Icon(
                  imageVector = Icons.Rounded.Delete,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Удалить", color = MaterialTheme.colorScheme.error)
              }
            }
          }

          if (backgroundType == AppBackgroundType.GIF || backgroundType == AppBackgroundType.VIDEO) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = if (backgroundType == AppBackgroundType.VIDEO) "Видео-фон" else "Анимированный GIF-фон",
              fontSize = 11.sp,
              color = textMuted
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        SettingsSection(
          icon = Icons.Rounded.Wallpaper,
          title = "Иконка приложения",
          expanded = iconSectionExpanded,
          onToggle = { iconSectionExpanded = !iconSectionExpanded },
          cardBg = cardBg
        ) {
          Text(
            text = "Выберите иконку для главного экрана. Если лаунчер не обновил её сразу — перезапустите лаунчер.",
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = textMuted
          )
          Spacer(modifier = Modifier.height(10.dp))
          IconManager.variants.chunked(2).forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              row.forEach { variant ->
                val selected = selectedIconId == variant.id
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                      width = if (selected) 2.dp else 1.dp,
                      color = if (selected) {
                        MaterialTheme.colorScheme.primary
                      } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                      },
                      shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                      val ok = IconManager.setIcon(context, variant.id)
                      selectedIconId = IconManager.currentId(context)
                      Toast.makeText(
                        context,
                        if (ok) {
                          "Иконка изменена. Если лаунчер не обновил её — перезапустите лаунчер."
                        } else {
                          "Не удалось изменить иконку"
                        },
                        Toast.LENGTH_SHORT
                      ).show()
                    }
                    .padding(vertical = 10.dp, horizontal = 8.dp)
                    .testTag("icon_variant_${variant.id}"),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Image(
                    painter = painterResource(id = variant.previewRes),
                    contentDescription = variant.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .size(64.dp)
                      .clip(RoundedCornerShape(16.dp))
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = variant.label,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                  )
                }
              }
              if (row.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        SettingsSection(
          icon = Icons.Rounded.Refresh,
          title = "Обновления",
          expanded = updatesExpanded,
          onToggle = { updatesExpanded = !updatesExpanded },
          cardBg = cardBg
        ) {
          SettingsSwitchRow(
            title = "Проверять обновления",
            subtitle = "Приватно: только запрос к публичным GitHub Releases проекта Open-UI-Project/OpenUI-Phone. Без аналитики, серверов и идентификаторов. При выходе новой версии появится предложение скачать APK.",
            checked = updateCheckEnabled,
            onCheckedChange = { enabled ->
              UpdateChecker.setEnabled(context, enabled)
              if (enabled) {
                scope.launch { UpdateChecker.checkForUpdate(context) }
              } else {
                UpdateChecker.dismiss()
              }
            },
            modifier = Modifier.testTag("settings_update_check_switch")
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Текущая версия: v${BuildConfig.VERSION_NAME}",
            fontSize = 11.sp,
            color = textMuted
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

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

  if (showCropDialog) {
    cropSource?.let { bitmap ->
      BackgroundCropDialog(
        source = bitmap,
        onDismiss = {
          showCropDialog = false
          cropSource = null
        },
        onConfirm = { cropped ->
          AppBackgroundStore.saveBitmap(context, cropped)
          showCropDialog = false
          cropSource = null
        }
      )
    }
  }
}

@Composable
private fun SettingsSection(
  icon: ImageVector,
  title: String,
  expanded: Boolean,
  onToggle: () -> Unit,
  cardBg: Color,
  content: @Composable () -> Unit
) {
  val rotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "settings_chevron"
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(cardBg)
      .padding(14.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onToggle),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = title,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f)
      )
      Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .size(20.dp)
          .rotate(rotation)
      )
    }

    AnimatedVisibility(
      visible = expanded,
      enter = expandVertically(
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        expandFrom = Alignment.Top
      ) + fadeIn(animationSpec = tween(180)),
      exit = shrinkVertically(
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        shrinkTowards = Alignment.Top
      ) + fadeOut(animationSpec = tween(120))
    ) {
      Column(modifier = Modifier.padding(top = 10.dp)) {
        content()
      }
    }
  }
}

@Composable
private fun ThemeRow(
  title: String,
  selected: Boolean,
  onClick: () -> Unit
) {
  val borderColor by animateColorAsState(
    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    label = "theme_row_border"
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .border(2.dp, borderColor, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 6.dp, vertical = 2.dp)
      .testTag("settings_theme_$title"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    RadioButton(
      selected = selected,
      onClick = onClick,
      colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
    )
    Text(
      text = title,
      fontSize = 14.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(modifier = Modifier.width(10.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange
    )
  }
}

private fun decodeBackgroundBitmap(context: android.content.Context, uri: Uri): Bitmap? {
  return try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxSide / sample > 2200) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, options)
    }
  } catch (_: Throwable) {
    null
  }
}
