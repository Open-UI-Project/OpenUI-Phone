package org.openui.phone.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import org.openui.phone.model.RecentCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

interface CallLogRepository {
    fun getCallLogs(context: Context): Flow<List<RecentCall>>
}

class CallLogRepositoryImpl : CallLogRepository {
    override fun getCallLogs(context: Context): Flow<List<RecentCall>> = flow {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CALL_LOG
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            emit(emptyList())
            return@flow
        }

        val callList = mutableListOf<RecentCall>()
        val contentResolver = context.contentResolver

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        try {
            val cursor = contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )

            cursor?.use { c ->
                val idIdx = c.getColumnIndex(CallLog.Calls._ID)
                val numIdx = c.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeIdx = c.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = c.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = c.getColumnIndex(CallLog.Calls.DURATION)

                val todayCal = Calendar.getInstance()
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                val dateFormat = SimpleDateFormat("d MMMM yyyy", Locale("ru"))

                while (c.moveToNext() && callList.size < 250) {
                    val id = if (idIdx >= 0) c.getLong(idIdx) else System.currentTimeMillis()
                    val number = if (numIdx >= 0) (c.getString(numIdx) ?: "") else ""
                    var name = if (nameIdx >= 0) c.getString(nameIdx) else null

                    if (name.isNullOrBlank()) {
                        name = if (number.isNotBlank()) number else "Неизвестно"
                    }

                    val callType = if (typeIdx >= 0) c.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
                    val timestamp = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()
                    val durationSec = if (durIdx >= 0) c.getLong(durIdx) else 0L

                    val callCal = Calendar.getInstance().apply { timeInMillis = timestamp }
                    val dateGroup = when {
                        todayCal.get(Calendar.YEAR) == callCal.get(Calendar.YEAR) &&
                        todayCal.get(Calendar.DAY_OF_YEAR) == callCal.get(Calendar.DAY_OF_YEAR) -> "Сегодня"

                        todayCal.get(Calendar.YEAR) == callCal.get(Calendar.YEAR) &&
                        todayCal.get(Calendar.DAY_OF_YEAR) - callCal.get(Calendar.DAY_OF_YEAR) == 1 -> "Вчера"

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

                    callList.add(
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
        } catch (_: Exception) {
        }

        emit(callList)
    }.flowOn(Dispatchers.IO)
}
