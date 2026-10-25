package org.openui.phone.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.openui.phone.R
import org.openui.phone.model.ContactItem
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.LightBackground
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.ui.theme.PureBlackBackground
import org.openui.phone.util.SmsHelper

enum class ContactsSubView {
  MAIN,
  FAVORITES,
  GROUPS,
  GROUP_DETAIL
}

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
  val themeMode = LocalAppThemeMode.current
  val isM3E = themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE

  var currentView by remember { mutableStateOf(ContactsSubView.MAIN) }
  var selectedGroup by remember { mutableStateOf<String?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var isSearchVisible by remember { mutableStateOf(false) }
  var isMenuExpanded by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var expandedContactId by remember { mutableStateOf<Long?>(null) }
  var selectedInfoContact by remember { mutableStateOf<ContactItem?>(null) }

  val favoritesCount = remember(contacts) { contacts.count { it.isFavorite } }
  val hasContactsPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

  val screenBg = if (isM3E) MaterialTheme.colorScheme.background else if (isDark) PureBlackBackground else LightBackground
  val cardBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else if (isDark) Color(0xFF1E1E22) else Color(0xFFF2F2F7)
  val iconCircleBg = if (isM3E) MaterialTheme.colorScheme.secondaryContainer else if (isDark) Color(0xFF303036) else Color(0xFFE5E5EA)
  val dividerColor = if (isM3E) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f) else if (isDark) Color(0xFF292930) else Color(0xFFE5E5EA)
  val textMuted = if (isM3E) MaterialTheme.colorScheme.onSurfaceVariant else if (isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
  val callPrimary = if (isM3E) MaterialTheme.colorScheme.primary else DialerGreen
  val cardShape = if (isM3E) RoundedCornerShape(20.dp) else RoundedCornerShape(22.dp)

  BackHandler(enabled = currentView != ContactsSubView.MAIN || isSearchVisible) {
    if (isSearchVisible) {
      isSearchVisible = false
      searchQuery = ""
    } else {
      when (currentView) {
        ContactsSubView.GROUP_DETAIL -> currentView = ContactsSubView.GROUPS
        ContactsSubView.GROUPS -> currentView = ContactsSubView.MAIN
        ContactsSubView.FAVORITES -> currentView = ContactsSubView.MAIN
        ContactsSubView.MAIN -> {}
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(screenBg)
      .statusBarsPadding()
      .padding(horizontal = 18.dp)
  ) {
    if (showAboutDialog) {
      AboutOpenUiDialog(onDismiss = { showAboutDialog = false })
    }

    if (!hasContactsPermission) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(bottom = 90.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(24.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = textMuted,
            modifier = Modifier.size(56.dp)
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = stringResource(R.string.access_contacts_needed),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.access_contacts_desc),
            color = textMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(24.dp))
          Button(
            onClick = onRequestPermissions,
            colors = ButtonDefaults.buttonColors(containerColor = callPrimary),
            shape = RoundedCornerShape(20.dp)
          ) {
            Text(
              text = stringResource(R.string.grant_access),
              color = Color.White,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
      return@Column
    }

    AnimatedContent(
      targetState = currentView,
      transitionSpec = {
        val isForward = targetState.ordinal > initialState.ordinal
        if (isForward) {
          slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetX = { fullWidth -> fullWidth }
          ) + fadeIn(tween(250)) togetherWith
          slideOutHorizontally(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            targetOffsetX = { fullWidth -> -fullWidth / 3 }
          ) + fadeOut(tween(200))
        } else {
          slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetX = { fullWidth -> -fullWidth / 3 }
          ) + fadeIn(tween(250)) togetherWith
          slideOutHorizontally(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            targetOffsetX = { fullWidth -> fullWidth }
          ) + fadeOut(tween(200))
        }
      },
      label = "contacts_screen_transition",
      modifier = Modifier.fillMaxSize()
    ) { subView ->
      when (subView) {
        ContactsSubView.MAIN -> {
          MainContactsView(
            contacts = contacts,
            favoritesCount = favoritesCount,
            searchQuery = searchQuery,
            isSearchVisible = isSearchVisible,
            expandedContactId = expandedContactId,
            cardBg = cardBg,
            iconCircleBg = iconCircleBg,
            dividerColor = dividerColor,
            textMuted = textMuted,
            callPrimary = callPrimary,
            cardShape = cardShape,
            isM3E = isM3E,
            onSearchQueryChange = { searchQuery = it },
            onToggleSearch = { isSearchVisible = !isSearchVisible },
            onRefresh = onRefresh,
            onRequestDefaultDialer = onRequestDefaultDialer,
            onOpenAbout = { showAboutDialog = true },
            onNavigateFavorites = { currentView = ContactsSubView.FAVORITES },
            onNavigateGroups = { currentView = ContactsSubView.GROUPS },
            onContactClick = onContactClick,
            onContactExpand = { id -> expandedContactId = if (expandedContactId == id) null else id },
            onShowInfo = { contact -> selectedInfoContact = contact }
          )
        }

        ContactsSubView.FAVORITES -> {
          FavoritesContactsView(
            contacts = contacts.filter { it.isFavorite },
            cardBg = cardBg,
            dividerColor = dividerColor,
            textMuted = textMuted,
            callPrimary = callPrimary,
            cardShape = cardShape,
            isM3E = isM3E,
            expandedContactId = expandedContactId,
            onBack = { currentView = ContactsSubView.MAIN },
            onContactClick = onContactClick,
            onContactExpand = { id -> expandedContactId = if (expandedContactId == id) null else id },
            onShowInfo = { contact -> selectedInfoContact = contact }
          )
        }

        ContactsSubView.GROUPS -> {
          GroupsListView(
            contacts = contacts,
            cardBg = cardBg,
            iconCircleBg = iconCircleBg,
            textMuted = textMuted,
            cardShape = cardShape,
            isM3E = isM3E,
            onBack = { currentView = ContactsSubView.MAIN },
            onSelectGroup = { groupName ->
              selectedGroup = groupName
              currentView = ContactsSubView.GROUP_DETAIL
            }
          )
        }

        ContactsSubView.GROUP_DETAIL -> {
          val groupName = selectedGroup ?: "Группа"
          val groupContacts = remember(contacts, groupName) {
            when (groupName) {
              "Семья" -> contacts.filter { it.name.contains("мама", ignoreCase = true) || it.name.contains("папа", ignoreCase = true) || it.name.contains("сестра", ignoreCase = true) || it.name.contains("брат", ignoreCase = true) || it.name.contains("сын", ignoreCase = true) || it.name.contains("дочь", ignoreCase = true) || it.isFavorite }
              "Работа" -> contacts.filter { it.name.contains("работа", ignoreCase = true) || it.name.contains("коллега", ignoreCase = true) || it.name.contains("офис", ignoreCase = true) || it.phoneType.contains("раб", ignoreCase = true) }
              "Друзья" -> contacts.filter { !it.isFavorite && !it.phoneType.contains("раб", ignoreCase = true) }
              "Мобильные" -> contacts.filter { it.number.isNotBlank() }
              else -> contacts
            }
          }

          GroupDetailView(
            groupName = groupName,
            contacts = groupContacts,
            cardBg = cardBg,
            dividerColor = dividerColor,
            textMuted = textMuted,
            callPrimary = callPrimary,
            cardShape = cardShape,
            isM3E = isM3E,
            expandedContactId = expandedContactId,
            onBack = { currentView = ContactsSubView.GROUPS },
            onContactClick = onContactClick,
            onContactExpand = { id -> expandedContactId = if (expandedContactId == id) null else id },
            onShowInfo = { contact -> selectedInfoContact = contact }
          )
        }
      }
    }

    selectedInfoContact?.let { contact ->
      AlertDialog(
        onDismissRequest = { selectedInfoContact = null },
        title = { Text(text = contact.name, fontWeight = FontWeight.Bold) },
        text = {
          Column {
            Text(text = stringResource(R.string.mobile_phone), fontSize = 13.sp, color = textMuted)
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
            Text(stringResource(R.string.call), color = callPrimary)
          }
        },
        dismissButton = {
          Row {
            TextButton(
              onClick = {
                val num = contact.number
                selectedInfoContact = null
                SmsHelper.openSmsConversation(context, num)
              }
            ) {
              Text(stringResource(R.string.message), color = Color(0xFF2A7FF6))
            }
            Spacer(modifier = Modifier.width(4.dp))
            TextButton(onClick = { selectedInfoContact = null }) {
              Text(stringResource(R.string.close))
            }
          }
        }
      )
    }
  }
}

@Composable
private fun MainContactsView(
  contacts: List<ContactItem>,
  favoritesCount: Int,
  searchQuery: String,
  isSearchVisible: Boolean,
  expandedContactId: Long?,
  cardBg: Color,
  iconCircleBg: Color,
  dividerColor: Color,
  textMuted: Color,
  callPrimary: Color,
  cardShape: RoundedCornerShape,
  isM3E: Boolean,
  onSearchQueryChange: (String) -> Unit,
  onToggleSearch: () -> Unit,
  onRefresh: () -> Unit,
  onRequestDefaultDialer: () -> Unit,
  onOpenAbout: () -> Unit,
  onNavigateFavorites: () -> Unit,
  onNavigateGroups: () -> Unit,
  onContactClick: (number: String, name: String?, photoUri: String?) -> Unit,
  onContactExpand: (Long) -> Unit,
  onShowInfo: (ContactItem) -> Unit
) {
  val context = LocalContext.current
  var isMenuExpanded by remember { mutableStateOf(false) }

  val filteredContacts = remember(contacts, searchQuery) {
    if (searchQuery.isBlank()) {
      contacts.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    } else {
      contacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.number.contains(searchQuery)
      }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
  }

  val groupedContacts = remember(filteredContacts) {
    filteredContacts.groupBy { contact ->
      val firstChar = contact.name.trim().firstOrNull()?.uppercaseChar()
      if (firstChar != null && (firstChar.isLetter() || firstChar in 'А'..'Я' || firstChar == 'Ё')) {
        firstChar.toString()
      } else {
        "#"
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 16.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(R.string.app_name),
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )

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
          contentDescription = stringResource(R.string.add_contact),
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(26.dp)
        )
      }

      IconButton(onClick = onToggleSearch) {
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
              onOpenAbout()
            }
          )
        }
      }
    }

    AnimatedVisibility(
      visible = isSearchVisible || searchQuery.isNotEmpty(),
      enter = fadeIn(),
      exit = fadeOut()
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text(stringResource(R.string.search_contacts), color = textMuted, fontSize = 14.sp) },
        leadingIcon = {
          Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = textMuted)
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChange("") }) {
              Icon(imageVector = Icons.Rounded.Close, contentDescription = null, tint = textMuted, modifier = Modifier.size(18.dp))
            }
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp)
          .testTag("contacts_search_input"),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = cardBg,
          unfocusedContainerColor = cardBg,
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = Color.Transparent
        ),
        singleLine = true
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (searchQuery.isBlank()) {
        // Tile 1: Избранные контакты
        item(key = "tile_favorites") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(cardShape)
              .background(cardBg)
              .clickable(onClick = onNavigateFavorites)
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag("contacts_tile_favorites"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(if (isM3E) RoundedCornerShape(12.dp) else CircleShape)
                .background(Color(0xFFFFB800)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
              )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Избранные контакты",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = if (favoritesCount > 0) "$favoritesCount контактов" else "Быстрый доступ",
                color = textMuted,
                fontSize = 12.sp
              )
            }

            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = null,
              tint = textMuted,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        // Tile 2: Группы контактов
        item(key = "tile_groups") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(cardShape)
              .background(cardBg)
              .clickable(onClick = onNavigateGroups)
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag("contacts_tile_groups"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(if (isM3E) RoundedCornerShape(12.dp) else CircleShape)
                .background(iconCircleBg),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
              )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Группы контактов",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = "Семья, Работа, Друзья...",
                color = textMuted,
                fontSize = 12.sp
              )
            }

            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = null,
              tint = textMuted,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      if (filteredContacts.isEmpty()) {
        item {
          Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 24.dp)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = stringResource(R.string.no_contacts),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = stringResource(R.string.no_results),
                fontSize = 13.sp,
                color = textMuted,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      }

      groupedContacts.forEach { (letter, contactsInGroup) ->
        item(key = "letter_header_$letter") {
          Text(
            text = letter,
            color = textMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
          )
        }

        item(key = "group_card_$letter") {
          Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              contactsInGroup.forEachIndexed { index, contact ->
                val isExpanded = expandedContactId == contact.id
                ContactRowItem(
                  contact = contact,
                  isExpanded = isExpanded,
                  callPrimary = callPrimary,
                  isM3E = isM3E,
                  onRowClick = { onContactExpand(contact.id) },
                  onCallClick = { onContactClick(contact.number, contact.name, contact.photoUri) },
                  onSmsClick = {
                    SmsHelper.openSmsConversation(context, contact.number)
                  },
                  onInfoClick = { onShowInfo(contact) }
                )
                if (index < contactsInGroup.size - 1) {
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
      }

      item {
        Spacer(modifier = Modifier.height(110.dp))
      }
    }
  }
}

