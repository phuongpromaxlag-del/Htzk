package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ActivityNotification
import com.example.data.CallRecord

object HtzkNotificationHelper {
    const val CHANNEL_CALLS = "htzk_calls"
    const val CHANNEL_MESSAGES = "htzk_messages"
    const val CHANNEL_ACTIVITY = "htzk_activity"
    const val CHANNEL_BACKGROUND = "htzk_background"

    const val NOTIFICATION_ID_BACKGROUND = 10010

    const val EXTRA_NAV_TYPE = "extra_nav_type"
    const val EXTRA_TARGET_ID = "extra_target_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_ACTION = "extra_call_action"

    const val ACTION_ACCEPT_CALL = "accept_call"
    const val ACTION_DECLINE_CALL = "decline_call"
    const val ACTION_STOP_BACKGROUND = "com.example.htzk.ACTION_STOP_BACKGROUND"
    const val NAV_CHAT = "chat"
    const val NAV_ACTIVITY = "activity"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Cuộc gọi HTZK Team",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Hiển thị thông báo cuộc gọi thoại và video đến."
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600)
            setSound(ringtoneUri, ringAttrs)
        }

        val messageChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Tin nhắn HTZK Team",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Hiển thị thông báo khi có tin nhắn mới."
            enableVibration(true)
        }

        val activityChannel = NotificationChannel(
            CHANNEL_ACTIVITY,
            "Hoạt động cộng đồng",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lượt thích, bình luận và người theo dõi mới."
        }

        val backgroundChannel = NotificationChannel(
            CHANNEL_BACKGROUND,
            "Trạng thái chạy ngầm",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Giữ kết nối nhận tin nhắn và cuộc gọi khi bạn thoát ứng dụng."
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        nm.createNotificationChannels(
            listOf(callChannel, messageChannel, activityChannel, backgroundChannel)
        )
    }

    fun buildBackgroundServiceNotification(context: Context): android.app.Notification {
        ensureChannels(context)
        val openPending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BACKGROUND,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            context,
            NOTIFICATION_ID_BACKGROUND + 1,
            Intent(context, HtzkBackgroundService::class.java).apply {
                action = ACTION_STOP_BACKGROUND
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val en = HtzkAppState.isEnglish
        return NotificationCompat.Builder(context, CHANNEL_BACKGROUND)
            .setSmallIcon(R.drawable.ic_stat_htzk)
            .setContentTitle(if (en) "HTZK Team running in background" else "HTZK Team đang chạy nền")
            .setContentText(
                if (en) "Ready for incoming messages, comments, and calls"
                else "Sẵn sàng nhận tin nhắn, bình luận và cuộc gọi đến"
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, if (en) "Pause" else "Tạm dừng", stopPending)
            .build()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showIncomingCallNotification(context: Context, call: CallRecord) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val callerName = call.callerName.ifBlank { "Thành viên HTZK" }
        val callLabel = if (call.callType == "video") "Cuộc gọi video đến" else "Cuộc gọi thoại đến"

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CALL_ID, call.id)
            putExtra(EXTRA_CALL_ACTION, ACTION_ACCEPT_CALL)
        }
        val acceptPending = PendingIntent.getActivity(
            context,
            call.id.hashCode() + 1,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openPending = PendingIntent.getActivity(
            context,
            call.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_CALL_ID, call.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            putExtra(EXTRA_CALL_ID, call.id)
            putExtra(EXTRA_CALL_ACTION, ACTION_DECLINE_CALL)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            call.id.hashCode() + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val en = HtzkAppState.isEnglish
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_htzk)
            .setContentTitle(callerName)
            .setContentText(
                if (en) {
                    if (call.callType == "video") "Incoming video call • HTZK Team"
                    else "Incoming voice call • HTZK Team"
                } else {
                    "$callLabel • HTZK Team"
                }
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, if (en) "Decline" else "Từ chối", declinePending)
            .addAction(0, if (en) "Answer" else "Nghe máy", acceptPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(call.id.hashCode(), notification)
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        if (callId.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(callId.hashCode())
        }
    }

    fun showMessageNotification(
        context: Context,
        senderId: String,
        senderName: String,
        previewText: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAV_TYPE, NAV_CHAT)
            putExtra(EXTRA_TARGET_ID, senderId)
        }
        val pending = PendingIntent.getActivity(
            context,
            ("msg_$senderId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_htzk)
            .setContentTitle(senderName.ifBlank { if (HtzkAppState.isEnglish) "New message • HTZK Team" else "Tin nhắn mới • HTZK Team" })
            .setContentText(previewText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(("msg_$senderId").hashCode(), notification)
        }
    }

    fun showActivityNotification(context: Context, notif: ActivityNotification) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAV_TYPE, if (notif.type == "message" || notif.type == "call") NAV_CHAT else NAV_ACTIVITY)
            putExtra(EXTRA_TARGET_ID, notif.actorId)
        }
        val pending = PendingIntent.getActivity(
            context,
            notif.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_htzk)
            .setContentTitle("HTZK Team")
            .setContentText("${notif.actorName} ${notif.message}")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notif.id.hashCode(), notification)
        }
    }
}
