package org.openui.phone.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openui.phone.R
import org.openui.phone.model.ContactItem
import org.openui.phone.model.RecentCall
import org.openui.phone.repository.ContactsRepository
import org.openui.phone.util.SmsHelper
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.DialerRed
import org.openui.phone.ui.theme.LightBackground
import org.openui.phone.ui.theme.PureBlackBackground
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.ui.theme.appSurface

/** How the call history is ordered. */
private enum class RecentsSort(val title: String) {
  NEWEST("Последние вызовы"),
  OLDEST("Самые первые"),
  BY_NAME("По имени"),
  MISSED("Только пропущенные")
}

@Composable
fun RecentsScreen(
  recents: List<RecentCall>,
  bottomContentPadding: Dp = 0.dp,
  onCallClick: (number: String, name: String?, photoUri: String?) -> Unit,
  onRequestPermissions: () -> Unit,
  onRefresh: () -> Unit,
  onRequestDefaultDialer: () -> Unit = {},
  onOpenContactCard: (ContactItem) -> Unit = {},
  onOpenUnknownCall: (RecentCall) -> Unit = {},

  onSelectionModeChange: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val isDark = isSystemInDarkTheme()
  var expandedCallId by remember { mutableStateOf<Long?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var isSearchVisible by remember { mutableStateOf(false) }
  var isMenuExpanded by remember { mutableStateOf(false) }
  var isSortMenuExpanded by remember { mutableStateOf(false) }
  var sortMode by remember { mutableStateOf(RecentsSort.NEWEST) }
  var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  val selectionMode = selectedIds.isNotEmpty()

  LaunchedEffect(selectionMode) {
    onSelectionModeChange(selectionMode)
  }

  val hasCallLogPermission = remember(context) {
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
  }

  val filteredRecents = remember(recents, searchQuery, sortMode) {
    val searched = if (searchQuery.isBlank()) {
      recents
    } else {
      recents.filter {
        it.displayName.contains(searchQuery, ignoreCase = true) ||
          it.number.contains(searchQuery)
      }
    }
    when (sortMode) {
      RecentsSort.NEWEST -> searched
      RecentsSort.OLDEST -> searched.reversed()
      RecentsSort.BY_NAME -> searched.sortedBy { it.displayName.lowercase() }
      RecentsSort.MISSED -> searched.filter { it.isMissed }
    }
  }

  val groupedRecents = remember(filteredRecents, sortMode) {
    if (sortMode == RecentsSort.BY_NAME) {
      mapOf("По имени" to filteredRecents)
    } else {
      filteredRecents.groupBy { it.dateGroup }
    }
  }

  fun clearSelection() {
    selectedIds = emptySet()
    expandedCallId = null
  }

  fun deleteSelectedForever() {
    val ids = selectedIds.toList()
    if (ids.isEmpty()) return
    scope.launch {
      withContext(Dispatchers.IO) {
        try {
          val placeholders = ids.joinToString(",") { "?" }
          context.contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            "${CallLog.Calls._ID} IN ($placeholders)",
            ids.map { it.toString() }.toTypedArray()
          )
        } catch (_: Exception) {}
      }
      clearSelection()
      onRefresh()
    }
  }

  val themeMode = LocalAppThemeMode.current
  val isM3E = themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE

  val screenBg = if (org.openui.phone.ui.theme.LocalAppWallpaperActive.current) {
    Color.Transparent
  } else if (isM3E) {
    MaterialTheme.colorScheme.background
  } else if (isDark) {
    PureBlackBackground
  } else {
    LightBackground
  }
  val cardBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else if (isDark) Color(0xFF161618) else Color.White
  val dividerColor = if (isM3E) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f) else if (isDark) Color(0xFF26262C) else Color(0xFFE5E5EA)
  val textMuted = if (isM3E) MaterialTheme.colorScheme.onSurfaceVariant else if (isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)

  BackHandler(enabled = selectionMode || isSearchVisible) {
    when {
      selectionMode -> clearSelection()
      else -> {
        isSearchVisible = false
        searchQuery = ""
      }
    }
  }

  if (showSettingsDialog) {
    SettingsDialog(onDismiss = { showSettingsDialog = false })
  }

  Box(modifier = modifier.fillMaxSize()) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .statusBarsPadding()
  ) {
    if (selectionMode) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = { clearSelection() }) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Отмена",
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp)
          )
        }
        Text(
          text = "Выбрано: ${selectedIds.size}",
          color = MaterialTheme.colorScheme.onBackground,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f)
        )
        TextButton(
          onClick = {
            selectedIds = filteredRecents.map { it.id }.toSet()
          },
          modifier = Modifier.testTag("recents_select_all")
        ) {
          Text(
            text = "Выбрать все",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
          )
        }
      }
    } else {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(R.string.app_name),
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold
      )

      Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
          IconButton(onClick = { isSortMenuExpanded = true }) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "Сортировка вызовов",
              tint = if (sortMode == RecentsSort.NEWEST) {
                MaterialTheme.colorScheme.onBackground
              } else {
                MaterialTheme.colorScheme.primary
              },
              modifier = Modifier.size(22.dp)
            )
          }

          DropdownMenu(
            expanded = isSortMenuExpanded,
            onDismissRequest = { isSortMenuExpanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
          ) {
            RecentsSort.entries.forEach { option ->
              DropdownMenuItem(
                text = {
                  Text(
                    text = option.title,
                    color = if (option == sortMode) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                    fontSize = 14.sp,
                    fontWeight = if (option == sortMode) FontWeight.Bold else FontWeight.Normal
                  )
                },
                leadingIcon = {
                  if (option == sortMode) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                },
                onClick = {
                  sortMode = option
                  isSortMenuExpanded = false
                }
              )
            }
          }
        }

        IconButton(onClick = { isSearchVisible = !isSearchVisible }) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.search),
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp)
          )
        }

        Box {
          IconButton(onClick = { isMenuExpanded = true }) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.menu_more),
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(24.dp)
            )
          }

          DropdownMenu(
            expanded = isMenuExpanded,
            onDismissRequest = { isMenuExpanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
          ) {
            DropdownMenuItem(
              text = { Text("Настройки", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
              onClick = {
                isMenuExpanded = false
                showSettingsDialog = true
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_refresh), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
              onClick = {
                isMenuExpanded = false
                onRefresh()
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_set_default), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
              onClick = {
                isMenuExpanded = false
                onRequestDefaultDialer()
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_about), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
              onClick = {
                isMenuExpanded = false
                showAboutDialog = true
              }
            )
          }
        }
      }
    }
    }

    if (showAboutDialog) {
      AboutOpenUiDialog(
        onDismiss = { showAboutDialog = false }
      )
    }

    AnimatedVisibility(
      visible = isSearchVisible || searchQuery.isNotEmpty(),
      enter = fadeIn(),
      exit = fadeOut()
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(stringResource(R.string.search_recents), color = textMuted, fontSize = 14.sp) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.search),
            tint = textMuted
          )
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.clear), tint = textMuted)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = DialerGreen,
          unfocusedBorderColor = Color.Transparent,
          focusedContainerColor = cardBg,
          unfocusedContainerColor = cardBg,
          focusedTextColor = MaterialTheme.colorScheme.onBackground,
          unfocusedTextColor = MaterialTheme.colorScheme.onBackground
        ),
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
      )
    }

    when {
      !hasCallLogPermission -> {
        PermissionRequestState(
          onRequestPermissions = onRequestPermissions,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        )
      }
      filteredRecents.isEmpty() -> {
        EmptyRecentsState(
          isSearchActive = searchQuery.isNotBlank(),
          onRefresh = onRefresh,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        )
      }
      else -> {
        val groupCardShape = if (isM3E) {
          MaterialTheme.shapes.largeIncreased
        } else {
          remember { RoundedCornerShape(22.dp) }
        }

        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          groupedRecents.forEach { (dateGroup, callsInGroup) ->
            item(key = "header_$dateGroup") {
              Text(
                text = dateGroup,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
              )
            }

            item(key = "card_$dateGroup") {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(groupCardShape)
                  .background(cardBg)
              ) {
                callsInGroup.forEachIndexed { index, call ->
                  val isExpanded = expandedCallId == call.id && !selectionMode

                  RecentCallRow(
                    call = call,
                    isExpanded = isExpanded,
                    isSelected = selectedIds.contains(call.id),
                    selectionMode = selectionMode,
                    onRowClick = {
                      if (selectionMode) {
                        selectedIds = if (selectedIds.contains(call.id)) {
                          selectedIds - call.id
                        } else {
                          selectedIds + call.id
                        }
                      } else {
                        expandedCallId = if (isExpanded) null else call.id
                      }
                    },
                    onLongPress = {
                      if (!selectionMode) {
                        expandedCallId = null
                        selectedIds = selectedIds + call.id
                      }
                    },
                    onCallClick = { onCallClick(call.number, call.name, call.photoUri) },
                    onSmsClick = {
                      org.openui.phone.util.SmsHelper.openSmsConversation(context, call.number)
                    },

                    onDetailsClick = {
                      scope.launch {
                        val contact = withContext(Dispatchers.IO) {
                          ContactsRepository.findContactForNumber(context, call.number)
                        }
                        if (contact != null) {
                          onOpenContactCard(contact)
                        } else {
                          onOpenUnknownCall(call)
                        }
                      }
                    }
                  )

                  if (index < callsInGroup.size - 1) {
                    HorizontalDivider(
                      color = dividerColor,
                      thickness = 0.5.dp,
                      modifier = Modifier.padding(horizontal = 16.dp)
                    )
                  }
                }
              }
            }
          }

          item {
            Spacer(modifier = Modifier.height(bottomContentPadding + 20.dp))
          }
        }
      }
    }
  }

    // Bottom action pill that replaces the navigation bar while calls are
    // selected: delete forever (with confirmation) or cancel.
    AnimatedVisibility(
      visible = selectionMode,
      enter = fadeIn() + slideInVertically { it / 2 },
      exit = fadeOut() + slideOutVertically { it / 2 },
      modifier = Modifier.align(Alignment.BottomCenter)
    ) {
      SelectionActionPill(
        count = selectedIds.size,
        onCancel = { clearSelection() },
        onDelete = { showDeleteConfirm = true }
      )
    }
  }

  if (showDeleteConfirm) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = {
        Text(
          text = "Удалить вызовы?",
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Text(
          text = "Выбранные вызовы (${selectedIds.size}) будут удалены из журнала навсегда. Восстановить их будет нельзя.",
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 14.sp
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteConfirm = false
            deleteSelectedForever()
          },
          modifier = Modifier.testTag("recents_delete_confirm")
        ) {
          Text(
            text = "Удалить",
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text(text = "Отмена", color = MaterialTheme.colorScheme.primary)
        }
      }
    )
  }
}

