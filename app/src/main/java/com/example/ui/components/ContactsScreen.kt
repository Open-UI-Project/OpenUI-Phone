package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.ContactItem
import com.example.ui.theme.DialerGreen
import com.example.ui.theme.LightBackground
import com.example.ui.theme.PureBlackBackground

@Composable
fun ContactsScreen(
  contacts: List<ContactItem>,
  onContactClick: (number: String, name: String?, photoUri: String?) -> Unit,
  onRequestPermissions: () -> Unit,
  onRefresh: () -> Unit,
  onRequestDefaultDialer: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val isDark = isSystemInDarkTheme()
  var searchQuery by remember { mutableStateOf("") }
  var isSearchVisible by remember { mutableStateOf(false) }
  var isMenuExpanded by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var expandedContactId by remember { mutableStateOf<Long?>(null) }
  var selectedInfoContact by remember { mutableStateOf<ContactItem?>(null) }

  val hasContactsPermission = remember(context) {
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
  }

  // Filter and sort contacts alphabetically
  val filteredSortedContacts = remember(contacts, searchQuery) {
    val filtered = if (searchQuery.isBlank()) {
      contacts
    } else {
      contacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
          it.number.contains(searchQuery)
      }
    }
    filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
  }

  // Group contacts by first character for OneUI alphabet section style
  val groupedContacts = remember(filteredSortedContacts) {
    filteredSortedContacts.groupBy { contact ->
      val firstChar = contact.name.trim().firstOrNull()?.uppercaseChar()
      if (firstChar != null && (firstChar.isLetter() || firstChar in 'А'..'Я' || firstChar == 'Ё')) {
        firstChar.toString()
      } else {
        "#"
      }
    }
  }

  val screenBg = if (isDark) PureBlackBackground else LightBackground
  val cardBg = if (isDark) Color(0xFF1E1E22) else Color(0xFFF2F2F7)
  val iconCircleBg = if (isDark) Color(0xFF303036) else Color(0xFFE5E5EA)
  val dividerColor = if (isDark) Color(0xFF292930) else Color(0xFFE5E5EA)
  val textMuted = if (isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(screenBg)
      .statusBarsPadding()
      .padding(horizontal = 18.dp)
  ) {
    // OneUI Top Title Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Телефон",
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )

      // Add Contact
      IconButton(
        onClick = {
          val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
          }
          context.startActivity(intent)
        }
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = "Добавить контакт",
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(26.dp)
        )
      }

      // Search Toggle
      IconButton(onClick = { isSearchVisible = !isSearchVisible }) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = "Поиск",
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(24.dp)
        )
      }

      // More Options Menu
      Box {
        IconButton(onClick = { isMenuExpanded = true }) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "Ещё",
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
            text = { Text("Обновить список", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
            onClick = {
              isMenuExpanded = false
              onRefresh()
            }
          )
          DropdownMenuItem(
            text = { Text("Сделать приложением по умолчанию", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
            onClick = {
              isMenuExpanded = false
              onRequestDefaultDialer()
            }
          )
          DropdownMenuItem(
            text = { Text("О программе", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
            onClick = {
              isMenuExpanded = false
              showAboutDialog = true
            }
          )
        }
      }
    }

    if (showAboutDialog) {
      AboutOpenUiDialog(
        onDismiss = { showAboutDialog = false }
      )
    }

    // Search bar field when active
    AnimatedVisibility(
      visible = isSearchVisible || searchQuery.isNotEmpty(),
      enter = fadeIn(),
      exit = fadeOut()
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Поиск контактов...", color = textMuted, fontSize = 14.sp) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Поиск",
            tint = textMuted
          )
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(imageVector = Icons.Rounded.Close, contentDescription = "Очистить", tint = textMuted)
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
          .padding(bottom = 12.dp)
      )
    }

    when {
      !hasContactsPermission -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Box(
            modifier = Modifier
              .size(70.dp)
              .clip(CircleShape)
              .background(DialerGreen.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = DialerGreen,
              modifier = Modifier.size(34.dp)
            )
          }

          Spacer(modifier = Modifier.height(16.dp))

          Text(
            text = "Нужен доступ к контактам",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
          )

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "Предоставьте разрешение, чтобы приложение отобразило вашу телефонную книгу.",
            color = textMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
          )

          Spacer(modifier = Modifier.height(20.dp))

          Button(
            onClick = onRequestPermissions,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DialerGreen)
          ) {
            Text(
              text = "Предоставить доступ",
              color = Color.White,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
      filteredSortedContacts.isEmpty() -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Contacts,
            contentDescription = null,
            tint = textMuted,
            modifier = Modifier.size(48.dp)
          )

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = if (searchQuery.isBlank()) "Контакты не найдены" else "Ничего не найдено",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
          )

          Spacer(modifier = Modifier.height(16.dp))

          Button(
            onClick = onRefresh,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = cardBg)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = "Обновить", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp)
            }
          }
        }
      }
      else -> {
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Top Samsung Cards (Shown when search is not active or blank)
          if (searchQuery.isBlank()) {
            item {
              // 1. Favorites Banner Card
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(22.dp))
                  .background(cardBg)
                  .clickable { /* Favorites filter or action */ }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(
                  modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFB800)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                  )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                  text = "Добавьте избранные контакты",
                  color = MaterialTheme.colorScheme.onBackground,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }

            item {
              // 2. Profile Section
              Column {
                Text(
                  text = "Профиль",
                  color = textMuted,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(start = 8.dp, bottom = 6.dp, top = 4.dp)
                )

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .clickable { /* Profile details */ }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .size(40.dp)
                      .clip(CircleShape)
                      .background(getAvatarColor("Вячеслав Попов")),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "В",
                      color = Color.White,
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }

                  Spacer(modifier = Modifier.width(14.dp))

                  Text(
                    text = "Вячеслав Попов",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                  )
                }
              }
            }

            item {
              // 3. Groups Card
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(22.dp))
                  .background(cardBg)
                  .clickable { /* Groups action */ }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconCircleBg),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = textMuted,
                    modifier = Modifier.size(22.dp)
                  )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                  text = "Группы",
                  color = MaterialTheme.colorScheme.onBackground,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }

          // Grouped Contacts Cards (A, Б, В, Г, ...)
          groupedContacts.forEach { (letter, contactsInGroup) ->
            item(key = "letter_header_$letter") {
              Text(
                text = letter,
                color = textMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp)
              )
            }

            item(key = "group_card_$letter") {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(22.dp))
                  .background(cardBg)
                  .animateContentSize(
                    animationSpec = spring(
                      dampingRatio = Spring.DampingRatioNoBouncy,
                      stiffness = Spring.StiffnessLow
                    )
                  )
              ) {
                contactsInGroup.forEachIndexed { index, contact ->
                  val isExpanded = expandedContactId == contact.id

                  ContactRowItem(
                    contact = contact,
                    isExpanded = isExpanded,
                    onRowClick = {
                      expandedContactId = if (isExpanded) null else contact.id
                    },
                    onCallClick = { onContactClick(contact.number, contact.name, contact.photoUri) },
                    onSmsClick = {
                      val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${contact.number}"))
                      context.startActivity(intent)
                    },
                    onInfoClick = {
                      selectedInfoContact = contact
                    }
                  )
                  if (index < contactsInGroup.size - 1 && !isExpanded && expandedContactId != contactsInGroup.getOrNull(index + 1)?.id) {
                    HorizontalDivider(
                      color = dividerColor,
                      thickness = 0.5.dp,
                      modifier = Modifier.padding(start = 68.dp)
                    )
                  }
                }
              }
            }
          }

          // Bottom padding so items scroll completely clear of floating island
          item {
            Spacer(modifier = Modifier.height(110.dp))
          }
        }
      }
    }

    selectedInfoContact?.let { contact ->
      AlertDialog(
        onDismissRequest = { selectedInfoContact = null },
        title = { Text(text = contact.name, fontWeight = FontWeight.Bold) },
        text = {
          Column {
            Text(text = "Мобильный телефон", fontSize = 13.sp, color = textMuted)
            Text(text = contact.number, fontSize = 16.sp, fontWeight = FontWeight.Medium)
          }
        },
        confirmButton = {
          TextButton(
            onClick = {
              selectedInfoContact = null
              onContactClick(contact.number, contact.name, contact.photoUri)
            }
          ) {
            Text("Позвонить", color = DialerGreen)
          }
        },
        dismissButton = {
          TextButton(onClick = { selectedInfoContact = null }) {
            Text("Закрыть")
          }
        }
      )
    }
  }
}

