package org.openui.phone.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.openui.phone.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Compact semi-transparent floating call window ("Dynamic Island" style):
 * - RINGING: avatar/name + round icon-only Decline / Answer buttons.
 * - ACTIVE: avatar/name/timer + round icon-only Mic / Speaker(route) / End.
 *
 * Window uses WRAP_CONTENT + FLAG_NOT_TOUCH_MODAL, so it never blocks touches
 * outside its own small card. Shown only while the full InCallActivity is not
 * on screen.
 */
object IncomingCallOverlay {
  private enum class Mode { HIDDEN, RINGING, ACTIVE }

  private var windowManager: WindowManager? = null
  private var root: FrameLayout? = null
  private var params: WindowManager.LayoutParams? = null
  private var mode = Mode.HIDDEN
  private var lastState: ActiveCallState? = null

  private var titleView: TextView? = null
  private var subtitleView: TextView? = null
  private var avatarView: TextView? = null

  private var cachedMuted = false
  private var cachedSpeaker = false
  private var cachedRoute = -1
  private var cachedName = ""
  private var cachedNumber = ""
  private var userMoved = false
  private var positioned = false

  fun canOverlay(context: Context): Boolean = try {
    Settings.canDrawOverlays(context.applicationContext)
  } catch (_: Exception) {
    false
  }

  fun isVisible(): Boolean = root != null
  fun isRinging(): Boolean = mode == Mode.RINGING

  fun showRinging(context: Context, state: ActiveCallState): Boolean {
    if (!canOverlay(context)) return false
    if (!ensureWindow(context)) return false
    lastState = state
    if (mode != Mode.RINGING) {
      mode = Mode.RINGING
      buildRinging(context, state)
    } else {
      updateTexts(state)
    }
    return true
  }

  fun showActive(context: Context, state: ActiveCallState): Boolean {
    if (!canOverlay(context)) return false
    if (!ensureWindow(context)) return false
    lastState = state
    val needsRebuild = mode != Mode.ACTIVE ||
      cachedMuted != state.isMuted ||
      cachedSpeaker != state.isSpeakerOn ||
      cachedRoute != state.audioRoute ||
      cachedName != state.name ||
      cachedNumber != state.number
    if (needsRebuild) {
      cachedMuted = state.isMuted
      cachedSpeaker = state.isSpeakerOn
      cachedRoute = state.audioRoute
      cachedName = state.name
      cachedNumber = state.number
      mode = Mode.ACTIVE
      buildActive(context, state)
    } else {
      updateTexts(state)
    }
    return true
  }

  fun update(state: ActiveCallState) {
    if (root == null) return
    lastState = state
    try {
      when (mode) {
        Mode.RINGING -> updateTexts(state)
        Mode.ACTIVE -> {
          updateTexts(state)
          if (cachedMuted != state.isMuted || cachedSpeaker != state.isSpeakerOn ||
            cachedRoute != state.audioRoute
          ) {
            val ctx = root?.context ?: return
            cachedMuted = state.isMuted
            cachedSpeaker = state.isSpeakerOn
            cachedRoute = state.audioRoute
            buildActive(ctx, state)
          }
        }
        Mode.HIDDEN -> {}
      }
    } catch (_: Throwable) {}
  }

  fun hide() {
    val view = root ?: return
    val wm = windowManager
    root = null
    windowManager = null
    params = null
    titleView = null
    subtitleView = null
    avatarView = null
    mode = Mode.HIDDEN
    lastState = null
    positioned = false
    userMoved = false
    try {
      view.animate().cancel()
      view.animate()
        .translationY(-view.height.toFloat() - 40f)
        .alpha(0f)
        .setDuration(160)
        .withEndAction {
          try {
            wm?.removeView(view)
          } catch (_: Exception) {}
        }
        .start()
    } catch (_: Exception) {
      try {
        wm?.removeView(view)
      } catch (_: Exception) {}
    }
  }

  private fun buildRinging(context: Context, state: ActiveCallState) {
    val ctx = context.applicationContext
    val density = ctx.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).roundToInt()

