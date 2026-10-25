package org.openui.phone.util

import android.content.Context
import android.content.Intent
import android.net.Uri

object SmsHelper {
  fun openSmsConversation(context: Context, rawNumber: String) {
    if (rawNumber.isBlank()) return
    val cleanNumber = rawNumber.trim().filterIndexed { index, c ->
      c.isDigit() || (index == 0 && c == '+')
    }
    if (cleanNumber.isEmpty()) return

    val uri = Uri.parse("smsto:${Uri.encode(cleanNumber)}")
    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
      putExtra("address", cleanNumber)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    try {
      context.startActivity(intent)
    } catch (_: Exception) {
      try {
        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
          data = Uri.parse("sms:${Uri.encode(cleanNumber)}")
          putExtra("address", cleanNumber)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallbackIntent)
      } catch (_: Exception) {}
    }
  }
}
