package org.openui.phone.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.openui.phone.model.ContactItem
import org.openui.phone.repository.ContactDetails
import org.openui.phone.repository.ContactPhoneDraft
import org.openui.phone.repository.ContactsRepository
import org.openui.phone.util.AppContactPhotoStore
import org.openui.phone.util.ContactsStorage
import org.openui.phone.util.ContactsStorageStore
import org.openui.phone.util.SimContactsStore

@Composable
fun ContactEditView(
  contact: ContactItem?,
  isM3E: Boolean,
  initialNumber: String? = null,
  bottomContentPadding: Dp = 0.dp,
  onCancel: () -> Unit,
  onSaved: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val contactId = contact?.id ?: 0L
  var details by remember(contactId) { mutableStateOf<ContactDetails?>(null) }
  var initialized by remember(contactId) { mutableStateOf(contact == null) }

  var givenName by remember(contactId) { mutableStateOf("") }
  var familyName by remember(contactId) { mutableStateOf("") }
  var email by remember(contactId) { mutableStateOf("") }
  var phones by remember(contactId) {
    mutableStateOf(
      listOf(ContactPhoneDraft(number = initialNumber.orEmpty()))
    )
  }
  var pickedPhoto by remember(contactId) { mutableStateOf<Uri?>(null) }
  var removePhoto by remember(contactId) { mutableStateOf(false) }
  // A contact that is not in the ContactsProvider (SIM / eSIM phone book entry,
  // or a freshly created row that is not aggregated yet).
  var isSimContact by remember(contactId) { mutableStateOf(false) }

  LaunchedEffect(contactId) {
    if (contactId <= 0L) return@LaunchedEffect
    val loaded = withContext(Dispatchers.IO) { ContactsRepository.loadDetails(context, contactId) }
    details = loaded
    if (initialized) return@LaunchedEffect

    if (loaded != null) {
      val fallbackParts = contact?.name.orEmpty().trim().split(" ")
        .filter { it.isNotBlank() }
      givenName = loaded.givenName.ifBlank { fallbackParts.firstOrNull().orEmpty() }
      familyName = loaded.familyName.ifBlank { fallbackParts.drop(1).joinToString(" ") }
      email = loaded.email
      phones = if (loaded.phones.isEmpty()) {
        listOf(ContactPhoneDraft(number = contact?.number.orEmpty()))
      } else {
        loaded.phones.map { ContactPhoneDraft(it.dataId, it.number, it.label) }
      }
      initialized = true
    } else if (contact != null) {
      // Not found in the provider — it lives on the SIM card (ADN), so fill the
      // form from the list entry instead of showing an empty editor.
      isSimContact = true
      val parts = contact.name.trim().split(" ").filter { it.isNotBlank() }
      givenName = parts.firstOrNull().orEmpty()
      familyName = parts.drop(1).joinToString(" ")
      phones = listOf(ContactPhoneDraft(number = contact.number))
      initialized = true
    }
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri ->
    if (uri != null) {
      pickedPhoto = uri
      removePhoto = false
    }
  }

  val canSave = givenName.isNotBlank() || familyName.isNotBlank() || phones.any { it.number.isNotBlank() }
  val previewPhoto = when {
    pickedPhoto != null -> pickedPhoto?.toString()
    removePhoto -> null
    else -> details?.photoUri ?: contact?.photoUri
  }
  val displayName = listOf(givenName, familyName)
    .filter { it.isNotBlank() }
    .joinToString(" ")
    .ifBlank { contact?.name ?: "Новый контакт" }

  fun save() {
    if (!canSave) return
    val cleanPhones = phones.filter { it.number.isNotBlank() }
    val fullName = listOf(givenName.trim(), familyName.trim())
      .filter { it.isNotBlank() }
      .joinToString(" ")
    val storage = ContactsStorageStore.storage.value
    val photoBytes = pickedPhoto?.let { ContactsRepository.encodeContactPhoto(context, it) }

    if (contact == null) {
      val created = ContactsRepository.createContact(
        context = context,
        givenName = givenName,
        familyName = familyName,
        phones = cleanPhones.map { it.number },
        email = email,
        photoBytes = photoBytes,
        storage = storage
      )
      when (created) {
        org.openui.phone.repository.CreateContactResult.SAVED_LOCAL_AND_SIM -> {
          Toast.makeText(context, "Сохранено на SIM и в телефонной книге", Toast.LENGTH_LONG).show()
          onSaved()
        }
        org.openui.phone.repository.CreateContactResult.SAVED_LOCAL -> {
          val message = if (storage == ContactsStorage.SIM) {
            "SIM отклонила запись — контакт сохранён локально"
          } else {
            "Контакт сохранён"
          }
          Toast.makeText(context, message, Toast.LENGTH_LONG).show()
          onSaved()
        }
        org.openui.phone.repository.CreateContactResult.FAILED -> {
          Toast.makeText(context, "Не удалось сохранить контакт", Toast.LENGTH_SHORT).show()
        }
      }
      return
    }

    // Contact stored on SIM/eSIM: update it through the SIM phone book.
    var updatedOnSim = false
    if (isSimContact) {
      val newNumber = cleanPhones.firstOrNull()?.number ?: contact.number
      updatedOnSim = SimContactsStore.update(
        context,
        oldNumber = contact.number,
        newNumber = newNumber,
        name = fullName.ifBlank { contact.name }
      )
      if (updatedOnSim) {
        photoBytes?.let { AppContactPhotoStore.save(context, newNumber, it) }
        Toast.makeText(context, "Сохранено на SIM", Toast.LENGTH_LONG).show()
        onSaved()
        return
      }
      // The SIM refused the write — keep the data as a normal local contact so
      // nothing the user typed is lost.
      val created = ContactsRepository.createContact(
        context = context,
        givenName = givenName,
        familyName = familyName,
        phones = cleanPhones.map { it.number },
        email = email,
        photoBytes = photoBytes,
        storage = ContactsStorage.DEVICE
      )
      val savedLocally = created != org.openui.phone.repository.CreateContactResult.FAILED
      Toast.makeText(
        context,
        if (savedLocally) {
          "SIM отклонила запись — контакт сохранён в памяти телефона"
        } else {
          "Не удалось сохранить контакт"
        },
        Toast.LENGTH_LONG
      ).show()
      if (savedLocally) onSaved()
      return
    }

    if (storage == ContactsStorage.SIM) {
      val oldNumber = details?.phones?.firstOrNull()?.number.orEmpty()
      val newNumber = cleanPhones.firstOrNull()?.number ?: oldNumber
      updatedOnSim = SimContactsStore.update(
        context,
        oldNumber = oldNumber,
        newNumber = newNumber,
        name = fullName
      ) && SimContactsStore.contains(context, newNumber)
      if (updatedOnSim) {
        photoBytes?.let { AppContactPhotoStore.save(context, newNumber, it) }
      }
    }

    val saved = ContactsRepository.saveContact(
      context = context,
      contactId = contact.id,
      givenName = givenName,
      familyName = familyName,
      phones = cleanPhones,
      email = email
    )
    if (saved) {
      val photo = pickedPhoto
      if (photo != null) {
        val bytes = photoBytes ?: ContactsRepository.encodeContactPhoto(context, photo)
        if (bytes != null) {
          ContactsRepository.savePhoto(context, contact.id, photo)
          cleanPhones.firstOrNull()?.number?.let { AppContactPhotoStore.save(context, it, bytes) }
        }
      } else if (removePhoto) {
        ContactsRepository.removePhoto(context, contact.id)
        cleanPhones.firstOrNull()?.number?.let { AppContactPhotoStore.delete(context, it) }
      }
      val message = when {
        updatedOnSim -> "Сохранено на SIM и в телефонной книге"
        storage == ContactsStorage.SIM -> "SIM отклонила запись — сохранено локально"
        else -> "Контакт сохранён"
      }
      Toast.makeText(context, message, Toast.LENGTH_LONG).show()
      onSaved()
    } else {
      Toast.makeText(context, "Не удалось сохранить контакт", Toast.LENGTH_SHORT).show()
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        if (org.openui.phone.ui.theme.LocalAppWallpaperActive.current) {
          Color.Transparent
        } else if (isM3E) {
          MaterialTheme.colorScheme.background
        } else if (androidx.compose.foundation.isSystemInDarkTheme()) {
          org.openui.phone.ui.theme.PureBlackBackground
        } else {
          org.openui.phone.ui.theme.LightBackground
        }
      )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    IconButton(onClick = onCancel, modifier = Modifier.testTag("contact_edit_cancel_top")) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Отмена",
        tint = MaterialTheme.colorScheme.onBackground
      )
    }
    Text(
      text = if (contact == null) "Новый контакт" else "Изменить контакт",
      fontSize = 18.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onBackground,
      modifier = Modifier
        .weight(1f)
        .padding(start = 4.dp)
    )
    if (isM3E) {
      TextButton(onClick = { save() }, enabled = canSave) {
        Text("Сохранить", fontWeight = FontWeight.Bold)
      }
    }
  }

  Column(
    modifier = Modifier
      .weight(1f)
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp)
  ) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      Box(
        modifier = Modifier
          .size(112.dp)
          .clip(CircleShape)
          .clickable { photoPicker.launch("image/*") },
        contentAlignment = Alignment.Center
      ) {
        ContactAvatar(
          name = displayName,
          photoUri = previewPhoto,
          size = 112.dp,
          shape = CircleShape,
          number = phones.firstOrNull()?.number?.takeIf { it.isNotBlank() } ?: contact?.number
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center
    ) {
      TextButton(onClick = { photoPicker.launch("image/*") }) {
        Text("Сменить фото")
      }
      if (previewPhoto != null) {
        TextButton(onClick = {
          pickedPhoto = null
          removePhoto = true
        }) {
          Text("Удалить фото", color = MaterialTheme.colorScheme.error)
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
      value = givenName,
      onValueChange = { givenName = it },
      label = { Text("Имя") },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("contact_edit_given_name")
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = familyName,
      onValueChange = { familyName = it },
      label = { Text("Фамилия") },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("contact_edit_family_name")
    )

    Spacer(modifier = Modifier.height(18.dp))

    Text(
      text = "Телефоны",
      fontSize = 13.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary
    )


    Spacer(modifier = Modifier.height(6.dp))

    phones.forEachIndexed { index, draft ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedTextField(
          value = draft.number,
          onValueChange = { value ->
            phones = phones.toMutableList().also { list ->
              list[index] = list[index].copy(number = value)
            }
          },
          label = { Text(if (index == 0) "Номер телефона" else "Доп. номер") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("contact_edit_phone_$index")
        )
        if (phones.size > 1) {
          IconButton(
            onClick = {
              phones = phones.toMutableList().also { it.removeAt(index) }
            }
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Удалить номер",
              tint = MaterialTheme.colorScheme.error
            )
          }
        }
      }
    }

    TextButton(
      onClick = { phones = phones + ContactPhoneDraft() },
      modifier = Modifier.testTag("contact_edit_add_phone")
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text("Добавить номер")
    }

    Spacer(modifier = Modifier.height(6.dp))

    OutlinedTextField(
      value = email,
      onValueChange = { email = it },
      label = { Text("Электронная почта") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("contact_edit_email")
    )

    Spacer(modifier = Modifier.height(22.dp))

    if (!isM3E) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedButton(
          onClick = onCancel,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.weight(1f)
        ) {
          Text("Отмена")
        }
        Button(
          onClick = { save() },
          enabled = canSave,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("contact_edit_save")
        ) {
          Text("Сохранить")
        }
      }
    }

    Spacer(modifier = Modifier.height(bottomContentPadding + 90.dp))
  }
  }
}

