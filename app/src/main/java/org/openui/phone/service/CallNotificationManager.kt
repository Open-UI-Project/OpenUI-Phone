package org.openui.phone.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import org.openui.phone.R
import org.openui.phone.ui.screen.InCallActivity

/**
 * Native call notifications built on NotificationCompat.CallStyle.
 * On Android 12+ SystemUI renders the call controls and (on Android 16+ with
 * POST_PROMOTED_NOTIFICATIONS + setRequestPromotedOngoing) the promoted Live
 * Update / status-bar chip. No overlays, no RemoteViews.
 */
object CallNotificationManager {

  private const val INCOMING_CHANNEL_ID = "incoming_calls_channel_v4"
  private const val INCOMING_SILENT_CHANNEL_ID = "incoming_calls_silent_v3"
  private const val ACTIVE_CHANNEL_ID = "active_calls_channel_v3"
  private const val MISSED_CHANNEL_ID = "missed_calls_channel"

  const val INCOMING_NOTIFICATION_ID = 1001
  const val ACTIVE_NOTIFICATION_ID = 1002
  const val MISSED_NOTIFICATION_BASE_ID = 2000

  fun setupNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
          ?: return

        val ringtoneAttrs = android.media.AudioAttributes.Builder()
          .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
          .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

        val incomingChannel = NotificationChannel(
          INCOMING_CHANNEL_ID,
          "Входящие вызовы",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "Уведомления о входящих звонках"
          setSound(null, ringtoneAttrs)
          enableVibration(true)
          vibrationPattern = longArrayOf(0, 400, 250, 400)
          enableLights(true)
          lightColor = android.graphics.Color.GREEN
          lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val silentChannel = NotificationChannel(
          INCOMING_SILENT_CHANNEL_ID,
          "Входящие вызовы (тихо)",
          NotificationManager.IMPORTANCE_LOW
        ).apply {
          description = "Тихая карточка входящего вызова (окно вызова уже показано)"
          setSound(null, ringtoneAttrs)
          enableVibration(false)
          setShowBadge(false)
          lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val activeChannel = NotificationChannel(
          ACTIVE_CHANNEL_ID,
          "Текущий вызов",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "Текущий разговор: таймер и управление звонком"
          setSound(null, ringtoneAttrs)
          enableVibration(false)
          setShowBadge(false)
          lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val missedChannel = NotificationChannel(
          MISSED_CHANNEL_ID,
          "Пропущенные вызовы",
          NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
          description = "Уведомления о пропущенных звонках"
          lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        notificationManager.createNotificationChannel(incomingChannel)
        notificationManager.createNotificationChannel(silentChannel)
        notificationManager.createNotificationChannel(activeChannel)
        notificationManager.createNotificationChannel(missedChannel)
      } catch (_: Exception) {}
    }
  }

  private fun canPostNotifications(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
  }

  private fun callerPerson(name: String, number: String): Person {
    val displayName = if (name.isNotBlank() && name != number) name else number.ifBlank { "Неизвестный номер" }
    return Person.Builder()
      .setName(displayName)
      .setImportant(true)
      .build()
  }

  private fun callActivityIntent(context: Context, action: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, InCallActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_SINGLE_TOP or
        Intent.FLAG_ACTIVITY_CLEAR_TOP
      this.action = action
    }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  private fun broadcastIntent(context: Context, requestCode: Int, action: String): PendingIntent {
    val intent = Intent(context, CallActionReceiver::class.java).apply {
      this.action = action
    }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  fun showIncomingCallNotification(
    context: Context,
    number: String,
    name: String,
    photoUri: String? = null,
    silent: Boolean = false
  ) {
    try {
      if (!canPostNotifications(context)) return
      setupNotificationChannels(context)

      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return

      val displayName = if (name.isNotBlank() && name != number) name else number
      val displaySub = if (name.isNotBlank() && name != number) number else "Входящий вызов"

      val fullScreenPendingIntent = callActivityIntent(context, "ACTION_INCOMING_CALL", 0)
      val answerPendingIntent = callActivityIntent(context, "ACTION_ANSWER_CALL", 1)
      val rejectPendingIntent = broadcastIntent(context, 2, CallActionReceiver.ACTION_REJECT)

      val canUseFullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        notificationManager.canUseFullScreenIntent()

      val builder = NotificationCompat.Builder(
        context,
        if (silent) INCOMING_SILENT_CHANNEL_ID else INCOMING_CHANNEL_ID
      )
        .setSmallIcon(R.drawable.ic_stat_phone)
        .setContentTitle(displayName)
        .setContentText(displaySub)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setPriority(if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setOnlyAlertOnce(true)
        .setContentIntent(fullScreenPendingIntent)
        .setFullScreenIntent(fullScreenPendingIntent, !silent && canUseFullScreen)
        .setSilent(silent)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setRequestPromotedOngoing(true)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setStyle(
          NotificationCompat.CallStyle.forIncomingCall(
            callerPerson(name, number),
            rejectPendingIntent,
            answerPendingIntent
          )
        )
      } else {
        builder.addAction(R.drawable.ic_call_decline, "Отклонить", rejectPendingIntent)
        builder.addAction(R.drawable.ic_call_answer, "Ответить", answerPendingIntent)
      }

      val notification = builder.build()
      notificationManager.notify(INCOMING_NOTIFICATION_ID, notification)
      if (context is CallService) {
        context.startCallForeground(notification, INCOMING_NOTIFICATION_ID)
      }
    } catch (_: Exception) {}
  }

  fun buildActiveCallNotification(
    context: Context,
    number: String,
    name: String,
    durationSec: Long = 0L,
    statusLabel: String? = null,
    connectTimeMillis: Long = 0L,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = false
  ): android.app.Notification {
    setupNotificationChannels(context)

    val displayName = if (name.isNotBlank() && name != number) name else number

    val contentPendingIntent = callActivityIntent(context, "ACTION_OPEN_CALL", 3)
    val endPendingIntent = broadcastIntent(context, 4, CallActionReceiver.ACTION_END)
    val mutePendingIntent = broadcastIntent(context, 5, CallActionReceiver.ACTION_TOGGLE_MUTE)
    val speakerPendingIntent = broadcastIntent(context, 6, CallActionReceiver.ACTION_TOGGLE_SPEAKER)

    val builder = NotificationCompat.Builder(context, ACTIVE_CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_phone)
      .setContentTitle(displayName)
      .setContentText(statusLabel ?: "Разговор")
      .setCategory(NotificationCompat.CATEGORY_CALL)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setAutoCancel(false)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
      .setContentIntent(contentPendingIntent)
      .setRequestPromotedOngoing(true)
      .addAction(
        if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic,
        if (isMuted) "Включить микрофон" else "Выключить микрофон",
        mutePendingIntent
      )
      .addAction(
        if (isSpeakerOn) R.drawable.ic_volume_up else R.drawable.ic_volume_off,
        if (isSpeakerOn) "Динамик вкл." else "Динамик",
        speakerPendingIntent
      )

    if (connectTimeMillis > 0L) {
      builder.setWhen(connectTimeMillis)
      builder.setShowWhen(true)
      builder.setUsesChronometer(true)
    } else {
      builder.setWhen(System.currentTimeMillis())
      builder.setShowWhen(false)
      builder.setUsesChronometer(false)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      builder.setStyle(
        NotificationCompat.CallStyle.forOngoingCall(
          callerPerson(name, number),
          endPendingIntent
        )
      )
    } else {
      builder.addAction(R.drawable.ic_call_decline, "Завершить", endPendingIntent)
    }

    return builder.build()
  }

  fun showActiveCallNotification(
    context: Context,
    number: String,
    name: String,
    durationSec: Long = 0L,
    statusLabel: String? = null,
    connectTimeMillis: Long = 0L,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = false
  ) {
    try {
      cancelIncomingNotification(context)

      if (!canPostNotifications(context)) return

      val notification = buildActiveCallNotification(
        context = context,
        number = number,
        name = name,
        durationSec = durationSec,
        statusLabel = statusLabel,
        connectTimeMillis = connectTimeMillis,
        isMuted = isMuted,
        isSpeakerOn = isSpeakerOn
      )
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.notify(ACTIVE_NOTIFICATION_ID, notification)

      if (context is CallService) {
        context.startCallForeground(notification, ACTIVE_NOTIFICATION_ID)
      }
    } catch (_: Exception) {}
  }

  fun showMissedCallNotification(context: Context, number: String, name: String) {
    try {
      if (!canPostNotifications(context)) return
      setupNotificationChannels(context)

      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return

      cancelIncomingNotification(context)

      val displayName = if (name.isNotBlank() && name != number) name else number
      val subText = if (name.isNotBlank() && name != number) number else "Пропущенный вызов"

      val callbackIntent = Intent(context, CallActionReceiver::class.java).apply {
        action = CallActionReceiver.ACTION_CALLBACK
        putExtra("EXTRA_NUMBER", number)
        putExtra("EXTRA_NAME", name)
      }
      val callbackPi = PendingIntent.getBroadcast(
        context,
        (MISSED_NOTIFICATION_BASE_ID + System.currentTimeMillis() % 1000).toInt(),
        callbackIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val cleanNumber = number.trim().filterIndexed { index, c -> c.isDigit() || (index == 0 && c == '+') }
      val smsIntent = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:${android.net.Uri.encode(cleanNumber)}")).apply {
        putExtra("address", cleanNumber)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
      val smsPendingIntent = PendingIntent.getActivity(
        context,
        (MISSED_NOTIFICATION_BASE_ID + 1).toInt(),
        smsIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val builder = NotificationCompat.Builder(context, MISSED_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_phone)
        .setContentTitle("Пропущенный вызов")
        .setContentText("$displayName • $subText")
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .addAction(R.drawable.ic_stat_phone, "Перезвонить", callbackPi)
        .addAction(R.drawable.ic_stat_phone, "Сообщение", smsPendingIntent)

      val notifId = MISSED_NOTIFICATION_BASE_ID + (System.currentTimeMillis() % 100).toInt()
      notificationManager.notify(notifId, builder.build())
    } catch (_: Exception) {}
  }

  fun cancelIncomingNotification(context: Context) {
    try {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancel(INCOMING_NOTIFICATION_ID)
    } catch (_: Exception) {}
  }

  fun cancelActiveNotification(context: Context) {
    try {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancel(ACTIVE_NOTIFICATION_ID)
    } catch (_: Exception) {}
  }

  fun cancelAllCallNotifications(context: Context) {
    cancelIncomingNotification(context)
    cancelActiveNotification(context)
  }
}