/**
 * The pill that takes the place of the bottom navigation bar while the user is
 * picking calls to delete: "Отмена" on the left, "Удалить (N)" on the right.
 */
@Composable
private fun SelectionActionPill(
  count: Int,
  onCancel: () -> Unit,
  onDelete: () -> Unit
) {
  val shape = RoundedCornerShape(34.dp)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      // Anchored to the very bottom of the screen, right above the system
      // navigation bar — it never depends on the height of the app nav bar.
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(bottom = 14.dp)
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .shadow(elevation = 12.dp, shape = shape, clip = false)
        .appSurface(
          shape = shape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
        )
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      TextButton(
        onClick = onCancel,
        modifier = Modifier
          .weight(1f)
          .height(52.dp)
          .testTag("recents_selection_cancel")
      ) {
        Text(
          text = "Отмена",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold
        )
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .height(52.dp)
          .testTag("recents_selection_delete")
      ) {
        Button(
          onClick = onDelete,
          shape = RoundedCornerShape(26.dp),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
          ),
          modifier = Modifier.fillMaxSize()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Delete,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onError,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Удалить ($count)",
              color = MaterialTheme.colorScheme.onError,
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
private fun PermissionRequestState(
  onRequestPermissions: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .size(80.dp)
        .clip(CircleShape)
        .background(DialerGreen.copy(alpha = 0.15f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.Lock,
        contentDescription = null,
        tint = DialerGreen,
        modifier = Modifier.size(38.dp)
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    Text(
      text = stringResource(R.string.access_call_logs_needed),
      color = MaterialTheme.colorScheme.onBackground,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = stringResource(R.string.access_call_logs_desc),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      fontSize = 14.sp,
      textAlign = TextAlign.Center,
      lineHeight = 20.sp
    )

    Spacer(modifier = Modifier.height(24.dp))

    Button(
      onClick = onRequestPermissions,
      shape = RoundedCornerShape(24.dp),
      colors = ButtonDefaults.buttonColors(containerColor = DialerGreen)
    ) {
      Text(
        text = stringResource(R.string.grant_access),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
      )
    }
  }
}

@Composable
private fun EmptyRecentsState(
  isSearchActive: Boolean,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isDark = isSystemInDarkTheme()
  val iconBg = if (isDark) Color(0xFF25252A) else Color(0xFFE5E5EA)

  Column(
    modifier = modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .size(80.dp)
        .clip(CircleShape)
        .background(iconBg),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.PhoneDisabled,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(36.dp)
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text = if (isSearchActive) stringResource(R.string.no_results) else stringResource(R.string.no_recent_calls),
      color = MaterialTheme.colorScheme.onBackground,
      fontSize = 18.sp,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(6.dp))

    if (!isSearchActive) {
      Text(
        text = stringResource(R.string.no_recent_calls_sub),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        textAlign = TextAlign.Center
      )
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
      onClick = onRefresh,
      shape = RoundedCornerShape(24.dp),
      colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSecondary,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.menu_refresh), color = MaterialTheme.colorScheme.onSecondary, fontSize = 14.sp)
      }
    }
  }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecentCallRow(
  call: RecentCall,
  isExpanded: Boolean,
  isSelected: Boolean,
  selectionMode: Boolean,
  onRowClick: () -> Unit,
  onLongPress: () -> Unit,
  onCallClick: () -> Unit,
  onSmsClick: () -> Unit,

  onDetailsClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isDark = isSystemInDarkTheme()

  val arrowIcon = when {
    call.isMissed -> Icons.Rounded.CallMissed
    call.isIncoming -> Icons.AutoMirrored.Rounded.CallReceived
    else -> Icons.AutoMirrored.Rounded.CallMade
  }

  val isM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE
  val callPrimaryColor = if (isM3E) MaterialTheme.colorScheme.primary else DialerGreen
  val containerShape = org.openui.phone.ui.theme.rememberAppContainerShape()

  val arrowTint = when {
    call.isMissed -> DialerRed
    call.isIncoming -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> callPrimaryColor
  }

  val buttonBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant else if (isDark) Color(0xFF2A2A30) else Color(0xFFF2F2F7)
  val expandedBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else if (isDark) Color(0xFF1E1E24) else Color(0xFFF5F5FA)
  val selectedBg = if (isM3E) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else if (isDark) Color(0xFF1B2A22) else Color(0xFFE3F5EA)

  val rowBackground by androidx.compose.animation.animateColorAsState(
    targetValue = when {
      isSelected -> selectedBg
      isExpanded -> expandedBg
      else -> Color.Transparent
    },
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "recent_row_bg"
  )

  val verticalPadding by animateDpAsState(
    targetValue = if (isExpanded) 16.dp else 14.dp,
    animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
    label = "recent_row_padding"
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(rowBackground)
      .combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f)),
        onClick = onRowClick,
        onLongClick = onLongPress
      )
      .padding(horizontal = 18.dp, vertical = verticalPadding)
  ) {
    AnimatedContent(
      targetState = isExpanded,
      transitionSpec = {
        (
          fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = 50)) +
            slideInVertically(animationSpec = tween(durationMillis = 220)) { height -> height / 10 }
          ).togetherWith(fadeOut(animationSpec = tween(durationMillis = 120)))
          .using(
            SizeTransform(
              clip = false,
              sizeAnimationSpec = { _, _ ->
                spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
              }
            )
          )
      },
      label = "recent_row_expand"
    ) { expanded ->
    if (!expanded) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (selectionMode) {
          SelectionCheckbox(isSelected = isSelected)
          Spacer(modifier = Modifier.width(12.dp))
        } else {
          Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowTint,
            modifier = Modifier.size(18.dp)
          )

          Spacer(modifier = Modifier.width(14.dp))
        }

        Text(
          text = call.displayName,
          color = if (call.isMissed) DialerRed else MaterialTheme.colorScheme.onBackground,
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.weight(1f)
        )

        Text(
          text = call.time,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 13.sp
        )
      }
    } else {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = call.displayName,
              color = MaterialTheme.colorScheme.onBackground,
              fontSize = 22.sp,
              fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
              text = "${call.phoneType} ... ${call.number}",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 13.sp
            )
          }

          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(if (isM3E) containerShape else CircleShape)
              .background(Color(0xFF4A80F6)),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = call.initial,
              color = Color.White,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowTint,
            modifier = Modifier.size(16.dp)
          )

          Spacer(modifier = Modifier.width(8.dp))

          Text(
            text = call.callTypeDetails,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
          )
        }

        Text(
          text = call.time,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.sp,
          modifier = Modifier.padding(start = 24.dp, top = 2.dp)
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(if (isM3E) containerShape else CircleShape)
              .background(buttonBg)
              .clickable(onClick = onCallClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Phone,
              contentDescription = stringResource(R.string.call),
              tint = callPrimaryColor,
              modifier = Modifier.size(22.dp)
            )
          }

          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(if (isM3E) containerShape else CircleShape)
              .background(buttonBg)
              .clickable(onClick = onSmsClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.ChatBubble,
              contentDescription = stringResource(R.string.message),
              tint = Color(0xFF2A7FF6),
              modifier = Modifier.size(20.dp)
            )
          }

          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(if (isM3E) containerShape else CircleShape)
              .background(buttonBg)
              .clickable(onClick = onDetailsClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.FormatListBulleted,
              contentDescription = stringResource(R.string.info),
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
    }
  }
}

/** Round selection indicator shown instead of the call arrow while picking calls. */
@Composable
private fun SelectionCheckbox(isSelected: Boolean) {
  Box(
    modifier = Modifier
      .size(22.dp)
      .clip(CircleShape)
      .background(
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
      )
      .then(
        if (isSelected) {
          Modifier
        } else {
          Modifier.padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        }
      ),
    contentAlignment = Alignment.Center
  ) {
    if (isSelected) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

