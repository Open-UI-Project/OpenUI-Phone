package org.openui.phone.viewmodel

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.provider.CallLog
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.openui.phone.model.CallStatus
import org.openui.phone.model.ContactItem
import org.openui.phone.model.DialerTab
import org.openui.phone.model.RecentCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DialerViewModel : ViewModel() {

  private var toneGenerator: ToneGenerator? = try {
    ToneGenerator(AudioManager.STREAM_MUSIC, 20)
  } catch (_: Exception) {
    null
  }

  private val _rawNumber = MutableStateFlow("")
  val rawNumber: StateFlow<String> = _rawNumber.asStateFlow()

  private val _selectedTab = MutableStateFlow(DialerTab.DIALPAD)
  val selectedTab: StateFlow<DialerTab> = _selectedTab.asStateFlow()

  private val _callStatus = MutableStateFlow<CallStatus>(CallStatus.Idle)
  val callStatus: StateFlow<CallStatus> = _callStatus.asStateFlow()

  private val _recents = MutableStateFlow<List<RecentCall>>(emptyList())
  val recents: StateFlow<List<RecentCall>> = _recents.asStateFlow()

  private val _contacts = MutableStateFlow<List<ContactItem>>(emptyList())
  val contacts: StateFlow<List<ContactItem>> = _contacts.asStateFlow()

  fun loadCallLogs(context: Context) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
      return
    }

    viewModelScope.launch(Dispatchers.IO) {
      try {
        val cursor = context.contentResolver.query(
          CallLog.Calls.CONTENT_URI,
          arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
          ),
          null,
          null,
          "${CallLog.Calls.DATE} DESC"
        )

        val rawList = mutableListOf<RecentCall>()
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEEE, d MMMM", Locale("ru"))
        val todayStr = "Сегодня"
        val yesterdayStr = "Вчера"

        val nowCal = Calendar.getInstance()
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        cursor?.use { c ->
          val idIdx = c.getColumnIndex(CallLog.Calls._ID)
          val nameIdx = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
          val numIdx = c.getColumnIndex(CallLog.Calls.NUMBER)
          val typeIdx = c.getColumnIndex(CallLog.Calls.TYPE)
          val dateIdx = c.getColumnIndex(CallLog.Calls.DATE)
          val durIdx = c.getColumnIndex(CallLog.Calls.DURATION)

          while (c.moveToNext() && rawList.size < 200) {
            val id = if (idIdx >= 0) c.getLong(idIdx) else System.currentTimeMillis()
            val number = if (numIdx >= 0) (c.getString(numIdx) ?: "") else ""
            var name = if (nameIdx >= 0) c.getString(nameIdx) else null

            if (name.isNullOrBlank() && number.isNotBlank()) {
              val cleanNum = number.replace(Regex("[^0-9+]"), "")
              name = _contacts.value.firstOrNull { 
                it.number.replace(Regex("[^0-9+]"), "") == cleanNum 
              }?.name
            }
            if (name.isNullOrBlank()) {
              name = if (number.isNotBlank()) number else "Неизвестно"
            }

            val callType = if (typeIdx >= 0) c.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
            val timestamp = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()
            val durationSec = if (durIdx >= 0) c.getLong(durIdx) else 0L

            val callCal = Calendar.getInstance().apply { timeInMillis = timestamp }
            val dateGroup = when {
              isSameDay(nowCal, callCal) -> todayStr
              isSameDay(yesterdayCal, callCal) -> yesterdayStr
              else -> dateFormat.format(callCal.time)
            }

            val timeStr = timeFormat.format(callCal.time)
            val isIncoming = callType == CallLog.Calls.INCOMING_TYPE || callType == CallLog.Calls.MISSED_TYPE || callType == CallLog.Calls.REJECTED_TYPE
            val isMissed = callType == CallLog.Calls.MISSED_TYPE || callType == CallLog.Calls.REJECTED_TYPE

            val mins = durationSec / 60
            val secs = durationSec % 60
            val durText = if (mins > 0) "$mins мин. $secs сек." else "$secs сек."
            val callTypeDetails = when (callType) {
              CallLog.Calls.INCOMING_TYPE -> "Входящий вызов, $durText"
              CallLog.Calls.OUTGOING_TYPE -> "Исходящий вызов, $durText"
              CallLog.Calls.MISSED_TYPE -> "Пропущенный вызов"
              CallLog.Calls.REJECTED_TYPE -> "Отклоненный вызов"
              else -> "Вызов, $durText"
            }

            rawList.add(
              RecentCall(
                id = id,
                name = name,
                number = number,
                time = timeStr,
                dateGroup = dateGroup,
                count = 1,
                callTypeDetails = callTypeDetails,
                phoneType = "Мобильный",
                isIncoming = isIncoming,
                isMissed = isMissed
              )
            )
          }
        }

        val groupedList = mutableListOf<RecentCall>()
        for (call in rawList) {
          val last = groupedList.lastOrNull()
          if (last != null && last.number == call.number && last.dateGroup == call.dateGroup && last.number.isNotBlank()) {
            groupedList[groupedList.size - 1] = last.copy(count = last.count + 1)
          } else {
            groupedList.add(call)
          }
        }

        _recents.value = groupedList
      } catch (_: Exception) {
      }
    }
  }

  private fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
        cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
  }

  fun loadContacts(context: Context) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
      return
    }

    viewModelScope.launch(Dispatchers.IO) {
      try {
        val cursor = context.contentResolver.query(
          android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          arrayOf(
            android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
            android.provider.ContactsContract.CommonDataKinds.Phone.STARRED,
            android.provider.ContactsContract.CommonDataKinds.Phone.PHOTO_URI
          ),
          null,
          null,
          "${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )

        cursor?.use { c ->
          val idIdx = c.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
          val nameIdx = c.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
          val numIdx = c.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
          val starIdx = c.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.STARRED)
          val photoIdx = c.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

          val list = mutableListOf<ContactItem>()
          val seenNumbers = mutableSetOf<String>()

          while (c.moveToNext()) {
            val id = if (idIdx >= 0) c.getLong(idIdx) else System.currentTimeMillis()
            val name = if (nameIdx >= 0) c.getString(nameIdx) else null
            if (name.isNullOrBlank()) continue
            val number = if (numIdx >= 0) c.getString(numIdx) else null
            if (number.isNullOrBlank()) continue
            val isStarred = if (starIdx >= 0) c.getInt(starIdx) == 1 else false
            val photoUri = if (photoIdx >= 0) c.getString(photoIdx) else null

            val cleanNum = number.replace(Regex("[^0-9+]"), "")
            if (cleanNum.isNotEmpty() && !seenNumbers.contains(cleanNum)) {
              seenNumbers.add(cleanNum)
              list.add(ContactItem(id, name, number, isFavorite = isStarred, photoUri = photoUri))
            }
          }

          _contacts.value = list
        }
      } catch (_: Exception) {
      }
    }
  }

  fun onDigitClick(digit: String, context: Context? = null) {
    playDtmfTone(digit, context)
    _rawNumber.update { current ->
      if (current.length < 30) current + digit else current
    }
  }

  fun onDigitLongClick(digit: String, symbol: String = "", context: Context? = null) {
    when {
      digit == "0" && symbol == "+" -> {
        playDtmfTone("0", context)
        _rawNumber.update { current -> current + "+" }
      }
      digit == "1" -> {
        playDtmfTone("1", context)
        initiateCall("900", "Голосовая почта", context)
      }
      else -> {
        onDigitClick(digit, context)
      }
    }
  }

  fun onBackspaceClick(context: Context? = null) {
    playDeleteTone(context)
    _rawNumber.update { current ->
      if (current.isNotEmpty()) current.dropLast(1) else current
    }
  }

  fun onBackspaceLongClick(context: Context? = null) {
    playDeleteTone(context)
    _rawNumber.value = ""
  }

  private fun playDtmfTone(digit: String, context: Context? = null) {
    if (context != null) {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
        return
      }
    }

    val tone = when (digit) {
      "0" -> ToneGenerator.TONE_DTMF_0
      "1" -> ToneGenerator.TONE_DTMF_1
      "2" -> ToneGenerator.TONE_DTMF_2
      "3" -> ToneGenerator.TONE_DTMF_3
      "4" -> ToneGenerator.TONE_DTMF_4
      "5" -> ToneGenerator.TONE_DTMF_5
      "6" -> ToneGenerator.TONE_DTMF_6
      "7" -> ToneGenerator.TONE_DTMF_7
      "8" -> ToneGenerator.TONE_DTMF_8
      "9" -> ToneGenerator.TONE_DTMF_9
      "*" -> ToneGenerator.TONE_DTMF_S
      "#" -> ToneGenerator.TONE_DTMF_P
      else -> ToneGenerator.TONE_PROP_BEEP
    }
    try {
      toneGenerator?.startTone(tone, 80)
    } catch (_: Exception) {}
  }

  private fun playDeleteTone(context: Context? = null) {
    if (context != null) {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
        return
      }
    }

    try {
      toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
    } catch (_: Exception) {}
  }

  override fun onCleared() {
    super.onCleared()
    try {
      toneGenerator?.release()
    } catch (_: Exception) {}
  }

  private val tabStack = java.util.ArrayDeque<DialerTab>()

  fun selectTab(tab: DialerTab) {
    if (_selectedTab.value != tab) {
      tabStack.push(_selectedTab.value)
      _selectedTab.value = tab
    }
  }

  fun navigateBack(): Boolean {
    if (tabStack.isNotEmpty()) {
      _selectedTab.value = tabStack.pop()
      return true
    } else if (_selectedTab.value != DialerTab.RECENTS) {
      _selectedTab.value = DialerTab.RECENTS
      return true
    }
    return false
  }

  fun clearNumber() {
    _rawNumber.value = ""
  }

  fun selectNumber(number: String) {
    _rawNumber.value = number
    _selectedTab.value = DialerTab.DIALPAD
  }

  fun onCallClick(context: Context) {
    val numberToCall = _rawNumber.value.trim()
    if (numberToCall.isEmpty()) return

    val contact = _contacts.value.find { 
      it.number.replace(Regex("[^0-9+]"), "") == numberToCall.replace(Regex("[^0-9+]"), "")
    }

    initiateCall(numberToCall, contact?.name, context, contact?.photoUri)
  }

  fun initiateCall(number: String, name: String? = null, context: Context? = null, photoUri: String? = null) {
    var resolvedName = name
    var resolvedPhoto = photoUri

    val cleanNum = number.replace(Regex("[^0-9+]"), "")
    if (resolvedName.isNullOrBlank() || resolvedName == number) {
      val foundContact = _contacts.value.firstOrNull { c ->
        val cNum = c.number.replace(Regex("[^0-9+]"), "")
        cNum == cleanNum || (cNum.length >= 7 && cleanNum.length >= 7 && cleanNum.endsWith(cNum.takeLast(7)))
      }
      if (foundContact != null) {
        resolvedName = foundContact.name
        if (resolvedPhoto == null) resolvedPhoto = foundContact.photoUri
      } else {
        val foundRecent = _recents.value.firstOrNull { r ->
          val rNum = r.number.replace(Regex("[^0-9+]"), "")
          rNum == cleanNum || (rNum.length >= 7 && cleanNum.length >= 7 && cleanNum.endsWith(rNum.takeLast(7)))
        }
        if (foundRecent != null && foundRecent.name.isNotBlank() && foundRecent.name != foundRecent.number) {
          resolvedName = foundRecent.name
          if (resolvedPhoto == null) resolvedPhoto = foundRecent.photoUri
        }
      }
    }

    val finalName = resolvedName ?: number

    _callStatus.value = CallStatus.Calling(number, finalName)

    viewModelScope.launch {
      val newEntry = RecentCall(
        id = System.currentTimeMillis(),
        name = finalName,
        number = number,
        time = "Только что",
        isIncoming = false,
        isMissed = false,
        photoUri = resolvedPhoto
      )
      _recents.update { list -> listOf(newEntry) + list }
    }

    context?.let { ctx ->
      org.openui.phone.service.InCallManager.startOutgoingCall(ctx, number, finalName, resolvedPhoto)
    }
  }

  fun endCall() {
    _callStatus.value = CallStatus.Idle
    org.openui.phone.service.InCallManager.endCall()
  }
}