@Composable
private fun ContactRowItem(
  contact: ContactItem,
  isExpanded: Boolean,
  onRowClick: () -> Unit,
  onCallClick: () -> Unit,
  onSmsClick: () -> Unit,
  onInfoClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isDark = isSystemInDarkTheme()
  val avatarColor = remember(contact.name) { getAvatarColor(contact.name) }
  val initial = remember(contact.name) {
    contact.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
  }
  val buttonBg = if (isDark) Color(0xFF2A2A30) else Color(0xFFE5E5EA)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f)),
        onClick = onRowClick
      )
      .padding(horizontal = 18.dp, vertical = 14.dp)
      .testTag("contact_item_${contact.id}")
  ) {
    if (!isExpanded) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(avatarColor),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = initial,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
          )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
          text = contact.name,
          color = MaterialTheme.colorScheme.onBackground,
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.weight(1f)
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
              text = contact.name,
              color = MaterialTheme.colorScheme.onBackground,
              fontSize = 22.sp,
              fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
              text = "Мобильный ... ${contact.number}",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 13.sp
            )
          }

          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(avatarColor),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = initial,
              color = Color.White,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Call Button
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(buttonBg)
              .clickable(onClick = onCallClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Phone,
              contentDescription = "Вызов",
              tint = DialerGreen,
              modifier = Modifier.size(22.dp)
            )
          }

          // SMS Button
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(buttonBg)
              .clickable(onClick = onSmsClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.ChatBubble,
              contentDescription = "Сообщение",
              tint = Color(0xFF2A7FF6),
              modifier = Modifier.size(20.dp)
            )
          }

          // Info Button
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(buttonBg)
              .clickable(onClick = onInfoClick),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.FormatListBulleted,
              contentDescription = "Информация",
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}

private fun getAvatarColor(name: String): Color {
  val colors = listOf(
    Color(0xFF5C6BC0), // Soft Indigo
    Color(0xFF42A5F5), // Soft Blue
    Color(0xFF26A69A), // Soft Teal
    Color(0xFF66BB6A), // Soft Green
    Color(0xFFFFA726), // Soft Amber / Orange
    Color(0xFFEC407A), // Soft Pink
    Color(0xFFAB47BC), // Soft Purple
    Color(0xFF26C6DA)  // Soft Cyan
  )
  val hash = name.hashCode()
  val index = kotlin.math.abs(hash) % colors.size
  return colors[index]
}
