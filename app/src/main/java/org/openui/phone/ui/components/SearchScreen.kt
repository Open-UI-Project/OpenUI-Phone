package org.openui.phone.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.openui.phone.R
import org.openui.phone.model.ContactItem
import org.openui.phone.model.RecentCall
import org.openui.phone.ui.theme.AppThemeMode
import org.openui.phone.ui.theme.DialerGreen
import org.openui.phone.ui.theme.DialerRed
import org.openui.phone.ui.theme.LightBackground
import org.openui.phone.ui.theme.LocalAppThemeMode
import org.openui.phone.ui.theme.LocalAppWallpaperActive
import org.openui.phone.ui.theme.PureBlackBackground
import org.openui.phone.util.PhoneNumbers
import org.openui.phone.util.SmsHelper

/** One entry of the horizontal «Недавние контакты» strip. */
private data class RecentContactEntry(
  val key: String,
  val name: String,
  val number: String,
  val photoUri: String?
)

/**
 * Full screen search: opens above the tabs, focuses the field immediately (so
 * the keyboard slides up on its own) and lets the user either scroll through
 * the recent contacts strip or type a name / number.
 *
 * Results behave exactly like the Recents tab: a rounded card that expands into
 * «Позвонить / Написать / Подробнее» on tap, where the last action opens the
 * contact card (with the edit pencil on the right and the full call history of
 * that person).
 */