@Composable
private fun FavoritesContactsView(
  contacts: List<ContactItem>,
  cardBg: Color,
  dividerColor: Color,
  textMuted: Color,
  callPrimary: Color,
  cardShape: RoundedCornerShape,
  isM3E: Boolean,
  expandedContactId: Long?,
  onBack: () -> Unit,
  onContactClick: (number: String, name: String?, photoUri: String?) -> Unit,
  onContactExpand: (Long) -> Unit,
  onShowInfo: (ContactItem) -> Unit
) {
  val context = LocalContext.current

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 16.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Назад",
          tint = MaterialTheme.colorScheme.onBackground
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      Text(
        text = "Избранные контакты",
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )

      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0xFFFFB800).copy(alpha = 0.16f))
          .padding(horizontal = 10.dp, vertical = 4.dp)
      ) {
        Text(
          text = "${contacts.size}",
          color = Color(0xFFFFB800),
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }

    if (contacts.isEmpty()) {
      Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 24.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = Color(0xFFFFB800),
            modifier = Modifier.size(52.dp)
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "В избранном пока пусто",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Откройте контакт в общем списке и нажмите звёздочку для быстрого доступа",
            fontSize = 13.sp,
            color = textMuted,
            textAlign = TextAlign.Center
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        item {
          Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              contacts.forEachIndexed { index, contact ->
                val isExpanded = expandedContactId == contact.id
                ContactRowItem(
                  contact = contact,
                  isExpanded = isExpanded,
                  callPrimary = callPrimary,
                  isM3E = isM3E,
                  onRowClick = { onContactExpand(contact.id) },
                  onCallClick = { onContactClick(contact.number, contact.name, contact.photoUri) },
                  onSmsClick = {
                    SmsHelper.openSmsConversation(context, contact.number)
                  },
                  onInfoClick = { onShowInfo(contact) }
                )
                if (index < contacts.size - 1) {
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

        item {
          Spacer(modifier = Modifier.height(110.dp))
        }
      }
    }
  }
}

@Composable
private fun GroupsListView(
  contacts: List<ContactItem>,
  cardBg: Color,
  iconCircleBg: Color,
  textMuted: Color,
  cardShape: RoundedCornerShape,
  isM3E: Boolean,
  onBack: () -> Unit,
  onSelectGroup: (String) -> Unit
) {
  val groupsData = remember(contacts) {
    listOf(
      Triple("Семья", Icons.Rounded.Favorite, contacts.count { it.name.contains("мама", ignoreCase = true) || it.name.contains("папа", ignoreCase = true) || it.name.contains("сестра", ignoreCase = true) || it.name.contains("брат", ignoreCase = true) || it.name.contains("сын", ignoreCase = true) || it.name.contains("дочь", ignoreCase = true) || it.isFavorite }),
      Triple("Работа", Icons.Rounded.Work, contacts.count { it.name.contains("работа", ignoreCase = true) || it.name.contains("коллега", ignoreCase = true) || it.name.contains("офис", ignoreCase = true) || it.phoneType.contains("раб", ignoreCase = true) }),
      Triple("Друзья", Icons.Rounded.Group, contacts.count { !it.isFavorite && !it.phoneType.contains("раб", ignoreCase = true) }),
      Triple("Мобильные", Icons.Rounded.Phone, contacts.count { it.number.isNotBlank() })
    )
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 16.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Назад",
          tint = MaterialTheme.colorScheme.onBackground
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      Text(
        text = "Группы контактов",
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      itemsIndexed(groupsData) { _, (groupName, icon, count) ->
        Card(
          shape = cardShape,
          colors = CardDefaults.cardColors(containerColor = cardBg),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectGroup(groupName) }
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(if (isM3E) RoundedCornerShape(14.dp) else CircleShape)
                .background(iconCircleBg),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
              )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = groupName,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
              )
              Text(
                text = "$count контактов",
                fontSize = 13.sp,
                color = textMuted
              )
            }

            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = null,
              tint = textMuted,
              modifier = Modifier.size(22.dp)
            )
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(110.dp))
      }
    }
  }
}