    val card = buildCard(ctx, ::dp)
    val header = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    val avatar = TextView(ctx).apply {
      setTextColor(Color.WHITE)
      textSize = 15f
      setTypeface(typeface, Typeface.BOLD)
      gravity = Gravity.CENTER
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#33FFFFFF"))
      }
    }
    header.addView(avatar, LinearLayout.LayoutParams(dp(40), dp(40)))
    val texts = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(9), 0, dp(8), 0)
    }
    val title = TextView(ctx).apply {
      setTextColor(Color.WHITE)
      textSize = 14f
      setTypeface(typeface, Typeface.BOLD)
      maxLines = 1
      ellipsize = TextUtils.TruncateAt.END
      maxWidth = dp(125)
    }
    val subtitle = TextView(ctx).apply {
      setTextColor(Color.parseColor("#B3FFFFFF"))
      textSize = 11f
      maxLines = 1
      ellipsize = TextUtils.TruncateAt.END
      maxWidth = dp(125)
    }
    texts.addView(title)
    texts.addView(subtitle)
    header.addView(texts, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    card.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

    val buttons = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    buttons.addView(
      roundButton(ctx, R.drawable.ic_call_decline, "#FF453A", "Отклонить", ::dp) {
        InCallManager.rejectCall()
        hide()
      },
      LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(6) }
    )
    buttons.addView(
      roundButton(ctx, R.drawable.ic_call_answer, "#34C759", "Ответить", ::dp) {
        InCallManager.answerCall()
      },
      LinearLayout.LayoutParams(dp(40), dp(40))
    )
    card.addView(buttons, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

    attachDrag(header) { InCallManager.openCallUi(ctx, force = true) }

    root?.removeAllViews()
    root?.addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    titleView = title
    subtitleView = subtitle
    avatarView = avatar
    updateTexts(state)
    afterLayout()
  }

  private fun buildActive(context: Context, state: ActiveCallState) {
    val ctx = context.applicationContext
    val density = ctx.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).roundToInt()

    val card = buildCard(ctx, ::dp)
    val header = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    val avatar = TextView(ctx).apply {
      setTextColor(Color.WHITE)
      textSize = 13f
      setTypeface(typeface, Typeface.BOLD)
      gravity = Gravity.CENTER
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#33FFFFFF"))
      }
    }
    header.addView(avatar, LinearLayout.LayoutParams(dp(36), dp(36)))
    val texts = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(8), 0, dp(6), 0)
    }
    val title = TextView(ctx).apply {
      setTextColor(Color.WHITE)
      textSize = 13f
      setTypeface(typeface, Typeface.BOLD)
      maxLines = 1
      ellipsize = TextUtils.TruncateAt.END
      maxWidth = dp(115)
    }
    val subtitle = TextView(ctx).apply {
      setTextColor(Color.parseColor("#B3FFFFFF"))
      textSize = 10f
      maxLines = 1
      ellipsize = TextUtils.TruncateAt.END
      maxWidth = dp(115)
    }
    texts.addView(title)
    texts.addView(subtitle)
    header.addView(texts, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    card.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

    val buttons = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    val audioIcon = when {
      state.isBluetoothConnected -> R.drawable.ic_bluetooth
      state.isWiredHeadsetConnected -> R.drawable.ic_headset
      state.isSpeakerOn -> R.drawable.ic_volume_up
      else -> R.drawable.ic_volume_off
    }
    val audioActive = state.isSpeakerOn || state.isBluetoothConnected || state.isWiredHeadsetConnected
    buttons.addView(
      roundButton(ctx, audioIcon, if (audioActive) "#2E7D32" else "#26FFFFFF", "Динамик", ::dp) {
        val s = InCallManager.activeCall.value ?: return@roundButton
        val hasHeadphones = s.isBluetoothConnected || s.isWiredHeadsetConnected ||
          s.isBluetoothAvailable || s.isWiredHeadsetAvailable
        if (hasHeadphones) InCallManager.cycleAudioRoute() else InCallManager.toggleSpeaker()
      },
      LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(5) }
    )
    buttons.addView(
      roundButton(
        ctx,
        if (state.isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic,
        if (state.isMuted) "#8E2A2A" else "#26FFFFFF",
        "Микрофон",
        ::dp
      ) { InCallManager.toggleMute() },
      LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(5) }
    )
    buttons.addView(
      roundButton(ctx, R.drawable.ic_call_decline, "#FF453A", "Завершить", ::dp) {
        InCallManager.endCall()
        hide()
      },
      LinearLayout.LayoutParams(dp(38), dp(38))
    )
    card.addView(buttons, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

    attachDrag(header) { InCallManager.openCallUi(ctx, force = true) }

    root?.removeAllViews()
    root?.addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    titleView = title
    subtitleView = subtitle
    avatarView = avatar
    updateTexts(state)
    afterLayout()
  }

  private fun buildCard(ctx: Context, dp: (Int) -> Int): LinearLayout {
    return LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(8), dp(6), dp(7), dp(6))
      background = GradientDrawable().apply {
        cornerRadius = dp(26).toFloat()
        setColor(Color.parseColor("#D91E1E2C"))
        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
      }
      elevation = dp(14).toFloat()
    }
  }

  private fun updateTexts(state: ActiveCallState) {
    val displayName = state.name.ifBlank { state.number }
    avatarView?.text = initials(displayName)
    titleView?.text = displayName
    subtitleView?.text = when (mode) {
      Mode.RINGING -> if (state.name.isNotBlank() && state.name != state.number) state.number else "Входящий вызов"
      Mode.ACTIVE -> "${durationText(state)} • ${state.audioRouteName}"
      Mode.HIDDEN -> ""
    }
  }

  private fun ensureWindow(context: Context): Boolean {
    if (root != null) return true
    return try {
      val ctx = context.applicationContext
      val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
      val density = ctx.resources.displayMetrics.density
      fun dp(v: Int): Int = (v * density).roundToInt()

      val container = FrameLayout(ctx).apply {
        setPadding(dp(4), dp(4), dp(4), dp(4))
      }
      val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      }
      val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        type,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        y = statusBarHeight(ctx) + dp(6)
      }
      windowManager = wm
      root = container
      params = lp
      positioned = false
      userMoved = false
      wm.addView(container, lp)
      container.alpha = 0f
      container.translationY = -dp(46).toFloat()
      container.animate()
        .translationY(0f)
        .alpha(1f)
        .setDuration(220)
        .start()
      true
    } catch (_: Exception) {
      hide()
      false
    }
  }

  private fun afterLayout() {
    val r = root ?: return
    r.post {
      val rr = root ?: return@post
      val ww = windowManager ?: return@post
      val pp = params ?: return@post
      val metrics = rr.resources.displayMetrics
      val maxX = (metrics.widthPixels - rr.width).coerceAtLeast(0)
      val maxY = (metrics.heightPixels - rr.height).coerceAtLeast(0)
      if (!positioned || !userMoved) {
        pp.x = maxX / 2
        positioned = true
      } else {
        pp.x = pp.x.coerceIn(0, maxX)
        pp.y = pp.y.coerceIn(0, maxY)
      }
      try {
        ww.updateViewLayout(rr, pp)
      } catch (_: Exception) {}
    }
  }

  private var dragDownX = 0f
  private var dragDownY = 0f
  private var dragStartX = 0
  private var dragStartY = 0
  private var dragMoved = false

  private fun attachDrag(view: View, onClick: (() -> Unit)?) {
    val density = view.resources.displayMetrics.density
    val touchSlop = (8 * density).toFloat()
    view.setOnTouchListener { v, event ->
      val ww = windowManager ?: return@setOnTouchListener false
      val pp = params ?: return@setOnTouchListener false
      val rr = root ?: return@setOnTouchListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          dragDownX = event.rawX
          dragDownY = event.rawY
          dragStartX = pp.x
          dragStartY = pp.y
          dragMoved = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = event.rawX - dragDownX
          val dy = event.rawY - dragDownY
          if (!dragMoved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
            dragMoved = true
            userMoved = true
          }
          if (dragMoved) {
            val metrics = rr.resources.displayMetrics
            val maxX = (metrics.widthPixels - rr.width).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - rr.height).coerceAtLeast(0)
            pp.x = (dragStartX + dx).toInt().coerceIn(0, maxX)
            pp.y = (dragStartY + dy).toInt().coerceIn(0, maxY)
            try {
              ww.updateViewLayout(rr, pp)
            } catch (_: Exception) {}
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!dragMoved && onClick != null) {
            v.post { onClick() }
          }
          true
        }
        MotionEvent.ACTION_CANCEL -> true
        else -> false
      }
    }
  }

  private fun roundButton(
    context: Context,
    iconRes: Int,
    color: String,
    description: String,
    dp: (Int) -> Int,
    onClick: () -> Unit
  ): ImageButton {
    return ImageButton(context).apply {
      setImageResource(iconRes)
      scaleType = ImageView.ScaleType.CENTER_INSIDE
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(color))
      }
      setPadding(dp(8), dp(8), dp(8), dp(8))
      contentDescription = description
      setOnClickListener { onClick() }
    }
  }

  private fun durationText(state: ActiveCallState): String {
    val minutes = state.durationSeconds / 60
    val seconds = state.durationSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
  }

  private fun initials(value: String): String {
    val parts = value.trim().split(" ").filter { it.isNotBlank() }
    val result = parts.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    return result.ifBlank { "#" }
  }

  private fun statusBarHeight(context: Context): Int {
    val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (id > 0) context.resources.getDimensionPixelSize(id) else 0
  }
}