@Composable
fun SearchScreen(
  contacts: List<ContactItem>,
  recents: List<RecentCall>,
  bottomContentPadding: Dp = 0.dp,
  backHandlerEnabled: Boolean = true,
  onDismiss: () -> Unit,
  onCall: (number: String, name: String?, photoUri: String?) -> Unit,
  onOpenContactCard: (ContactItem) -> Unit,
  onOpenUnknownCall: (RecentCall) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val isDark = isSystemInDarkTheme()
  val isM3E = LocalAppThemeMode.current == AppThemeMode.MATERIAL_3_EXPRESSIVE

  var query by remember { mutableStateOf("") }
  var expandedKey by remember { mutableStateOf<String?>(null) }

  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current

  LaunchedEffect(Unit) {
    delay(140)
    focusRequester.requestFocus()
    keyboardController?.show()
  }

  BackHandler(enabled = backHandlerEnabled) { onDismiss() }

  val screenBg = if (LocalAppWallpaperActive.current) {
    Color.Transparent
  } else if (isM3E) {
    MaterialTheme.colorScheme.background
  } else if (isDark) {
    PureBlackBackground
  } else {
    LightBackground
  }
  // Material 3 Expressive paints the field with the Monet palette; OpenUI keeps
  // its green brand accent.
  val accent = if (isM3E) MaterialTheme.colorScheme.primary else DialerGreen
  val fieldBg = if (isM3E) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else if (isDark) {
    Color(0xFF1E1E22)
  } else {
    Color(0xFFF2F2F7)
  }
  val cardBg = if (isM3E) {
    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
  } else if (isDark) {
    Color(0xFF161618)
  } else {
    Color.White
  }
  val buttonBg = if (isM3E) {
    MaterialTheme.colorScheme.surfaceVariant
  } else if (isDark) {
    Color(0xFF2A2A30)
  } else {
    Color(0xFFF2F2F7)
  }
  val expandedBg = if (isM3E) {
    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
  } else if (isDark) {
    Color(0xFF1E1E24)
  } else {
    Color(0xFFF5F5FA)
  }
  val dividerColor = if (isM3E) {
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
  } else if (isDark) {
    Color(0xFF26262C)
  } else {
    Color(0xFFE5E5EA)
  }
  val textMuted = if (isM3E) {
    MaterialTheme.colorScheme.onSurfaceVariant
  } else if (isDark) {
    Color(0xFF8E8E93)
  } else {
    Color(0xFF6E6E73)
  }
  val callPrimary = accent

  val trimmedQuery = query.trim()
  val queryDigits = remember(trimmedQuery) { PhoneNumbers.digits(trimmedQuery) }

  // Recent contacts: newest calls first, one tile per subscriber.
  val recentContacts = remember(recents, contacts) {
    recents
      .map { call ->
        val known = contacts.firstOrNull { PhoneNumbers.matches(it.number, call.number) }
        RecentContactEntry(
          key = "recent_${call.id}",
          name = known?.name?.takeIf { it.isNotBlank() } ?: call.name,
          number = known?.number?.takeIf { it.isNotBlank() } ?: call.number,
          photoUri = known?.photoUri ?: call.photoUri
        )
      }
      .distinctBy { PhoneNumbers.tenKey(it.number) }
      .take(14)
  }

  val matchingContacts = remember(contacts, trimmedQuery, queryDigits) {
    if (trimmedQuery.isBlank()) {
      emptyList()
    } else {
      contacts
        .filter { contact ->
          contact.name.contains(trimmedQuery, ignoreCase = true) ||
            contact.number.contains(trimmedQuery) ||
            (queryDigits.isNotEmpty() && PhoneNumbers.digits(contact.number).contains(queryDigits))
        }
        .distinctBy { it.id }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
  }

  val matchingCalls = remember(recents, trimmedQuery, queryDigits) {
    if (trimmedQuery.isBlank()) {
      emptyList()
    } else {
      recents.filter { call ->
        call.displayName.contains(trimmedQuery, ignoreCase = true) ||
          call.number.contains(trimmedQuery) ||
          (queryDigits.isNotEmpty() && PhoneNumbers.digits(call.number).contains(queryDigits))
      }
    }
  }


  Column(
    modifier = modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("search_back")
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Назад",
          tint = MaterialTheme.colorScheme.onBackground
        )
      }

      OutlinedTextField(
        value = query,
        onValueChange = {
          query = it
          expandedKey = null
        },
        placeholder = {
          Text(
            text = stringResource(R.string.search_everything),
            color = textMuted,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = textMuted
          )
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = {
              query = ""
              expandedKey = null
            }) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.clear),
                tint = textMuted,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = accent,
          unfocusedBorderColor = Color.Transparent,
          focusedContainerColor = fieldBg,
          unfocusedContainerColor = fieldBg,
          cursorColor = accent,
          focusedTextColor = MaterialTheme.colorScheme.onBackground,
          unfocusedTextColor = MaterialTheme.colorScheme.onBackground
        ),
        modifier = Modifier
          .weight(1f)
          .focusRequester(focusRequester)
          .testTag("search_screen_input")
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        bottom = bottomContentPadding + 24.dp
      )
    ) {
      if (trimmedQuery.isBlank()) {
        item(key = "recent_contacts_header") {
          Text(
            text = stringResource(R.string.recent_contacts),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 6.dp)
          )
        }

        if (recentContacts.isEmpty()) {
          item(key = "recent_contacts_empty") {
            Text(
              text = stringResource(R.string.no_recent_calls),
              color = textMuted,
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
            )
          }
        } else {
          item(key = "recent_contacts_row") {
            LazyRow(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("search_recent_contacts"),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
              items(recentContacts, key = { it.key }) { entry ->
                RecentContactTile(
                  entry = entry,
                  isM3E = isM3E,
                  onClick = {
                    query = entry.name.ifBlank { entry.number }
                    expandedKey = null
                  }
                )
              }
            }
          }
        }
      } else {
        if (matchingContacts.isNotEmpty()) {
          item(key = "contacts_header") {
            Text(
              text = stringResource(R.string.tab_contacts),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
            )
          }

          itemsIndexed(
            matchingContacts,
            key = { _, contact -> "contact_${contact.id}" }
          ) { index, contact ->
            val key = "contact_${contact.id}"
            SearchResultRow(
              title = contact.name,
              number = contact.number,
              photoUri = contact.photoUri,
              isMissed = false,
              trailing = null,
              extra = null,
              isExpanded = expandedKey == key,
              isFirst = index == 0,
              isLast = index == matchingContacts.lastIndex,
              showDivider = index > 0,
              cardBg = cardBg,
              buttonBg = buttonBg,
              expandedBg = expandedBg,
              dividerColor = dividerColor,
              callPrimary = callPrimary,
              isM3E = isM3E,
              onToggle = { expandedKey = if (expandedKey == key) null else key },
              onCallClick = { onCall(contact.number, contact.name, contact.photoUri) },
              onSmsClick = { SmsHelper.openSmsConversation(context, contact.number) },
              onDetailsClick = { onOpenContactCard(contact) }
            )
          }
        }

        if (matchingCalls.isNotEmpty()) {
          item(key = "calls_header") {
            Text(
              text = stringResource(R.string.tab_recents),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
            )
          }

          itemsIndexed(
            matchingCalls,
            key = { _, call -> "call_${call.id}" }
          ) { index, call ->
            val key = "call_${call.id}"
            SearchResultRow(
              title = call.displayName,
              number = call.number,
              photoUri = call.photoUri,
              isMissed = call.isMissed,
              trailing = call.time,
              extra = call.callTypeDetails,
              isExpanded = expandedKey == key,
              isFirst = index == 0,
              isLast = index == matchingCalls.lastIndex,
              showDivider = index > 0,
              cardBg = cardBg,
              buttonBg = buttonBg,
              expandedBg = expandedBg,
              dividerColor = dividerColor,
              callPrimary = callPrimary,
              isM3E = isM3E,
              onToggle = { expandedKey = if (expandedKey == key) null else key },
              onCallClick = { onCall(call.number, call.name, call.photoUri) },
              onSmsClick = { SmsHelper.openSmsConversation(context, call.number) },
              onDetailsClick = { onOpenUnknownCall(call) }
            )
          }
        }

        if (matchingContacts.isEmpty() && matchingCalls.isEmpty()) {
          item(key = "no_results") {
            Text(
              text = stringResource(R.string.no_results),
              color = textMuted,
              fontSize = 15.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp)
            )
          }
        }
      }
    }
  }
}

