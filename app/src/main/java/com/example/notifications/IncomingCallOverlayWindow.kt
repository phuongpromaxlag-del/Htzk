package com.example.notifications

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.CallRecord

/**
 * Optional floating incoming-call overlay window displayed over other apps
 * ONLY when the user explicitly grants SYSTEM_ALERT_WINDOW ("Hiển thị trên ứng dụng khác").
 */
object IncomingCallOverlayWindow {
    private var overlayView: View? = null
    private var activeCallId: String? = null
    private var windowManager: WindowManager? = null

    fun canDrawOverlays(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun show(
        context: Context,
        call: CallRecord,
        onAccept: () -> Unit,
        onDecline: () -> Unit
    ) {
        if (!canDrawOverlays(context)) return
        if (activeCallId == call.id && overlayView != null) return
        dismiss()

        val appCtx = context.applicationContext
        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        activeCallId = call.id

        val dp = { value: Int ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value.toFloat(),
                appCtx.resources.displayMetrics
            ).toInt()
        }

        val container = LinearLayout(appCtx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF151922"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#FF2DD4BF"))
            }
            elevation = dp(12).toFloat()
        }

        val title = TextView(appCtx).apply {
            text = call.callerName.ifBlank { "Thành viên HTZK" }
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val subtitle = TextView(appCtx).apply {
            text = if (call.callType == "video") "Cuộc gọi video đến • HTZK Team" else "Cuộc gọi thoại đến • HTZK Team"
            setTextColor(Color.parseColor("#FF2DD4BF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(2), 0, dp(10))
        }

        val btnRow = LinearLayout(appCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val declineBtn = Button(appCtx).apply {
            text = "Từ chối"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFF43F5E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener {
                dismiss()
                onDecline()
            }
        }

        val spacer = View(appCtx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), 1)
        }

        val acceptBtn = Button(appCtx).apply {
            text = "Nghe máy"
            setTextColor(Color.parseColor("#FF0B0E14"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF2DD4BF"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(18), dp(8), dp(18), dp(8))
            setOnClickListener {
                dismiss()
                val intent = Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(HtzkNotificationHelper.EXTRA_CALL_ID, call.id)
                    putExtra(HtzkNotificationHelper.EXTRA_CALL_ACTION, HtzkNotificationHelper.ACTION_ACCEPT_CALL)
                }
                runCatching { appCtx.startActivity(intent) }
                onAccept()
            }
        }

        btnRow.addView(declineBtn)
        btnRow.addView(spacer)
        btnRow.addView(acceptBtn)

        container.addView(title)
        container.addView(subtitle)
        container.addView(btnRow)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }

        runCatching {
            wm.addView(container, params)
            overlayView = container
        }
    }

    fun dismiss() {
        val view = overlayView
        val wm = windowManager
        if (view != null && wm != null) {
            runCatching { wm.removeView(view) }
        }
        overlayView = null
        activeCallId = null
    }
}
