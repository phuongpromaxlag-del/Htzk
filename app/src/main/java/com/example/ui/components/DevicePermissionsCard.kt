package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notifications.BackgroundServicePreferences
import com.example.notifications.HtzkBackgroundService
import com.example.notifications.HtzkNotificationHelper
import com.example.notifications.IncomingCallOverlayWindow
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.i18n.trText
import com.example.ui.theme.HtzkMint

@Composable
fun DevicePermissionsCard(
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = LocalAppLanguage.current

    fun checkMic(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun checkCamera(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun checkBatteryUnrestricted(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    var notifGranted by remember { mutableStateOf(HtzkNotificationHelper.hasNotificationPermission(context)) }
    var overlayGranted by remember { mutableStateOf(IncomingCallOverlayWindow.canDrawOverlays(context)) }
    var micGranted by remember { mutableStateOf(checkMic()) }
    var camGranted by remember { mutableStateOf(checkCamera()) }
    var batteryUnrestricted by remember { mutableStateOf(checkBatteryUnrestricted()) }
    val bgEnabled by BackgroundServicePreferences.enabledFlow.collectAsStateWithLifecycle()
    val bgRunning by HtzkBackgroundService.isRunning.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        BackgroundServicePreferences.isEnabled(context)
        onDispose { }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = HtzkNotificationHelper.hasNotificationPermission(context)
                overlayGranted = IncomingCallOverlayWindow.canDrawOverlays(context)
                micGranted = checkMic()
                camGranted = checkCamera()
                batteryUnrestricted = checkBatteryUnrestricted()
                BackgroundServicePreferences.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (granted) {
            HtzkBackgroundService.startIfEnabled(context)
        }
        onShowFeedback(
            if (granted) trText(lang, "Đã bật thông báo trên thiết bị!", "Device notifications enabled!")
            else trText(lang, "Bạn có thể bật thông báo trong Cài đặt ứng dụng.", "You can enable notifications in app settings.")
        )
    }

    val callPermsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        micGranted = result[Manifest.permission.RECORD_AUDIO] == true || checkMic()
        camGranted = result[Manifest.permission.CAMERA] == true || checkCamera()
        onShowFeedback(
            if (micGranted) trText(lang, "Đã cấp quyền micro & camera cho cuộc gọi HTZK.", "Mic & camera permissions granted for calls.")
            else trText(lang, "Cần cấp quyền Micro để nói chuyện khi gọi điện.", "Microphone permission is required for voice calls.")
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr("Thông báo nền & Quyền", "Background & Permissions"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = null,
                    tint = if (bgEnabled && bgRunning) HtzkMint else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Chạy ngầm nhận thông báo", "Background notifications"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = when {
                            bgEnabled && bgRunning -> tr(
                                "Đang hoạt động • Vẫn nhận tin & cuộc gọi khi thoát app",
                                "Active • Receives messages & calls outside the app"
                            )
                            bgEnabled -> tr(
                                "Đã bật • Sẽ tự kích hoạt khi có kết nối",
                                "Enabled • Starts automatically when connected"
                            )
                            else -> tr(
                                "Đã tắt • Chỉ báo khi đang mở ứng dụng",
                                "Off • Alerts only while the app is open"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bgEnabled && bgRunning) HtzkMint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = bgEnabled,
                    onCheckedChange = { enabled ->
                        BackgroundServicePreferences.setEnabled(context, enabled)
                        if (enabled) {
                            HtzkBackgroundService.startIfEnabled(context)
                            onShowFeedback(
                                trText(
                                    lang,
                                    "Đã bật chạy ngầm nhận tin nhắn & cuộc gọi.",
                                    "Background alerts enabled."
                                )
                            )
                        } else {
                            HtzkBackgroundService.stop(context)
                            onShowFeedback(
                                trText(
                                    lang,
                                    "Đã tạm dừng dịch vụ chạy ngầm.",
                                    "Background service paused."
                                )
                            )
                        }
                    },
                    modifier = Modifier.testTag("toggle_background_service_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionStatusRow(
                icon = Icons.Outlined.NotificationsActive,
                title = tr("Thông báo trên thiết bị", "Device notifications"),
                subtitle = if (notifGranted) {
                    tr("Đang bật cho tin nhắn & cuộc gọi", "Enabled for messages & calls")
                } else {
                    tr("Cấp quyền để nhận thông báo nổi", "Allow heads-up alerts on device")
                },
                granted = notifGranted,
                buttonTestTag = "grant_notifications_button",
                grantedLabel = tr("Đã bật", "Enabled"),
                pendingLabel = tr("Cấp quyền", "Allow"),
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (!notifGranted) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onShowFeedback(
                                trText(
                                    lang,
                                    "Thông báo trên thiết bị đã được bật.",
                                    "Device notifications are already enabled."
                                )
                            )
                        }
                    } else {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionStatusRow(
                icon = Icons.Outlined.Layers,
                title = tr("Hiển thị trên ứng dụng khác", "Display over other apps"),
                subtitle = if (overlayGranted) {
                    tr("Đã cấp • Hiện cửa sổ cuộc gọi đến", "Allowed • Shows floating incoming calls")
                } else {
                    tr("Tùy chọn • Hiện popup cuộc gọi khi dùng app khác", "Optional • Floating call popup over other apps")
                },
                granted = overlayGranted,
                buttonTestTag = "grant_overlay_button",
                grantedLabel = tr("Đã bật", "Enabled"),
                pendingLabel = tr("Cấp quyền", "Allow"),
                onAction = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            onShowFeedback(
                                trText(
                                    lang,
                                    "Thiết bị không mở được mục cài đặt lớp phủ.",
                                    "Could not open overlay settings on this device."
                                )
                            )
                        }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionStatusRow(
                icon = Icons.Outlined.Mic,
                title = tr("Micro & Camera gọi trực tiếp", "Mic & Camera for calls"),
                subtitle = when {
                    micGranted && camGranted -> tr("Sẵn sàng gọi thoại & video trực tiếp", "Ready for voice & video calls")
                    micGranted -> tr("Sẵn sàng gọi thoại (chưa bật camera)", "Ready for voice calls (camera off)")
                    else -> tr("Cần cấp quyền Micro để nói chuyện", "Microphone needed to talk on calls")
                },
                granted = micGranted && camGranted,
                buttonTestTag = "grant_call_perms_button",
                grantedLabel = tr("Đã bật", "Enabled"),
                pendingLabel = tr("Cấp quyền", "Allow"),
                onAction = {
                    callPermsLauncher.launch(
                        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                    )
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionStatusRow(
                icon = Icons.Outlined.BatterySaver,
                title = tr("Không hạn chế pin nền", "Unrestricted battery"),
                subtitle = if (batteryUnrestricted) {
                    tr("Đã tối ưu • Khó bị máy tự đóng khi chạy ngầm", "Optimized • Less likely to be stopped")
                } else {
                    tr("Khuyên bật để máy không tự tắt thông báo nền", "Recommended to keep background alerts alive")
                },
                granted = batteryUnrestricted,
                buttonTestTag = "open_battery_settings_button",
                grantedLabel = tr("Đã bật", "Enabled"),
                pendingLabel = tr("Cài đặt", "Settings"),
                onAction = {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            val fallback = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(fallback) }
                                .onFailure {
                                    onShowFeedback(
                                        trText(
                                            lang,
                                            "Không mở được cài đặt pin trên máy này.",
                                            "Could not open battery settings on this device."
                                        )
                                    )
                                }
                        }
                }
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonTestTag: String,
    grantedLabel: String,
    pendingLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) HtzkMint else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) HtzkMint else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(buttonTestTag)
        ) {
            Text(
                text = if (granted) grantedLabel else pendingLabel,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