/** Round tile of the «Недавние контакты» strip: avatar above, name below. */
@Composable
private fun RecentContactTile(
  entry: RecentContactEntry,
  isM3E: Boolean,
  onClick: () -> Unit
) {
  Column(
    modifier = Modifier
      .width(76.dp)
      .clip(RoundedCornerShape(18.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
        ),
        onClick = onClick
      )
      .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    ContactAvatar(
      name = entry.name,
      photoUri = entry.photoUri,
      number = entry.number,
      size = 58.dp,
      shape = CircleShape
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = entry.name,
      color = MaterialTheme.colorScheme.onBackground,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )
  }
}

/**
 * One result of the search list: a rounded card while collapsed and the
 * «Позвонить / Написать / Подробнее» row while expanded — the same behaviour
 * as the Recents tab.
 */
@Composable
private fun SearchResultRow(
  title: String,
  number: String,
  photoUri: String?,
  isMissed: Boolean,
  trailing: String?,
  extra: String?,
  isExpanded: Boolean,
  isFirst: Boolean,
  isLast: Boolean,
  showDivider: Boolean,
  cardBg: Color,
  buttonBg: Color,
  expandedBg: Color,
  dividerColor: Color,
  callPrimary: Color,
  isM3E: Boolean,
  onToggle: () -> Unit,
  onCallClick: () -> Unit,
  onSmsClick: () -> Unit,
  onDetailsClick: () -> Unit
) {
  val radius = 22.dp
  val shape = RoundedCornerShape(
    topStart = if (isFirst) radius else 0.dp,
    topEnd = if (isFirst) radius else 0.dp,
    bottomStart = if (isLast) radius else 0.dp,
    bottomEnd = if (isLast) radius else 0.dp
  )

  val rowBackground by animateColorAsState(
    targetValue = if (isExpanded) expandedBg else cardBg,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "search_row_bg"
  )

  val verticalPadding by animateDpAsState(
    targetValue = if (isExpanded) 16.dp else 12.dp,
    animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
    label = "search_row_padding"
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(rowBackground)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f)
        ),
        onClick = onToggle
      )
  ) {
    if (showDivider) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .height(0.5.dp)
          .background(dividerColor)
      )
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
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
        label = "search_row_expand"
      ) { expanded ->
        if (!expanded) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            ContactAvatar(
              name = title,
              photoUri = photoUri,
              number = number,
              size = 40.dp,
              shape = if (isM3E) RoundedCornerShape(12.dp) else CircleShape
            )

            Spacer(modifier = Modifier.width(14.dp))

            Text(
              text = title,
              color = if (isMissed) DialerRed else MaterialTheme.colorScheme.onBackground,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )

            if (trailing != null) {
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = trailing,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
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
                  text = title,
                  color = MaterialTheme.colorScheme.onBackground,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                  text = number,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp
                )

                if (extra != null) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = extra,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                  )
                }
              }

              ContactAvatar(
                name = title,
                photoUri = photoUri,
                number = number,
                size = 44.dp,
                shape = if (isM3E) RoundedCornerShape(14.dp) else CircleShape
              )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically
            ) {
              SearchRowActionButton(
                icon = Icons.Rounded.Phone,
                description = stringResource(R.string.call),
                tint = callPrimary,
                background = buttonBg,
                onClick = onCallClick
              )
              SearchRowActionButton(
                icon = Icons.Rounded.ChatBubble,
                description = stringResource(R.string.message),
                tint = Color(0xFF2A7FF6),
                background = buttonBg,
                onClick = onSmsClick
              )
              SearchRowActionButton(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                description = stringResource(R.string.info),
                tint = MaterialTheme.colorScheme.onBackground,
                background = buttonBg,
                onClick = onDetailsClick
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchRowActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  tint: Color,
  background: Color,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(CircleShape)
      .background(background)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = description,
      tint = tint,
      modifier = Modifier.size(21.dp)
    )
  }
}

