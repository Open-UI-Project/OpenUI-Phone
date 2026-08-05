package org.openui.phone.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import org.openui.phone.MainActivity
import org.openui.phone.R

object CallNotificationManager {

  private const val INCOMING_CHANNEL_ID = "incoming_calls_channel"
  private const val ACTIVE_CHANNEL_ID = "active_calls_channel"
  private const val MISSED_CHANNEL_ID = "missed_calls_channel"

  private const val INCOMING_NOTIFICATION_ID = 1001
  private const val ACTIVE_NOTIFICATION_ID = 1002
  private const val MISSED_NOTIFICATION_BASE_ID = 2000

  fun setupNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return

      // Incoming Call Channel (High Importance, Ring/Vibrate)
      val incomingChannel = NotificationChannel(
        INCOMING_CHANNEL_ID,
        "Входящие вызовы",
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Уведомления о входящих звонках"
        setSound(null, null)
        enableVibration(true)
        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
      }

      // Active Call Channel (Ongoing)
      val activeChannel = NotificationChannel(
        ACTIVE_CHANNEL_ID,
        "Текущий вызов",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "Уведомления о текущем разговоре"
        setSound(null, null)
        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
      }

      // Missed Call Channel
      val missedChannel = NotificationChannel(
        MISSED_CHANNEL_ID,
        "Пропущенные вызовы",
        NotificationManager.IMPORTANCE_DEFAULT
      ).apply {
        description = "Уведомления о пропущенных звонках"
        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
      }

      notificationManager.createNotificationChannel(incomingChannel)
      notificationManager.createNotificationChannel(activeChannel)
      notificationManager.createNotificationChannel(missedChannel)
    }
  }

  fun showIncomingCallNotification(context: Context, number: String, name: String, photoUri: String? = null) {
    setupNotificationChannels(context)

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return

    val displayName = if (name.isNotBlank() && name != number) name else number
    val displaySub = if (name.isNotBlank() && name != number) number else "Входящий вызов"

    // Fullscreen / Tap Intent to open app
    val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      action = "ACTION_INCOMING_CALL"
    }
    val fullScreenPendingIntent = PendingIntent.getActivity(
      context,
      0,
      fullScreenIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // Action Answer
    val answerIntent = Intent(context, CallActionReceiver::class.java).apply {
      action = CallActionReceiver.ACTION_ANSWER
    }
    val answerPendingIntent = PendingIntent.getBroadcast(
      context,
      1,
      answerIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // Action Reject
    val rejectIntent = Intent(context, CallActionReceiver::class.java).apply {
      action = CallActionReceiver.ACTION_REJECT
    }
    val rejectPendingIntent = PendingIntent.getBroadcast(
      context,
      2,
      rejectIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, INCOMING_CHANNEL_ID)
      .setSmallIcon(R.drawable.app_icon)
      .setContentTitle(displayName)
      .setContentText(displaySub)
      .setCategory(NotificationCompat.CATEGORY_CALL)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setAutoCancel(false)
      .setContentIntent(fullScreenPendingIntent)
      .setFullScreenIntent(fullScreenPendingIntent, true)
      .addAction(
        R.drawable.app_icon,
        "Отклонить",
        rejectPendingIntent
      )
      .addAction(
        R.drawable.app_icon,
        "Ответить",
        answerPendingIntent
      )

    notificationManager.notify(INCOMING_NOTIFICATION_ID, builder.build())
  }

  fun showActiveCallNotification(context: Context, number: String, name: String, durationSec: Long = 0L) {
    setupNotificationChannels(context)

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return

    cancelIncomingNotification(context)

    val displayName = if (name.isNotBlank() && name != number) name else number
    val mins = durationSec / 60
    val secs = durationSec % 60
    val durationText = String.format("%02d:%02d", mins, secs)

    val contentIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pendingContentIntent = PendingIntent.getActivity(
      context,
      3,
      contentIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val endCallIntent = Intent(context, CallActionReceiver::class.java).apply {
      action = CallActionReceiver.ACTION_END
    }
    val endCallPendingIntent = PendingIntent.getBroadcast(
      context,
      4,
      endCallIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, ACTIVE_CHANNEL_ID)
      .setSmallIcon(R.drawable.app_icon)
      .setContentTitle(displayName)
      .setContentText("Разговор ($durationText)")
      .setCategory(NotificationCompat.CATEGORY_CALL)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setOngoing(true)
      .setContentIntent(pendingContentIntent)
      .addAction(
        R.drawable.app_icon,
        "Завершить",
        endCallPendingIntent
      )

    notificationManager.notify(ACTIVE_NOTIFICATION_ID, builder.build())
  }

  fun showMissedCallNotification(context: Context, number: String, name: String) {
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
    val callbackPendingIntent = PendingIntent.getBroadcast(
      context,
      (MISSED_NOTIFICATION_BASE_ID + System.currentTimeMillis() % 1000).toInt(),
      callbackIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    val smsPendingIntent = PendingIntent.getActivity(
      context,
      (MISSED_NOTIFICATION_BASE_ID + 1).toInt(),
      smsIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, MISSED_CHANNEL_ID)
      .setSmallIcon(R.drawable.app_icon)
      .setContentTitle("Пропущенный вызов")
      .setContentText("$displayName • $subText")
      .setCategory(NotificationCompat.CATEGORY_CALL)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .addAction(
        R.drawable.app_icon,
        "Перезвонить",
        callbackPendingIntent
      )
      .addAction(
        R.drawable.app_icon,
        "Сообщение",
        smsPendingIntent
      )

    val notifId = MISSED_NOTIFICATION_BASE_ID + (System.currentTimeMillis() % 100).toInt()
    notificationManager.notify(notifId, builder.build())
  }

  fun cancelIncomingNotification(context: Context) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.cancel(INCOMING_NOTIFICATION_ID)
  }

  fun cancelActiveNotification(context: Context) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.cancel(ACTIVE_NOTIFICATION_ID)
  }

  fun cancelAllCallNotifications(context: Context) {
    cancelIncomingNotification(context)
    cancelActiveNotification(context)
  }
}