@Composable
private fun GroupDetailView(
  groupName: String,
  contacts: List<ContactItem>,
  cardBg: Color,
  dividerColor: Color,
  textMuted: Color,
  callPrimary: Color,
  cardShape: RoundedCornerShape,
  isM3E: Boolean,
  expandedContactId: Long?,
  onBack: () -> Unit,
  onContactClick: (number: String, name: String?, photoUri: String?) -> Unit,
  onContactExpand: (Long) -> Unit,
  onShowInfo: (ContactItem) -> Unit
) {
  val context = LocalContext.current

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 16.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Назад",
          tint = MaterialTheme.colorScheme.onBackground
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      Text(
        text = groupName,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )

      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
          .padding(horizontal = 10.dp, vertical = 4.dp)
      ) {
        Text(
          text = "${contacts.size}",
          color = MaterialTheme.colorScheme.primary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }

    if (contacts.isEmpty()) {
      Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 24.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Icon(
            imageVector = Icons.Rounded.Contacts,
            contentDescription = null,
            tint = textMuted,
            modifier = Modifier.size(52.dp)
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "В группе \"$groupName\" нет контактов",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        item {
          Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              contacts.forEachIndexed { index, contact ->
                val isExpanded = expandedContactId == contact.id
                ContactRowItem(
                  contact = contact,
                  isExpanded = isExpanded,
                  callPrimary = callPrimary,
                  isM3E = isM3E,
                  onRowClick = { onContactExpand(contact.id) },
                  onCallClick = { onContactClick(contact.number, contact.name, contact.photoUri) },
                  onSmsClick = {
                    SmsHelper.openSmsConversation(context, contact.number)
                  },
                  onInfoClick = { onShowInfo(contact) }
                )
                if (index < contacts.size - 1) {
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

        item {
          Spacer(modifier = Modifier.height(110.dp))
        }
      }
    }
  }
}

@Composable
private fun ContactRowItem(
  contact: ContactItem,
  isExpanded: Boolean,
  callPrimary: Color,
  isM3E: Boolean,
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
  val buttonBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant else if (isDark) Color(0xFF2A2A30) else Color(0xFFE5E5EA)
  val expandedBg = if (isM3E) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else if (isDark) Color(0xFF1E1E24) else Color(0xFFF5F5FA)
  val avatarShape = if (isM3E) RoundedCornerShape(14.dp) else CircleShape

  val rowBackground by animateColorAsState(
    targetValue = if (isExpanded) expandedBg else Color.Transparent,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "contact_row_bg"
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .animateContentSize(
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioLowBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
      .background(rowBackground)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f)),
        onClick = onRowClick
      )
      .padding(horizontal = 18.dp, vertical = if (isExpanded) 16.dp else 12.dp)
  ) {
    if (!isExpanded) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(avatarShape)
            .background(avatarColor),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = initial,
            color = Color.White,
            fontSize = 18.sp,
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

        if (contact.isFavorite) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = Color(0xFFFFB800),
            modifier = Modifier.size(16.dp)
          )
        }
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
              text = "${stringResource(R.string.mobile)} ... ${contact.number}",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 13.sp
            )
          }

          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(avatarShape)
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
              contentDescription = stringResource(R.string.call),
              tint = callPrimary,
              modifier = Modifier.size(22.dp)
            )
          }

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
              contentDescription = stringResource(R.string.message),
              tint = Color(0xFF2A7FF6),
              modifier = Modifier.size(20.dp)
            )
          }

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

private fun getAvatarColor(name: String): Color {
  val colors = listOf(
    Color(0xFF5C6BC0),
    Color(0xFF42A5F5),
    Color(0xFF26A69A),
    Color(0xFF66BB6A),
    Color(0xFFFFA726),
    Color(0xFFEC407A),
    Color(0xFFAB47BC),
    Color(0xFF26C6DA)
  )
  val hash = name.hashCode()
  val index = kotlin.math.abs(hash) % colors.size
  return colors[index]
}
